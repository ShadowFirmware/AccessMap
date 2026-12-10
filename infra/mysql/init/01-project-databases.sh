#!/bin/bash
# Se ejecuta solo en el primer arranque de MySQL (con el volumen vacío).
# Crea una base por proyecto y entorno, y le da permisos al usuario de las apps.
set -e
for db in $PROJECT_DATABASES; do
  echo "Creando base de datos $db"
  mysql -uroot -p"$MYSQL_ROOT_PASSWORD" <<SQL
CREATE DATABASE IF NOT EXISTS \`$db\` CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
GRANT ALL PRIVILEGES ON \`$db\`.* TO '$MYSQL_USER'@'%';
SQL
done
mysql -uroot -p"$MYSQL_ROOT_PASSWORD" -e "FLUSH PRIVILEGES;"
