import { Navigate, Route, Routes } from 'react-router-dom';
import Header from './components/Header.jsx';
import MapPage from './pages/MapPage.jsx';
import ReportsPage from './pages/ReportsPage.jsx';
import { LoginPage, RegisterPage } from './pages/AuthPages.jsx';
import AboutPage from './pages/AboutPage.jsx';
import AdminPage from './pages/AdminPage.jsx';
import ProfilePage from './pages/ProfilePage.jsx';
import { useOnline } from './pwa.js';

export default function App() {
  const online = useOnline();
  return (
    <>
      <a href="#contenido" className="skip-link">Saltar al contenido</a>
      <Header />
      {!online && (
        <div className="offline-banner" role="status">
          <span aria-hidden="true">⚡</span> Sin conexión. Ves la última información guardada; para agregar o editar necesitas internet.
        </div>
      )}
      <Routes>
        <Route path="/" element={<MapPage />} />
        <Route path="/lugar/:id" element={<MapPage />} />
        <Route path="/reportes" element={<ReportsPage />} />
        <Route path="/acerca" element={<AboutPage />} />
        <Route path="/admin" element={<AdminPage />} />
        <Route path="/perfil" element={<ProfilePage />} />
        <Route path="/login" element={<LoginPage />} />
        <Route path="/registro" element={<RegisterPage />} />
        <Route path="*" element={<Navigate to="/" replace />} />
      </Routes>
    </>
  );
}
