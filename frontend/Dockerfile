# ---------- Etapa 1: build de Vite ----------
FROM node:22-alpine AS build
WORKDIR /app

COPY package.json package-lock.json ./
RUN npm ci --include=dev

COPY . .
# Ruta donde se publica la app detrás del proxy (p. ej. /accessmap/) y ruta de la API (p. ej. /accessmap-api).
ARG VITE_BASE_PATH=/
ARG VITE_API_URL=/api
ENV VITE_BASE_PATH=${VITE_BASE_PATH} \
    VITE_API_URL=${VITE_API_URL}
RUN npm run build

# ---------- Etapa 2: servidor estático ----------
FROM nginx:1.27-alpine
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/dist /usr/share/nginx/html

# Solo se expone dentro de la red de Docker: el proxy inverso es el único que entra.
EXPOSE 80

HEALTHCHECK --interval=30s --timeout=5s --retries=3 \
  CMD wget -qO- http://localhost/ > /dev/null || exit 1
