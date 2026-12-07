/* AccessMap — catálogos y datos de ejemplo (ficticios) */

const MAP_CENTER = [18.9218, -99.2347]; // Centro de Cuernavaca, Morelos
const MAP_ZOOM = 15;

const FEATURES = {
  rampa:           { label: 'Rampa de acceso',              short: 'Rampa',        icon: '♿' },
  elevador:        { label: 'Elevador',                     short: 'Elevador',     icon: '🛗' },
  bano:            { label: 'Baño adaptado',                short: 'Baño',         icon: '🚻' },
  estacionamiento: { label: 'Cajón de estacionamiento',     short: 'Estac.',       icon: '🅿️' },
  puerta:          { label: 'Puertas anchas (≥ 90 cm)',     short: 'Puertas',      icon: '🚪' },
  braille:         { label: 'Señalización braille / táctil', short: 'Braille',     icon: '⠿' },
  lsm:             { label: 'Atención en Lengua de Señas',  short: 'LSM',          icon: '🤟' },
  perro:           { label: 'Admite perros de asistencia',  short: 'Perro guía',   icon: '🦮' },
};

const LEVELS = {
  total:       { label: 'Totalmente accesible', short: 'Accesible',   mark: '✓', desc: 'Entrada sin escalones y todas las áreas son accesibles sin escalones.' },
  parcial:     { label: 'Parcialmente accesible', short: 'Parcial',   mark: '!', desc: 'La entrada tiene un escalón o algunas áreas no son accesibles.' },
  no:          { label: 'No accesible',          short: 'No accesible', mark: '✕', desc: 'La entrada tiene escalones o el lugar no es accesible en silla de ruedas.' },
  desconocido: { label: 'Sin información',       short: 'Sin datos',  mark: '?', desc: 'Aún no hay datos suficientes. ¡Ayuda a completarlos!' },
};

const CATEGORIES = {
  restaurante: { label: 'Restaurante',          icon: '🍽️' },
  cafe:        { label: 'Cafetería',            icon: '☕' },
  tienda:      { label: 'Tienda / comercio',    icon: '🛍️' },
  salud:       { label: 'Salud',                icon: '🏥' },
  educacion:   { label: 'Educación',            icon: '🎓' },
  cultura:     { label: 'Cultura / museo',      icon: '🏛️' },
  gobierno:    { label: 'Oficina de gobierno',  icon: '🏢' },
  transporte:  { label: 'Transporte',           icon: '🚌' },
  banco:       { label: 'Banco',                icon: '🏦' },
  hotel:       { label: 'Hotel',                icon: '🏨' },
  parque:      { label: 'Parque',               icon: '🌳' },
};

const REPORT_TYPES = {
  incorrecto:  'La información es incorrecta',
  fuera:       'Rampa o elevador fuera de servicio',
  obstaculo:   'Obstáculo en el acceso',
  bano:        'Baño adaptado no disponible',
  cerrado:     'El lugar cerró o se mudó',
  otro:        'Otro problema',
};

/* Lugares de ejemplo: nombres y datos FICTICIOS, solo para demostración. */
const SAMPLE_PLACES = [
  {
    id: 'p1', name: 'Biblioteca Pública Las Palmas', category: 'educacion', level: 'total',
    address: 'Av. Morelos 120, Centro', lat: 18.9241, lng: -99.2339,
    features: { rampa: true, elevador: true, bano: true, estacionamiento: true, puerta: true, braille: true, lsm: false, perro: true },
    description: 'Sala de lectura en planta baja con mesas a altura de silla de ruedas. Colección de libros en braille en el 2.º piso.',
    reviews: [
      { id: 'r1', author: 'Mariana G.', rating: 5, text: 'El elevador funciona perfecto y el personal es muy amable.', date: '2026-10-12' },
      { id: 'r2', author: 'Anónimo', rating: 4, text: 'Muy accesible, solo el estacionamiento se llena rápido.', date: '2026-11-03' },
    ],
    reports: [], createdAt: '2026-09-01',
  },
  {
    id: 'p2', name: 'Café Jacarandas', category: 'cafe', level: 'parcial',
    address: 'Calle Hidalgo 45, Centro', lat: 18.9206, lng: -99.2361,
    features: { rampa: true, elevador: null, bano: false, estacionamiento: false, puerta: true, braille: false, lsm: null, perro: true },
    description: 'Rampa portátil en la entrada (pedirla al personal). El baño está en el segundo nivel.',
    reviews: [
      { id: 'r3', author: 'Luis P.', rating: 3, text: 'Entré sin problema, pero el baño no es accesible.', date: '2026-11-15' },
    ],
    reports: [], createdAt: '2026-09-04',
  },
  {
    id: 'p3', name: 'Clínica Santa Fe del Centro', category: 'salud', level: 'total',
    address: 'Av. Juárez 300, Centro', lat: 18.9179, lng: -99.2322,
    features: { rampa: true, elevador: true, bano: true, estacionamiento: true, puerta: true, braille: true, lsm: true, perro: true },
    description: 'Cuenta con intérprete de LSM entre semana de 9:00 a 14:00.',
    reviews: [
      { id: 'r4', author: 'Rosa M.', rating: 5, text: 'Me atendieron en Lengua de Señas. Excelente.', date: '2026-10-28' },
    ],
    reports: [
      { id: 'k1', type: 'fuera', text: 'El elevador del ala norte está en mantenimiento.', date: '2026-11-25', status: 'abierto' },
    ],
    createdAt: '2026-09-10',
  },
  {
    id: 'p4', name: 'Restaurante El Tlacoyo', category: 'restaurante', level: 'no',
    address: 'Calle Galeana 12, Centro', lat: 18.9227, lng: -99.2381,
    features: { rampa: false, elevador: false, bano: false, estacionamiento: false, puerta: false, braille: false, lsm: false, perro: null },
    description: 'Tres escalones en la entrada, sin rampa.',
    reviews: [
      { id: 'r5', author: 'Anónimo', rating: 1, text: 'No pude entrar con mi silla.', date: '2026-10-02' },
    ],
    reports: [], createdAt: '2026-09-12',
  },
  {
    id: 'p5', name: 'Museo de Arte Popular Tlahuica', category: 'cultura', level: 'total',
    address: 'Plaza de Armas s/n, Centro', lat: 18.9213, lng: -99.2330,
    features: { rampa: true, elevador: true, bano: true, estacionamiento: false, puerta: true, braille: true, lsm: true, perro: true },
    description: 'Recorridos táctiles los sábados y visitas guiadas en LSM con reservación.',
    reviews: [
      { id: 'r6', author: 'Jorge T.', rating: 5, text: 'Las piezas táctiles son una gran idea.', date: '2026-11-08' },
    ],
    reports: [], createdAt: '2026-09-15',
  },
  {
    id: 'p6', name: 'Plaza Comercial Centro Morelos', category: 'tienda', level: 'total',
    address: 'Av. Plan de Ayala 800', lat: 18.9168, lng: -99.2268,
    features: { rampa: true, elevador: true, bano: true, estacionamiento: true, puerta: true, braille: false, lsm: false, perro: true },
    description: 'Elevadores en ambos extremos. Baños adaptados en cada piso.',
    reviews: [], reports: [
      { id: 'k2', type: 'obstaculo', text: 'Los cajones para personas con discapacidad están ocupados por puestos ambulantes los fines de semana.', date: '2026-11-22', status: 'abierto' },
    ],
    createdAt: '2026-09-18',
  },
  {
    id: 'p7', name: 'Farmacia del Jardín', category: 'salud', level: 'parcial',
    address: 'Calle Guerrero 8, Centro', lat: 18.9233, lng: -99.2318,
    features: { rampa: true, elevador: null, bano: null, estacionamiento: false, puerta: false, braille: false, lsm: false, perro: true },
    description: 'Rampa con pendiente pronunciada; puerta estrecha.',
    reviews: [], reports: [], createdAt: '2026-09-20',
  },
  {
    id: 'p8', name: 'Central de Autobuses Cuauhnáhuac', category: 'transporte', level: 'parcial',
    address: 'Av. Emiliano Zapata 50', lat: 18.9270, lng: -99.2365,
    features: { rampa: true, elevador: false, bano: true, estacionamiento: true, puerta: true, braille: false, lsm: false, perro: true },
    description: 'Andenes con rampa, pero la sala de espera superior solo tiene escaleras.',
    reviews: [
      { id: 'r7', author: 'Ana L.', rating: 3, text: 'El baño adaptado estaba limpio. La sala de arriba no es accesible.', date: '2026-11-19' },
    ],
    reports: [
      { id: 'k3', type: 'bano', text: 'El baño adaptado estaba cerrado con llave.', date: '2026-10-30', status: 'resuelto' },
    ],
    createdAt: '2026-09-22',
  },
  {
    id: 'p9', name: 'Banco Popular — Sucursal Centro', category: 'banco', level: 'total',
    address: 'Av. Morelos 210, Centro', lat: 18.9196, lng: -99.2342,
    features: { rampa: true, elevador: null, bano: false, estacionamiento: false, puerta: true, braille: true, lsm: false, perro: true },
    description: 'Cajero automático con audio y teclado braille.',
    reviews: [], reports: [], createdAt: '2026-09-25',
  },
  {
    id: 'p10', name: 'Hotel Casa Bugambilia', category: 'hotel', level: 'parcial',
    address: 'Calle Netzahualcóyotl 33', lat: 18.9189, lng: -99.2393,
    features: { rampa: true, elevador: false, bano: true, estacionamiento: true, puerta: true, braille: false, lsm: false, perro: true },
    description: 'Dos habitaciones adaptadas en planta baja. Alberca sin grúa de acceso.',
    reviews: [
      { id: 'r8', author: 'Carlos R.', rating: 4, text: 'La habitación adaptada era amplia y la regadera sin escalón.', date: '2026-10-20' },
    ],
    reports: [], createdAt: '2026-09-27',
  },
  {
    id: 'p11', name: 'Oficina de Trámites Municipales', category: 'gobierno', level: 'parcial',
    address: 'Calle Matamoros 15, Centro', lat: 18.9252, lng: -99.2308,
    features: { rampa: true, elevador: false, bano: true, estacionamiento: true, puerta: true, braille: false, lsm: false, perro: null },
    description: 'Ventanilla preferente en planta baja. Las oficinas de catastro están en el 2.º piso sin elevador.',
    reviews: [], reports: [], createdAt: '2026-10-01',
  },
  {
    id: 'p12', name: 'Librería La Hoja', category: 'tienda', level: 'desconocido',
    address: 'Calle Rayón 27', lat: 18.9244, lng: -99.2372,
    features: { rampa: null, elevador: null, bano: null, estacionamiento: null, puerta: null, braille: null, lsm: null, perro: null },
    description: '',
    reviews: [], reports: [], createdAt: '2026-10-05',
  },
  {
    id: 'p13', name: 'Jardín Las Fuentes', category: 'parque', level: 'total',
    address: 'Av. Río Mayo s/n', lat: 18.9158, lng: -99.2355,
    features: { rampa: true, elevador: null, bano: true, estacionamiento: true, puerta: null, braille: false, lsm: false, perro: true },
    description: 'Andadores pavimentados y nivelados. Juegos infantiles inclusivos.',
    reviews: [
      { id: 'r9', author: 'Sofía V.', rating: 5, text: 'Mi hija pudo usar el columpio adaptado.', date: '2026-11-11' },
    ],
    reports: [], createdAt: '2026-10-08',
  },
  {
    id: 'p14', name: 'Panadería San Juan', category: 'tienda', level: 'no',
    address: 'Calle Degollado 61', lat: 18.9262, lng: -99.2335,
    features: { rampa: false, elevador: null, bano: null, estacionamiento: false, puerta: false, braille: false, lsm: false, perro: true },
    description: 'Un escalón alto en la entrada; atienden en la puerta si se les pide.',
    reviews: [], reports: [], createdAt: '2026-10-11',
  },
];
