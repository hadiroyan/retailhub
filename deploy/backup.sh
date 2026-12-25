#!/usr/bin/env bash
# Writes a compressed dump to backups/ and keeps the dumps of the last 7 days.
set -euo pipefail
cd "$(dirname "$0")"
umask 077
mkdir -p backups

file=backups/retailhub-$(date +%Y%m%d-%H%M%S).sql.gz
# The .part name keeps a failed dump from looking like a good one
docker compose exec -T postgres sh -c 'pg_dump -U "$POSTGRES_USER" "$POSTGRES_DB"' | gzip > "$file.part"
mv "$file.part" "$file"
find backups -name 'retailhub-*.sql.gz*' -mtime +7 -delete
echo "Backup: $file"
