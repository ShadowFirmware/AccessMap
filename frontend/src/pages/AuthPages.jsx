import { useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { errorMessage } from '../api/client.js';
import { useAuth } from '../context/AuthContext.jsx';
import { useToast } from '../context/ToastContext.jsx';
import { Logo } from '../components/Header.jsx';

function useAuthForm(submitFn, successMsg) {
  const navigate = useNavigate();
  const location = useLocation();
  const toast = useToast();
  const [error, setError] = useState(null);
  const [fieldErrors, setFieldErrors] = useState({});
  const [busy, setBusy] = useState(false);

  async function onSubmit(e) {
    e.preventDefault();
    setBusy(true);
    setError(null);
    setFieldErrors({});
    try {
      const user = await submitFn(new FormData(e.target));
      toast(successMsg(user));
      navigate(location.state?.from || '/', { replace: true });
    } catch (err) {
      setError(errorMessage(err));
      setFieldErrors(err.response?.data?.errors ?? {});
      setBusy(false);
    }
  }
  return { onSubmit, error, fieldErrors, busy, reason: location.state?.reason, from: location.state?.from };
}

function Field({ label, name, type = 'text', error, ...rest }) {
  return (
    <label className="field">
      <span>{label}</span>
      <input name={name} type={type} aria-invalid={!!error} {...rest} />
      {error && <small className="field-error">{error}</small>}
    </label>
  );
}

export function LoginPage() {
  const { login } = useAuth();
  const f = useAuthForm(
    (fd) => login(fd.get('email'), fd.get('password')),
    (u) => `¡Hola, ${u.name}!`,
  );

  return (
    <main className="page auth-page" id="contenido">
      <form className="page-card auth-card" onSubmit={f.onSubmit}>
        <div className="auth-logo"><Logo /></div>
        <h1>Iniciar sesión</h1>
        {f.reason && <p className="info-box">{f.reason}</p>}
        {f.error && <p className="error-box" role="alert">{f.error}</p>}
        <Field label="Correo electrónico" name="email" type="email" autoComplete="email" required error={f.fieldErrors.email} autoFocus />
        <Field label="Contraseña" name="password" type="password" autoComplete="current-password" required error={f.fieldErrors.password} />
        <button type="submit" className="btn btn-block" disabled={f.busy}>{f.busy ? 'Entrando…' : 'Entrar'}</button>
        <p className="center">¿No tienes cuenta? <Link to="/registro" state={{ from: f.from, reason: f.reason }}>Regístrate</Link></p>
      </form>
    </main>
  );
}

export function RegisterPage() {
  const { register } = useAuth();
  const f = useAuthForm(
    (fd) => register(fd.get('name'), fd.get('email'), fd.get('password')),
    (u) => `¡Bienvenido/a a AccessMap, ${u.name}!`,
  );

  return (
    <main className="page auth-page" id="contenido">
      <form className="page-card auth-card" onSubmit={f.onSubmit}>
        <div className="auth-logo"><Logo /></div>
        <h1>Crear cuenta</h1>
        <p className="muted">Con una cuenta puedes agregar lugares, escribir reseñas y reportar problemas.</p>
        {f.error && <p className="error-box" role="alert">{f.error}</p>}
        <Field label="Nombre" name="name" autoComplete="name" required maxLength={80} error={f.fieldErrors.name} autoFocus />
        <Field label="Correo electrónico" name="email" type="email" autoComplete="email" required error={f.fieldErrors.email} />
        <Field label="Contraseña (mínimo 6 caracteres)" name="password" type="password" autoComplete="new-password"
               required minLength={6} maxLength={72} error={f.fieldErrors.password} />
        <button type="submit" className="btn btn-block" disabled={f.busy}>{f.busy ? 'Creando…' : 'Crear cuenta'}</button>
        <p className="center">¿Ya tienes cuenta? <Link to="/login" state={{ from: f.from }}>Inicia sesión</Link></p>
      </form>
    </main>
  );
}
