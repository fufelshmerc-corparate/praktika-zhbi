## 10. Git

Ветка `feature/etap4-project` от `main` (bc8abd4), автор всех коммитов — «Иван Соломатин <i.solomatin2005@gmail.com>». Порядок: для каждого дефекта сначала коммит с падающим тестом, затем отдельный `fix(...)`. Отчёт закоммичен в ветке до слияния; затем `git merge --no-ff feature/etap4-project` в `main` и аннотированный тег `v0.4.0`. Удалённого репозитория нет, push не выполнялся. Весь репозиторий (все ветки и тег) — `zhbi_repo.bundle`.

Коммиты ветки (сверху — ранние):

```
54b37c6 feat(db): PostgreSQL 16 physical model — schema zhbi, enums/domains, 24 tables + audit, views, triggers, roles, demo data, deploy.sh
e87f441 feat(python): procedural DB access module (psycopg) and --db demo mode
b692c3d test(python): boundary and negative unit tests for A1-A5 (2 failing: D-01, D-02)
efa8295 fix(python): D-01 place_batch rejects negative qty and non-positive max_stack
e8eec3a fix(python): D-02 place_batch never puts a negative count into an over-limit stack
8964c54 feat(java): JDBC Repository for orders, DataProvider (in-memory / JDBC), --db mode; pom: PostgreSQL JDBC, checkstyle, PMD, JaCoCo
c5c363c test(db): integration tests app<->DB, DB constraint/trigger/role tests (3 failing: D-03, D-04)
323eaeb fix(db): D-03 v_order_status.ready_on accounts for the curing (ТВО) day
ff0bc4a fix(db): D-04 add order_item.due_date (item-level due date), per-item due risk in v_order_status; loaders use coalesce
908b37a test(java): boundary/negative JUnit tests, JDBC integration tests (1 failing: D-05)
27c2277 fix(java): D-05 in-memory demo form and chamber identifiers match the DB (Ф-ПК60-01, ТВО-1)
5211621 feat(db): typical queries and EXPLAIN ANALYZE
20ecd4b style(python): ruff/pycodestyle/pylint config in pyproject.toml and setup.cfg; fix lint findings
a11cad4 refactor(java): keep exception cause, Queue interface types; PMD check in verify, runtime libs copied at package
b050b07 build: scripts/run_checks.sh (deploy, queries, tests, coverage, metrics, backup/restore check), cron example
7232d2f test(python): main.py entry point tests; coverage measured for zhbi and main
21e7708 ci: GitHub Actions / GitVerse workflow with postgres:16 service (file only, not pushed)
2d2a043 docs: catalog export query for physical ER
fc99cf1 docs: physical ER (Graphviz from server catalog), component and deployment diagrams (PlantUML)
9bd2653 docs(db): precise D-04 description in V008 header comment (no schema change)
42161bc docs(etap4): physical model, DB access, testing, defect log, code quality, storage, project solution, DBeaver list, sources; README, CHANGELOG
```

и последним — коммит с этим отчётом. Примечание: в одном коммите исправления D-02 сначала случайно оказались незаконченные Java-файлы; до слияния история ветки локально переписана (`rebase`), чтобы `fix(python): D-02` содержал только исправление `warehouse.py`, а Java-часть целиком вошла в `feat(java)`. Содержимое файлов при этом не изменилось (сверено `git diff` — пусто).

