import { FEATURES, LEVEL_ORDER, LEVELS } from '../constants.js';
import { useCategories } from '../context/CategoriesContext.jsx';

function toggle(set, key) {
  const next = new Set(set);
  if (next.has(key)) next.delete(key); else next.add(key);
  return next;
}

export default function Filters({ filters, onChange }) {
  const { categories } = useCategories();
  const active = filters.features.size + filters.levels.size + (filters.category ? 1 : 0);

  return (
    <details className="filters" open>
      <summary>Filtros de accesibilidad {active > 0 && <span className="count">{active}</span>}</summary>

      <fieldset>
        <legend>Debe contar con</legend>
        <div className="chips">
          {Object.entries(FEATURES).map(([k, f]) => (
            <button key={k} type="button" className="chip" aria-pressed={filters.features.has(k)}
                    onClick={() => onChange({ ...filters, features: toggle(filters.features, k) })}>
              <span aria-hidden="true">{f.icon}</span> {f.short}
            </button>
          ))}
        </div>
      </fieldset>

      <fieldset>
        <legend>Nivel de accesibilidad</legend>
        <div className="chips">
          {LEVEL_ORDER.map((k) => (
            <button key={k} type="button" className={`chip lvl-${LEVELS[k].css}`} aria-pressed={filters.levels.has(k)}
                    title={`${LEVELS[k].label}: ${LEVELS[k].rule}`}
                    onClick={() => onChange({ ...filters, levels: toggle(filters.levels, k) })}>
              <span className="dot" aria-hidden="true">{LEVELS[k].mark}</span> {LEVELS[k].short}
            </button>
          ))}
        </div>
      </fieldset>

      <label className="field">
        <span>Categoría</span>
        <select value={filters.category} onChange={(e) => onChange({ ...filters, category: e.target.value })}>
          <option value="">Todas las categorías</option>
          {Object.entries(categories).map(([k, c]) => <option key={k} value={k}>{c.icon} {c.label}</option>)}
        </select>
      </label>

      {active > 0 && (
        <button type="button" className="text-btn"
                onClick={() => onChange({ ...filters, category: '', levels: new Set(), features: new Set() })}>
          Limpiar filtros
        </button>
      )}
    </details>
  );
}
