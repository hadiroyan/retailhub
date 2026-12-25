#!/usr/bin/env bash
# Runs one version of the app: deploy.sh <commit sha>. For a rollback, pass an older sha.
set -euo pipefail
cd "$(dirname "$0")"

tag=${1:?Usage: deploy.sh <commit sha>}
registry=ghcr.io/hadiroyan

for app in backend frontend; do
  image=$registry/retailhub-$app:$tag
  docker image inspect "$image" > /dev/null 2>&1 || docker pull -q "$image"
done

# A new version can bring migrations, and a rollback does not undo those
if [ -n "$(docker compose ps -q postgres)" ]; then
  bash backup.sh
fi

for app in backend frontend; do
  docker tag "$registry/retailhub-$app:$tag" "retailhub-$app:live"
done
docker compose up -d --wait --wait-timeout 180

# Images of the last week stay for a rollback
docker image prune -af --filter label=project=retailhub --filter until=168h > /dev/null
echo "Running version $tag"
