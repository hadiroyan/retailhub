#!/usr/bin/env bash
# Runs one version of the app: deploy.sh <commit sha>. For a rollback, pass an older sha.
# If the version does not start, the one that ran before is started again and the script fails.
set -euo pipefail
cd "$(dirname "$0")"

tag=${1:?Usage: deploy.sh <commit sha>}
registry=ghcr.io/hadiroyan

start() {
  docker compose up -d --wait --wait-timeout 180
}

for app in backend frontend; do
  image=$registry/retailhub-$app:$tag
  docker image inspect "$image" > /dev/null 2>&1 || docker pull -q "$image"
done

# A new version can bring migrations, and a rollback does not undo those
if [ -n "$(docker compose ps -q postgres)" ]; then
  bash backup.sh
fi

old_backend=$(docker image inspect -f '{{.Id}}' retailhub-backend:live 2> /dev/null || true)
old_frontend=$(docker image inspect -f '{{.Id}}' retailhub-frontend:live 2> /dev/null || true)

for app in backend frontend; do
  docker tag "$registry/retailhub-$app:$tag" "retailhub-$app:live"
done

if ! start; then
  # The logs contain email addresses and the job output is public, so show only the status
  docker compose ps -a
  if [ -z "$old_backend" ] || [ -z "$old_frontend" ]; then
    echo "Version $tag did not start, and there is no older version to go back to"
    exit 1
  fi
  echo "Version $tag did not start, going back to the version before it"
  docker tag "$old_backend" retailhub-backend:live
  docker tag "$old_frontend" retailhub-frontend:live
  if [ -f compose.previous.yml ]; then
    cp compose.previous.yml compose.yml
  fi
  if start; then
    echo "ROLLED BACK: the version before $tag runs again"
  else
    echo "ROLLBACK FAILED: the website is down"
  fi
  exit 1
fi
cp compose.yml compose.previous.yml

# Images of the last week stay for a rollback
docker image prune -af --filter label=project=retailhub --filter until=168h > /dev/null
echo "Running version $tag"
