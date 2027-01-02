#!/usr/bin/env bash
# Yayınlanmış imajı kayıt deposundan (registry) indirip başlatır ve çalıştığını doğrular.
# Kullanım: scripts/deploy.sh <imaj> [port]   (örn. scripts/deploy.sh ghcr.io/10sinan/cvlens:latest)
# GEMINI_API_KEY isteğe bağlıdır. Var olan "cvlens-app" konteyneri yenisiyle değiştirilir.
set -euo pipefail

IMAGE="${1:?Kullanım: scripts/deploy.sh <imaj> [port]}"
PORT="${2:-8090}"
NAME=cvlens-app

docker pull "$IMAGE"
docker rm -f "$NAME" >/dev/null 2>&1 || true
docker run -d --name "$NAME" -p "$PORT:8080" -e GEMINI_API_KEY="${GEMINI_API_KEY:-}" --restart unless-stopped "$IMAGE" >/dev/null

for _ in $(seq 60); do
  status=$(docker inspect -f '{{.State.Health.Status}}' "$NAME")
  [ "$status" = healthy ] && break
  sleep 2
done
if [ "$status" != healthy ] || ! "$(dirname "$0")/docker-smoke-test.sh" "http://localhost:$PORT"; then
  echo "❌ Dağıtım doğrulanamadı (durum: $status). Konteyner logları:" >&2
  docker logs --tail 100 "$NAME" >&2
  exit 1
fi
echo "✅ Dağıtım doğrulandı: $IMAGE"
