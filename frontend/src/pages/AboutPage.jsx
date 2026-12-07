import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { api } from '../api/client.js';
import { FEATURES, LEVEL_ORDER, LEVELS } from '../constants.js';

const n = (v) => (v ?? 0).toLocaleString('es-MX');

export default function AboutPage() {
  const [stats, setStats] = useState(null);
  useEffect(() => { api.stats().then(setStats).catch(() => {}); }, []);

  const pctData = stats?.totalPlaces ? Math.round((stats.withAccessData / stats.totalPlaces) * 100) : 0;

  return (
    <main className="page" id="contenido">
      <div className="page-card prose">
        <h1>Acerca de AccessMap</h1>
        <p><strong>Problema:</strong> las personas con discapacidad no saben de antemano qué establecimientos cuentan con instalaciones accesibles.</p>
        <p><strong>Solución:</strong> un mapa colaborativo donde la comunidad registra rampas, elevadores, baños adaptados y otros servicios, deja reseñas y reporta problemas.</p>

        {stats && (
          <>
            <div className="stats-grid">
              <div className="stat"><b>{n(stats.totalPlaces)}</b><span>lugares en el mapa</span></div>
              <div className="stat"><b>{n(stats.withAccessData)}</b><span>con datos de accesibilidad ({pctData}%)</span></div>
              <div className="stat"><b>{n(stats.reviews)}</b><span>reseñas</span></div>
              <div className="stat"><b>{n(stats.openReports)}</b><span>reportes abiertos</span></div>
            </div>
            <ul className="level-bars">
              {LEVEL_ORDER.map((k) => {
                const v = stats.byLevel[k] ?? 0;
                const pct = stats.totalPlaces ? (v / stats.totalPlaces) * 100 : 0;
                return (
                  <li key={k} className={`lvl-${LEVELS[k].css}`}>
                    <span className="bar-label">{LEVELS[k].label}</span>
                    <span className="bar"><span style={{ width: `${Math.max(pct, v ? 1 : 0)}%` }} /></span>
                    <span className="bar-value">{n(v)}</span>
                  </li>
                );
              })}
            </ul>
            {stats.totalPlaces > 0 && pctData < 50 && (
              <p className="info-box">
                La mayoría de los lugares aún no tiene datos de accesibilidad. Cada vez que visites uno, abre su ficha y
                marca lo que viste: así el mapa se vuelve útil para todas las personas.
              </p>
            )}
          </>
        )}

        <h2>¿Cómo se decide el nivel de accesibilidad?</h2>
        <p>Cada lugar se evalúa con {Object.keys(FEATURES).length} instalaciones:{' '}
          {Object.values(FEATURES).map((f) => f.label.toLowerCase()).join(', ')}. El nivel depende de cuántas tiene:</p>
        <ul className="level-rules">
          {LEVEL_ORDER.map((k) => (
            <li key={k} className={`lvl-${LEVELS[k].css}`}>
              <span className="dot" aria-hidden="true">{LEVELS[k].mark}</span>
              <strong>{LEVELS[k].label}:</strong> {LEVELS[k].rule}.
            </li>
          ))}
        </ul>
        <p className="hint">Una instalación marcada como “No sé” no cuenta. “No accesible” solo se usa cuando alguien confirmó
          que el lugar no tiene ninguna; si nadie ha dado datos, el lugar queda “Sin información”.</p>

        <h2>¿De dónde vienen los datos?</h2>
        <ul>
          <li><strong>Lugares de todo México:</strong> vienen de <a href="https://www.openstreetmap.org" target="_blank" rel="noopener noreferrer">OpenStreetMap</a>,
            el mapa libre hecho por voluntarios. Los que ya tienen datos de accesibilidad (etiqueta <code>wheelchair</code>, baños adaptados, etc.)
            se cargan de todo el país; los demás se cargan la primera vez que alguien mira esa zona del mapa.</li>
          <li><strong>Accesibilidad, reseñas y reportes:</strong> los aporta la comunidad de AccessMap. Cuando alguien actualiza un lugar,
            su información se conserva aunque se vuelva a sincronizar con OpenStreetMap.</li>
          <li>Lugares nuevos que agregues aparecen marcados como “agregado por la comunidad”.</li>
        </ul>

        <h2>Funciones</h2>
        <ul>
          <li><strong>Mapa</strong> con lugares marcados por nivel de accesibilidad (color y símbolo).</li>
          <li><strong>Filtros</strong> por instalación, nivel y categoría, y búsqueda por nombre o dirección.</li>
          <li><strong>Reseñas</strong> con calificación de accesibilidad.</li>
          <li><strong>Reportes comunitarios</strong> para avisar de rampas bloqueadas, elevadores fuera de servicio, etc.</li>
        </ul>
        <p className="hint">
          Datos de lugares y mapa © <a href="https://www.openstreetmap.org/copyright" target="_blank" rel="noopener noreferrer">colaboradores de OpenStreetMap</a>,
          disponibles bajo la licencia ODbL.
        </p>
        <Link to="/" className="btn">Ir al mapa</Link>
      </div>
    </main>
  );
}
