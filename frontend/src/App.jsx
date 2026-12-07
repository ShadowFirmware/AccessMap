import { Navigate, Route, Routes } from 'react-router-dom';
import Header from './components/Header.jsx';
import MapPage from './pages/MapPage.jsx';
import ReportsPage from './pages/ReportsPage.jsx';
import { LoginPage, RegisterPage } from './pages/AuthPages.jsx';
import AboutPage from './pages/AboutPage.jsx';
import AdminPage from './pages/AdminPage.jsx';

export default function App() {
  return (
    <>
      <a href="#contenido" className="skip-link">Saltar al contenido</a>
      <Header />
      <Routes>
        <Route path="/" element={<MapPage />} />
        <Route path="/lugar/:id" element={<MapPage />} />
        <Route path="/reportes" element={<ReportsPage />} />
        <Route path="/acerca" element={<AboutPage />} />
        <Route path="/admin" element={<AdminPage />} />
        <Route path="/login" element={<LoginPage />} />
        <Route path="/registro" element={<RegisterPage />} />
        <Route path="*" element={<Navigate to="/" replace />} />
      </Routes>
    </>
  );
}
