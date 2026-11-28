#!/usr/bin/env bash
set -euo pipefail
ROOT=$(cd "$(dirname "$0")/../.." && pwd)
cd "$ROOT"
ENV_FILE=${ENV_FILE:-.env}
set -a; source "$ENV_FILE"; set +a
STACK_NAME=${STACK_NAME:-campus}
TARGET=${1:-}
if [[ -z "$TARGET" ]]; then TARGET=$(cat ".run/releases/$STACK_NAME/previous"); fi
echo "回退应用到 $TARGET；数据库保留当前结构，必须事先确认旧应用兼容。"
PULL_IMAGES=false ENV_FILE="$ENV_FILE" bash infra/scripts/deploy.sh "$TARGET"
