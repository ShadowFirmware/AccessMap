#!/bin/bash
# Primer arranque de la infraestructura: obtiene el certificado SSL de Let's Encrypt.
#
# nginx no arranca si los certificados no existen, y certbot necesita a nginx para validar el dominio.
# Por eso: 1) se crea un certificado temporal, 2) se levanta nginx, 3) se pide el real y 4) se recarga nginx.
# Después, el contenedor "certbot" lo renueva solo.
#
# Uso (en el EC2, dentro de infra/):   ./scripts/init-letsencrypt.sh        (STAGING=1 para pruebas)
set -euo pipefail
cd "$(dirname "$0")/.."

if [ ! -f .env ]; then
  echo "Falta infra/.env (copia .env.example y complétalo)." >&2
  exit 1
fi
set -a; . ./.env; set +a
: "${DOMAIN:?Define DOMAIN en .env}" "${CERTBOT_EMAIL:?Define CERTBOT_EMAIL en .env}"

live="certbot/conf/live/$DOMAIN"
mkdir -p certbot/conf certbot/www

if [ -f "$live/fullchain.pem" ] && [ ! -f "$live/.dummy" ]; then
  echo "Ya existe un certificado para $DOMAIN. Para renovarlo basta el contenedor certbot."
  docker compose up -d
  exit 0
fi

echo "### Parámetros TLS recomendados"
docker compose run --rm --entrypoint "sh -c 'test -f /etc/letsencrypt/ssl-dhparams.pem || openssl dhparam -out /etc/letsencrypt/ssl-dhparams.pem 2048'" certbot

echo "### Certificado temporal para $DOMAIN"
mkdir -p "$live"
docker compose run --rm --entrypoint "sh -c 'openssl req -x509 -nodes -newkey rsa:2048 -days 1 \
  -keyout /etc/letsencrypt/live/$DOMAIN/privkey.pem -out /etc/letsencrypt/live/$DOMAIN/fullchain.pem \
  -subj /CN=localhost && touch /etc/letsencrypt/live/$DOMAIN/.dummy'" certbot

echo "### Levantando nginx, MySQL y DuckDNS"
docker compose up -d nginx mysql duckdns

echo "### Borrando el certificado temporal"
docker compose run --rm --entrypoint "sh -c 'rm -rf /etc/letsencrypt/live/$DOMAIN /etc/letsencrypt/archive/$DOMAIN /etc/letsencrypt/renewal/$DOMAIN.conf'" certbot

echo "### Solicitando el certificado de Let's Encrypt"
staging=""
[ "${STAGING:-0}" != "0" ] && staging="--staging"
docker compose run --rm --entrypoint "certbot certonly --webroot -w /var/www/certbot $staging \
  --email $CERTBOT_EMAIL --agree-tos --no-eff-email --rsa-key-size 4096 -d $DOMAIN --non-interactive" certbot

echo "### Recargando nginx y arrancando certbot (renovación automática)"
docker compose exec nginx nginx -s reload
docker compose up -d certbot

echo "Listo: https://$DOMAIN"
