# Infraestructura del EC2 (compartida por los 3 proyectos)

> **Nota:** el equipo despliega en un **servidor compartido** que ya tiene nginx, Certbot, MySQL y Jenkins (ver [`../deploy/README.md`](../deploy/README.md)). Esta carpeta es el modelo de esa infraestructura en Docker, para levantarla en un EC2 propio si hiciera falta.

```
Dominio DuckDNS ─► EC2
                   ├─ 22   SSH
                   ├─ 8080 Jenkins (instalado en el host)
                   ├─ 80   ─┐
                   ├─ 443  ─┴► nginx (proxy inverso, HTTPS) ──► red Docker "proxy-net"
                   │             ▲ certificados de certbot          ├─ accessmap-front-{test,prod}
                   │                                                ├─ accessmap-api-{test,prod}
                   │                                                ├─ proyecto2-… / proyecto3-…
                   └─ 3306 MySQL 8 ◄────────────────────────────────┘
```

Solo estos puertos se abren en el grupo de seguridad. Los contenedores de los proyectos **no publican puertos** en el host: solo nginx los alcanza por la red `proxy-net`.

| Carpeta / archivo | Para qué |
|---|---|
| `docker-compose.yml` | nginx, certbot, MySQL 8 y DuckDNS |
| `nginx/templates/default.conf.template` | Proxy inverso: una sola configuración HTTPS con un `location` por app |
| `scripts/setup-ec2.sh` | Instala Docker, compose, git y Jenkins en Ubuntu |
| `scripts/init-letsencrypt.sh` | Primer certificado SSL; después certbot lo renueva solo |
| `mysql/init/` | Crea una base por proyecto y entorno en el primer arranque |
| `.env.example` | Variables (dominio, token de DuckDNS, contraseñas de MySQL) |

## 1. Instancia EC2

1. Ubuntu 24.04, de preferencia `t3.medium` o `t3.small` (el script agrega 2 GB de swap), con 20 GB de disco.
2. Reglas de entrada del grupo de seguridad:

   | Puerto | Uso |
   |---|---|
   | 22 | SSH |
   | 8080 | Jenkins |
   | 80 | HTTP (validación de Let's Encrypt y redirección) |
   | 443 | HTTPS |
   | 3306 | MySQL |

3. Instalar todo:
   ```bash
   git clone <url-de-este-repo> && cd AccessMap/infra
   sudo bash scripts/setup-ec2.sh
   ```

## 2. Dominio (DuckDNS)

1. En https://www.duckdns.org crea un subdominio y copia el token.
2. Apúntalo a la IP pública del EC2. El contenedor `duckdns` la mantiene actualizada si cambia al reiniciar la instancia.

## 3. Proxy inverso, HTTPS y MySQL

```bash
cd infra
cp .env.example .env && nano .env          # DOMAIN, DUCKDNS_*, CERTBOT_EMAIL, MYSQL_*
chmod +x scripts/*.sh
./scripts/init-letsencrypt.sh              # STAGING=1 ./scripts/init-letsencrypt.sh para probar sin gastar el límite de Let's Encrypt
```

Después de esto `docker compose up -d` basta. El contenedor `certbot` intenta renovar cada 12 h y nginx recarga cada 6 h.

## 4. Jenkins

1. Abre `http://<ip>:8080`, instala los plugins sugeridos más **GitHub** y **Docker Pipeline**.
2. **Credenciales** (*Administrar Jenkins → Credentials*):

   | ID | Tipo | Contenido |
   |---|---|---|
   | `github-credentials` | Username with password | Usuario de GitHub + token personal |
   | `accessmap-env-test` | Secret file | `.env` del entorno test (ver `../.env.example`) |
   | `accessmap-env-prod` | Secret file | `.env` del entorno prod |

   Cada integrante hace lo mismo con su proyecto (`proyecto2-env-test`, etc.).
3. **Jobs**: un *Multibranch Pipeline* por proyecto (fuente GitHub, credencial `github-credentials`, Jenkinsfile en la raíz). Construye solo `test` y `prod`. También funcionan dos jobs *Pipeline* (`accessmap-test` y `accessmap-prod`), cada uno apuntando a su rama.
4. **Webhook** en GitHub (*Settings → Webhooks*): `http://<ip>:8080/github-webhook/`, tipo `application/json`, evento *push*. Cada merge a `test` o `prod` despliega solo.

## 5. Flujo de ramas

```
main (subida inicial, ya no se toca) → develop ──PR──► test ──PR──► prod
```

- Se trabaja en `develop`.
- Un PR de `develop` a `test` despliega `https://<dominio>/accessmap-test/`.
- Un PR de `test` a `prod` despliega `https://<dominio>/accessmap/`.

## 6. Agregar los proyectos 2 y 3

Cada proyecto necesita en su repositorio:
- `Dockerfile` del front y de la API.
- `docker-compose.yml` con `container_name: <proyecto>-front-${APP_ENV}` y `<proyecto>-api-${APP_ENV}`, en la red externa `proxy-net` y **sin `ports:`**.
- `Jenkinsfile` y `.env.example`.

Toma como plantilla los de AccessMap, en la raíz del repo.

Después, en `nginx/templates/default.conf.template`, reemplaza `proyecto2` y `proyecto3` por los nombres reales y ajusta el puerto de cada API. Para aplicarlo: `docker compose restart nginx`.

**Frontend bajo un subpath:** el build debe saber su ruta pública, por ejemplo:
- Vite: `base: '/proyecto2/'`.
- Angular: `--base-href /proyecto2/`.

La API se llama con `/proyecto2-api/...`.

## Comandos útiles

```bash
docker compose ps                         # estado de la infraestructura
docker compose logs -f nginx              # peticiones y errores del proxy
docker exec -it mysql mysql -uroot -p     # consola de MySQL
docker compose run --rm certbot certificates   # vigencia del certificado
```
