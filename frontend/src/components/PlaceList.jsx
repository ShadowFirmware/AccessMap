import { FEATURES, LEVELS } from '../constants.js';
import { useCategories } from '../context/CategoriesContext.jsx';
import { distance, fmtDist } from '../utils.js';
import { Stars } from './Stars.jsx';

const MAX_LIST = 100;

export default function PlaceList({ places, total, origin, loading, error, tooFar, searching, onSelect, onAdd }) {
  const { categories } = useCategories();
  if (error) return <p className="error-box" role="alert">{error}</p>;
  if (tooFar) return <p className="info-box">Acerca el mapa para ver los lugares de la zona, o busca uno por nombre.</p>;
  if (loading) return <p className="muted">Cargando lugares…</p>;

  const sorted = [...places].sort((a, b) => distance(origin, a) - distance(origin, b));
  const shown = sorted.slice(0, MAX_LIST);
  const where = searching ? '' : ' en esta zona';

  return (
    <>
      <p className="results-count" aria-live="polite">
        {total === 1 ? `1 lugar${where}` : `${total.toLocaleString('es-MX')} lugares${where}`}
        {total > places.length && <> · en el mapa se muestran {places.length} (primero los que tienen datos). Acércate para ver todos.</>}
        {shown.length < sorted.length && <> · aquí, los {MAX_LIST} más cercanos.</>}
      </p>
      {sorted.length === 0 ? (
        <p className="empty">
          No hay lugares que cumplan con los filtros{where}. Prueba quitar alguno o mover el mapa
          {onAdd ? <>, o <button type="button" className="text-btn" onClick={onAdd}>agrega un lugar nuevo</button>.</> : '.'}
        </p>
      ) : (
        <ul className="results">
          {shown.map((p) => {
            const lvl = LEVELS[p.level];
            const feats = Object.keys(FEATURES).filter((k) => p.features?.[k] === true);
            return (
              <li key={p.id}>
                <button type="button" className="result" onClick={() => onSelect(p.id)}>
                  <span className={`result-pin lvl-${lvl.css}`} aria-hidden="true">{categories[p.category]?.icon}</span>
                  <span className="result-main">
                    <span className="result-name">{p.name}</span>
                    <span className="result-meta">
                      <span className={`lvl-text lvl-${lvl.css}`}>{lvl.short}</span>
                      {' · '}{categories[p.category]?.label}{' · '}{fmtDist(distance(origin, p))}
                    </span>
                    {feats.length > 0 && (
                      <span className="result-feats">
                        {feats.map((k) => <span key={k} title={FEATURES[k].label}>{FEATURES[k].icon}</span>)}
                      </span>
                    )}
                  </span>
                  <span className="result-side">
                    {p.avgRating != null && <Stars value={p.avgRating} />}
                    {p.openReports > 0 && <span className="warn-pill" title="Reportes abiertos">⚠ {p.openReports}</span>}
                  </span>
                </button>
              </li>
            );
          })}
        </ul>
      )}
    </>
  );
}
