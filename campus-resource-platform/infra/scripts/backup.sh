#!/usr/bin/env bash
set -euo pipefail
ROOT=$(cd "$(dirname "$0")/../.." && pwd);cd "$ROOT"
ENV_FILE=${ENV_FILE:-.env};set -a;source "$ENV_FILE";set +a
BACKUP_DIR=${BACKUP_DIR:-.run/backups/$(date -u +%Y%m%dT%H%M%SZ)}
mkdir -p "$BACKUP_DIR";chmod 700 "$BACKUP_DIR"
for name in d m1 m2 m3; do
  docker compose --env-file "$ENV_FILE" -f infra/compose.yaml -p "${STACK_NAME:-campus}" exec -T db pg_dump -U postgres -d "campus_$name" -Fc > "$BACKUP_DIR/$name.dump"
done
echo "备份写入 $BACKUP_DIR，请复制到受控的独立存储，并在隔离环境验证恢复。"
