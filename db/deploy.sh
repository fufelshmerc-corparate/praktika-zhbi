#!/usr/bin/env bash
# Развёртывание БД «ЖБИ-Заказ» (PostgreSQL 16).
#   ./db/deploy.sh                 — создать БД (если нет) и применить новые миграции
#   ZHBI_DB=zhbi_factory           — имя БД (по умолчанию zhbi_factory)
#   PGHOST / PGPORT / PGUSER       — стандартные переменные libpq (по умолчанию — локальный сокет)
#   ZHBI_APP_PASSWORD=...          — если задан, создаётся/обновляется пользователь приложения zhbi_app (LOGIN;
#                                    члены групп технолога, ОТК, кладовщика и менеджера — сервисная учётная запись)
#   ZHBI_GRANT_SELF=1              — выдать текущему пользователю групповые роли zhbi_* (для тестов прав через SET ROLE)
# Скрипт ничего не удаляет; повторный запуск применяет только ещё не применённые миграции.
set -euo pipefail
cd "$(dirname "$0")"
DB="${ZHBI_DB:-zhbi_factory}"
PSQL=(psql -X -v ON_ERROR_STOP=1 -q)

if ! "${PSQL[@]}" -d postgres -Atc "SELECT 1 FROM pg_database WHERE datname = '$DB'" | grep -q 1; then
  echo "Создаю БД $DB"
  "${PSQL[@]}" -d postgres -c "CREATE DATABASE \"$DB\" ENCODING 'UTF8' TEMPLATE template0"
fi

applied() {
  "${PSQL[@]}" -d "$DB" -Atc "SELECT to_regclass('zhbi.schema_migration') IS NOT NULL" | grep -q t &&
    "${PSQL[@]}" -d "$DB" -Atc "SELECT 1 FROM zhbi.schema_migration WHERE version = '$1'" | grep -q 1
}

for f in migrations/V*.sql; do
  name=$(basename "$f" .sql); ver=${name%%__*}; desc=${name#*__}
  if applied "$ver"; then echo "  = $ver уже применена"; continue; fi
  echo "  + $ver $desc"
  "${PSQL[@]}" -d "$DB" -1 -f "$f" \
    -c "INSERT INTO zhbi.schema_migration (version, description) VALUES ('$ver', '$desc')"
done

if [[ -n "${ZHBI_APP_PASSWORD:-}" ]]; then
  "${PSQL[@]}" -d "$DB" -v pw="$ZHBI_APP_PASSWORD" <<'SQL'
SELECT format('CREATE ROLE zhbi_app LOGIN PASSWORD %L', :'pw')
 WHERE NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'zhbi_app') \gexec
SELECT format('ALTER ROLE zhbi_app PASSWORD %L', :'pw') \gexec
GRANT zhbi_technologist, zhbi_qc, zhbi_storekeeper, zhbi_manager TO zhbi_app;
SQL
  echo "Пользователь zhbi_app готов"
fi
if [[ "${ZHBI_GRANT_SELF:-0}" == 1 ]]; then
  "${PSQL[@]}" -d "$DB" -c "GRANT zhbi_reader, zhbi_technologist, zhbi_qc, zhbi_storekeeper, zhbi_manager TO CURRENT_USER WITH INHERIT FALSE, SET TRUE"
fi
"${PSQL[@]}" -d "$DB" -c "SELECT version, description, applied_at FROM zhbi.schema_migration ORDER BY version"
