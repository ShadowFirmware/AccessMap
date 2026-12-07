import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

// En desarrollo, las llamadas a /api se redirigen al backend de Spring Boot.
// Si el backend corre en otro puerto: BACKEND_URL=http://localhost:8081 npm run dev
export default defineConfig({
  // Ruta donde se publica la app. Detrás del proxy inverso del EC2 es, p. ej., /accessmap/ (ver Dockerfile).
  base: process.env.VITE_BASE_PATH || '/',
  plugins: [react()],
  server: {
    port: 5173,
    proxy: {
      '/api': {
        target: process.env.BACKEND_URL || 'http://localhost:8080',
        // Para el navegador la petición es del mismo origen; se quita Origin para que el CORS
        // del backend no la rechace si Vite arranca en otro puerto (p. ej. 5174 si 5173 está ocupado).
        configure: (proxy) => proxy.on('proxyReq', (req) => req.removeHeader('origin')),
      },
    },
  },
});
