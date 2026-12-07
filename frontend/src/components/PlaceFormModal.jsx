import { useEffect, useState } from 'react';
import { FEATURES, LEVELS, computeLevel, countAvailable } from '../constants.js';
import { useCategories } from '../context/CategoriesContext.jsx';
import { api, errorMessage } from '../api/client.js';
import Modal from './Modal.jsx';

const emptyFeatures = () => Object.fromEntries(Object.keys(FEATURES).map((k) => [k, null]));

/**
 * Formulario para crear (mode="create") o editar (mode="edit", con place) un lugar.
 * La ubicación se elige en el mapa: "Obtener del mapa" llama a onPickLocation(); mientras tanto el formulario
 * se oculta (hidden) sin perder lo escrito, y al volver recibe el punto en latlng.
 * onSubmit(payload) debe devolver una promesa.
 */
export default function PlaceFormModal({ mode, latlng, place, hidden, onPickLocation, onSubmit, onClose }) {
  const { categories } = useCategories();
  // Solo categorías activas, más la que ya tenía el lugar aunque se haya desactivado.
  const options = Object.entries(categories).filter(([k, c]) => c.active || k === place?.category);
  const [form, setForm] = useState(() => ({
    name: place?.name ?? '',
    category: place?.category ?? 'RESTAURANTE',
    address: place?.address ?? '',
    description: place?.description ?? '',
    features: place ? { ...emptyFeatures(), ...place.features } : emptyFeatures(),
    phone: place?.phone ?? '',
    website: place?.website ?? '',
    openingHours: place?.openingHours ?? '',
  }));
  const [saving, setSaving] = useState(false);
  const [locating, setLocating] = useState(false);
  const [error, setError] = useState(null);
  const [fieldErrors, setFieldErrors] = useState({});

  const set = (k, v) => setForm((f) => ({ ...f, [k]: v }));
  const setFeature = (k, v) => setForm((f) => ({ ...f, features: { ...f.features, [k]: v } }));
  // El nivel no se elige: se calcula con las instalaciones marcadas (igual que en el servidor).
  const level = computeLevel(form.features);
  const available = countAvailable(form.features);
  // Punto elegido en el mapa; si no se ha elegido, el que ya tenía el lugar (al editar).
  const pos = latlng ?? (place ? { lat: place.lat, lng: place.lng } : null);

  // Al elegir un punto en el mapa, propone su dirección (la persona la puede corregir).
  useEffect(() => {
    if (!latlng) return;
    let cancelled = false;
    setLocating(true);
    api.reverseGeocode(latlng.lat, latlng.lng)
      .then((address) => { if (!cancelled && address) set('address', address); })
      .catch(() => { /* sin conexión con Nominatim: la persona puede escribirla */ })
      .finally(() => { if (!cancelled) setLocating(false); });
    return () => { cancelled = true; };
  }, [latlng]);

  async function submit(e) {
    e.preventDefault();
    if (!pos) {
      setError('Elige la ubicación del lugar con “Obtener del mapa”, junto a Dirección.');
      return;
    }
    setSaving(true);
    setError(null);
    setFieldErrors({});
    try {
      await onSubmit({
        name: form.name,
        category: form.category,
        address: form.address,
        description: form.description,
        lat: pos.lat,
        lng: pos.lng,
        features: form.features,
        phone: form.phone,
        website: form.website,
        openingHours: form.openingHours,
      });
    } catch (err) {
      setError(errorMessage(err));
      setFieldErrors(err.response?.data?.errors ?? {});
      setSaving(false);
    }
  }

  // Mientras se elige el punto en el mapa: el diálogo se cierra, pero el estado del formulario se conserva.
  if (hidden) return null;

  return (
    <Modal title={mode === 'edit' ? 'Editar lugar' : 'Agregar un lugar'} onClose={onClose}>
      <form onSubmit={submit} id="place-form" noValidate={false}>
        {error && <p className="error-box" role="alert">{error}</p>}

        <label className="field">
          <span>Nombre del lugar *</span>
          <input value={form.name} onChange={(e) => set('name', e.target.value)} required maxLength={150}
                 aria-invalid={!!fieldErrors.name} autoFocus />
          {fieldErrors.name && <small className="field-error">{fieldErrors.name}</small>}
        </label>

        <label className="field">
          <span>Categoría *</span>
          <select value={form.category} onChange={(e) => set('category', e.target.value)} required>
            {options.map(([k, c]) => <option key={k} value={k}>{c.icon} {c.label}</option>)}
          </select>
        </label>

        <label className="field">
          <span>
            Dirección{' '}
            <button type="button" className="text-btn small" onClick={onPickLocation} disabled={locating}>
              {locating ? 'Buscando…' : 'Obtener del mapa'}
            </button>
          </span>
          {!pos && <small className="muted">Usa “Obtener del mapa” para marcar dónde está el lugar.</small>}
          <input value={form.address} onChange={(e) => set('address', e.target.value)} maxLength={150}
                 placeholder="Calle, número, colonia" />
        </label>

        <fieldset className="feature-inputs">
          <legend>¿Con qué cuenta el lugar?</legend>
          {Object.entries(FEATURES).map(([k, f]) => (
            <div className="tri" role="radiogroup" aria-label={f.label} key={k}>
              <span className="tri-label"><span aria-hidden="true">{f.icon}</span> {f.label}</span>
              <span className="tri-opts">
                {[[true, 'Sí'], [false, 'No'], [null, 'No sé']].map(([v, label]) => (
                  <label key={label}>
                    <input type="radio" name={`f_${k}`} checked={form.features[k] === v} onChange={() => setFeature(k, v)} /> {label}
                  </label>
                ))}
              </span>
            </div>
          ))}
          <p className={`level-preview lvl-${LEVELS[level].css}`} aria-live="polite">
            <span className="dot" aria-hidden="true">{LEVELS[level].mark}</span>
            <span>
              <strong>{LEVELS[level].label}</strong>
              {level === 'DESCONOCIDO'
                ? ' · marca al menos una instalación'
                : ` · ${available} de ${Object.keys(FEATURES).length} instalaciones`}
            </span>
          </p>
          <small className="hint">5 a 8 = totalmente accesible · 1 a 4 = parcial · ninguna = no accesible · “No sé” no cuenta.</small>
        </fieldset>

        <label className="field">
          <span>Notas para otras personas</span>
          <textarea rows={3} maxLength={500} value={form.description} onChange={(e) => set('description', e.target.value)}
                    placeholder="Ej. La rampa está por la entrada lateral." />
        </label>

        <details className="more-fields" open={!!(form.phone || form.website || form.openingHours)}>
          <summary>Contacto y horario (opcional)</summary>
          <div className="row">
            <label className="field"><span>Teléfono</span>
              <input value={form.phone} onChange={(e) => set('phone', e.target.value)} maxLength={40} inputMode="tel" />
            </label>
            <label className="field"><span>Sitio web</span>
              <input value={form.website} onChange={(e) => set('website', e.target.value)} maxLength={255} inputMode="url" placeholder="https://" />
            </label>
          </div>
          <label className="field"><span>Horario</span>
            <input value={form.openingHours} onChange={(e) => set('openingHours', e.target.value)} maxLength={255} placeholder="Ej. Lun-Vie 9:00-18:00" />
          </label>
        </details>

        <p className="hint">
          Ubicación: {pos ? `${pos.lat.toFixed(5)}, ${pos.lng.toFixed(5)}` : 'sin elegir'}
          {place?.source === 'OSM' && <> · Tus cambios se guardan en AccessMap. Para mejorar el mapa para todo el mundo, también puedes <a href={place.osmUrl} target="_blank" rel="noopener noreferrer">editarlo en OpenStreetMap</a>.</>}
        </p>

        <div className="dialog-actions">
          <button type="button" className="btn btn-ghost" onClick={onClose}>Cancelar</button>
          <button type="submit" className="btn" disabled={saving}>{saving ? 'Guardando…' : 'Guardar'}</button>
        </div>
      </form>
    </Modal>
  );
}
