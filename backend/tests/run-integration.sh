#!/bin/sh
# Run against a new, disposable database on an automatically selected localhost port.
set -eu
cd "$(dirname "$0")/../.."
project="castlist-it-$(date +%s)-$$"
export CASTLIST_MANAGER=integration
CASTLIST_PASSWORD=$(python3 -c 'import secrets; print(secrets.token_urlsafe(24))')
export CASTLIST_PASSWORD APP_PORT=0
cleanup() { docker compose -p "$project" down -v; }
trap cleanup EXIT
docker compose -p "$project" up -d --build
endpoint=$(docker compose -p "$project" port app 8080)
CASTLIST_TEST_URL="http://$endpoint" python3 backend/tests/test_schedule.py
