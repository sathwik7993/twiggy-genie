#!/usr/bin/env bash
# Dump the database to ~/backups and keep the last 7 days. Meant to run from cron.
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")/.."
umask 077

backup_dir="${BACKUP_DIR:-$HOME/backups}"
mkdir -p "$backup_dir"
file="$backup_dir/twiggy-$(date +%F-%H%M).sql.gz"

# write to a temp name first, so a failed dump never looks like a good backup
trap 'rm -f "$file.tmp"' EXIT

# the single quotes are on purpose: the variables are read inside the db container
docker compose -f docker-compose.prod.yml exec -T db \
    sh -c 'pg_dump -U "$POSTGRES_USER" -d "$POSTGRES_DB" --clean --if-exists' |
    gzip >"$file.tmp"
mv "$file.tmp" "$file"

find "$backup_dir" -name 'twiggy-*.sql.gz' -mtime +6 -delete
echo "Saved $file"
