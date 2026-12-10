#!/bin/bash
# Crea la base <nombre> y su usuario <nombre>_user, que solo puede entrar desde la red "integradora".
# La contraseña se lee por stdin para que no quede en el historial:
#   ./crear-base.sh accessmap_test <<< "$DB_PASSWORD"
set -euo pipefail
db="${1:?Uso: crear-base.sh <base>}"
read -r pass
[[ "$db" =~ ^[a-z0-9_]+$ ]] || { echo "Nombre de base inválido" >&2; exit 1; }
[[ "$pass" =~ ^[A-Za-z0-9_-]{20,}$ ]] || { echo "Contraseña: mínimo 20 letras, números, - o _" >&2; exit 1; }

docker exec -i mysql-db sh -c 'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" mysql -uroot' <<SQL
CREATE DATABASE IF NOT EXISTS \`$db\`;
CREATE USER IF NOT EXISTS '${db}_user'@'172.30.%' IDENTIFIED BY '$pass';
ALTER USER '${db}_user'@'172.30.%' IDENTIFIED BY '$pass';
GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, INDEX, REFERENCES ON \`$db\`.* TO '${db}_user'@'172.30.%';
SQL
echo "Base $db lista (usuario ${db}_user)"
