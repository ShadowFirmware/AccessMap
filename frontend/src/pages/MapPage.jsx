import { useCallback, useEffect, useMemo, useState } from 'react';
import { useLocation, useNavigate, useParams, useSearchParams } from 'react-router-dom';
import { api, errorMessage } from '../api/client.js';
import { useAuth } from '../context/AuthContext.jsx';
import { useToast } from '../context/ToastContext.jsx';
import { LEVEL_ORDER, LEVELS, MAP_CENTER, MIN_ZOOM } from '../constants.js';
import MapView from '../components/MapView.jsx';
import Filters from '../components/Filters.jsx';
import PlaceList from '../components/PlaceList.jsx';
import PlaceDetail from '../components/PlaceDetail.jsx';
import PlaceFormModal from '../components/PlaceFormModal.jsx';

const initialFilters = () => ({ q: '', category: '', levels: new Set(), features: new Set() });

export default function MapPage() {
  const { id } = useParams();
  const selectedId = id ? Number(id) : null;
  const [searchParams, setSearchParams] = useSearchParams();
  const navigate = useNavigate();
  const location = useLocation();
  const { user, loading: authLoading } = useAuth();
  const toast = useToast();

  const [filters, setFilters] = useState(initialFilters);
  const [places, setPlaces] = useState([]);
  const [total, setTotal] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [detail, setDetail] = useState(null);
  const [map, setMap] = useState(null);
  const [view, setView] = useState(null); // { bbox, zoom, center } del área visible
  const [userPos, setUserPos] = useState(null);
  const [picking, setPicking] = useState(false); // eligiendo en el mapa la ubicación del formulario abierto
  const [form, setForm] = useState(null); // { mode: 'create' | 'edit', latlng? } (latlng: punto elegido en el mapa)
  const [importing, setImporting] = useState(false);
  const [pending, setPending] = useState(0); // zonas que el servidor aún está trayendo de OpenStreetMap
  const [unavailable, setUnavailable] = useState(0); // zonas que OpenStreetMap no pudo entregar (se reintentan)
  const [poll, setPoll] = useState(0);
  const [geoResults, setGeoResults] = useState([]);
  const [version, setVersion] = useState(0);
  const reload = () => setVersion((v) => v + 1);
  const { isAdmin } = useAuth();

  const updateView = useCallback((m) => {
    const b = m.getBounds().pad(0.15); // un margen para que no "aparezcan" lugares al mover poco
    const r = (n) => n.toFixed(4);
    const c = m.getCenter();
    setView({
      bbox: `${r(b.getSouth())},${r(b.getWest())},${r(b.getNorth())},${r(b.getEast())}`,
      bounds: { south: b.getSouth(), west: b.getWest(), north: b.getNorth(), east: b.getEast() },
      zoom: m.getZoom(),
      center: { lat: c.lat, lng: c.lng },
    });
  }, []);

  useEffect(() => { if (map) map.whenReady(() => updateView(map)); }, [map, updateView]);

  /* ----- Carga de lugares del área visible (o búsqueda por texto en toda la base) ----- */
  const tooFar = !filters.q && view && view.zoom < MIN_ZOOM;
  useEffect(() => {
    if (!view) return;
    if (tooFar) { setPlaces([]); setTotal(0); setPending(0); setUnavailable(0); setLoading(false); return; }
    let cancelled = false;
    // Búsqueda por texto: en todo México, primero lo más cercano. Sin texto: el área visible.
    const where = filters.q ? { near: view.center } : { bbox: view.bbox };
    const t = setTimeout(() => {
      api.searchPlaces(filters, where)
        .then((r) => {
          if (cancelled) return;
          setPlaces(r.places); setTotal(r.total); setPending(r.pending); setUnavailable(r.unavailable); setError(null);
        })
        .catch((e) => { if (!cancelled) setError(errorMessage(e)); })
        .finally(() => { if (!cancelled) setLoading(false); });
    }, filters.q ? 300 : 150);
    return () => { cancelled = true; clearTimeout(t); };
  }, [filters, version, poll, view?.bbox, tooFar]); // eslint-disable-line react-hooks/exhaustive-deps

  // Mientras el servidor trae la zona de OpenStreetMap, se vuelve a consultar cada pocos segundos;
  // si OpenStreetMap no respondió, se vuelve a intentar cada minuto.
  useEffect(() => {
    if (!pending && !unavailable) return;
    const t = setTimeout(() => setPoll((n) => n + 1), pending ? 5000 : 60000);
    return () => clearTimeout(t);
  }, [pending, unavailable, poll]);

  /* ----- Búsqueda de ciudades y direcciones (Nominatim) para moverse por todo México ----- */
  useEffect(() => {
    const q = filters.q.trim();
    if (q.length < 3) { setGeoResults([]); return; }
    let cancelled = false;
    const t = setTimeout(() => {
      api.geoSearch(q).then((r) => { if (!cancelled) setGeoResults(r); }).catch(() => {});
    }, 700);
    return () => { cancelled = true; clearTimeout(t); };
  }, [filters.q]);

  function goTo(r) {
    const [s, w, n, e] = r.bbox ?? [r.lat, r.lng, r.lat, r.lng];
    if (r.kind === 'Estado') {
      map?.fitBounds([[s, w], [n, e]]); // se ve el estado completo; luego la persona se acerca a una ciudad
    } else {
      const big = n - s > 0.03 || e - w > 0.03; // ciudad o colonia → vista de zona; dirección → de cerca
      map?.setView([r.lat, r.lng], big ? 14 : 17);
    }
    setFilters((f) => ({ ...f, q: '' }));
    setGeoResults([]);
    if (selectedId) navigate('/');
  }

  async function importVisibleArea() {
    if (!view) return;
    if (!confirm('¿Importar o actualizar los lugares de OpenStreetMap en la zona visible? Puede tardar hasta un minuto.')) return;
    setImporting(true);
    try {
      const r = await api.importOsm(view.bounds);
      toast(`OpenStreetMap: ${r.created} lugares nuevos, ${r.updated} actualizados.`);
      reload();
    } catch (e) {
      toast(errorMessage(e));
    } finally {
      setImporting(false);
    }
  }

  /* ----- Detalle del lugar seleccionado ----- */
  useEffect(() => {
    if (!selectedId) { setDetail(null); return; }
    let cancelled = false;
    api.getPlace(selectedId)
      .then((d) => { if (!cancelled) setDetail(d); })
      .catch((e) => { toast(errorMessage(e)); navigate('/', { replace: true }); });
    return () => { cancelled = true; };
  }, [selectedId, version, navigate, toast]);

  useEffect(() => {
    if (map && detail) map.flyTo([detail.lat, detail.lng], Math.max(map.getZoom(), 17), { duration: 0.6 });
    // Solo al cambiar de lugar, no en cada recarga de datos.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [map, detail?.id]);

  /* ----- ?agregar=1 (desde el botón del encabezado) ----- */
  const requireLogin = useCallback((reason, from = location.pathname) => {
    navigate('/login', { state: { from, reason } });
  }, [navigate, location.pathname]);

  // Alta de lugares: solo el administrador (botón del encabezado o "Nuevo lugar" del panel de administración).
  useEffect(() => {
    if (!searchParams.get('agregar') || authLoading) return;
    if (!user) { requireLogin('Inicia sesión como administrador para agregar un lugar.', '/?agregar=1'); return; }
    setSearchParams({}, { replace: true });
    if (isAdmin) startAdd();
    else toast('Solo el administrador puede agregar lugares. Si falta uno, avísale con un reporte.');
  }, [searchParams, user, isAdmin, authLoading, requireLogin, setSearchParams, toast]);

  // ?editar=1 abre el formulario de edición (desde el catálogo de lugares del panel de administración).
  useEffect(() => {
    if (!searchParams.get('editar') || !detail || detail.id !== selectedId || authLoading) return;
    setSearchParams({}, { replace: true });
    if (isAdmin) setForm({ mode: 'edit' });
  }, [searchParams, detail, selectedId, isAdmin, authLoading, setSearchParams]);

  useEffect(() => {
    const onKey = (e) => {
      if (e.key !== 'Escape' || document.querySelector('dialog[open]')) return;
      if (picking) setPicking(false);
      else if (selectedId) navigate('/');
    };
    document.addEventListener('keydown', onKey);
    return () => document.removeEventListener('keydown', onKey);
  }, [picking, selectedId, navigate]);

  /* ----- Acciones ----- */
  const select = useCallback((pid) => navigate(`/lugar/${pid}`), [navigate]);

  // Abre el formulario de alta sin ubicación; se elige después con "Obtener del mapa".
  function startAdd() {
    if (!isAdmin) return;
    if (selectedId) navigate('/');
    setPicking(false);
    setForm({ mode: 'create', latlng: null });
  }

  /** Pone en el formulario el punto elegido en el mapa y lo vuelve a mostrar. */
  function pickLocation(latlng) {
    setForm((f) => (f ? { ...f, latlng: { lat: latlng.lat, lng: latlng.lng } } : f));
    setPicking(false);
  }

  async function savePlace(payload) {
    if (form.mode === 'edit') {
      await api.updatePlace(detail.id, payload);
      toast('Lugar actualizado.');
      setForm(null);
      reload();
    } else {
      const created = await api.createPlace(payload);
      toast('Lugar agregado.');
      setForm(null);
      reload();
      navigate(`/lugar/${created.id}`);
    }
  }

  const withReload = (fn, okMsg) => async (...args) => {
    try {
      await fn(...args);
      if (okMsg) toast(okMsg);
      reload();
    } catch (e) {
      toast(errorMessage(e));
    }
  };

  const legendCounts = useMemo(() => {
    const c = Object.fromEntries(LEVEL_ORDER.map((k) => [k, 0]));
    places.forEach((p) => { c[p.level]++; });
    return c;
  }, [places]);

  // El lugar abierto siempre se dibuja, aunque esté fuera del área cargada.
  const mapPlaces = useMemo(() => {
    if (!detail || places.some((p) => p.id === detail.id)) return places;
    return [...places, detail];
  }, [places, detail]);

  const origin = userPos || view?.center || { lat: MAP_CENTER[0], lng: MAP_CENTER[1] };

  return (
    <main className="layout" id="contenido">
      {tooFar && (
        <div className="zoom-hint" role="status">Acércate para ver los lugares</div>
      )}
      {!tooFar && pending > 0 && !filters.q && (
        <div className="zoom-hint loading-hint" role="status">
          <span className="spinner" aria-hidden="true" /> Trayendo los lugares de esta zona desde OpenStreetMap…
        </div>
      )}
      {!tooFar && !pending && unavailable > 0 && !filters.q && (
        <div className="zoom-hint warn-hint" role="status">
          OpenStreetMap no responde en este momento. Los lugares de esta zona se cargarán en cuanto vuelva.
        </div>
      )}
      <MapView
        places={mapPlaces}
        selectedId={selectedId}
        onSelect={select}
        onMapReady={setMap}
        addMode={picking}
        pendingLatLng={form?.latlng ?? null}
        userPos={userPos}
        onMapClick={(latlng) => picking && pickLocation(latlng)}
        onMove={updateView}
        onLocated={(latlng) => setUserPos({ lat: latlng.lat, lng: latlng.lng })}
        onLocateError={() => toast('No se pudo obtener tu ubicación.')}
      />

      <button type="button" className="locate-btn" title="Mi ubicación" aria-label="Centrar el mapa en mi ubicación"
              onClick={() => map?.locate({ setView: true, maxZoom: 16 })}>
        <svg viewBox="0 0 24 24" aria-hidden="true"><path d="M3 11 21 3l-8 18-2-8-8-2Z" fill="none" stroke="currentColor" strokeWidth="2" strokeLinejoin="round" /></svg>
      </button>

      <aside className="panel" aria-label="Lugares">
        <div className="search-box">
          <svg viewBox="0 0 24 24" aria-hidden="true"><circle cx="10.5" cy="10.5" r="6.5" fill="none" stroke="currentColor" strokeWidth="2" /><path d="M15.5 15.5 21 21" stroke="currentColor" strokeWidth="2" strokeLinecap="round" /></svg>
          <input type="search" placeholder="Buscar lugar, ciudad o dirección" aria-label="Buscar lugar, ciudad o dirección" autoComplete="off"
                 value={filters.q}
                 onChange={(e) => { setFilters({ ...filters, q: e.target.value }); if (selectedId) navigate('/'); }} />
        </div>

        <div className="panel-body">
          {selectedId ? (
            detail ? (
              <PlaceDetail
                place={detail}
                toast={toast}
                requireLogin={requireLogin}
                onClose={() => navigate('/')}
                onSelect={select}
                onEdit={() => setForm({ mode: 'edit' })}
                onDelete={async () => {
                  if (!confirm(`¿Eliminar "${detail.name}" con todas sus reseñas y reportes?`)) return;
                  try {
                    await api.deletePlace(detail.id);
                    toast('Lugar eliminado.');
                    navigate('/');
                    reload();
                  } catch (e) { toast(errorMessage(e)); }
                }}
                onReview={withReload((rating, comment) => api.saveReview(detail.id, rating, comment), '¡Gracias por tu reseña!')}
                onDeleteReview={withReload((rid) => api.deleteReview(rid), 'Reseña eliminada.')}
                onReport={withReload((type, text) => api.createReport(detail.id, type, text), 'Reporte enviado. ¡Gracias por avisar!')}
                onResolve={withReload((rid) => api.resolveReport(rid), 'Reporte marcado como resuelto.')}
              />
            ) : <p className="muted">Cargando…</p>
          ) : (
            <>
              {geoResults.length > 0 && (
                <div className="geo-results">
                  <p className="geo-title">Ir a una ciudad o dirección</p>
                  <ul>
                    {geoResults.map((r, i) => (
                      <li key={i}>
                        <button type="button" className="geo-result" onClick={() => goTo(r)}>
                          <span aria-hidden="true">📍</span>
                          <span>
                            <strong>{r.name}</strong> <span className="geo-kind">{r.kind}</span>
                            {r.detail && <small>{r.detail}</small>}
                          </span>
                        </button>
                      </li>
                    ))}
                  </ul>
                </div>
              )}
              <Filters filters={filters} onChange={setFilters} />
              <PlaceList places={places} total={total} origin={origin} loading={loading} error={error}
                         tooFar={tooFar} searching={!!filters.q} onSelect={select} onAdd={isAdmin ? startAdd : null} />
              {isAdmin && (
                <div className="admin-box">
                  <strong>Administración</strong>
                  <p>Trae lugares reales de OpenStreetMap para la zona que ves en el mapa, o actualiza los que ya existen.</p>
                  <button type="button" className="btn btn-small" onClick={importVisibleArea} disabled={importing || tooFar}>
                    {importing ? 'Importando…' : 'Importar de OpenStreetMap (zona visible)'}
                  </button>
                </div>
              )}
            </>
          )}
        </div>
      </aside>

      <div className="legend" aria-label="Leyenda">
        {LEVEL_ORDER.map((k) => (
          <span key={k} className="legend-item" title={`${LEVELS[k].label}: ${LEVELS[k].rule}`}>
            <span className={`dot lvl-${LEVELS[k].css}`} aria-hidden="true">{LEVELS[k].mark}</span>
            {LEVELS[k].short} <b>{legendCounts[k]}</b>
          </span>
        ))}
      </div>

      {/* "Obtener del mapa" en el formulario: se oculta el formulario y se elige el punto */}
      {picking && form && (
        <div className="add-banner" role="status">
          <span>Haz clic en el mapa donde está el lugar.</span>
          <button type="button" className="btn btn-small" onClick={() => pickLocation(map.getCenter())}>
            Usar centro del mapa
          </button>
          <button type="button" className="btn btn-small btn-ghost" onClick={() => setPicking(false)}>Cancelar</button>
        </div>
      )}

      {form && (
        <PlaceFormModal
          mode={form.mode}
          latlng={form.latlng}
          place={form.mode === 'edit' ? detail : null}
          hidden={picking}
          onPickLocation={() => setPicking(true)}
          onSubmit={savePlace}
          onClose={() => { setForm(null); setPicking(false); }}
        />
      )}
    </main>
  );
}
