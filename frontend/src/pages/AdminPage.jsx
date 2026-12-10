import { useEffect, useState } from 'react';
import { Link, Navigate, useNavigate, useSearchParams } from 'react-router-dom';
import { api, errorMessage } from '../api/client.js';
import { useAuth } from '../context/AuthContext.jsx';
import { useCategories } from '../context/CategoriesContext.jsx';
import { useToast } from '../context/ToastContext.jsx';
import { LEVELS } from '../constants.js';
import Modal from '../components/Modal.jsx';

const TABS = [['lugares', 'Lugares'], ['categorias', 'Categorías']];
const PAGE = 50;

/** Vista del administrador (SUPERADMIN): catálogos de lugares y de categorías. */
export default function AdminPage() {
  const { user, loading, isAdmin } = useAuth();
  const [params, setParams] = useSearchParams();
  const tab = params.get('tab') === 'categorias' ? 'categorias' : 'lugares';

  if (loading) return <main className="page" id="contenido"><p className="muted center">Cargando…</p></main>;
  if (!user) return <Navigate to="/login" replace state={{ from: '/admin', reason: 'Inicia sesión como administrador.' }} />;
  if (!isAdmin) {
    return (
      <main className="page" id="contenido">
        <div className="page-card"><h1>Sin permiso</h1><p className="muted">Esta sección es solo para el administrador.</p></div>
      </main>
    );
  }

  return (
    <main className="page" id="contenido">
      <div className="page-card wide">
        <h1>Administración</h1>
        <p className="muted">Catálogos principales de AccessMap.</p>
        <div className="seg" role="tablist" aria-label="Catálogo">
          {TABS.map(([value, label]) => (
            <button key={value} type="button" role="tab" aria-selected={tab === value}
                    onClick={() => setParams({ tab: value }, { replace: true })}>
              {label}
            </button>
          ))}
        </div>
        {tab === 'lugares' ? <PlacesCatalog /> : <CategoriesCatalog />}
      </div>
    </main>
  );
}

/* ---------------- Lugares ---------------- */

/**
 * Catálogo de lugares: búsqueda en toda la base, edición y baja.
 * El alta y la edición se hacen sobre el mapa (para ubicar el punto): "Nuevo lugar" abre /?agregar=1
 * y "Editar" abre la ficha con el formulario (/lugar/:id?editar=1).
 */
function PlacesCatalog() {
  const toast = useToast();
  const navigate = useNavigate();
  const { categories } = useCategories();
  const [q, setQ] = useState('');
  const [category, setCategory] = useState('');
  const [limit, setLimit] = useState(PAGE);
  const [data, setData] = useState(null); // { places, total }
  const [error, setError] = useState(null);
  const [version, setVersion] = useState(0);

  useEffect(() => { setLimit(PAGE); }, [q, category]);

  useEffect(() => {
    const t = setTimeout(() => {
      api.searchPlaces({ q, category }, {}, limit)
        .then((r) => { setData(r); setError(null); })
        .catch((e) => setError(errorMessage(e)));
    }, 250); // espera a que termine de escribir
    return () => clearTimeout(t);
  }, [q, category, limit, version]);

  async function remove(p) {
    if (!window.confirm(`¿Eliminar "${p.name}" con todas sus reseñas y reportes?`)) return;
    try {
      await api.deletePlace(p.id);
      toast('Lugar eliminado.');
      setVersion((v) => v + 1);
    } catch (e) { toast(errorMessage(e)); }
  }

  return (
    <section aria-label="Lugares">
      <div className="admin-toolbar">
        <input type="search" placeholder="Buscar por nombre o dirección" value={q} onChange={(e) => setQ(e.target.value)}
               aria-label="Buscar lugares" />
        <select value={category} onChange={(e) => setCategory(e.target.value)} aria-label="Filtrar por categoría">
          <option value="">Todas las categorías</option>
          {Object.entries(categories).map(([k, c]) => <option key={k} value={k}>{c.icon} {c.label}</option>)}
        </select>
        <button type="button" className="btn btn-small" onClick={() => navigate('/?agregar=1')}>+ Nuevo lugar</button>
      </div>

      {error && <p className="error-box" role="alert">{error}</p>}
      {!data && !error && <p className="muted">Cargando…</p>}
      {data && (data.places.length ? (
        <>
          <p className="muted small">
            {data.total.toLocaleString('es-MX')} lugares{data.total > data.places.length && `, se muestran ${data.places.length}`}.
            Para agregar uno, se marca su ubicación en el mapa.
          </p>
          <div className="table-wrap">
            <table className="admin-table">
              <thead><tr><th>Lugar</th><th>Categoría</th><th>Accesibilidad</th><th>Dirección</th><th><span className="sr-only">Acciones</span></th></tr></thead>
              <tbody>
                {data.places.map((p) => (
                  <tr key={p.id}>
                    <td><Link to={`/lugar/${p.id}`}>{p.name}</Link></td>
                    <td>{categories[p.category]?.icon} {categories[p.category]?.label ?? p.category}</td>
                    <td><span className={`lvl-text lvl-${LEVELS[p.level].css}`}>{LEVELS[p.level].short}</span></td>
                    <td className="muted">{p.address || '—'}</td>
                    <td className="row-actions">
                      <button type="button" className="text-btn" onClick={() => navigate(`/lugar/${p.id}?editar=1`)}>Editar</button>
                      <button type="button" className="text-btn danger" onClick={() => remove(p)}>Eliminar</button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          {data.total > data.places.length && limit < 1000 && (
            <p className="center"><button type="button" className="btn btn-ghost btn-small" onClick={() => setLimit((l) => l + PAGE)}>Mostrar más</button></p>
          )}
        </>
      ) : <p className="muted">No hay lugares que coincidan.</p>)}
    </section>
  );
}

/* ---------------- Categorías ---------------- */

function CategoriesCatalog() {
  const toast = useToast();
  const { list, reload } = useCategories();
  const [editing, setEditing] = useState(null); // null | 'new' | categoría

  useEffect(() => { reload(); }, [reload]); // trae los conteos de lugares al día

  async function remove(c) {
    if (!window.confirm(`¿Eliminar la categoría "${c.label}"?`)) return;
    try {
      await api.deleteCategory(c.code);
      toast('Categoría eliminada.');
      reload();
    } catch (e) { toast(errorMessage(e)); }
  }

  return (
    <section aria-label="Categorías">
      <div className="admin-toolbar">
        <p className="muted small grow">
          Las categorías base vienen de OpenStreetMap: se pueden renombrar o desactivar, pero no eliminar.
          Una categoría desactivada ya no se ofrece al agregar lugares.
        </p>
        <button type="button" className="btn btn-small" onClick={() => setEditing('new')}>+ Nueva categoría</button>
      </div>
      <div className="table-wrap">
        <table className="admin-table">
          <thead><tr><th>Icono</th><th>Nombre</th><th>Clave</th><th>Lugares</th><th>Estado</th><th><span className="sr-only">Acciones</span></th></tr></thead>
          <tbody>
            {list.map((c) => (
              <tr key={c.code} className={c.active ? '' : 'inactive'}>
                <td className="cat-icon" aria-hidden="true">{c.icon}</td>
                <td>{c.label}{c.builtIn && <small className="muted"> · base</small>}</td>
                <td><code>{c.code}</code></td>
                <td>{c.places.toLocaleString('es-MX')}</td>
                <td>{c.active ? 'Activa' : 'Desactivada'}</td>
                <td className="row-actions">
                  <button type="button" className="text-btn" onClick={() => setEditing(c)}>Editar</button>
                  {!c.builtIn && c.places === 0 && (
                    <button type="button" className="text-btn danger" onClick={() => remove(c)}>Eliminar</button>
                  )}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      {editing && (
        <CategoryForm category={editing === 'new' ? null : editing} onClose={() => setEditing(null)}
                      onSaved={(msg) => { toast(msg); setEditing(null); reload(); }} />
      )}
    </section>
  );
}

function CategoryForm({ category, onClose, onSaved }) {
  const [form, setForm] = useState({
    code: category?.code ?? '', label: category?.label ?? '', icon: category?.icon ?? '📍',
    active: category?.active ?? true, sortOrder: category?.sortOrder ?? '',
  });
  const [error, setError] = useState(null);
  const [fieldErrors, setFieldErrors] = useState({});
  const [saving, setSaving] = useState(false);
  const set = (k, v) => setForm((f) => ({ ...f, [k]: v }));

  async function submit(e) {
    e.preventDefault();
    setSaving(true);
    setError(null);
    setFieldErrors({});
    const data = { ...form, sortOrder: form.sortOrder === '' ? null : Number(form.sortOrder) };
    try {
      if (category) await api.updateCategory(category.code, data);
      else await api.createCategory(data);
      onSaved(category ? 'Categoría actualizada.' : 'Categoría creada.');
    } catch (err) {
      setError(errorMessage(err));
      setFieldErrors(err.response?.data?.errors ?? {});
      setSaving(false);
    }
  }

  return (
    <Modal title={category ? 'Editar categoría' : 'Nueva categoría'} onClose={onClose}>
      <form onSubmit={submit}>
        {error && <p className="error-box" role="alert">{error}</p>}
        <TextField label="Nombre *" value={form.label} onChange={(v) => set('label', v)} error={fieldErrors.label}
                   maxLength={60} required autoFocus />
        {!category && (
          <TextField label="Clave * (mayúsculas, sin espacios; p. ej. MERCADO)" value={form.code}
                     onChange={(v) => set('code', v.toUpperCase().replace(/[^A-Z0-9_]/g, ''))}
                     error={fieldErrors.code} maxLength={20} required pattern="[A-Z][A-Z0-9_]{1,19}" />
        )}
        <TextField label="Icono * (un emoji)" value={form.icon} onChange={(v) => set('icon', v)} error={fieldErrors.icon}
                   maxLength={16} required />
        <TextField label="Orden en las listas" type="number" value={form.sortOrder} onChange={(v) => set('sortOrder', v)} min={0} />
        <label className="check-row">
          <input type="checkbox" checked={form.active} onChange={(e) => set('active', e.target.checked)} /> Activa
        </label>
        <div className="form-row">
          <button type="button" className="btn btn-ghost" onClick={onClose}>Cancelar</button>
          <button type="submit" className="btn" disabled={saving}>{saving ? 'Guardando…' : 'Guardar'}</button>
        </div>
      </form>
    </Modal>
  );
}

function TextField({ label, value, onChange, error, type = 'text', ...rest }) {
  return (
    <label className="field">
      <span>{label}</span>
      <input type={type} value={value} onChange={(e) => onChange(e.target.value)} aria-invalid={!!error} {...rest} />
      {error && <small className="field-error">{error}</small>}
    </label>
  );
}
