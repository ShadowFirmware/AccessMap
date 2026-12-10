#!/bin/bash
# Respaldo diario de todas las bases. Guarda uno por día de la semana (7 en total) y los va sobrescribiendo.
set -euo pipefail
umask 077
dir=/var/backups/mysql
mkdir -p "$dir"
out="$dir/$(date +%u).sql.gz"
docker exec mysql-db sh -c 'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" mysqldump -uroot --all-databases --single-transaction' | gzip > "$out.tmp"
mv "$out.tmp" "$out"
