#!/usr/bin/env bash
# Pull the latest code, rebuild and restart. Run on the VM: bash deploy/deploy.sh
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")/.."

compose() {
    docker compose -f docker-compose.prod.yml "$@"
}

if [ ! -f .env ]; then
    echo "No .env file. Copy .env.example to .env and fill it in first." >&2
    exit 1
fi

echo "==> Pulling latest code"
git pull --ff-only

echo "==> Building and starting (a few minutes on a small VM)"
if ! compose up -d --build --wait --wait-timeout 300; then
    compose ps
    compose logs --tail 60 app
    echo "Deploy failed, see the log above." >&2
    exit 1
fi

# compose does not notice edits to a mounted file, so restart caddy to reread the Caddyfile
compose up -d --force-recreate --no-deps caddy

echo "==> Removing old images and week-old build cache"
docker image prune -f
docker builder prune -f --filter until=168h

compose ps

domain="$(grep '^DOMAIN=' .env | tail -n 1 | cut -d= -f2- | tr -d '\r')"
echo "==> Checking https://$domain/api/health"
health="$(mktemp)"
trap 'rm -f "$health"' EXIT
if status="$(curl -fsS --max-time 10 --retry 12 --retry-delay 5 --retry-all-errors \
    -o "$health" -w '%{http_code}' "https://$domain/api/health")" &&
    [ "$status" = 200 ] && grep -Eq '^\{"status":"ok"\}$' "$health"; then
    echo "HTTPS health check passed. Verify chat and MCP separately."
else
    echo "Public health check failed. Check: docker compose -f docker-compose.prod.yml logs caddy" >&2
    exit 1
fi
