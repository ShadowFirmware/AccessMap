package mx.accessmap.osm;

import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import mx.accessmap.model.OsmTile;
import mx.accessmap.repository.OsmTileRepository;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Carga bajo demanda: el mapa se divide en cuadros de 0.1° (unos 11 km). Cuando alguien mira una zona
 * cuyos cuadros aún no se han importado (o se importaron hace más de {@code refresh-days}), se piden
 * a Overpass en segundo plano. Así se cubre todo el país sin descargarlo completo de una vez.
 * <p>Las consultas se hacen de una en una, para respetar los límites de los servidores públicos de Overpass.
 */
@Service
@Slf4j
public class OsmAreaLoader {

    /** Cuadros por grado (10 → cuadros de 0.1°). Se trabaja con enteros para evitar errores de redondeo. */
    static final int PER_DEGREE = 10;
    private static final double EPS = 1e-7;
    /** Zonas más grandes que esto (mapa muy alejado) no se cargan automáticamente. */
    static final double MAX_AUTO_SPAN = 0.6;
    /** Si una zona falla (Overpass saturado), se espera esto antes de volver a intentarla. */
    private static final Duration RETRY_AFTER = Duration.ofMinutes(3);

    private final OsmProperties props;
    private final OsmTileRepository tiles;
    private final OsmImportService importService;
    private final ExecutorService worker = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "osm-zonas");
        t.setDaemon(true);
        return t;
    });
    private final Set<String> pending = ConcurrentHashMap.newKeySet();
    private final Map<String, Instant> failedUntil = new ConcurrentHashMap<>();

    public OsmAreaLoader(OsmProperties props, OsmTileRepository tiles, OsmImportService importService) {
        this.props = props;
        this.tiles = tiles;
        this.importService = importService;
    }

    /**
     * Estado de una zona del mapa.
     *
     * @param loading     cuadros que se están importando ahora
     * @param unavailable cuadros que no se pudieron importar (Overpass no respondió); se reintentan más tarde
     */
    public record ZoneStatus(int loading, int unavailable) {
        static final ZoneStatus COMPLETE = new ZoneStatus(0, 0);
    }

    /** Pide (si hace falta) los cuadros del área visible y dice cuántos faltan. */
    public ZoneStatus request(double[] bbox) {
        if (!props.autoLoad()) return ZoneStatus.COMPLETE;
        if (bbox[2] - bbox[0] > MAX_AUTO_SPAN || bbox[3] - bbox[1] > MAX_AUTO_SPAN) return ZoneStatus.COMPLETE;

        List<String> missing = missing(tilesIn(bbox));
        if (missing.isEmpty()) return ZoneStatus.COMPLETE;

        Instant now = Instant.now();
        List<String> toQueue = missing.stream()
                .filter(id -> !pending.contains(id))
                .filter(id -> failedUntil.getOrDefault(id, Instant.MIN).isBefore(now))
                .toList();
        if (!toQueue.isEmpty()) {
            pending.addAll(toQueue);
            worker.submit(() -> load(toQueue));
        }
        int loading = (int) missing.stream().filter(pending::contains).count();
        return new ZoneStatus(loading, missing.size() - loading);
    }

    public int pendingCount() {
        return pending.size();
    }

    /** Registra como importados los cuadros que quedan completamente dentro del área. */
    public void markImported(double south, double west, double north, double east) {
        Instant now = Instant.now();
        List<OsmTile> done = new ArrayList<>();
        for (int row = ceil(south); row < floor(north); row++) {
            for (int col = ceil(west); col < floor(east); col++) {
                done.add(new OsmTile(row + ":" + col, now));
            }
        }
        tiles.saveAll(done);
    }

    private void load(List<String> ids) {
        List<String> todo = missing(ids); // otra tarea pudo haberlos importado mientras esperaban
        try {
            if (todo.isEmpty()) return;
            double[] b = bounds(todo);
            String area = String.format(Locale.ROOT, "%.1f,%.1f,%.1f,%.1f", b[0], b[1], b[2], b[3]);
            var r = importService.fetchAndSave(OsmMapper.query(props.country(), b[0], b[1], b[2], b[3]),
                    Duration.ofSeconds(150), area);
            Instant now = Instant.now();
            tiles.saveAll(todo.stream().map(id -> new OsmTile(id, now)).toList());
            todo.forEach(failedUntil::remove);
            log.info("Zona {} cargada de OpenStreetMap: {} lugares nuevos, {} actualizados", area, r.created(), r.updated());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (Exception e) {
            Instant retry = Instant.now().plus(RETRY_AFTER);
            todo.forEach(id -> failedUntil.put(id, retry));
            log.warn("No se pudo cargar una zona de OpenStreetMap ({}); se reintentará cuando alguien la vuelva a ver.", e.toString());
        } finally {
            ids.forEach(pending::remove);
        }
    }

    /** Cuadros que aún no se han importado o cuya importación ya venció. */
    private List<String> missing(List<String> ids) {
        if (ids.isEmpty()) return ids;
        Instant since = Instant.now().minus(Duration.ofDays(props.refreshDays()));
        Set<String> fresh = new HashSet<>();
        tiles.findByIdInAndImportedAtAfter(ids, since).forEach(t -> fresh.add(t.getId()));
        return ids.stream().filter(id -> !fresh.contains(id)).toList();
    }

    /** Cuadros que tocan el área, sin los que quedan fuera del país. */
    List<String> tilesIn(double[] bbox) {
        double[] c = props.countryBboxValues();
        double s = Math.max(bbox[0], c[0]), w = Math.max(bbox[1], c[1]);
        double n = Math.min(bbox[2], c[2]), e = Math.min(bbox[3], c[3]);
        if (s >= n || w >= e) return List.of();
        List<String> ids = new ArrayList<>();
        for (int row = floor(s); row < ceil(n); row++) {
            for (int col = floor(w); col < ceil(e); col++) {
                ids.add(row + ":" + col);
            }
        }
        return ids;
    }

    /** Rectángulo que cubre todos los cuadros: sur, oeste, norte, este. */
    static double[] bounds(List<String> ids) {
        int minRow = Integer.MAX_VALUE, maxRow = Integer.MIN_VALUE, minCol = Integer.MAX_VALUE, maxCol = Integer.MIN_VALUE;
        for (String id : ids) {
            String[] p = id.split(":");
            int row = Integer.parseInt(p[0]), col = Integer.parseInt(p[1]);
            minRow = Math.min(minRow, row); maxRow = Math.max(maxRow, row);
            minCol = Math.min(minCol, col); maxCol = Math.max(maxCol, col);
        }
        double d = PER_DEGREE;
        return new double[]{minRow / d, minCol / d, (maxRow + 1) / d, (maxCol + 1) / d};
    }

    /** Índice del cuadro que contiene la coordenada (con tolerancia: 18.9 cae en 189, no en 188.99…). */
    private static int floor(double deg) {
        return (int) Math.floor(deg * PER_DEGREE + EPS);
    }

    private static int ceil(double deg) {
        return (int) Math.ceil(deg * PER_DEGREE - EPS);
    }

    @PreDestroy
    void shutdown() {
        worker.shutdownNow();
    }
}
