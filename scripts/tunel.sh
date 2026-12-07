#!/usr/bin/env bash
# Túnel rápido da Cloudflare: endereço público provisório, que muda a cada execução.
# Grava o endereço em HUM_URL_BASE no .env e reinicia o app. Uso: bash scripts/tunel.sh
set -euo pipefail
cd "$(dirname "$0")/.."

if [ ! -f .env ]; then
  echo "Crie o .env a partir do .env.example antes de subir o túnel." >&2
  exit 1
fi

docker compose --profile tunel up -d --force-recreate tunel

url=""
for _ in $(seq 1 30); do
  url=$(docker compose --profile tunel logs tunel 2>&1 | grep -o 'https://[a-z0-9-]*\.trycloudflare\.com' | tail -n 1 || true)
  [ -n "$url" ] && break
  sleep 2
done
if [ -z "$url" ]; then
  echo "O túnel não informou o endereço. Veja: docker compose --profile tunel logs tunel" >&2
  exit 1
fi

if grep -q '^HUM_URL_BASE=' .env; then
  sed -i.bak "s#^HUM_URL_BASE=.*#HUM_URL_BASE=$url#" .env
  rm -f .env.bak
else
  printf '\nHUM_URL_BASE=%s\n' "$url" >> .env
fi

docker compose up -d
echo "Endereço público: $url"
