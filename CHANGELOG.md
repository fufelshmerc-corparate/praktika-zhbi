# Журнал изменений

Формат — [Keep a Changelog](https://keepachangelog.com/ru/1.1.0/), версии — по этапам практики.

## [0.4.0] — 2026-11-23 — этап 4 «Проектный этап и тестирование»

### Добавлено
- Физическая модель PostgreSQL 16 (`db/migrations/V001…V008`): схема `zhbi`, 10 enum и 7 доменов, 26 таблиц, 34 внешних ключа, CHECK/UNIQUE/индексы, `COMMENT ON`.
- Представления `v_production_plan`, `v_warehouse_stock`, `v_order_status`; функция `fn_material_need`; триггеры проверки заданий, размещения, отгрузки, списания материалов и аудита статусов.
- Роли `zhbi_technologist`, `zhbi_qc`, `zhbi_storekeeper`, `zhbi_manager`, `zhbi_reader` и пользователь приложения `zhbi_app`; `db/deploy.sh`.
- Демо-данные в БД (те же, что в Python/Java), 10 типовых запросов и EXPLAIN ANALYZE (`db/queries.sql`).
- Python: модуль `zhbi.db` (psycopg 3), режим `main.py --demo --db`.
- Java: `DataProvider` (in-memory / JDBC), `JdbcOrderRepository`, `DbConfig`, режим `--demo --db`; драйвер pgjdbc 42.7.7.
- Тесты: граничные и негативные (Python 26, Java 21 запуск), интеграционные с БД, тесты ограничений, триггеров и прав; всего Python 83, Java 32.
- Checkstyle (Google) в `validate`, PMD в `verify`, JaCoCo; настройки Ruff/pylint/pycodestyle; `scripts/run_checks.sh`; CI `.github/workflows/ci.yml`.
- Документация этапа 4, физическая ER-диаграмма, диаграммы компонентов и развёртывания, `.env.example`, этот файл.

### Исправлено
- D-01: `place_batch` принимал отрицательное количество.
- D-02: `place_batch` давал отрицательные количества, если штабель выше нового предела.
- D-03: `v_order_status` не учитывал сутки ТВО в дате готовности (V007).
- D-04: в модели не было срока позиции заказа (V008, `order_item.due_date`).
- D-05: идентификаторы форм и камер в Java-демо не совпадали с БД.

### Изменено
- Исключения JDBC сохраняют причину; `Queue` вместо `PriorityQueue` в объявлениях; версия jar 0.4.0, зависимости в `target/lib`.

## [0.3.0] — 2026-11-23 — этап 3
- ООП-реализация на Java 17 (Maven, JUnit 5), рецензирование кода (замечания R1–R8), сравнение с Python, замеры.

## [0.2.0] — 2026-11-23 — этап 2
- BPMN-модели процессов, логическая модель данных (24 сущности), алгоритмы А1–А5 на Python, pytest.

## [0.1.0] — 2026-11-23 — этап 1
- Анализ предметной области, структура репозитория, правила работы.
