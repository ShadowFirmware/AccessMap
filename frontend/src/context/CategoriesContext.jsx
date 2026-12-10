import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import { api } from '../api/client.js';
import { CATEGORIES } from '../constants.js';

/**
 * Catálogo de categorías, administrado por el superadministrador (GET /api/categories).
 * Mientras carga, o si no hay conexión, se usan las categorías base de constants.js.
 */
const fallback = Object.fromEntries(Object.entries(CATEGORIES).map(([k, c]) => [k, { ...c, active: true }]));

const CategoriesContext = createContext({ categories: fallback, list: [], reload: () => {} });

export function CategoriesProvider({ children }) {
  const [list, setList] = useState(null);

  const reload = useCallback(() => api.listCategories().then(setList).catch(() => {}), []);
  useEffect(() => { reload(); }, [reload]);

  const value = useMemo(() => {
    const categories = list
      ? Object.fromEntries(list.map((c) => [c.code, { label: c.label, icon: c.icon, active: c.active }]))
      : fallback;
    return { categories, list: list ?? [], reload };
  }, [list, reload]);

  return <CategoriesContext.Provider value={value}>{children}</CategoriesContext.Provider>;
}

/** { categories: { CODIGO: { label, icon, active } }, list: [...], reload() } */
export const useCategories = () => useContext(CategoriesContext);
