import axios from 'axios';

const TOKEN_KEY = 'accessmap.token';

export const tokenStore = {
  get: () => localStorage.getItem(TOKEN_KEY),
  set: (t) => localStorage.setItem(TOKEN_KEY, t),
  clear: () => localStorage.removeItem(TOKEN_KEY),
};

// En desarrollo Vite redirige /api al backend (ver vite.config.js).
// En producción se puede definir VITE_API_URL, p. ej. https://mi-servidor.com/api
const http = axios.create({ baseURL: import.meta.env.VITE_API_URL || '/api' });

http.interceptors.request.use((config) => {
  const token = tokenStore.get();
  if (token) config.headers.Authorization = `Bearer ${token}`;
  return config;
});

/** Lista para enviar varios valores como "a,b,c". */
const csv = (set) => (set && set.size ? [...set].join(',') : undefined);

/** Extrae un mensaje legible del error de la API. */
export function errorMessage(err, fallback = 'Ocurrió un error. Intenta de nuevo.') {
  if (!err?.response) return 'No se pudo conectar con el servidor.';
  return err.response.data?.message || fallback;
}

export const api = {
  // Autenticación
  login: (email, password) => http.post('/auth/login', { email, password }).then((r) => r.data),
  register: (name, email, password) => http.post('/auth/register', { name, email, password }).then((r) => r.data),
  me: () => http.get('/auth/me').then((r) => r.data),

  // Lugares. bbox = "sur,oeste,norte,este"; near = { lat, lng } para ordenar una búsqueda por cercanía.
  // Devuelve { places, total, pending, unavailable }: zonas que aún se importan de OpenStreetMap
  // y zonas que no se pudieron importar porque OpenStreetMap no respondió.
  searchPlaces: ({ q, category, levels, features }, { bbox, near } = {}, limit = 400) =>
    http.get('/places', {
      params: {
        q: q || undefined, category: category || undefined, levels: csv(levels), features: csv(features),
        bbox: bbox || undefined, near: near ? `${near.lat.toFixed(5)},${near.lng.toFixed(5)}` : undefined, limit,
      },
    }).then((r) => ({
      places: r.data,
      total: Number(r.headers['x-total-count'] ?? r.data.length),
      pending: Number(r.headers['x-osm-pending'] ?? 0),
      unavailable: Number(r.headers['x-osm-unavailable'] ?? 0),
    })),
  getPlace: (id) => http.get(`/places/${id}`).then((r) => r.data),
  createPlace: (data) => http.post('/places', data).then((r) => r.data),
  updatePlace: (id, data) => http.put(`/places/${id}`, data).then((r) => r.data),
  deletePlace: (id) => http.delete(`/places/${id}`),

  // Reseñas
  saveReview: (placeId, rating, comment) => http.post(`/places/${placeId}/reviews`, { rating, comment }).then((r) => r.data),
  deleteReview: (id) => http.delete(`/reviews/${id}`),

  // Reportes
  listReports: (status) => http.get('/reports', { params: { status: status || undefined } }).then((r) => r.data),
  createReport: (placeId, type, description) => http.post(`/places/${placeId}/reports`, { type, description }).then((r) => r.data),
  resolveReport: (id) => http.patch(`/reports/${id}/resolve`).then((r) => r.data),

  stats: () => http.get('/stats').then((r) => r.data),

  // Catálogo de categorías (lectura pública; administración solo SUPERADMIN)
  listCategories: () => http.get('/categories').then((r) => r.data),
  createCategory: (data) => http.post('/admin/categories', data).then((r) => r.data),
  updateCategory: (code, data) => http.put(`/admin/categories/${code}`, data).then((r) => r.data),
  deleteCategory: (code) => http.delete(`/admin/categories/${code}`),

  // Perfil del usuario que inició sesión
  getProfile: () => http.get('/profile').then((r) => r.data),
  updateProfile: (data) => http.put('/profile', data).then((r) => r.data),
  changePassword: (currentPassword, newPassword) => http.put('/profile/password', { currentPassword, newPassword }),
  myReviews: () => http.get('/profile/reviews').then((r) => r.data),
  myReports: () => http.get('/profile/reports').then((r) => r.data),

  // OpenStreetMap
  importOsm: (bounds) => http.post('/admin/osm/import', bounds, { timeout: 240000 }).then((r) => r.data),
  reverseGeocode: (lat, lng) => http.get('/geo/reverse', { params: { lat, lng } }).then((r) => r.data.address),
  // Ciudades, colonias y direcciones de México: [{ name, detail, lat, lng, bbox: [sur, oeste, norte, este] }]
  geoSearch: (q) => http.get('/geo/search', { params: { q } }).then((r) => r.data),
};
