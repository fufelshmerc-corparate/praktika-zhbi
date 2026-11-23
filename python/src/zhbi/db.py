"""Процедурный модуль доступа к БД zhbi_factory (PostgreSQL, psycopg 3).

Загружает из БД те же структуры (словари, списки, кортежи), что описаны в
demo_data, поэтому алгоритмы А1–А5 работают без изменений.

Параметры подключения — только из окружения (пароли в коде не хранятся):
ZHBI_DB_DSN (строка подключения libpq) или стандартные PGHOST, PGPORT,
PGUSER, PGPASSWORD и ZHBI_DB (имя БД, по умолчанию zhbi_factory).
"""

import os
from types import SimpleNamespace

import psycopg

ACTIVE = ("принят", "в производстве")


def conninfo() -> str:
    """Строка подключения из переменных окружения."""
    return os.environ.get("ZHBI_DB_DSN") or \
        f"dbname={os.environ.get('ZHBI_DB', 'zhbi_factory')}"


def connect() -> psycopg.Connection:
    """Открывает соединение (схема zhbi первой в search_path)."""
    conn = psycopg.connect(conninfo())
    conn.execute("SET search_path = zhbi")
    return conn


def _rows(conn, sql: str, params=()) -> list[tuple]:
    """Выполняет запрос и возвращает все строки."""
    return conn.execute(sql, params).fetchall()


def _products(conn) -> dict:
    """Справочник изделий: марка -> характеристики."""
    products = {}
    for row in _rows(conn, """
            SELECT p.mark, p.name, p.volume_m3, p.mass_t, p.class_code, ft.code,
                   coalesce((SELECT sum(ps.per_unit) FROM product_spec ps
                             JOIN material m USING (material_id)
                             WHERE ps.product_id = p.product_id
                               AND m.kind = 'арматура'), 0),
                   p.release_pct, p.release_days, p.max_stack
            FROM product p JOIN form_type ft USING (form_type_id)
            ORDER BY p.product_id"""):
        products[row[0]] = {
            "name": row[1], "volume_m3": float(row[2]), "mass_t": float(row[3]),
            "concrete_class": row[4], "form_type": row[5],
            "rebar_kg": float(row[6]), "release_pct": row[7],
            "release_days": row[8], "max_stack": row[9]}
    return products


def _recipes(conn) -> dict:
    """Утверждённые рецептуры: класс -> {материал: кг на 1 м3}."""
    recipes: dict = {}
    for cls, mat, kg in _rows(conn, """
            SELECT r.class_code, m.name, rc.per_m3
            FROM recipe r JOIN recipe_component rc USING (recipe_id)
            JOIN material m USING (material_id)
            WHERE r.status = 'утверждена' ORDER BY r.class_code, m.material_id"""):
        recipes.setdefault(cls, {})[mat] = float(kg)
    return recipes


def _series(conn) -> dict:
    """Серии испытаний отпускной прочности: партия -> (марка, вид, значения)."""
    series: dict = {}
    for bno, mark, kind, value in _rows(conn, """
            SELECT b.batch_no, p.mark, t.kind::text, r.strength_mpa
            FROM strength_test t JOIN batch b USING (batch_id)
            JOIN product p USING (product_id)
            JOIN test_result r USING (test_id)
            WHERE t.kind = 'отпускная'
            ORDER BY b.batch_no, t.test_id, r.sample_no"""):
        series.setdefault(bno, (mark, kind, []))[2].append(float(value))
    return series


def load_data(conn) -> SimpleNamespace:
    """Читает справочники и операционные данные в структуры demo_data."""
    stock = {m: float(s) for m, s in _rows(
        conn, "SELECT name, stock FROM material ORDER BY material_id")}
    forms = {code: (cnt, places) for code, cnt, places in _rows(conn, """
            SELECT ft.code, count(f.form_id)::int, ft.places
            FROM form_type ft JOIN form f ON f.form_type_id = ft.form_type_id
                                         AND f.state = 'исправна'
            GROUP BY ft.form_type_id ORDER BY ft.form_type_id""")}
    items = [tuple(r) for r in _rows(conn, """
            SELECT o.order_no, i.line_no, p.mark, i.quantity, coalesce(i.due_date, o.due_date)
            FROM order_item i JOIN customer_order o USING (order_id)
            JOIN product p USING (product_id)
            WHERE o.status = ANY(%s) ORDER BY o.order_id, i.line_no""",
                                         (list(ACTIVE),))]
    orders = {no: {"customer": cust, "due": due, "status": st}
              for no, cust, due, st in _rows(conn, """
            SELECT o.order_no, c.name, o.due_date, o.status::text
            FROM customer_order o JOIN customer c USING (customer_id)
            ORDER BY o.order_id""")}
    stacks = {sid: (zone, mark) for sid, zone, mark in _rows(conn, """
            SELECT sp.stack_no, sp.zone, p.mark FROM storage_place sp
            LEFT JOIN product p USING (product_id) ORDER BY sp.stack_no""")}
    batches = [tuple(r) for r in _rows(conn, """
            SELECT p.mark, b.batch_no, b.made_on, b.quantity FROM batch b
            JOIN product p USING (product_id)
            WHERE EXISTS (SELECT 1 FROM placement pm WHERE pm.batch_id = b.batch_id)
            ORDER BY b.batch_id""")]
    return SimpleNamespace(
        PLAN_START=_rows(conn, "SELECT min(shift_date) FROM production_task "
                               "WHERE status = 'запланировано'")[0][0],
        PRODUCTS=_products(conn),
        CONCRETE_CLASSES={c: float(s) for c, s in _rows(
            conn, "SELECT class_code, norm_strength FROM concrete_class "
                  "ORDER BY class_code")},
        RECIPES=_recipes(conn), MATERIAL_STOCK=stock,
        REBAR_MATERIAL=_rows(conn, "SELECT name FROM material WHERE kind = "
                                   "'арматура' ORDER BY material_id LIMIT 1")[0][0],
        FORMS=forms,
        CHAMBER_CAPACITY=_rows(conn, "SELECT coalesce(sum(capacity), 0)::int "
                                     "FROM curing_chamber")[0][0],
        ORDER_ITEMS=items, ORDERS=orders, STRENGTH_SERIES=_series(conn),
        STACKS=stacks,
        VEHICLES=[(plate, float(cap)) for plate, cap in _rows(
            conn, "SELECT plate, capacity_t FROM vehicle ORDER BY vehicle_id")],
        WAREHOUSE_BATCHES=batches)
