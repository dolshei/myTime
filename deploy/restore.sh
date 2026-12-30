#!/usr/bin/env bash
# 백업으로 되돌린다. 지금의 데이터는 모두 바뀌므로 먼저 백업을 하나 남긴다.
# 사용법: ./restore.sh backups/mytime-20261230-030000.sql.gz
set -euo pipefail
cd "$(dirname "$0")"
file=${1:?되돌릴 백업 파일을 적어 주세요}
gzip -t "$file"

read -r -p "지금의 데이터를 $file 로 바꿀까요? (yes 입력) " answer
[ "$answer" = yes ] || exit 1

IMAGE_TAG=$(cat .image-tag)
export IMAGE_TAG
echo "지금의 데이터를 저장했어요: $(./backup.sh)"
docker compose stop server
mysql() { docker compose exec -T mysql sh -c 'MYSQL_PWD=$MYSQL_PASSWORD exec mysql -umytime'" $*"; }
mysql <<< 'DROP DATABASE mytime; CREATE DATABASE mytime;'
gzip -dc "$file" | mysql mytime
docker compose up -d --wait
echo "되돌렸어요."
