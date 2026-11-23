## 2. Связь приложений с БД

### 2.1. Python (процедурный стиль, psycopg 3)

Модуль `python/src/zhbi/db.py` — набор функций без классов, как и вся Python-часть:
- `conninfo()` — строка подключения из окружения: `ZHBI_DB_DSN` или `dbname=$ZHBI_DB` (остальное — стандартные переменные libpq `PGHOST`, `PGPORT`, `PGUSER`, `PGPASSWORD`);
- `connect()` — соединение psycopg 3 со `search_path = zhbi`;
- `load_data(conn)` — читает справочники и операционные данные и возвращает объект с теми же полями, что модуль `demo_data` (PLAN_START, PRODUCTS, RECIPES, MATERIAL_STOCK, FORMS, ORDER_ITEMS, ORDERS, STRENGTH_SERIES, STACKS, VEHICLES, WAREHOUSE_BATCHES и др.). Срок позиции — `coalesce(i.due_date, o.due_date)`; в план попадают позиции заказов в статусах «принят» и «в производстве»; порядок строк задаётся `ORDER BY`, чтобы результат не зависел от физического порядка в таблицах.

`main.py --demo --db` подменяет встроенные данные на загруженные из БД, алгоритмы А1–А5 при этом не меняются. Запросы параметризованы (`%s`), склейки строк с данными нет.

### 2.2. Java (Repository на JDBC рядом с in-memory)

- `data/DataProvider` — интерфейс источника данных для алгоритмов (13 методов: `planStart`, `products`, `recipes`, `materialStock`, `forms`, `chambers`, `orderItems`, `orders`, `strengthSeries`, `stacks`, `vehicles`, `warehouseBatches`, `rebarMaterial`).
- `data/InMemoryDataProvider` — прежние демо-данные (`DemoData`), поведение этапа 3 не изменилось.
- `data/JdbcDataProvider` — те же данные из PostgreSQL через `PreparedStatement`; строки в объекты превращает небольшой функциональный интерфейс `RowMapper`.
- `repository/JdbcOrderRepository implements Repository<String, Order>` — тот же интерфейс, что у хранилища в памяти, поэтому `OrderService` работает с ним без изменений: `save()` обновляет срок и статус существующего заказа или добавляет новый для известного заказчика, `findById()`, `findAll()`; ошибки SQL заворачиваются в `ZhbiException` с сохранением причины (`cause`).
- `data/DbConfig` — подключение только из окружения: `ZHBI_JDBC_URL` или `PGHOST`/`PGPORT`/`ZHBI_DB`, пользователь `ZHBI_DB_USER` (по умолчанию `zhbi_app`), пароль `ZHBI_DB_PASSWORD`; `currentSchema=zhbi`, `ApplicationName=zhbi-order-java`.
- `Main --demo --db` открывает соединение в try-with-resources и запускает то же демо на `JdbcDataProvider`.

Драйвер `org.postgresql:postgresql:42.7.7` подключён в `pom.xml`; при сборке он копируется в `target/lib/`, а в манифесте jar прописан `Class-Path: lib/…`, поэтому запуск — по-прежнему `java -jar target/zhbi-order-0.4.0.jar --demo --db`.

### 2.3. Пароли и окружение

Паролей в коде и в репозитории нет. Шаблон переменных — `.env.example` в корне; настоящий `.env` лежит на сервере в `~/praktika_zhbi/.env` с правами `600` (`-rw-------`), вне репозитория, и подключается командой `set -a; . ~/praktika_zhbi/.env; set +a`. Пароль `zhbi_app` сгенерирован `openssl rand -hex 16`. Python ходит в БД через unix-сокет (peer, без пароля), Java — по TCP `localhost:5432` под `zhbi_app` (scram-sha-256).

### 2.4. Одинаковость результатов

На сервере (`scripts/run_checks.sh`, 23.11.2026 23:37 МСК) оба демо выполнены дважды — на встроенных данных и на данных из БД — и выводы сравнены `diff`:

```
Python: вывод из БД совпадает со встроенными данными
Java: вывод из БД совпадает со встроенными данными
```

Кроме того, вывод Python и Java на встроенных данных совпадает с эталонами этапа 3 (`etap3/python_demo_output.txt`, `etap3/java_demo_output.txt`). До исправления D-04 вывод из БД отличался одной строкой (срок З-104/2 — 03.12 вместо 04.12), это и было обнаружено этим сравнением.
