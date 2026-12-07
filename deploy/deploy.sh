#!/usr/bin/env bash
# Deploy (or redeploy) the latest code on the VM.
# Run on the VM:              bash deploy/deploy.sh [branch]
# Or from your own computer:  ssh ubuntu@<public-ip> "cd ~/laundromat && bash deploy/deploy.sh"
set -euo pipefail

cd "$(dirname "$0")/.."
branch="${1:-main}"
compose=(docker compose -f docker-compose.yml -f deploy/docker-compose.prod.yml)

if [ ! -f .env ]; then
    echo "No .env found. Run: bash deploy/setup-vm.sh" >&2
    exit 1
fi
domain=$(grep -E '^DOMAIN=' .env | cut -d= -f2-)

# Secrets added after the VM was set up: generate any that are missing
for key in NOTIFICATION_TOKEN; do
    if ! grep -qE "^${key}=" .env; then
        echo "${key}=$(openssl rand -base64 24 | tr -d '/+=' | cut -c1-24)" >> .env
        echo "==> Added missing ${key} to .env"
    fi
done

echo "==> Updating code ($branch)"
git fetch --quiet origin
git checkout --quiet "$branch"
git pull --quiet --ff-only origin "$branch"
echo "    now at $(git log --oneline -1)"

echo "==> Building and starting containers"
"${compose[@]}" up -d --build --remove-orphans

echo "==> Waiting for the app to become healthy"
container=$("${compose[@]}" ps -q app)
for _ in $(seq 1 60); do
    status=$(docker inspect -f '{{.State.Health.Status}}' "$container" 2>/dev/null || echo starting)
    [ "$status" = healthy ] && break
    if [ "$status" = unhealthy ]; then
        echo "App is unhealthy. Recent logs:" >&2
        "${compose[@]}" logs --tail 50 app >&2
        exit 1
    fi
    sleep 5
done
if [ "$status" != healthy ]; then
    echo "App did not become healthy in time. Check: ${compose[*]} logs app" >&2
    exit 1
fi

# Remove old image layers so the disk doesn't fill up over many deploys
docker image prune -f >/dev/null

"${compose[@]}" ps --format 'table {{.Service}}\t{{.Status}}'
echo
echo "Deployed: https://$domain"
