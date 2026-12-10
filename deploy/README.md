# Despliegue de AccessMap en el servidor compartido del equipo

AccessMap es el proyecto del **integrante B**. Comparte el EC2 con los demás proyectos del equipo.

Ese servidor ya tiene la infraestructura: nginx con HTTPS (Certbot), MySQL 8 y Jenkins, con el dominio de DuckDNS `ivan-utez.duckdns.org`. AccessMap usa su propio dominio, `pablo-utez.duckdns.org` (mismo servidor, certificado propio), y solo agrega lo suyo.

| Entorno | Rama | Proyecto Compose | API (host) | Front (host) | URL pública | Base |
|---|---|---|---|---|---|---|
| test | `test` | `accessmap` | 8090 | 8091 | `https://pablo-utez.duckdns.org/accessmap-test/` | `accessmap_test` |
| prod | `prod` | `accessmap-prod` | 8092 | 8093 | `https://pablo-utez.duckdns.org/accessmap/` | `accessmap_prod` |

- Contenedores: `accessmap-servicios-<env>` (API) y `accessmap-cliente-<env>` (front).
- La API está en la red externa `integradora`, donde MySQL responde como `mysql-host`.
- Los puertos del host solo los usa nginx. El grupo de seguridad deja abiertos únicamente 22, 80, 443, 8080 y 3306.

## Archivos

| Archivo | Para qué |
|---|---|
| `../docker-compose.yml` | API + front de un entorno; nombres y puertos salen del `.env` |
| `../.github/workflows/imagenes.yml` | GitHub Actions: construye las imágenes (con pruebas) y las publica en GHCR |
| `../Jenkinsfile` | Despliega la rama `test` o `prod`: descarga las imágenes del commit → down → up → espera a que la API esté sana → borra sus imágenes anteriores |
| `../.env.example` | Plantilla de variables |
| `nginx-accessmap.conf` | Bloques `location` que se agregan al nginx compartido |

## 1. Base de datos (una vez por entorno)

Con el usuario root de MySQL (se lee del contenedor con `sudo`, nunca se guarda):

```sql
CREATE DATABASE IF NOT EXISTS accessmap_test CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER IF NOT EXISTS 'accessmap_test_user'@'%' IDENTIFIED BY '<DB_PASSWORD de .env.test>';
GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, INDEX, REFERENCES
  ON accessmap_test.* TO 'accessmap_test_user'@'%';
FLUSH PRIVILEGES;
```

Para prod se repite con `accessmap_prod` y `accessmap_prod_user`, con otra contraseña.

AccessMap crea sus tablas al arrancar (Hibernate `ddl-auto: update`), así que no hay que crear tablas a mano. Tampoco hay que sembrar roles: el superadministrador se crea solo con `SUPERADMIN_EMAIL` y `SUPERADMIN_PASSWORD`.

## 2. Jenkins

Las imágenes **no se construyen en el servidor**: con 1.9 GB de RAM y sin swap, compilar ahí agotaba la memoria y el sistema mataba a Jenkins. Las construye GitHub Actions (`.github/workflows/imagenes.yml`), que corre las pruebas y publica en GHCR (`ghcr.io/shadowfirmware/accessmap-back` y `accessmap-front-<env>`) con el commit como etiqueta. Jenkins espera esa imagen, la descarga y la levanta.

1. Credenciales:
   - `accessmap-test-env` (*Secret file*), con el `.env.test`.
   - `accessmap-prod-env` (*Secret file*), con el `.env.prod`.
   - `ghcr-accessmap` (*Username with password*): usuario de GitHub y un token clásico con `read:packages`.
   - `github-accessmap` (*Username with password*): usuario de GitHub y token para clonar el repo.
2. Dos jobs *Pipeline*: `accessmap-test` (rama `*/test`) y `accessmap-prod` (rama `*/prod`):
   - *Pipeline script from SCM*, repositorio `https://github.com/ShadowFirmware/AccessMap.git`, credencial `github-accessmap`.
   - Jenkinsfile en la raíz; disparador *GitHub hook trigger for GITScm polling*.
3. Webhook en GitHub: `http://<servidor>:8080/github-webhook/`, evento *push*.

## 3. Nginx (procedimiento seguro)

El archivo `/home/ubuntu/environment/nginx/default.conf` es compartido, así que solo se **agregan** los bloques de `nginx-accessmap.conf`:

1. Pedir el certificado de `pablo-utez.duckdns.org` (comando al inicio de `nginx-accessmap.conf`) y agregar los dos `server` de ese archivo al final de `default.conf`, sin tocar los de `ivan-utez`.
2. Respaldar con `sudo cp default.conf default.conf.bak.<fecha>`.
3. Escribir con `sudo tee default.conf < nuevo` (mismo inodo; nada de `sed -i` ni `mv`).
4. Comprobar con `docker exec nginx nginx -t` y, solo si es correcto, recargar con `docker exec nginx nginx -s reload`.
5. Verificar que los sitios de los demás sigan respondiendo `200`.

## 4. Flujo

```
develop ──PR──► test  (despliega /accessmap-test/)
test    ──PR──► prod  (despliega /accessmap/)
```

## Verificación

```bash
docker ps --filter name=accessmap --format 'table {{.Names}}\t{{.Status}}\t{{.Ports}}'
curl -s -o /dev/null -w '%{http_code}\n' https://pablo-utez.duckdns.org/accessmap-test/
curl -s -o /dev/null -w '%{http_code}\n' https://pablo-utez.duckdns.org/accessmap-test-api/categories
```
