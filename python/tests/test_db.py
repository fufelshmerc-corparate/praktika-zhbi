"""Интеграционные тесты с БД zhbi_factory и тесты ограничений СУБД.

Запускаются, только если задано ZHBI_TEST_DB=1 (и параметры подключения,
см. .env.example). Каждый тест работает в транзакции, которая в конце
откатывается, — демо-данные в БД не меняются.
"""

import os
import sys
from datetime import date
from pathlib import Path

import pytest

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "src"))

pytestmark = pytest.mark.skipif(os.environ.get("ZHBI_TEST_DB") != "1",
                                reason="нет ZHBI_TEST_DB=1")
psycopg = pytest.importorskip("psycopg")
errors = psycopg.errors

from zhbi import db
from zhbi import demo_data as d
from zhbi.materials import calc_requirements
from zhbi.scheduling import schedule_edd

FIELDS = ["PLAN_START", "PRODUCTS", "CONCRETE_CLASSES", "RECIPES",
          "MATERIAL_STOCK", "REBAR_MATERIAL", "FORMS", "CHAMBER_CAPACITY",
          "ORDER_ITEMS", "ORDERS", "STRENGTH_SERIES", "STACKS", "VEHICLES",
          "WAREHOUSE_BATCHES"]


@pytest.fixture()
def conn():
    """Соединение в транзакции с откатом после теста."""
    connection = db.connect()
    yield connection
    connection.rollback()
    connection.close()


def one(conn, sql, params=()):
    """Первое значение первой строки."""
    return conn.execute(sql, params).fetchone()[0]


def fails(conn, exc, sql, params=()):
    """Проверяет, что оператор отклоняется СУБД с ошибкой exc."""
    with pytest.raises(exc), conn.transaction():
        conn.execute(sql, params)


# ---------- Интеграция: данные БД = демо-данные приложения ----------
@pytest.mark.parametrize("field", FIELDS)
def test_db_data_equals_demo_data(conn, field):
    loaded = db.load_data(conn)
    assert getattr(loaded, field) == getattr(d, field)


def test_plan_from_db_equals_inmemory(conn):
    loaded = db.load_data(conn)
    args = (loaded.PRODUCTS, loaded.FORMS, loaded.CHAMBER_CAPACITY,
            loaded.PLAN_START)
    assert schedule_edd(loaded.ORDER_ITEMS, *args) == schedule_edd(
        d.ORDER_ITEMS, d.PRODUCTS, d.FORMS, d.CHAMBER_CAPACITY, d.PLAN_START)


def test_tasks_in_db_equal_a1_plan(conn):
    plan, _ = schedule_edd(d.ORDER_ITEMS, d.PRODUCTS, d.FORMS,
                           d.CHAMBER_CAPACITY, d.PLAN_START)
    rows = conn.execute("""SELECT shift_date, order_no, line_no, mark, forms, quantity
                           FROM zhbi.v_production_plan
                           ORDER BY shift_date, order_no, line_no""").fetchall()
    expected = sorted((r["day"], r["order"], r["line"], r["mark"], r["forms"],
                       r["qty"]) for r in plan)
    assert rows == expected


def test_view_ready_date_equals_a1(conn):
    _, summary = schedule_edd(d.ORDER_ITEMS, d.PRODUCTS, d.FORMS,
                              d.CHAMBER_CAPACITY, d.PLAN_START)
    ready: dict = {}
    for (oid, _), s in summary.items():
        ready[oid] = max(ready.get(oid, s["ready"]), s["ready"])
    rows = dict(conn.execute("SELECT order_no, ready_on FROM zhbi.v_order_status "
                             "WHERE ready_on IS NOT NULL").fetchall())
    assert rows == ready


def test_material_need_function_equals_a2(conn):
    items = [(mark, qty) for _, _, mark, qty, _ in d.ORDER_ITEMS]
    need = calc_requirements(items, d.PRODUCTS, d.RECIPES, d.REBAR_MATERIAL)
    rows = conn.execute("SELECT material, need FROM zhbi.fn_material_need("
                        "'2026-12-01', '2026-12-31')").fetchall()
    assert {m: float(v) for m, v in rows} == {m: round(v, 1) for m, v in need.items()}


# ---------- Ограничения: CHECK, NOT NULL, UNIQUE, FK, домены ----------
def test_check_positive_quantity(conn):
    fails(conn, errors.CheckViolation,
          "UPDATE zhbi.order_item SET quantity = 0 WHERE line_no = 1")


def test_not_null_mark(conn):
    fails(conn, errors.NotNullViolation,
          "UPDATE zhbi.product SET mark = NULL WHERE product_id = 1")


def test_unique_order_no(conn):
    fails(conn, errors.UniqueViolation,
          "INSERT INTO zhbi.customer_order (order_no, customer_id, due_date) "
          "VALUES ('З-101', 1, current_date + 7)")


def test_fk_unknown_product(conn):
    fails(conn, errors.ForeignKeyViolation,
          "INSERT INTO zhbi.order_item VALUES (1, 9, 99999, 1, 'принята')")


def test_fk_restrict_delete_customer_with_orders(conn):
    fails(conn, errors.ForeignKeyViolation, "DELETE FROM zhbi.customer WHERE customer_id = 1")


def test_cascade_delete_order_removes_items_and_tasks(conn):
    oid = one(conn, "SELECT order_id FROM zhbi.customer_order WHERE order_no = 'З-104'")
    conn.execute("DELETE FROM zhbi.customer_order WHERE order_id = %s", (oid,))
    assert one(conn, "SELECT count(*) FROM zhbi.order_item WHERE order_id = %s", (oid,)) == 0
    assert one(conn, "SELECT count(*) FROM zhbi.production_task WHERE order_id = %s", (oid,)) == 0


@pytest.mark.parametrize("inn", ["123", "77000000011", "77000000AB"])
def test_domain_inn(conn, inn):
    fails(conn, errors.CheckViolation,
          "INSERT INTO zhbi.customer (inn, name) VALUES (%s, 'X')", (inn,))


def test_domain_plate(conn):
    fails(conn, errors.CheckViolation,
          "INSERT INTO zhbi.vehicle (plate, capacity_t) VALUES ('A123BC77', 10)")


def test_due_date_not_before_order_date(conn):
    fails(conn, errors.CheckViolation,
          "UPDATE zhbi.customer_order SET due_date = order_date - 1 WHERE order_no = 'З-101'")


def test_only_one_approved_recipe_per_class(conn):
    fails(conn, errors.UniqueViolation,
          "INSERT INTO zhbi.recipe (class_code, workability, approved_on, status) "
          "VALUES ('B15', 'П2', current_date, 'утверждена')")


def test_accepted_batch_needs_quality_doc(conn):
    fails(conn, errors.CheckViolation,
          "UPDATE zhbi.batch SET status = 'принята', quality_doc_no = NULL "
          "WHERE batch_no = 'П-2611-02'")


def test_form_one_shift_per_day(conn):
    fails(conn, errors.UniqueViolation, """
        INSERT INTO zhbi.production_task (order_id, line_no, form_id, chamber_id, recipe_id,
                                          shift_date, quantity)
        SELECT order_id, line_no, form_id,
               (SELECT chamber_id FROM zhbi.curing_chamber WHERE name = 'ТВО-3'),
               recipe_id, shift_date, quantity
        FROM zhbi.production_task WHERE shift_date = '2026-12-01'
        ORDER BY task_id LIMIT 1""")   # в ТВО-3 01.12 есть 1 свободное место — сработает UNIQUE


# ---------- Триггеры ----------
def _shipment(conn, order_no, plate):
    return one(conn, """INSERT INTO zhbi.shipment (waybill_no, order_id, vehicle_id)
        VALUES ('ТТН-T', (SELECT order_id FROM zhbi.customer_order WHERE order_no = %s),
                (SELECT vehicle_id FROM zhbi.vehicle WHERE plate = %s))
        RETURNING shipment_id""", (order_no, plate))


def _batch(conn, no):
    return one(conn, "SELECT batch_id FROM zhbi.batch WHERE batch_no = %s", (no,))


def test_trigger_forbids_shipping_rejected_batch(conn):
    sid = _shipment(conn, "З-101", "А123ВС77")
    fails(conn, errors.CheckViolation, "INSERT INTO zhbi.shipment_item VALUES (%s, %s, 1)",
          (sid, _batch(conn, "П-2611-01")))


def test_trigger_allows_accepted_batch_and_updates_stock_view(conn):
    sid = _shipment(conn, "З-101", "А123ВС77")
    batch = _batch(conn, "П-2612-04")
    conn.execute("INSERT INTO zhbi.shipment_item VALUES (%s, %s, 7)", (sid, batch))
    stock = "SELECT on_hand FROM zhbi.v_warehouse_stock WHERE batch_no = 'П-2612-04'"
    assert one(conn, stock) == 2


def test_trigger_forbids_overload(conn):
    sid = _shipment(conn, "З-101", "Е789ОР50")   # 10 т; 4 плиты по 2,8 т = 11,2 т
    fails(conn, errors.CheckViolation, "INSERT INTO zhbi.shipment_item VALUES (%s, %s, 4)",
          (sid, _batch(conn, "П-2612-04")))


def test_trigger_forbids_more_than_on_hand(conn):
    sid = _shipment(conn, "З-102", "А123ВС77")   # на складе 4 блока партии П-2611-03
    fails(conn, errors.CheckViolation, "INSERT INTO zhbi.shipment_item VALUES (%s, %s, 5)",
          (sid, _batch(conn, "П-2611-03")))


def test_trigger_forbids_mark_not_in_order(conn):
    sid = _shipment(conn, "З-103", "А123ВС77")   # в З-103 только сваи
    fails(conn, errors.CheckViolation, "INSERT INTO zhbi.shipment_item VALUES (%s, %s, 1)",
          (sid, _batch(conn, "П-2612-04")))


def test_trigger_placement_foreign_mark_and_overflow(conn):
    pk = _batch(conn, "П-2612-04")
    fails(conn, errors.CheckViolation, "INSERT INTO zhbi.placement VALUES (%s, "
          "(SELECT place_id FROM zhbi.storage_place WHERE stack_no = 'B-01'), 1)", (pk,))
    fails(conn, errors.CheckViolation, "INSERT INTO zhbi.placement VALUES (%s, "
          "(SELECT place_id FROM zhbi.storage_place WHERE stack_no = 'C-02'), 1)", (pk,))
    fails(conn, errors.CheckViolation, "INSERT INTO zhbi.placement VALUES (%s, "
          "(SELECT place_id FROM zhbi.storage_place WHERE stack_no = 'C-01'), 1)", (pk,))


def test_trigger_chamber_capacity(conn):
    # 01.12 камера ТВО-1 заполнена (6 форм); свободная форма ПК в этот день отсутствует,
    # поэтому берём форму перемычек и позицию З-101/2.
    fails(conn, errors.CheckViolation, """
        INSERT INTO zhbi.production_task (order_id, line_no, form_id, chamber_id, recipe_id,
                                          shift_date, quantity)
        VALUES ((SELECT order_id FROM zhbi.customer_order WHERE order_no = 'З-101'), 2,
                (SELECT form_id FROM zhbi.form WHERE inventory_no = 'Ф-ПБ19-01'), 1,
                (SELECT recipe_id FROM zhbi.recipe WHERE class_code = 'B15'), '2026-12-20', 11)""")
    fails(conn, errors.CheckViolation, """
        INSERT INTO zhbi.production_task (order_id, line_no, form_id, chamber_id, recipe_id,
                                          shift_date, quantity)
        VALUES ((SELECT order_id FROM zhbi.customer_order WHERE order_no = 'З-101'), 1,
                (SELECT form_id FROM zhbi.form WHERE inventory_no = 'Ф-ПБ19-01'), 1,
                (SELECT recipe_id FROM zhbi.recipe WHERE class_code = 'B25'), '2026-12-20', 1)""")
    fails(conn, errors.CheckViolation, """
        INSERT INTO zhbi.production_task (order_id, line_no, form_id, chamber_id, recipe_id,
                                          shift_date, quantity)
        VALUES ((SELECT order_id FROM zhbi.customer_order WHERE order_no = 'З-101'), 2,
                (SELECT form_id FROM zhbi.form WHERE inventory_no = 'Ф-ПБ19-02'),
                (SELECT chamber_id FROM zhbi.curing_chamber WHERE name = 'ТВО-1'),
                (SELECT recipe_id FROM zhbi.recipe WHERE class_code = 'B15'), '2026-12-01', 5)""")


def test_trigger_write_off_materials(conn):
    task = one(conn, """SELECT t.task_id FROM zhbi.production_task t
                        JOIN zhbi.order_item i USING (order_id, line_no)
                        JOIN zhbi.product p USING (product_id)
                        WHERE p.mark = 'ПК 60.12-8' ORDER BY t.task_id LIMIT 1""")
    cement = "SELECT stock FROM zhbi.material WHERE name = 'Цемент ЦЕМ I 42,5Н'"
    before = one(conn, cement)
    conn.execute("UPDATE zhbi.production_task SET status = 'отформовано' "
                 "WHERE task_id = %s", (task,))
    assert float(before - one(conn, cement)) == pytest.approx(0.86 * 1.02 * 380)
    assert one(conn, "SELECT count(*) FROM zhbi.material_movement WHERE task_id = %s", (task,)) == 6
    assert one(conn, "SELECT formed_at IS NOT NULL FROM zhbi.production_task WHERE task_id = %s",
               (task,))
    fails(conn, errors.CheckViolation,
          "UPDATE zhbi.production_task SET status = 'запланировано' WHERE task_id = %s", (task,))


def test_trigger_write_off_fails_without_stock(conn):
    conn.execute("UPDATE zhbi.material SET stock = 0 WHERE name = 'Пластификатор'")
    task = one(conn, "SELECT min(task_id) FROM zhbi.production_task")
    fails(conn, errors.CheckViolation,
          "UPDATE zhbi.production_task SET status = 'отформовано' WHERE task_id = %s", (task,))


def test_trigger_audit_order_status(conn):
    oid = one(conn, "SELECT order_id FROM zhbi.customer_order WHERE order_no = 'З-103'")
    conn.execute("UPDATE zhbi.customer_order SET status = 'в производстве' "
                 "WHERE order_id = %s", (oid,))
    row = conn.execute("SELECT old_status::text, new_status::text FROM zhbi.order_status_log "
                       "WHERE order_id = %s ORDER BY log_id DESC LIMIT 1", (oid,)).fetchone()
    assert row == ("принят", "в производстве")


# ---------- Права ролей (нужен ZHBI_GRANT_SELF=1 при развёртывании) ----------
def _as(conn, role):
    conn.execute(f"SET LOCAL ROLE {role}")


def test_role_manager_can_create_order_but_not_batch(conn):
    _as(conn, "zhbi_manager")
    conn.execute("INSERT INTO zhbi.customer_order (order_no, customer_id, due_date) "
                 "VALUES ('З-900', 1, %s)", (date(2026, 12, 31),))
    fails(conn, errors.InsufficientPrivilege,
          "UPDATE zhbi.batch SET status = 'принята' WHERE batch_no = 'П-2611-02'")


def test_role_qc_accepts_batch_but_cannot_change_quantity(conn):
    _as(conn, "zhbi_qc")
    conn.execute("UPDATE zhbi.batch SET status = 'принята', quality_doc_no = 'ДК-T' "
                 "WHERE batch_no = 'П-2611-02'")
    fails(conn, errors.InsufficientPrivilege,
          "UPDATE zhbi.batch SET quantity = 1 WHERE batch_no = 'П-2611-02'")


def test_role_storekeeper_cannot_read_customers(conn):
    _as(conn, "zhbi_storekeeper")
    fails(conn, errors.InsufficientPrivilege, "SELECT * FROM zhbi.customer")


def test_role_technologist_forming_writes_off_via_definer(conn):
    _as(conn, "zhbi_technologist")
    task = one(conn, "SELECT min(task_id) FROM zhbi.production_task")
    conn.execute("UPDATE zhbi.production_task SET status = 'отформовано' "
                 "WHERE task_id = %s", (task,))
    fails(conn, errors.InsufficientPrivilege, "UPDATE zhbi.material SET stock = 0")
