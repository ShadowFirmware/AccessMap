/* Catálogos: las claves coinciden con los enums del backend. */

export const MAP_CENTER = [18.9218, -99.2347]; // Centro de Cuernavaca, Morelos
export const MAP_ZOOM = 15;

export const FEATURES = {
  rampa:           { label: 'Entrada sin escalones o con rampa', short: 'Sin escalones', icon: '♿' },
  elevador:        { label: 'Elevador',                      short: 'Elevador',   icon: '🛗' },
  bano:            { label: 'Baño adaptado',                 short: 'Baño',       icon: '🚻' },
  estacionamiento: { label: 'Cajón de estacionamiento',      short: 'Estac.',     icon: '🅿️' },
  puerta:          { label: 'Puertas anchas (≥ 90 cm)',      short: 'Puertas',    icon: '🚪' },
  braille:         { label: 'Señalización braille / táctil', short: 'Braille',    icon: '⠿' },
  lsm:             { label: 'Atención en Lengua de Señas',   short: 'LSM',        icon: '🤟' },
  perro:           { label: 'Admite perros de asistencia',   short: 'Perro guía', icon: '🦮' },
};

/** Instalaciones necesarias (de 8) para "Totalmente accesible". */
export const MIN_TOTAL = 5;

export const LEVELS = {
  TOTAL:        { label: 'Totalmente accesible',   short: 'Accesible',    mark: '✓', css: 'total',
                  rule: '5 a 8 instalaciones',
                  desc: 'Cuenta con 5 o más de las 8 instalaciones de accesibilidad.' },
  PARCIAL:      { label: 'Parcialmente accesible', short: 'Parcial',      mark: '!', css: 'parcial',
                  rule: '1 a 4 instalaciones',
                  desc: 'Cuenta con 1 a 4 de las 8 instalaciones de accesibilidad.' },
  NO_ACCESIBLE: { label: 'No accesible',           short: 'No accesible', mark: '✕', css: 'no',
                  rule: 'ninguna instalación',
                  desc: 'Se confirmó que no cuenta con ninguna de las instalaciones de accesibilidad.' },
  DESCONOCIDO:  { label: 'Sin información',        short: 'Sin datos',    mark: '?', css: 'desconocido',
                  rule: 'sin datos',
                  desc: 'Aún no hay datos de sus instalaciones. ¡Ayuda a completarlos!' },
};
export const LEVEL_ORDER = ['TOTAL', 'PARCIAL', 'NO_ACCESIBLE', 'DESCONOCIDO'];

export const CATEGORIES = {
  RESTAURANTE: { label: 'Restaurante',         icon: '🍽️' },
  CAFE:        { label: 'Cafetería',           icon: '☕' },
  TIENDA:      { label: 'Tienda / comercio',   icon: '🛍️' },
  SALUD:       { label: 'Salud',               icon: '🏥' },
  EDUCACION:   { label: 'Educación',           icon: '🎓' },
  CULTURA:     { label: 'Cultura / museo',     icon: '🏛️' },
  GOBIERNO:    { label: 'Oficina de gobierno', icon: '🏢' },
  TRANSPORTE:  { label: 'Transporte',          icon: '🚌' },
  BANCO:       { label: 'Banco',               icon: '🏦' },
  HOTEL:       { label: 'Hotel',               icon: '🏨' },
  PARQUE:      { label: 'Parque',              icon: '🌳' },
  SANITARIO:   { label: 'Sanitario público',   icon: '🚻' },
};

/** Zoom mínimo para cargar lugares (más lejos habría demasiados). */
export const MIN_ZOOM = 13;

export const REPORT_TYPES = {
  INFO_INCORRECTA:    'La información es incorrecta',
  FUERA_DE_SERVICIO:  'Rampa o elevador fuera de servicio',
  OBSTACULO:          'Obstáculo en el acceso',
  BANO_NO_DISPONIBLE: 'Baño adaptado no disponible',
  CERRADO:            'El lugar cerró o se mudó',
  OTRO:               'Otro problema',
};

/** Cuántas instalaciones están confirmadas ("sí"). */
export const countAvailable = (f = {}) => Object.keys(FEATURES).filter((k) => f[k] === true).length;

/**
 * Nivel según el número de instalaciones (misma regla que Features.computeLevel() en el backend):
 * 5–8 = totalmente accesible, 1–4 = parcial, 0 con algún dato = no accesible, ningún dato = sin información.
 */
export function computeLevel(f = {}) {
  const yes = countAvailable(f);
  if (yes >= MIN_TOTAL) return 'TOTAL';
  if (yes >= 1) return 'PARCIAL';
  return Object.keys(FEATURES).some((k) => f[k] === true || f[k] === false) ? 'NO_ACCESIBLE' : 'DESCONOCIDO';
}
