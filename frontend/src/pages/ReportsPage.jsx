import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { api, errorMessage } from '../api/client.js';
import { useAuth } from '../context/AuthContext.jsx';
import { useToast } from '../context/ToastContext.jsx';
import { useCategories } from '../context/CategoriesContext.jsx';
import { ReportItem } from '../components/PlaceDetail.jsx';

const TABS = [['ABIERTO', 'Abiertos'], ['RESUELTO', 'Resueltos'], ['', 'Todos']];

export default function ReportsPage() {
  const { user, isAdmin } = useAuth();
  const { categories } = useCategories();
  const toast = useToast();
  const [status, setStatus] = useState('ABIERTO');
  const [reports, setReports] = useState(null);
  const [error, setError] = useState(null);
  const [version, setVersion] = useState(0);

  useEffect(() => {
    setReports(null);
    api.listReports(status).then(setReports).catch((e) => setError(errorMessage(e)));
  }, [status, version]);

  async function resolve(id) {
    try {
      await api.resolveReport(id);
      toast('Reporte marcado como resuelto.');
      setVersion((v) => v + 1);
    } catch (e) { toast(errorMessage(e)); }
  }

  return (
    <main className="page" id="contenido">
      <div className="page-card">
        <h1>Reportes de la comunidad</h1>
        <p className="muted">
          Avisos sobre rampas bloqueadas, elevadores fuera de servicio y otros problemas.
          {isAdmin ? ' Como administrador puedes marcar cualquier reporte como resuelto.' : ' Quien levantó un reporte puede marcarlo como resuelto.'}
        </p>

        <div className="seg" role="tablist" aria-label="Estado">
          {TABS.map(([value, label]) => (
            <button key={label} type="button" role="tab" aria-selected={status === value} onClick={() => setStatus(value)}>
              {label}
            </button>
          ))}
        </div>

        {error && <p className="error-box" role="alert">{error}</p>}
        {!reports && !error && <p className="muted">Cargando…</p>}
        {reports && (reports.length ? (
          <ul className="reports-list">
            {reports.map((r) => (
              <ReportItem
                key={r.id}
                report={r}
                canResolve={user && (isAdmin || r.userId === user.id)}
                onResolve={resolve}
                placeLink={<Link to={`/lugar/${r.placeId}`} className="place-link">{categories[r.placeCategory]?.icon} {r.placeName}</Link>}
              />
            ))}
          </ul>
        ) : <p className="muted">No hay reportes en esta categoría.</p>)}
      </div>
    </main>
  );
}
