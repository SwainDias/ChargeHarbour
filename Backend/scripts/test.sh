#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")/.."

test_password=$(openssl rand -hex 24)
test_database=$(docker run --rm --detach --publish 127.0.0.1::5432 \
    --env POSTGRES_DB=chargeharbour --env POSTGRES_USER=chargeharbour \
    --env "POSTGRES_PASSWORD=$test_password" postgres:17)
trap 'docker stop "$test_database" >/dev/null 2>&1 || true' EXIT

for attempt in {1..30}; do
    if docker exec "$test_database" pg_isready -h 127.0.0.1 -U chargeharbour -d chargeharbour >/dev/null; then
        break
    fi
    if [[ $attempt == 30 ]]; then
        docker logs "$test_database"
        exit 1
    fi
    sleep 1
done

db_port=$(docker port "$test_database" 5432/tcp)
export CHARGEHARBOUR_TEST_DB_URL="jdbc:postgresql://$db_port/chargeharbour"
export CHARGEHARBOUR_TEST_DB_PASSWORD="$test_password"
./mvnw -B -ntp verify "$@"
