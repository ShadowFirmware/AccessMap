/** Muestra una calificación de 0 a 5 estrellas. */
export function Stars({ value }) {
  const r = Math.round(value);
  return (
    <span className="stars" role="img" aria-label={`${value.toFixed(1)} de 5 estrellas`}>
      {'★'.repeat(r)}<span className="off">{'☆'.repeat(5 - r)}</span>
    </span>
  );
}

/** Selector accesible de 1 a 5 estrellas (grupo de radios). */
export function StarInput({ value, onChange, name = 'rating' }) {
  return (
    <fieldset className="star-input">
      <legend>¿Qué tan accesible te pareció? *</legend>
      <div className="star-row">
        {[1, 2, 3, 4, 5].map((n) => (
          <label key={n} className={n <= value ? 'on' : ''} title={`${n} estrella${n > 1 ? 's' : ''}`}>
            <input type="radio" name={name} value={n} checked={value === n} onChange={() => onChange(n)} required />
            <span aria-hidden="true">★</span>
            <span className="sr-only">{n} estrella{n > 1 ? 's' : ''}</span>
          </label>
        ))}
      </div>
    </fieldset>
  );
}
