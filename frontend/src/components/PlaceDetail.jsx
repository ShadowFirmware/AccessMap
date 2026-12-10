import { useEffect, useRef, useState } from 'react';
import { FEATURES, LEVELS, REPORT_TYPES, countAvailable } from '../constants.js';
import { useCategories } from '../context/CategoriesContext.jsx';
import { fmtDate, fmtDist } from '../utils.js';
import { useAuth } from '../context/AuthContext.jsx';
import { StarInput, Stars } from './Stars.jsx';

/** Solo enlaces http(s); evita esquemas como javascript: provenientes de datos externos. */
function safeUrl(url) {
  if (!url) return null;
  const u = /^https?:\/\//i.test(url) ? url : `https://${url}`;
  try { return ['http:', 'https:'].includes(new URL(u).protocol) ? u : null; } catch { return null; }
}

function FeatureValue({ v }) {
  if (v === true) return <span className="yes">Sí</span>;
  if (v === false) return <span className="no">No</span>;
  return <span className="unk">Sin datos</span>;
}

export function ReportItem({ report, canResolve, onResolve, placeLink }) {
  return (
    <li className={`report-item ${report.status === 'ABIERTO' ? 'abierto' : 'resuelto'}`}>
      <div>
        <strong>{REPORT_TYPES[report.type] ?? 'Reporte'}</strong>
        <span className={`status-pill ${report.status === 'ABIERTO' ? 'abierto' : 'resuelto'}`}>
          {report.status === 'ABIERTO' ? 'Abierto' : 'Resuelto'}
        </span>
      </div>
      {placeLink}
      {report.description && <p>{report.description}</p>}
      <small>
        {report.author} · {fmtDate(report.createdAt)}
        {report.resolvedAt && ` · resuelto ${fmtDate(report.resolvedAt)}${report.resolvedBy ? ` por ${report.resolvedBy}` : ''}`}
      </small>
      {report.status === 'ABIERTO' && canResolve && (
        <button type="button" className="text-btn" onClick={() => onResolve(report.id)}>Marcar como resuelto</button>
      )}
    </li>
  );
}

export default function PlaceDetail({
  place, onClose, onSelect, onEdit, onDelete, onReview, onDeleteReview, onReport, onResolve, requireLogin, toast,
}) {
  const { user, isAdmin } = useAuth();
  const headingRef = useRef(null);
  const reportFormRef = useRef(null);
  const myReview = user ? place.reviews.find((r) => r.userId === user.id) : null;

  const [rating, setRating] = useState(myReview?.rating ?? 0);
  const [comment, setComment] = useState(myReview?.comment ?? '');
  const [showReport, setShowReport] = useState(false);
  const [reportType, setReportType] = useState('INFO_INCORRECTA');
  const [reportText, setReportText] = useState('');
  const [busy, setBusy] = useState(false);

  // Al cambiar de lugar: reiniciar formularios y mover el foco al título.
  useEffect(() => {
    setRating(myReview?.rating ?? 0);
    setComment(myReview?.comment ?? '');
    setShowReport(false);
    setReportText('');
    headingRef.current?.focus({ preventScroll: true });
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [place.id, myReview?.id]);

  const lvl = LEVELS[place.level];
  const { categories } = useCategories();
  const cat = categories[place.category];
  const features = place.features ?? {};

  async function run(fn) {
    setBusy(true);
    try { await fn(); } finally { setBusy(false); }
  }

  async function share() {
    const url = `${location.origin}/lugar/${place.id}`;
    try {
      if (navigator.share) await navigator.share({ title: place.name, text: `${place.name} — ${lvl.label}`, url });
      else { await navigator.clipboard.writeText(url); toast('Enlace copiado al portapapeles.'); }
    } catch { /* cancelado por el usuario */ }
  }

  function openReport(type) {
    if (!user) return requireLogin('Inicia sesión para reportar un problema.');
    if (typeof type === 'string') setReportType(type);
    setShowReport(true);
    setTimeout(() => reportFormRef.current?.querySelector('select')?.focus(), 0);
  }

  return (
    <article aria-labelledby="detail-name">
      <div className="detail-head">
        <span className={`detail-icon lvl-${lvl.css}`} aria-hidden="true">{cat.icon}</span>
        <div className="detail-title">
          <h2 id="detail-name" tabIndex={-1} ref={headingRef}>{place.name}</h2>
          <p>{cat.label}</p>
        </div>
        <button type="button" className="icon-btn" onClick={onClose} aria-label="Cerrar detalle y volver a la lista">✕</button>
      </div>

      <div className={`status-card lvl-${lvl.css}`}>
        <h3><span className="dot" aria-hidden="true">{lvl.mark}</span> {lvl.label}</h3>
        <p>
          {place.level !== 'DESCONOCIDO' && <strong>{countAvailable(features)} de {Object.keys(FEATURES).length} instalaciones. </strong>}
          {lvl.desc}
        </p>
        {features.bano === true ? (
          <p className="wc-row"><strong>🚻 Cuenta con baño adaptado</strong></p>
        ) : place.nearestBathroom && (
          <p className="wc-row">
            <strong>Baño adaptado más cercano</strong>
            <button type="button" className="link-btn" onClick={() => onSelect(place.nearestBathroom.id)}>
              {fmtDist(place.nearestBathroom.distance)} →<span className="sr-only"> en {place.nearestBathroom.name}</span>
            </button>
          </p>
        )}
      </div>

      {place.level === 'DESCONOCIDO' && (
        isAdmin ? (
          <p className="info-box help-box">
            Este lugar aún no tiene datos.{' '}
            <button type="button" className="text-btn" onClick={onEdit}>Agrega su información de accesibilidad</button>.
          </p>
        ) : (
          <p className="info-box help-box">
            ¿Conoces este lugar?{' '}
            <button type="button" className="text-btn" onClick={() => openReport('INFO_INCORRECTA')}>
              Cuéntale al administrador cómo es su accesibilidad
            </button> y ayuda a otras personas.
          </p>
        )
      )}

      {place.openReports > 0 && (
        <p className="warn-box">⚠ Hay {place.openReports} reporte{place.openReports > 1 ? 's' : ''} abierto{place.openReports > 1 ? 's' : ''} sobre este lugar. Revísalo{place.openReports > 1 ? 's' : ''} abajo antes de ir.</p>
      )}

      <h3 className="section-title">Instalaciones</h3>
      <ul className="feature-list">
        {Object.entries(FEATURES).map(([k, f]) => (
          <li key={k}>
            <span className="f-icon" aria-hidden="true">{f.icon}</span>
            <span className="f-label">{f.label}:</span> <FeatureValue v={features[k]} />
          </li>
        ))}
      </ul>
      {place.description && <p className="description">{place.description}</p>}

      <ul className="actions">
        <li><span aria-hidden="true">📍</span> {place.address || 'Dirección no registrada'}</li>
        {place.openingHours && <li><span aria-hidden="true">🕒</span> <span title="Formato de OpenStreetMap">{place.openingHours}</span></li>}
        {place.phone && <li><a href={`tel:${place.phone.replace(/[^\d+]/g, '')}`}><span aria-hidden="true">📞</span> {place.phone}</a></li>}
        {safeUrl(place.website) && (
          <li><a href={safeUrl(place.website)} target="_blank" rel="noopener noreferrer"><span aria-hidden="true">🌐</span> Sitio web</a></li>
        )}
        <li>
          <a href={`https://www.openstreetmap.org/directions?route=%3B${place.lat}%2C${place.lng}`} target="_blank" rel="noopener noreferrer">
            <span aria-hidden="true">🧭</span> Cómo llegar
          </a>
        </li>
        <li>
          <a href={place.osmUrl || `https://www.openstreetmap.org/?mlat=${place.lat}&mlon=${place.lng}#map=19/${place.lat}/${place.lng}`}
             target="_blank" rel="noopener noreferrer">
            <span aria-hidden="true">🗺️</span> {place.osmUrl ? 'Ver o editar en OpenStreetMap' : 'Abrir en OpenStreetMap'}
          </a>
        </li>
        <li><button type="button" className="link-btn" onClick={share}><span aria-hidden="true">🔗</span> Compartir</button></li>
        <li><button type="button" className="link-btn" onClick={openReport}><span aria-hidden="true">⚑</span> Reportar un problema</button></li>
        {/* Catálogo de lugares: solo el administrador edita o elimina */}
        {isAdmin && (
          <>
            <li><button type="button" className="link-btn" onClick={onEdit}><span aria-hidden="true">✏️</span> Editar lugar</button></li>
            <li><button type="button" className="link-btn danger" onClick={onDelete}><span aria-hidden="true">🗑️</span> Eliminar lugar</button></li>
          </>
        )}
      </ul>

      {/* ---------- Reportes ---------- */}
      <section className="block" aria-labelledby="h-reports">
        <h3 id="h-reports" className="section-title">
          Reportes de la comunidad {place.reports.length > 0 && <span className="count">{place.reports.length}</span>}
        </h3>
        {place.reports.length ? (
          <ul className="report-items">
            {place.reports.map((r) => (
              <ReportItem key={r.id} report={r} onResolve={(id) => run(() => onResolve(id))}
                          canResolve={user && (isAdmin || r.userId === user.id)} />
            ))}
          </ul>
        ) : <p className="muted">Sin reportes. ¿Notaste algo? Avísale a la comunidad.</p>}

        {showReport && (
          <form ref={reportFormRef} className="inline-form" onSubmit={(e) => {
            e.preventDefault();
            run(async () => { await onReport(reportType, reportText); setShowReport(false); setReportText(''); });
          }}>
            <label className="field">
              <span>¿Qué problema encontraste?</span>
              <select value={reportType} onChange={(e) => setReportType(e.target.value)}>
                {Object.entries(REPORT_TYPES).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
              </select>
            </label>
            <label className="field">
              <span>Detalles</span>
              <textarea rows={2} maxLength={500} value={reportText} onChange={(e) => setReportText(e.target.value)}
                        placeholder="Ej. La rampa está bloqueada por una jardinera." />
            </label>
            <div className="form-row">
              <button type="button" className="btn btn-ghost btn-small" onClick={() => setShowReport(false)}>Cancelar</button>
              <button type="submit" className="btn btn-small" disabled={busy}>Enviar reporte</button>
            </div>
          </form>
        )}
      </section>

      {/* ---------- Reseñas ---------- */}
      <section className="block" aria-labelledby="h-reviews">
        <h3 id="h-reviews" className="section-title">
          Reseñas {place.avgRating != null && (
            <span className="avg"><Stars value={place.avgRating} /> {place.avgRating.toFixed(1)} · {place.reviewCount}</span>
          )}
        </h3>
        {place.reviews.length ? (
          <ul className="review-items">
            {place.reviews.map((r) => (
              <li key={r.id}>
                <div className="review-head"><strong>{r.author}</strong> <Stars value={r.rating} /></div>
                {r.comment && <p>{r.comment}</p>}
                <small>{fmtDate(r.createdAt)}</small>
                {user && (isAdmin || r.userId === user.id) && (
                  <button type="button" className="text-btn danger small"
                          onClick={() => confirm('¿Borrar esta reseña?') && run(() => onDeleteReview(r.id))}>
                    Borrar
                  </button>
                )}
              </li>
            ))}
          </ul>
        ) : <p className="muted">Aún no hay reseñas. ¡Sé la primera persona en opinar!</p>}

        {user ? (
          <form className="inline-form" onSubmit={(e) => {
            e.preventDefault();
            if (!rating) return toast('Elige una calificación de 1 a 5 estrellas.');
            run(() => onReview(rating, comment));
          }}>
            <h4>{myReview ? 'Actualiza tu reseña' : 'Escribe una reseña'}</h4>
            <StarInput value={rating} onChange={setRating} />
            <label className="field">
              <span>Comentario</span>
              <textarea rows={3} maxLength={500} value={comment} onChange={(e) => setComment(e.target.value)}
                        placeholder="Cuéntanos cómo fue tu experiencia." />
            </label>
            <button type="submit" className="btn btn-small" disabled={busy}>{myReview ? 'Actualizar reseña' : 'Publicar reseña'}</button>
          </form>
        ) : (
          <p className="inline-form">
            <button type="button" className="text-btn" onClick={() => requireLogin('Inicia sesión para escribir una reseña.')}>
              Inicia sesión
            </button>{' '}para escribir una reseña.
          </p>
        )}
      </section>

      <p className="source">
        {place.source === 'OSM' ? (
          <>
            Fuente: <a href={place.osmUrl} target="_blank" rel="noopener noreferrer">OpenStreetMap</a>
            {' '}(© colaboradores de OSM, ODbL)
            {place.osmSyncedAt && <> · sincronizado {fmtDate(place.osmSyncedAt)}</>}
          </>
        ) : (
          <>Agregado por {place.createdByName ?? 'la comunidad'} · {fmtDate(place.createdAt)}</>
        )}
        {place.updatedAt && <><br />Información de accesibilidad actualizada por {place.updatedByName} · {fmtDate(place.updatedAt)}</>}
      </p>
    </article>
  );
}
