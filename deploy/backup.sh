#!/usr/bin/env bash
# 데이터베이스를 backups/에 저장하고 30일이 지난 파일을 지운다.
set -euo pipefail
cd "$(dirname "$0")"
umask 077
mkdir -p backups

file="backups/mytime-$(date +%Y%m%d-%H%M%S).sql.gz"
trap 'rm -f "$file.part"' EXIT
docker compose exec -T mysql sh -c \
  'MYSQL_PWD=$MYSQL_PASSWORD mysqldump -umytime --single-transaction --no-tablespaces --set-gtid-purged=OFF mytime' \
  | gzip > "$file.part"
mv "$file.part" "$file"
find backups -name 'mytime-*.sql.gz' -mtime +30 -delete
echo "$file"
