import { useEffect, useState } from 'react';
import { Link, Navigate, useSearchParams } from 'react-router-dom';
import { api, errorMessage } from '../api/client.js';
import { useAuth } from '../context/AuthContext.jsx';
import { useCategories } from '../context/CategoriesContext.jsx';
import { useToast } from '../context/ToastContext.jsx';
import { ReportItem } from '../components/PlaceDetail.jsx';
import { Stars } from '../components/Stars.jsx';
import { fmtDate } from '../utils.js';

const ROLE_LABEL = { USER: 'Usuario', SUPERADMIN: 'Administrador' };
const TABS = [['resenas', 'Mis reseñas'], ['reportes', 'Mis reportes'], ['cuenta', 'Cuenta']];

/** Perfil del usuario que inició sesión: su actividad y los datos de su cuenta. */
export default function ProfilePage() {
  const { user, loading, isAdmin } = useAuth();
  const [params, setParams] = useSearchParams();
  const tab = TABS.some(([k]) => k === params.get('tab')) ? params.get('tab') : 'resenas';
  const [profile, setProfile] = useState(null);
  const [version, setVersion] = useState(0);
  const refresh = () => setVersion((v) => v + 1);

  useEffect(() => {
    if (user) api.getProfile().then(setProfile).catch(() => {});
  }, [user, version]);

  if (loading) return <main className="page" id="contenido"><p className="muted center">Cargando…</p></main>;
  if (!user) return <Navigate to="/login" replace state={{ from: '/perfil', reason: 'Inicia sesión para ver tu perfil.' }} />;

  return (
    <main className="page" id="contenido">
      <div className="page-card">
        <header className="profile-head">
          <span className="avatar avatar-lg" aria-hidden="true">{user.name.charAt(0).toUpperCase()}</span>
          <div>
            <h1>{user.name}</h1>
            <p className="muted">
              {user.email} · {ROLE_LABEL[user.role] ?? user.role}
              {profile && <> · desde {fmtDate(profile.createdAt)}</>}
            </p>
          </div>
        </header>

        {profile && (
          <div className="stats-grid profile-stats">
            <div className="stat"><b>{profile.reviews}</b><span>reseñas</span></div>
            <div className="stat"><b>{profile.reports}</b><span>reportes</span></div>
            <div className="stat"><b>{profile.openReports}</b><span>abiertos</span></div>
          </div>
        )}
        {isAdmin && (
          <p className="info-box">Eres administrador: gestiona los lugares y las categorías en <Link to="/admin">Administración</Link>.</p>
        )}

        <div className="seg" role="tablist" aria-label="Secciones del perfil">
          {TABS.map(([value, label]) => (
            <button key={value} type="button" role="tab" aria-selected={tab === value}
                    onClick={() => setParams({ tab: value }, { replace: true })}>
              {label}
            </button>
          ))}
        </div>

        {tab === 'resenas' && <MyReviews onChange={refresh} />}
        {tab === 'reportes' && <MyReports onChange={refresh} />}
        {tab === 'cuenta' && <AccountForms />}
      </div>
    </main>
  );
}

function MyReviews({ onChange }) {
  const toast = useToast();
  const { categories } = useCategories();
  const [reviews, setReviews] = useState(null);
  const [error, setError] = useState(null);
  const load = () => api.myReviews().then(setReviews).catch((e) => setError(errorMessage(e)));
  useEffect(() => { load(); }, []);

  async function remove(r) {
    if (!window.confirm(`¿Borrar tu reseña de "${r.placeName}"?`)) return;
    try {
      await api.deleteReview(r.id);
      toast('Reseña borrada.');
      load();
      onChange();
    } catch (e) { toast(errorMessage(e)); }
  }

  if (error) return <p className="error-box" role="alert">{error}</p>;
  if (!reviews) return <p className="muted">Cargando…</p>;
  if (!reviews.length) {
    return <p className="muted">Aún no has escrito reseñas. Abre un lugar en el <Link to="/">mapa</Link> y cuéntanos qué tan accesible es.</p>;
  }
  return (
    <ul className="review-items">
      {reviews.map((r) => (
        <li key={r.id} className="my-review">
          <div className="review-head">
            <Link to={`/lugar/${r.placeId}`} className="place-link">{categories[r.placeCategory]?.icon} {r.placeName}</Link>
            <Stars value={r.rating} />
          </div>
          {r.comment && <p>{r.comment}</p>}
          <div className="review-meta">
            <small className="muted">{fmtDate(r.createdAt)}</small>{' · '}
            <button type="button" className="text-btn small danger" onClick={() => remove(r)}>Borrar</button>
          </div>
        </li>
      ))}
    </ul>
  );
}

function MyReports({ onChange }) {
  const toast = useToast();
  const { categories } = useCategories();
  const [reports, setReports] = useState(null);
  const [error, setError] = useState(null);
  const load = () => api.myReports().then(setReports).catch((e) => setError(errorMessage(e)));
  useEffect(() => { load(); }, []);

  async function resolve(id) {
    try {
      await api.resolveReport(id);
      toast('Reporte marcado como resuelto.');
      load();
      onChange();
    } catch (e) { toast(errorMessage(e)); }
  }

  if (error) return <p className="error-box" role="alert">{error}</p>;
  if (!reports) return <p className="muted">Cargando…</p>;
  if (!reports.length) return <p className="muted">No has levantado reportes.</p>;
  return (
    <ul className="reports-list">
      {reports.map((r) => (
        <ReportItem key={r.id} report={r} canResolve onResolve={resolve}
                    placeLink={<Link to={`/lugar/${r.placeId}`} className="place-link">{categories[r.placeCategory]?.icon} {r.placeName}</Link>} />
      ))}
    </ul>
  );
}

function AccountForms() {
  const { user, updateUser } = useAuth();
  const toast = useToast();
  const [name, setName] = useState(user.name);
  const [pwd, setPwd] = useState({ current: '', next: '', confirm: '' });
  const [nameError, setNameError] = useState(null);
  const [pwdError, setPwdError] = useState(null);
  const [busy, setBusy] = useState(false);

  async function saveName(e) {
    e.preventDefault();
    setBusy(true);
    setNameError(null);
    try {
      const p = await api.updateProfile({ name });
      updateUser({ name: p.name });
      toast('Nombre actualizado.');
    } catch (err) { setNameError(errorMessage(err)); }
    setBusy(false);
  }

  async function savePassword(e) {
    e.preventDefault();
    setPwdError(null);
    if (pwd.next !== pwd.confirm) { setPwdError('Las contraseñas nuevas no coinciden.'); return; }
    setBusy(true);
    try {
      await api.changePassword(pwd.current, pwd.next);
      setPwd({ current: '', next: '', confirm: '' });
      toast('Contraseña actualizada.');
    } catch (err) {
      setPwdError(err.response?.data?.errors?.newPassword ?? errorMessage(err));
    }
    setBusy(false);
  }

  return (
    <div className="account-forms">
      <form onSubmit={saveName}>
        <h2 className="section-title">Datos</h2>
        {nameError && <p className="error-box" role="alert">{nameError}</p>}
        <label className="field">
          <span>Nombre</span>
          <input value={name} onChange={(e) => setName(e.target.value)} maxLength={80} required />
        </label>
        <label className="field">
          <span>Correo electrónico</span>
          <input value={user.email} disabled />
          <small className="muted">Es tu usuario para iniciar sesión; no se puede cambiar.</small>
        </label>
        <button type="submit" className="btn btn-small" disabled={busy || !name.trim() || name === user.name}>Guardar nombre</button>
      </form>

      <form onSubmit={savePassword}>
        <h2 className="section-title">Cambiar contraseña</h2>
        {pwdError && <p className="error-box" role="alert">{pwdError}</p>}
        <label className="field">
          <span>Contraseña actual</span>
          <input type="password" value={pwd.current} onChange={(e) => setPwd({ ...pwd, current: e.target.value })}
                 autoComplete="current-password" required />
        </label>
        <label className="field">
          <span>Nueva contraseña (mínimo 6 caracteres)</span>
          <input type="password" value={pwd.next} onChange={(e) => setPwd({ ...pwd, next: e.target.value })}
                 autoComplete="new-password" minLength={6} maxLength={72} required />
        </label>
        <label className="field">
          <span>Confirma la nueva contraseña</span>
          <input type="password" value={pwd.confirm} onChange={(e) => setPwd({ ...pwd, confirm: e.target.value })}
                 autoComplete="new-password" minLength={6} maxLength={72} required />
        </label>
        <button type="submit" className="btn btn-small" disabled={busy}>Cambiar contraseña</button>
      </form>
    </div>
  );
}
