#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")/.."

if [[ ! -e .env ]]; then
    jwt_secret=$(openssl rand -base64 48)
    db_password=$(openssl rand -hex 24)
    (
        umask 077
        set -o noclobber
        printf 'DB_PASSWORD=%s\nJWT_SECRET=%s\n' "$db_password" "$jwt_secret" > .env
    )
fi

docker compose up -d --build --wait "$@"
docker compose ps
