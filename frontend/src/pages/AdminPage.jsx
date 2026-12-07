import { useCallback, useEffect, useState } from 'react';
import { Navigate, useSearchParams } from 'react-router-dom';
import { api, errorMessage } from '../api/client.js';
import { useAuth } from '../context/AuthContext.jsx';
import { useCategories } from '../context/CategoriesContext.jsx';
import { useToast } from '../context/ToastContext.jsx';
import Modal from '../components/Modal.jsx';

export const ROLES = {
  USER: { label: 'Usuario', desc: 'Agrega y edita lugares, deja reseñas y reportes.' },
  ADMIN: { label: 'Moderador', desc: 'Además elimina lugares y reseñas, resuelve reportes e importa de OpenStreetMap.' },
  SUPERADMIN: { label: 'Superadministrador', desc: 'Además administra usuarios y categorías.' },
};

const TABS = [['usuarios', 'Usuarios'], ['categorias', 'Categorías']];

/** Panel del superadministrador: catálogos de usuarios y de categorías. */
export default function AdminPage() {
  const { user, loading, isSuperAdmin } = useAuth();
  const [params, setParams] = useSearchParams();
  const tab = params.get('tab') === 'categorias' ? 'categorias' : 'usuarios';

  if (loading) return <main className="page" id="contenido"><p className="muted center">Cargando…</p></main>;
  if (!user) return <Navigate to="/login" replace state={{ from: '/admin', reason: 'Inicia sesión como superadministrador.' }} />;
  if (!isSuperAdmin) {
    return (
      <main className="page" id="contenido">
        <div className="page-card"><h1>Sin permiso</h1><p className="muted">Esta sección es solo para el superadministrador.</p></div>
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
        {tab === 'usuarios' ? <UsersCatalog currentId={user.id} /> : <CategoriesCatalog />}
      </div>
    </main>
  );
}

/* ---------------- Usuarios ---------------- */

function UsersCatalog({ currentId }) {
  const toast = useToast();
  const [users, setUsers] = useState(null);
  const [error, setError] = useState(null);
  const [q, setQ] = useState('');
  const [role, setRole] = useState('');
  const [editing, setEditing] = useState(null); // null | 'new' | usuario

  const load = useCallback(() => {
    api.listUsers({ q: q || undefined, role: role || undefined })
      .then((u) => { setUsers(u); setError(null); })
      .catch((e) => setError(errorMessage(e)));
  }, [q, role]);

  useEffect(() => {
    const t = setTimeout(load, 250); // espera a que termine de escribir
    return () => clearTimeout(t);
  }, [load]);

  async function remove(u) {
    if (!window.confirm(`¿Eliminar la cuenta de ${u.name}? Se borran sus reseñas y reportes; los lugares que agregó se conservan.`)) return;
    try {
      await api.deleteUser(u.id);
      toast('Cuenta eliminada.');
      load();
    } catch (e) { toast(errorMessage(e)); }
  }

  async function toggleActive(u) {
    try {
      await api.updateUser(u.id, { name: u.name, email: u.email, role: u.role, active: !u.active });
      toast(u.active ? 'Cuenta desactivada.' : 'Cuenta activada.');
      load();
    } catch (e) { toast(errorMessage(e)); }
  }

  return (
    <section aria-label="Usuarios">
      <div className="admin-toolbar">
        <input type="search" placeholder="Buscar por nombre o correo" value={q} onChange={(e) => setQ(e.target.value)}
               aria-label="Buscar usuarios" />
        <select value={role} onChange={(e) => setRole(e.target.value)} aria-label="Filtrar por rol">
          <option value="">Todos los roles</option>
          {Object.entries(ROLES).map(([k, r]) => <option key={k} value={k}>{r.label}</option>)}
        </select>
        <button type="button" className="btn btn-small" onClick={() => setEditing('new')}>+ Nuevo usuario</button>
      </div>

      {error && <p className="error-box" role="alert">{error}</p>}
      {!users && !error && <p className="muted">Cargando…</p>}
      {users && (users.length ? (
        <div className="table-wrap">
          <table className="admin-table">
            <thead><tr><th>Nombre</th><th>Correo</th><th>Rol</th><th>Estado</th><th><span className="sr-only">Acciones</span></th></tr></thead>
            <tbody>
              {users.map((u) => (
                <tr key={u.id} className={u.active ? '' : 'inactive'}>
                  <td>{u.name}{u.id === currentId && <small className="muted"> (tú)</small>}</td>
                  <td>{u.email}</td>
                  <td><span className={`role-pill role-${u.role.toLowerCase()}`}>{ROLES[u.role]?.label ?? u.role}</span></td>
                  <td>{u.active ? 'Activa' : 'Desactivada'}</td>
                  <td className="row-actions">
                    <button type="button" className="text-btn" onClick={() => setEditing(u)}>Editar</button>
                    {u.id !== currentId && (
                      <>
                        <button type="button" className="text-btn" onClick={() => toggleActive(u)}>
                          {u.active ? 'Desactivar' : 'Activar'}
                        </button>
                        <button type="button" className="text-btn danger" onClick={() => remove(u)}>Eliminar</button>
                      </>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      ) : <p className="muted">No hay usuarios que coincidan.</p>)}

      {editing && (
        <UserForm user={editing === 'new' ? null : editing} self={editing !== 'new' && editing.id === currentId}
                  onClose={() => setEditing(null)}
                  onSaved={(msg) => { toast(msg); setEditing(null); load(); }} />
      )}
    </section>
  );
}

function UserForm({ user, self, onClose, onSaved }) {
  const [form, setForm] = useState({
    name: user?.name ?? '', email: user?.email ?? '', password: '', role: user?.role ?? 'USER', active: user?.active ?? true,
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
    try {
      if (user) await api.updateUser(user.id, form);
      else await api.createUser(form);
      onSaved(user ? 'Usuario actualizado.' : 'Usuario creado.');
    } catch (err) {
      setError(errorMessage(err));
      setFieldErrors(err.response?.data?.errors ?? {});
      setSaving(false);
    }
  }

  return (
    <Modal title={user ? 'Editar usuario' : 'Nuevo usuario'} onClose={onClose}>
      <form onSubmit={submit}>
        {error && <p className="error-box" role="alert">{error}</p>}
        <TextField label="Nombre *" value={form.name} onChange={(v) => set('name', v)} error={fieldErrors.name} maxLength={80} required autoFocus />
        <TextField label="Correo electrónico *" type="email" value={form.email} onChange={(v) => set('email', v)}
                   error={fieldErrors.email} maxLength={120} required />
        <TextField label={user ? 'Nueva contraseña (déjala vacía para no cambiarla)' : 'Contraseña *'} type="password"
                   value={form.password} onChange={(v) => set('password', v)} error={fieldErrors.password}
                   minLength={6} maxLength={72} required={!user} autoComplete="new-password" />
        <label className="field">
          <span>Rol *</span>
          <select value={form.role} onChange={(e) => set('role', e.target.value)} disabled={self}>
            {Object.entries(ROLES).map(([k, r]) => <option key={k} value={k}>{r.label}</option>)}
          </select>
          <small className="muted">{ROLES[form.role].desc}</small>
        </label>
        {user && !self && (
          <label className="check-row">
            <input type="checkbox" checked={form.active} onChange={(e) => set('active', e.target.checked)} /> Cuenta activa
          </label>
        )}
        <div className="form-row">
          <button type="button" className="btn btn-ghost" onClick={onClose}>Cancelar</button>
          <button type="submit" className="btn" disabled={saving}>{saving ? 'Guardando…' : 'Guardar'}</button>
        </div>
      </form>
    </Modal>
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
