#!/usr/bin/env bash
# 새 이미지로 바꾼다. 정상으로 뜨지 않으면 이전 이미지로 되돌린다.
# 사용법: ./deploy.sh <이미지 태그>
set -euo pipefail
cd "$(dirname "$0")"
tag=${1:?이미지 태그를 적어 주세요}
previous=$(cat .image-tag 2>/dev/null || true)

if [ -n "$previous" ]; then
  # 데이터베이스 변경은 이미지처럼 되돌릴 수 없으므로 먼저 백업한다.
  echo "백업했어요: $(./backup.sh)"
fi

if IMAGE_TAG=$tag docker compose up -d --wait --wait-timeout 240; then
  # 설정 파일만 바뀌면 컨테이너가 그대로이므로 Caddy가 다시 읽게 한다.
  IMAGE_TAG=$tag docker compose exec -T caddy caddy reload --config /etc/caddy/Caddyfile
  echo "$tag" > .image-tag
  docker images mytime-server --format '{{.Tag}}' | grep -vxF -e "$tag" -e "${previous:-$tag}" \
    | sed 's/^/mytime-server:/' | xargs -r docker rmi || true
  echo "배포했어요: $tag"
  exit 0
fi

IMAGE_TAG=$tag docker compose logs --tail 80 server
if [ -n "$previous" ]; then
  echo "새 버전이 뜨지 않아 $previous 로 되돌려요."
  IMAGE_TAG=$previous docker compose up -d --wait --wait-timeout 240
fi
exit 1
