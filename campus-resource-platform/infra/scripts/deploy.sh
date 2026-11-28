#!/usr/bin/env bash
set -euo pipefail
ROOT=$(cd "$(dirname "$0")/../.." && pwd)
cd "$ROOT"
ENV_FILE=${ENV_FILE:-.env}
VERSION=${1:?用法：ENV_FILE=.env.test bash infra/scripts/deploy.sh 版本 [--build]}
[[ "$VERSION" =~ ^[A-Za-z0-9][A-Za-z0-9_.-]{0,100}$ ]] || { echo '版本标签格式不合法' >&2; exit 1; }
[[ -f "$ENV_FILE" ]] || { echo '请先生成环境文件' >&2; exit 1; }
set -a
source "$ENV_FILE"
set +a
export RELEASE_VERSION="$VERSION"
if [[ ${APP_PROFILE:-prod} == prod && ${APPROVED_RELEASE:-} != "$VERSION" ]]; then
  echo '生产发布需人工审核后由流水线传入 APPROVED_RELEASE=目标版本。' >&2
  exit 1
fi
STACK_NAME=${STACK_NAME:-campus}
[[ "$STACK_NAME" =~ ^[a-z0-9][a-z0-9_-]*$ ]] || exit 1
mkdir -p ".run/releases/$STACK_NAME"
exec 9>".run/releases/$STACK_NAME/deploy.lock"
flock -n 9 || { echo '本环境已有部署/迁移正在执行' >&2; exit 1; }
compose=(docker compose --env-file "$ENV_FILE" -f infra/compose.yaml -p "$STACK_NAME")
if [[ ${2:-} == --build ]]; then "${compose[@]}" build; elif [[ ${PULL_IMAGES:-true} == true ]]; then "${compose[@]}" pull; fi
"${compose[@]}" up -d --wait db
# PostgreSQL 内的迁移账号独立于业务账号，普通应用默认不执行迁移。
for service in d m1 m2 m3; do
  upper=$(printf '%s' "$service" | tr '[:lower:]' '[:upper:]')
  secret_name="MIGRATOR_PASSWORD_$upper"
  "${compose[@]}" run --rm --no-deps -e DB_USER="campus_${service}_migrator" -e DB_PASSWORD="${!secret_name}" -e MIGRATION_ENABLED=true -e MIGRATE_ONLY=true -e PORT=0 "$service"
done
"${compose[@]}" up -d --wait --wait-timeout 180 d m1 m2 m3 web
for service in d m1 m2 m3; do
  "${compose[@]}" exec -T "$service" wget -q -O - http://127.0.0.1:8080/health
  echo
done
record=".run/releases/$STACK_NAME"
if [[ -f "$record/current" ]]; then cp "$record/current" "$record/previous"; fi
printf '%s\n' "$VERSION" > "$record/current"
"${compose[@]}" images --format json > "$record/$VERSION-images.json"
"${compose[@]}" ps --format json > "$record/$VERSION-containers.json"
date -u '+%Y-%m-%dT%H:%M:%SZ' > "$record/$VERSION-time.txt"
echo "已部署 $STACK_NAME / $VERSION。发布记录：$record；请继续执行与本次变更相关的业务验收。"
