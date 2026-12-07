import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import { api, tokenStore } from '../api/client.js';

const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null);
  const [loading, setLoading] = useState(Boolean(tokenStore.get()));

  // Al cargar, valida el token guardado.
  useEffect(() => {
    if (!tokenStore.get()) return;
    api.me()
      .then(setUser)
      .catch(() => tokenStore.clear())
      .finally(() => setLoading(false));
  }, []);

  const handleAuth = useCallback(({ token, user }) => {
    tokenStore.set(token);
    setUser(user);
    return user;
  }, []);

  const value = useMemo(() => ({
    user,
    loading,
    // Jerarquía: SUPERADMIN incluye los permisos de ADMIN (moderador).
    isAdmin: user?.role === 'ADMIN' || user?.role === 'SUPERADMIN',
    isSuperAdmin: user?.role === 'SUPERADMIN',
    login: (email, password) => api.login(email, password).then(handleAuth),
    register: (name, email, password) => api.register(name, email, password).then(handleAuth),
    logout: () => { tokenStore.clear(); setUser(null); },
  }), [user, loading, handleAuth]);

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export const useAuth = () => useContext(AuthContext);
