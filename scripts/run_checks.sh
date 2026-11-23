#!/usr/bin/env bash
# Полный прогон проверок этапа 4: развёртывание БД, типовые запросы, тесты и
# покрытие Python/Java, метрики качества, демо из БД, резервная копия и
# проверка восстановления. Результаты — в каталог OUT.
#
#   ENV_FILE=~/praktika_zhbi/.env TOOLS=~/praktika_zhbi/tools OUT=../logs scripts/run_checks.sh
#
# ENV_FILE — файл с переменными окружения (см. .env.example), в git не хранится.
# TOOLS    — каталог с jdk-*/, apache-maven-*/ и venv/ (если java/mvn/python не в PATH).
set -uo pipefail
ROOT=$(cd "$(dirname "$0")/.." && pwd)
OUT=${OUT:-$ROOT/../logs}
mkdir -p "$OUT"
OUT=$(cd "$OUT" && pwd)
if [ -n "${ENV_FILE:-}" ]; then set -a; . "$ENV_FILE"; set +a; fi
if [ -n "${TOOLS:-}" ]; then
  JAVA_HOME=$(ls -d "$TOOLS"/jdk-* 2>/dev/null | head -1); export JAVA_HOME
  PATH="$JAVA_HOME/bin:$(ls -d "$TOOLS"/apache-maven-* | head -1)/bin:$TOOLS/venv/bin:$PATH"
fi
DB=${ZHBI_DB:-zhbi_factory}
RESTORE_DB=${ZHBI_RESTORE_DB:-zhbi_factory_restore_test}
stamp() { echo "# $(date '+%F %T %Z') $(hostname) $(whoami)"; }

echo "== 1. Окружение"
{ stamp; uname -srm; psql -XAtc "select version()" -d "$DB" 2>/dev/null || psql -XAtc "select version()" -d postgres
  java -version 2>&1 | head -1; mvn -v | head -1; python --version
  pip list 2>/dev/null | grep -Ei '^(psycopg|pytest|coverage|ruff|pylint|radon|pycodestyle|pyflakes) '; } > "$OUT/00_environment.txt"

echo "== 2. Развёртывание БД"
{ stamp; bash "$ROOT/db/deploy.sh"; } > "$OUT/01_deploy.txt" 2>&1

echo "== 3. Структура БД и типовые запросы"
{ stamp; psql -X -d "$DB" -c '\dn+ zhbi' -c '\dt+ zhbi.*' -c '\dv zhbi.*' -c '\df zhbi.*' \
    -c '\dT zhbi.*' -c '\dD zhbi.*' -c '\du zhbi*' -c '\dp zhbi.*'; } > "$OUT/02_schema_psql.txt" 2>&1
{ stamp; psql -X -e -v ON_ERROR_STOP=1 -d "$DB" -f "$ROOT/db/queries.sql"; } > "$OUT/03_queries_psql.txt" 2>&1

echo "== 4. Python: тесты, покрытие, метрики"
cd "$ROOT/python"
{ stamp; ZHBI_TEST_DB=1 coverage run -m pytest -v; coverage report; } > "$OUT/10_pytest_coverage.txt" 2>&1
coverage json -q -o "$OUT/10_coverage.json"
{ stamp; echo '--- ruff check'; ruff check --statistics .; ruff check .
  echo '--- pycodestyle'; pycodestyle main.py src tests && echo 'pycodestyle: 0 замечаний'
  echo '--- pyflakes'; pyflakes main.py src tests && echo 'pyflakes: 0 замечаний'
  echo '--- pylint'; pylint main.py src/zhbi; } > "$OUT/11_python_lint.txt" 2>&1
{ stamp; echo '--- radon cc (цикломатическая сложность)'; radon cc -s -a main.py src/zhbi
  echo '--- radon mi (индекс сопровождаемости)'; radon mi -s main.py src/zhbi
  echo '--- radon raw'; radon raw -s main.py src/zhbi | tail -14; } > "$OUT/12_python_radon.txt" 2>&1

echo "== 5. Java: сборка, тесты, JaCoCo, Checkstyle, PMD"
cd "$ROOT/java"
{ stamp; mvn -B -ntp clean verify; } > "$OUT/20_mvn_verify.txt" 2>&1
python - "$ROOT/java/target/site/jacoco/jacoco.csv" > "$OUT/21_jacoco_summary.txt" <<'PY'
import csv, sys
rows = list(csv.DictReader(open(sys.argv[1])))
for kind in ["INSTRUCTION", "BRANCH", "LINE", "METHOD", "CLASS"]:
    m = sum(int(r[kind + "_MISSED"]) for r in rows); c = sum(int(r[kind + "_COVERED"]) for r in rows)
    print(f"{kind:12s} покрыто {c:5d} из {m + c:5d} = {100 * c / (m + c):5.1f} %")
print("\nПо пакетам (строки):")
pk = {}
for r in rows:
    a = pk.setdefault(r["PACKAGE"], [0, 0]); a[0] += int(r["LINE_COVERED"]); a[1] += int(r["LINE_MISSED"])
for p, (c, m) in sorted(pk.items()):
    print(f"  {p:28s} {c:4d}/{c + m:4d} = {100 * c / (c + m):5.1f} %")
PY
cp "$ROOT/java/target/pmd.xml" "$OUT/22_pmd.xml" 2>/dev/null
cp "$ROOT/java/target/checkstyle-result.xml" "$OUT/23_checkstyle-result.xml" 2>/dev/null

echo "== 6. Демо: встроенные данные и данные из БД"
cd "$ROOT/python"
python main.py --demo > "$OUT/30_python_demo_memory.txt"
python main.py --demo --db > "$OUT/31_python_demo_db.txt"
cd "$ROOT/java"
java -jar target/zhbi-order-0.4.0.jar --demo > "$OUT/32_java_demo_memory.txt"
java -jar target/zhbi-order-0.4.0.jar --demo --db > "$OUT/33_java_demo_db.txt"
{ stamp
  diff "$OUT/30_python_demo_memory.txt" "$OUT/31_python_demo_db.txt" && echo "Python: вывод из БД совпадает со встроенными данными"
  diff "$OUT/32_java_demo_memory.txt" "$OUT/33_java_demo_db.txt" && echo "Java: вывод из БД совпадает со встроенными данными"
} > "$OUT/34_demo_diff.txt"

echo "== 7. Резервная копия и проверка восстановления"
mkdir -p "$ROOT/../backup"
DUMP="$ROOT/../backup/${DB}_$(date +%Y%m%d_%H%M).dump"
COUNT_SQL="select table_name, (xpath('/row/c/text()', query_to_xml(format('select count(*) as c from zhbi.%I', table_name), false, true, '')))[1]::text::int as n from information_schema.tables where table_schema = 'zhbi' and table_type = 'BASE TABLE' order by 1"
{ stamp
  pg_dump -Fc -d "$DB" -f "$DUMP" && ls -l "$DUMP"
  pg_restore -l "$DUMP" | head -20
  if psql -XAt -d postgres -c "select 1 from pg_database where datname = '$RESTORE_DB'" | grep -q 1; then
    echo "БД $RESTORE_DB уже есть — восстанавливаю с --clean --if-exists (объекты только этой БД)"
    pg_restore --clean --if-exists -d "$RESTORE_DB" "$DUMP"
  else
    createdb -T template0 -E UTF8 "$RESTORE_DB" && pg_restore -d "$RESTORE_DB" "$DUMP"
  fi
  echo "restore exit code: $?"
  psql -XAt -F' ' -d "$DB" -c "$COUNT_SQL" > "$OUT/41_counts_source.txt"
  psql -XAt -F' ' -d "$RESTORE_DB" -c "$COUNT_SQL" > "$OUT/42_counts_restored.txt"
  paste -d' ' "$OUT/41_counts_source.txt" "$OUT/42_counts_restored.txt" | awk '{printf "%-20s %6s %6s %s\n", $1, $2, $4, ($2==$4 && $1==$3) ? "OK" : "РАЗЛИЧИЕ"}'
  diff "$OUT/41_counts_source.txt" "$OUT/42_counts_restored.txt" && echo "Число строк во всех таблицах совпадает"
  echo "--- проверка представлений и функций в восстановленной БД"
  psql -X -d "$RESTORE_DB" -c "select * from zhbi.v_order_status order by order_no" \
       -c "select * from zhbi.fn_material_need('2026-12-01','2026-12-31')"
} > "$OUT/40_backup_restore.txt" 2>&1

echo "== Готово: $OUT"
ls "$OUT"
