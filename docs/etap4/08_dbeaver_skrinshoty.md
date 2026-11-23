## 8. Скриншоты DBeaver (сделать Ивану)

БД `zhbi_factory` с демо-данными оставлена на ivan-server. Подключение в DBeaver: PostgreSQL, Host `localhost`, Port `5432`, Database `zhbi_factory`.
- Если DBeaver запущен на самом сервере: аутентификация «Database Native», пользователь `ivan-server` по TCP требует пароль, поэтому проще пользователь `zhbi_app` и пароль из `~/praktika_zhbi/.env` (строка `ZHBI_APP_PASSWORD`).
- С другого компьютера: вкладка SSH → Use SSH tunnel, хост ivan-server, пользователь ОС `ivan-server`; на вкладке Main — `localhost:5432`, пользователь `zhbi_app` и тот же пароль. Порт PostgreSQL наружу открывать не нужно.

Под `zhbi_app` видно всё, что нужно для скриншотов (он член всех четырёх ролей). Чтобы показать ограничение прав, в SQL-редакторе выполнить `SET ROLE zhbi_storekeeper; SELECT * FROM zhbi.customer;` — DBeaver покажет `permission denied`.

| № | Что открыть | Что должно быть видно | Куда в отчёт |
|---|---|---|---|
| 1 | Навигатор: `zhbi_factory` → Схемы → `zhbi` → Таблицы (развернуть) | 27 таблиц (24 сущности, 2 служебные, `schema_migration`) | п. 1.2 |
| 2 | Схема `zhbi` → контекстное меню → «Просмотр диаграммы» (ER Diagram) | автоматическая ER-диаграмма DBeaver (сравнить с рисунками п. 1.3) | п. 1.3 |
| 3 | Таблица `production_task` → вкладка «Свойства» → «Столбцы» | типы, NOT NULL, DEFAULT, identity, домен `pos_qty` | п. 1.2 |
| 4 | `production_task` → «Ограничения» и «Внешние ключи» | PK, `ux_task_form_shift`, `ck_task_formed`, 5 FK с правилами ON DELETE | п. 1.2 |
| 5 | `production_task` → «Триггеры» | `trg_check_task`, `trg_write_off_materials` | п. 1.4 |
| 6 | Схема `zhbi` → «Типы данных» / «Домены» | enum (`order_status`, `batch_status` …) и домены (`inn_code`, `plate_no` …) | п. 1.2 |
| 7 | Таблица `production_task` → вкладка «Данные» | 65 строк заданий (план А1) | п. 1.5 |
| 8 | Представление `v_order_status` → «Данные» | 5 заказов, ready_on, «риск срыва срока» у З-102 и З-104 | п. 1.4, 1.6 |
| 9 | Представление `v_warehouse_stock` → «Данные» | остатки по партиям и штабелям | п. 1.4 |
| 10 | SQL-редактор: `SELECT * FROM zhbi.fn_material_need('2026-12-01','2026-12-31');` | 6 материалов (цемент 23 521,6 кг …) | п. 1.4 |
| 11 | SQL-редактор: Q7 или Q3 из `db/queries.sql` | результат типового запроса | п. 1.6 |
| 12 | SQL-редактор: запрос E3 → кнопка «Объяснить план выполнения» (Ctrl+Shift+E), отметить ANALYZE | дерево плана с временем выполнения | п. 1.6 |
| 13 | Роли: «Роли» на уровне соединения (или SQL `\du`-аналог: `SELECT rolname FROM pg_roles WHERE rolname LIKE 'zhbi%';`) | `zhbi_technologist`, `zhbi_qc`, `zhbi_storekeeper`, `zhbi_manager`, `zhbi_reader`, `zhbi_app` | п. 1.5 |
| 14 | Таблица `customer` → «Права» (Permissions) | кому выданы права (только `zhbi_manager`) | п. 1.5 |
| 15 | SQL-редактор: `SET ROLE zhbi_storekeeper; SELECT * FROM zhbi.customer;` | ошибка `permission denied for table customer` | п. 7.5 |
| 16 | SQL-редактор: попытка нарушить правило, например `INSERT INTO zhbi.shipment_item VALUES (1, (SELECT batch_id FROM zhbi.batch WHERE batch_no = 'П-2611-01'), 1);` (в режиме ручного коммита, потом Rollback) | ошибка триггера `fn_check_shipment_item` (партия не принята ОТК) | п. 1.4 |
| 17 | `zhbi.schema_migration` → «Данные» | применённые миграции V001–V008 с датами | п. 6 |
| 18 | БД `zhbi_factory_restore_test` → схема `zhbi` → таблицы | восстановленная копия рядом с основной | п. 6.2 |
