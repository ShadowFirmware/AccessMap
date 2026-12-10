import { useEffect, useState } from 'react';
import { Link, NavLink, useLocation, useNavigate } from 'react-router-dom';
import { api } from '../api/client.js';
import { useAuth } from '../context/AuthContext.jsx';
import { useInstallPrompt } from '../pwa.js';

export function Logo() {
  return (
    <svg className="logo" viewBox="0 0 32 32" aria-hidden="true">
      <circle cx="16" cy="16" r="15" fill="#1b7f3b" />
      <circle cx="17" cy="7.5" r="2.6" fill="#fff" />
      <path d="M15 11.5v7h6.5l2.5 6" stroke="#fff" strokeWidth="2.4" fill="none" strokeLinecap="round" strokeLinejoin="round" />
      <path d="M12.5 15.2a6 6 0 1 0 8.3 7.3" stroke="#fff" strokeWidth="2.2" fill="none" strokeLinecap="round" />
    </svg>
  );
}

export default function Header() {
  const { user, isAdmin, logout } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [openReports, setOpenReports] = useState(0);
  const install = useInstallPrompt();

  // Contador de reportes abiertos (se actualiza al navegar).
  useEffect(() => {
    api.stats().then((s) => setOpenReports(s.openReports)).catch(() => {});
  }, [location.pathname]);

  return (
    <header className="topbar">
      <Link to="/" className="brand" aria-label="AccessMap, inicio">
        <Logo />
        <span className="brand-name">AccessMap</span>
        <span className="tagline">Encuentra lugares accesibles en tu ciudad.</span>
      </Link>
      <nav className="topnav" aria-label="Principal">
        <NavLink to="/reportes" className="nav-btn">
          Reportes {openReports > 0 && <span className="badge" aria-label={`${openReports} abiertos`}>{openReports}</span>}
        </NavLink>
        <NavLink to="/acerca" className="nav-btn hide-sm">Acerca de</NavLink>
        {install && <button type="button" className="nav-btn" onClick={install}>Instalar app</button>}
        {/* Vista del administrador: catálogos y alta de lugares */}
        {isAdmin && (
          <>
            <NavLink to="/admin" className="nav-btn">Administración</NavLink>
            <button type="button" className="nav-btn nav-primary" onClick={() => navigate('/?agregar=1')}>
              + Agregar lugar
            </button>
          </>
        )}
        {user ? (
          <div className="user-menu">
            <NavLink to="/perfil" className="profile-link" aria-label={`Mi perfil (${user.name})`}>
              <span className="avatar" aria-hidden="true">{user.name.charAt(0).toUpperCase()}</span>
              <span className="user-name hide-sm">
                {user.name}{isAdmin && <small className="role-tag">admin</small>}
              </span>
            </NavLink>
            <button type="button" className="nav-btn" onClick={() => { logout(); navigate('/'); }}>Salir</button>
          </div>
        ) : (
          <NavLink to="/login" state={{ from: location.pathname + location.search }} className="nav-btn">Iniciar sesión</NavLink>
        )}
      </nav>
    </header>
  );
}
