package mx.accessmap.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.List;

/**
 * Migra bases de datos creadas con la primera versión de AccessMap, que cargaba datos de ejemplo ficticios:
 * <ol>
 *   <li>Rellena las columnas nuevas ({@code source}, {@code community_edited}) en filas antiguas.</li>
 *   <li>Borra los 14 lugares ficticios y los usuarios de demostración ({@code @demo.mx}) con sus reseñas y reportes.</li>
 * </ol>
 * Los lugares que alguien agregó a mano se conservan como "agregados por la comunidad".
 * Es idempotente: si no hay nada que migrar, no hace nada.
 */
@Component
@Order(0) // antes de crear el administrador
@RequiredArgsConstructor
@Slf4j
public class LegacyDataCleanup implements CommandLineRunner {

    /** Nombres de los lugares ficticios de la versión anterior. */
    static final List<String> FICTIONAL_PLACES = List.of(
            "Biblioteca Pública Las Palmas", "Café Jacarandas", "Clínica Santa Fe del Centro", "Restaurante El Tlacoyo",
            "Museo de Arte Popular Tlahuica", "Plaza Comercial Centro Morelos", "Farmacia del Jardín",
            "Central de Autobuses Cuauhnáhuac", "Banco Popular — Sucursal Centro", "Hotel Casa Bugambilia",
            "Oficina de Trámites Municipales", "Librería La Hoja", "Jardín Las Fuentes", "Panadería San Juan");

    private final JdbcTemplate jdbc;

    /** Columnas que versiones anteriores crearon como ENUM de SQL: [tabla, columna, nulo permitido]. */
    private static final String[][] ENUM_COLUMNS = {
            {"places", "category", "NOT NULL"}, {"places", "level", "NOT NULL"}, {"places", "source", "NULL"},
            {"reports", "type", "NOT NULL"}, {"reports", "status", "NOT NULL"}, {"users", "role", "NOT NULL"}};

    @Override
    @Transactional
    public void run(String... args) {
        convertEnumColumnsToVarchar();
        // Versiones anteriores tenían el rol ADMIN (el administrador inicial): ahora es SUPERADMIN.
        int promoted = jdbc.update("update users set role = 'SUPERADMIN' where role = 'ADMIN'");
        if (promoted > 0) log.info("{} cuentas con el rol ADMIN pasaron a SUPERADMIN", promoted);
        jdbc.update("update places set source = 'COMUNIDAD' where source is null");
        jdbc.update("update places set community_edited = true where community_edited is null");
        recomputeLevels();

        String names = String.join(",", Collections.nCopies(FICTIONAL_PLACES.size(), "?"));
        Object[] params = FICTIONAL_PLACES.toArray();
        String fictional = "select id from places where osm_id is null and name in (" + names + ")";
        String demoUsers = "select id from users where email like '%@demo.mx'";

        int places = jdbc.queryForObject("select count(*) from (" + fictional + ") t", Integer.class, params);
        int users = jdbc.queryForObject("select count(*) from (" + demoUsers + ") t", Integer.class);
        if (places == 0 && users == 0) return;

        // Reseñas y reportes de los lugares ficticios o hechos por usuarios de demostración
        jdbc.update("delete from reviews where place_id in (" + fictional + ")", params);
        jdbc.update("delete from reports where place_id in (" + fictional + ")", params);
        jdbc.update("delete from reviews where user_id in (" + demoUsers + ")");
        jdbc.update("delete from reports where user_id in (" + demoUsers + ")");
        jdbc.update("delete from places where id in (" + fictional + ")", params);

        // Referencias restantes a usuarios de demostración
        jdbc.update("update places set created_by = null where created_by in (" + demoUsers + ")");
        jdbc.update("update places set updated_by = null where updated_by in (" + demoUsers + ")");
        jdbc.update("update reports set resolved_by = null where resolved_by in (" + demoUsers + ")");
        jdbc.update("delete from users where email like '%@demo.mx'");

        log.info("Datos de ejemplo de la versión anterior eliminados: {} lugares ficticios y {} usuarios de demostración.",
                places, users);
    }

    private static final List<String> FEATURE_COLUMNS = List.of(
            "f_rampa", "f_elevador", "f_bano", "f_estacionamiento", "f_puerta", "f_braille", "f_lsm", "f_perro");

    /**
     * Recalcula el nivel con la regla de {@link mx.accessmap.model.Features#computeLevel()}
     * (5–8 instalaciones = total, 1–4 = parcial, 0 = no accesible, sin datos = sin información).
     * Corrige los lugares guardados con reglas anteriores; si ya están bien, no cambia nada.
     */
    private void recomputeLevels() {
        String yes = FEATURE_COLUMNS.stream().map(c -> "(case when " + c + " = true then 1 else 0 end)")
                .collect(java.util.stream.Collectors.joining(" + "));
        String anyData = FEATURE_COLUMNS.stream().map(c -> c + " is not null")
                .collect(java.util.stream.Collectors.joining(" or "));
        String level = "(case when " + yes + " >= " + mx.accessmap.model.Features.MIN_TOTAL + " then 'TOTAL'"
                + " when " + yes + " >= 1 then 'PARCIAL'"
                + " when " + anyData + " then 'NO_ACCESIBLE'"
                + " else 'DESCONOCIDO' end)";
        int changed = jdbc.update("update places set level = " + level + " where level <> " + level);
        if (changed > 0) log.info("Nivel de accesibilidad recalculado en {} lugares (regla por número de instalaciones)", changed);
    }

    /**
     * Hibernate 6 crea los enums como tipo ENUM en H2 y MySQL; agregar un valor nuevo (p. ej. SANITARIO)
     * haría fallar los INSERT. Se convierten a VARCHAR, solo si aún son ENUM.
     */
    private void convertEnumColumnsToVarchar() {
        String db = jdbc.execute((java.sql.Connection c) -> c.getMetaData().getDatabaseProductName());
        boolean mysql = db != null && db.toLowerCase().contains("mysql");
        for (String[] col : ENUM_COLUMNS) {
            String type = jdbc.query(
                    "select data_type from information_schema.columns where lower(table_name) = ? and lower(column_name) = ?"
                            + (mysql ? " and table_schema = database()" : ""),
                    rs -> rs.next() ? rs.getString(1) : null, col[0], col[1]);
            if (type == null || !type.toUpperCase().startsWith("ENUM")) continue;
            String sql = mysql
                    ? "alter table " + col[0] + " modify " + col[1] + " varchar(30) " + col[2]
                    : "alter table " + col[0] + " alter column " + col[1] + " set data type varchar(30)";
            jdbc.execute(sql);
            log.info("Columna {}.{} convertida de ENUM a VARCHAR", col[0], col[1]);
        }
    }
}
