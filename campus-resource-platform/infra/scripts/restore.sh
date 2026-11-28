#!/usr/bin/env bash
set -euo pipefail
ROOT=$(cd "$(dirname "$0")/../.." && pwd);cd "$ROOT"
ENV_FILE=${ENV_FILE:-.env};BACKUP_DIR=${1:?用法：ENV_FILE=隔离环境配置 bash infra/scripts/restore.sh 备份目录}
set -a;source "$ENV_FILE";set +a
[[ ${RESTORE_CONFIRM:-} == "${STACK_NAME:-campus}" ]] || { echo '恢复会替换目标库。核对隔离环境后传入 RESTORE_CONFIRM=目标STACK_NAME。' >&2;exit 1; }
compose=(docker compose --env-file "$ENV_FILE" -f infra/compose.yaml -p "${STACK_NAME:-campus}")
"${compose[@]}" stop d m1 m2 m3 web
for name in d m1 m2 m3; do "${compose[@]}" exec -T db pg_restore -U postgres -d "campus_$name" --clean --if-exists < "$BACKUP_DIR/$name.dump"; done
"${compose[@]}" up -d --wait d m1 m2 m3 web
echo '已恢复，请验证版本、预约和来源记录，不能只以容器启动判断恢复成功。'
