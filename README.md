# AccessMap — Accesibilidad urbana

Mapa colaborativo de lugares accesibles: rampas, elevadores, baños adaptados y otros servicios.

- **Problema:** las personas con discapacidad no saben de antemano qué establecimientos tienen instalaciones accesibles.
- **Solución:** un mapa de lugares con su accesibilidad. La comunidad deja reseñas y reporta problemas, y el administrador mantiene el catálogo de lugares.
- **Funciones:** mapa, filtros de accesibilidad, reseñas y reportes comunitarios.
- **Datos reales de todo México:** los lugares se importan de [OpenStreetMap](https://www.openstreetmap.org) con la accesibilidad que ya tienen registrada. Lo que falta lo completa la comunidad.

### Niveles de accesibilidad

El nivel no se elige a mano: se calcula con las 8 instalaciones (entrada sin escalones o rampa, elevador, baño adaptado, cajón de estacionamiento, puertas anchas, braille, Lengua de Señas y perros de asistencia).

| Nivel | Regla |
|---|---|
| Totalmente accesible | 5 a 8 instalaciones |
| Parcialmente accesible | 1 a 4 instalaciones |
| No accesible | ninguna, con al menos un dato confirmado ("no") |
| Sin información | ningún dato |

"No sé" no cuenta. La regla está en `Features.computeLevel()` (backend) y `computeLevel()` en `constants.js` (frontend). Al arrancar, los niveles guardados con reglas anteriores se recalculan.

| Capa | Tecnología |
|---|---|
| Backend | Java 21 · Spring Boot 3.4 (Web, Data JPA, Security, Validation) · JWT (jjwt) · H2 / MySQL |
| Frontend | React 19 · Vite 5 · React Router 6 · React Leaflet 5 + OpenStreetMap · Axios |
| Datos | OpenStreetMap (API Overpass para los lugares, Nominatim para las direcciones) |

```
AccessMap/
├── backend/          API REST (Spring Boot)
├── frontend/         Aplicación web (React)
├── infra/            Infraestructura compartida del EC2 (nginx, Certbot, MySQL, DuckDNS)
├── prototipo-html/   Primer prototipo estático (referencia)
└── docker-compose.yml · Jenkinsfile · .env.example   Despliegue en Docker
```

### Roles

| Rol | Qué puede hacer |
|---|---|
| `USER` | Consultar el mapa, escribir reseñas, levantar reportes y administrar su **perfil** (`/perfil`): sus datos, su contraseña, sus reseñas y sus reportes |
| `SUPERADMIN` (administrador) | Lo anterior, más los catálogos de **lugares** (agregar, editar, eliminar) y **categorías** en *Administración* (`/admin`). También resuelve cualquier reporte, borra reseñas e importa de OSM |

Si un usuario ve un dato faltante o incorrecto, lo avisa con un reporte y el administrador corrige el lugar.

## Cómo ejecutarlo

### 1. Backend (puerto 8080)

```bash
cd backend
mvn spring-boot:run
```
Por defecto usa **H2 en archivo** (`backend/data/`), así que no hay que instalar nada. No trae datos inventados:

- **Lugares de todo México**, en dos partes:
  1. **Al arrancar** se importan del país entero los lugares que ya tienen datos de accesibilidad en OSM (unos 6,600). Corre en segundo plano y tarda unos 5 minutos. Si Overpass está saturado, se reintenta a los 2, 10 y 30 minutos, y si sigue fallando, en el siguiente arranque.
  2. **Por zonas:** el resto se importa la primera vez que alguien mira esa parte del mapa. Se usan cuadros de 0.1°, unos 11 km. El mapa muestra *"Trayendo los lugares de esta zona…"* y se actualiza solo en cuanto llegan, normalmente en menos de un minuto. Cada zona se vuelve a sincronizar después de `OSM_REFRESH_DAYS`.
- **Moverse por el país:** el buscador también encuentra ciudades, colonias y direcciones de México con Nominatim.
- **Superadministrador:** se crea una sola cuenta, la que indiquen `SUPERADMIN_EMAIL` y `SUPERADMIN_PASSWORD`. Desde *Administración* gestiona los lugares y las categorías. Los usuarios normales se registran desde la app.

```powershell
$env:SUPERADMIN_EMAIL="tu@correo.mx"; $env:SUPERADMIN_PASSWORD="una-contraseña-segura"; mvn spring-boot:run
```

Si no defines esas variables, el superadministrador es `superadmin@accessmap.mx` con contraseña `cambiar-esta-contrasena`, y el log muestra una advertencia. Las variables solo se usan si la cuenta aún no existe.

**Bases creadas con la versión anterior:** al arrancar se borran automáticamente los 14 lugares ficticios y los usuarios `@demo.mx`, con sus reseñas y reportes. Las cuentas reales y los lugares agregados a mano se conservan.

#### Datos de OpenStreetMap

| Variable | Por defecto | Uso |
|---|---|---|
| `OSM_COUNTRY` | `MX` | País que cubre el mapa (código ISO 3166-1) |
| `OSM_COUNTRY_BBOX` | `14.3,-118.7,32.8,-86.5` | Rectángulo que contiene al país (sur,oeste,norte,este) |
| `OSM_IMPORT_ON_STARTUP` | `true` | Importación nacional de lugares con datos de accesibilidad |
| `OSM_AUTO_LOAD` | `true` | Importar cada zona la primera vez que alguien la mira |
| `OSM_REFRESH_DAYS` | `30` | Días tras los que una zona se vuelve a sincronizar |
| `OSM_OVERPASS_URL` | overpass-api.de y un espejo | Servidores Overpass, separados por comas |
| `OSM_NOMINATIM_URL` | nominatim.openstreetmap.org | Búsqueda de ciudades y dirección automática |

Los servidores públicos de Overpass a veces se saturan (respuestas 429, 502 o 504). La app reintenta sola y, mientras tanto, el mapa avisa que la zona se cargará en cuanto el servidor vuelva.

Desde la app, el administrador puede **forzar la importación o actualización del área visible** con el botón *Importar de OpenStreetMap* de la lista.

Al volver a importar se actualizan el nombre, la ubicación y el contacto. La accesibilidad que haya capturado la comunidad no se sobrescribe.

Etiquetas de OSM que se leen: `wheelchair`, `toilets:wheelchair`, `ramp`, `elevator`, `capacity:disabled`, `entrance:width`, `tactile_paving`, `opening_hours`, `phone` y `website`.

#### Con MySQL

```bash
# PowerShell
$env:DB_PASSWORD="tu_contraseña"; mvn spring-boot:run "-Dspring-boot.run.profiles=mysql"
# Bash
DB_PASSWORD=tu_contraseña mvn spring-boot:run -Dspring-boot.run.profiles=mysql
```

La base `accessmap` se crea sola. Variables disponibles: `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASSWORD`, `JWT_SECRET`, `CORS_ORIGINS`, `SUPERADMIN_EMAIL` y `SUPERADMIN_PASSWORD`.

**Pruebas:** `mvn test` prueba la API con un extracto real de OSM guardado en `src/test/resources/osm/`, sin conexión a internet.

### 2. Frontend (puerto 5173)

```bash
cd frontend
npm install
npm run dev
```

Abre http://localhost:5173. Vite redirige `/api` al backend en `localhost:8080`, también cuando arranca en otro puerto porque el 5173 está ocupado.

### Problemas comunes

- **"Port 8080 was already in use"**: otro programa (p. ej. Apache/XAMPP) ocupa el puerto. Usa otro puerto:
  ```powershell
  # Backend
  $env:PORT="8081"; mvn spring-boot:run
  # Frontend
  $env:BACKEND_URL="http://localhost:8081"; npm run dev
  ```
- **`npm install` no instala Vite** (no aparece `node_modules/.bin/vite`): la variable `NODE_ENV=production` hace que npm omita las `devDependencies`. Usa `npm install --include=dev`.
- **El mapa sale vacío al arrancar por primera vez:** la importación de OpenStreetMap todavía está en curso. En el log del backend aparece "Importación inicial de OpenStreetMap: …" cuando termina.
- **Producción:** `npm run build` genera `frontend/dist/`. Si el backend está en otro dominio, define `VITE_API_URL` antes del build y agrega ese dominio a `CORS_ORIGINS`.

## Despliegue (Docker + Jenkins en AWS EC2)

- **Servidor:** AccessMap (integrante B) se despliega en el **servidor compartido** del equipo, que ya tiene nginx con HTTPS (Certbot), MySQL y Jenkins. AccessMap usa su propio dominio, `pablo-utez.duckdns.org`, con su propio certificado.

  | Rama | URL | Base |
  |---|---|---|
  | `test` | `https://pablo-utez.duckdns.org/accessmap-test/` (API en `/accessmap-test-api/`) | `accessmap_test` |
  | `prod` | `https://pablo-utez.duckdns.org/accessmap/` (API en `/accessmap-api/`) | `accessmap_prod` |

- **Flujo de ramas:** `main` (subida inicial) → `develop` → PR a `test` → PR a `prod`. En cada push a `test` o `prod`:
  1. GitHub Actions (`.github/workflows/imagenes.yml`) construye las imágenes, corre las pruebas del backend dentro del build y las publica en GHCR con el commit como etiqueta.
  2. El webhook de GitHub dispara el `Jenkinsfile`, que toma el `.env` de la credencial de Jenkins del entorno, espera y descarga las imágenes de ese commit,
  3. apaga solo los contenedores de AccessMap, levanta el `docker-compose.yml` y espera a que la API esté sana,
  4. borra solo las imágenes anteriores de AccessMap.

  El servidor compartido (1.9 GB, sin swap) no compila nada: solo descarga y ejecuta.
- **Variables:** ver `.env.example`.
- **Paso a paso:** base de datos, credenciales de Jenkins y bloques de nginx en [`deploy/README.md`](deploy/README.md).

## API REST

| Método | Ruta | Acceso | Descripción |
|---|---|---|---|
| POST | `/api/auth/register` | Público | Crear cuenta → `{ token, user }` |
| POST | `/api/auth/login` | Público | Iniciar sesión → `{ token, user }` |
| GET | `/api/auth/me` | Usuario | Usuario actual |
| GET | `/api/places?q=&category=&levels=&features=&bbox=&near=&limit=` | Público | Buscar y filtrar lugares (detalles abajo) |
| GET | `/api/places/{id}` | Público | Detalle con reseñas, reportes, enlace a OSM y baño adaptado más cercano |
| POST | `/api/places` | Admin | Agregar lugar (si no se envía `level`, se calcula) |
| PUT | `/api/places/{id}` | Admin | Editar lugar |
| DELETE | `/api/places/{id}` | Admin | Eliminar lugar |
| POST | `/api/places/{id}/reviews` | Usuario | Crear o actualizar su reseña (una por persona y lugar) |
| DELETE | `/api/reviews/{id}` | Autor / Admin | Borrar reseña |
| POST | `/api/places/{id}/reports` | Usuario | Reportar un problema |
| GET | `/api/reports?status=ABIERTO\|RESUELTO` | Público | Lista de reportes |
| PATCH | `/api/reports/{id}/resolve` | Autor / Admin | Marcar reporte como resuelto |
| GET / PUT | `/api/profile` | Usuario | Su perfil (datos y contadores) y cambio de nombre |
| PUT | `/api/profile/password` | Usuario | Cambiar su contraseña (pide la actual) |
| GET | `/api/profile/reviews`, `/api/profile/reports` | Usuario | Sus reseñas y sus reportes |
| GET | `/api/stats` | Público | Totales: lugares, lugares con datos, niveles, reseñas y reportes |
| GET | `/api/geo/search?q=` | Público | Ciudades, colonias y direcciones de México (Nominatim) |
| GET | `/api/geo/reverse?lat=&lng=` | Usuario | Dirección aproximada de un punto (Nominatim) |
| POST | `/api/admin/osm/import` | Admin | Importar de OSM un área `{south, west, north, east}` de máximo 0.6° |
| GET | `/api/admin/osm/status` | Admin | Estado de la importación nacional y de las zonas en carga |
| GET | `/api/categories` | Público | Catálogo de categorías (con cuántos lugares tiene cada una) |
| POST / PUT / DELETE | `/api/admin/categories[/{code}]` | Admin | Alta, edición y baja de categorías (las base y las que tienen lugares solo se desactivan) |

*Admin* = rol `SUPERADMIN`. *Usuario* = cualquier cuenta con sesión iniciada.

**Parámetros de `GET /api/places`:**
- `bbox` = `sur,oeste,norte,este`: el área visible.
- `near` = `lat,lng`: en una búsqueda por texto, ordena por cercanía.
- `limit`: 400 por defecto, máximo 1000.

**Encabezados de la respuesta:**
- `X-Total-Count`: cuántos lugares coinciden en total.
- `X-Osm-Pending`: zonas del área que aún se están importando. Conviene repetir la consulta unos segundos después.
- `X-Osm-Unavailable`: zonas que no se pudieron importar porque OpenStreetMap no respondió. Se reintentan más tarde.

Ejemplo: `GET /api/places?features=rampa,bano&levels=TOTAL,PARCIAL&category=SALUD&bbox=18.90,-99.25,18.95,-99.20`

Los envíos protegidos usan el encabezado `Authorization: Bearer <token>`.

**Valores:**
- Niveles: `TOTAL`, `PARCIAL`, `NO_ACCESIBLE`, `DESCONOCIDO` (sin datos). Los calcula el servidor; si una petición incluye `level`, se ignora.
- Instalaciones: `rampa`, `elevador`, `bano`, `estacionamiento`, `puerta`, `braille`, `lsm`, `perro`. Cada una vale `true`, `false` o `null` (sin datos).

## Modelo de datos

- **User**: nombre, correo, contraseña (BCrypt) y rol `USER` / `SUPERADMIN`.
- **PlaceCategory** (tabla `categories`): clave, nombre, icono, activa y orden. Se siembra con las 12 categorías base.
- **Place**:
  - Nombre, categoría, dirección, latitud y longitud, nivel, descripción, instalaciones (embebidas), horario, teléfono y sitio web.
  - Origen: `OSM` o `COMUNIDAD`. Los de OSM guardan su tipo e id, y ese par es único.
  - `communityEdited`: indica si la comunidad corrigió su accesibilidad.
  - Quién lo creó y quién lo actualizó.
- **Review**: lugar, usuario, calificación 1–5 y comentario. Es única por (lugar, usuario).
- **Report**: lugar, usuario, tipo, descripción, estado `ABIERTO` / `RESUELTO`, quién lo resolvió y cuándo.
- **OsmTile**: zonas del mapa (cuadros de 0.1°) ya importadas de OSM y cuándo; también marca si ya se hizo la importación nacional.

## Accesibilidad de la propia app

- Se puede usar con teclado y tiene un enlace para saltar al contenido.
- Los pines usan color **y** símbolo (✓ ! ✕ ?), para no depender solo del color.
- Usa etiquetas ARIA y anuncios para lectores de pantalla.
- Respeta `prefers-reduced-motion` y se adapta a móvil.

## Licencia de los datos

Los lugares provienen de © colaboradores de OpenStreetMap, bajo la licencia [ODbL](https://www.openstreetmap.org/copyright). La app muestra la atribución en el mapa, en cada ficha y en *Acerca de*. Cada ficha enlaza a su objeto en OpenStreetMap para editarlo allí.
