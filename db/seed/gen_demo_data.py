"""Генерирует migrations/V006__demo_data.sql из демо-данных Python (этапы 2–3).

Производственные задания строятся тем же алгоритмом А1 (EDD), что и в
приложении: каждая строка плана «N форм» разворачивается в N заданий
«одна форма — одна смена», формы и камеры ТВО назначаются по порядку.
Запуск: python3 db/seed/gen_demo_data.py  (из корня репозитория).
"""
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "python" / "src"))
from zhbi import demo_data as d  # noqa: E402
from zhbi.scheduling import schedule_edd  # noqa: E402

KINDS = {  # префикс марки -> (вид, нормативный документ)
    "ПК": ("Плиты перекрытия пустотные", "ГОСТ 9561-2016"),
    "ФБС": ("Блоки фундаментные стеновые", "ГОСТ 13579-2018"),
    "С": ("Сваи забивные", "ГОСТ 19804-2012"),
    "КС": ("Кольца стеновые колодцев", "ГОСТ 8020-2016"),
    "ПБ": ("Перемычки брусковые", "ГОСТ 948-2016"),
}
MAT_KIND = {"Цемент ЦЕМ I 42,5Н": "вяжущее", "Песок": "заполнитель",
            "Щебень 5-20": "заполнитель", "Вода": "вода",
            "Пластификатор": "добавка", "Арматура А500С": "арматура"}
CUSTOMERS = {  # условные заказчики; ИНН условные (только формат)
    "ООО «СтройМонтаж»": "7700000001", "АО «ФундаментПроект»": "7700000002",
    "ООО «СвайСтрой»": "5000000003", "МУП «Водоканал»": "5000000004",
}
ORDER_DATES = {"З-099": "2026-11-16", "З-101": "2026-11-23", "З-102": "2026-11-20",
               "З-103": "2026-11-23", "З-104": "2026-11-24"}
# Партии для склада (в том же порядке, что в демо А4) и партия свай под испытанием.
BATCHES = [("П-2611-01", "ПК 60.12-8", "2026-12-02", 10),
           ("П-2612-04", "ПК 60.12-8", "2026-12-04", 9),
           ("П-2611-03", "ФБС 24.4.6-Т", "2026-12-02", 6),
           ("П-2611-02", "С 90.30-8", "2026-12-02", 8)]
# Решения ОТК соответствуют результатам А3 на тех же сериях.
BATCH_STATUS = {"П-2611-01": ("забракована", "null"),
                "П-2612-04": ("принята", "'ДК-2612-04'"),
                "П-2611-03": ("принята", "'ДК-2611-03'"),
                "П-2611-02": ("на испытании", "null")}
PLACEMENTS = [("П-2611-01", "A-01", 8), ("П-2611-01", "A-02", 2),
              ("П-2612-04", "A-02", 6), ("П-2612-04", "B-02", 3),
              ("П-2611-03", "B-01", 4), ("П-2611-03", "C-02", 2)]


def q(s: str) -> str:
    """SQL-литерал строки."""
    return "'" + s.replace("'", "''") + "'"


def prefix(mark: str) -> str:
    """Буквенный индекс марки: '2ПБ 19-3' -> 'ПБ'."""
    return "".join(ch for ch in mark.split()[0] if not ch.isdigit())


def main() -> None:
    """Пишет файл миграции."""
    out = ["-- V006. Демо-данные (условные, те же, что в Python/Java). Сгенерировано db/seed/gen_demo_data.py.",
           "SET search_path = zhbi;", ""]
    w = out.append
    for pref, (name, std) in KINDS.items():
        w(f"INSERT INTO product_kind (name, standard) VALUES ({q(name)}, {q(std)});")
    for code, mpa in d.CONCRETE_CLASSES.items():
        w(f"INSERT INTO concrete_class VALUES ({q(code)}, {mpa});")
    for code, (cnt, places) in d.FORMS.items():
        w(f"INSERT INTO form_type (code, places) VALUES ({q(code)}, {places});")
    for mark, p in d.PRODUCTS.items():
        kind = KINDS[prefix(mark)][0]
        w("INSERT INTO product (mark, name, kind_id, class_code, form_type_id, volume_m3, mass_t, "
          "release_pct, release_days, max_stack) VALUES "
          f"({q(mark)}, {q(p['name'])}, (SELECT kind_id FROM product_kind WHERE name = {q(kind)}), "
          f"{q(p['concrete_class'])}, (SELECT form_type_id FROM form_type WHERE code = {q(p['form_type'])}), "
          f"{p['volume_m3']}, {p['mass_t']}, {p['release_pct']}, {p['release_days']}, {p['max_stack']});")
    for mat, stock in d.MATERIAL_STOCK.items():
        w(f"INSERT INTO material (name, kind, stock) VALUES ({q(mat)}, {q(MAT_KIND[mat])}, {stock});")
    for cls, comp in d.RECIPES.items():
        w(f"INSERT INTO recipe (class_code, workability, approved_on, status) VALUES "
          f"({q(cls)}, 'П1', '2026-09-01', 'утверждена');")
        for mat, kg in comp.items():
            w(f"INSERT INTO recipe_component VALUES ((SELECT recipe_id FROM recipe WHERE class_code = {q(cls)} "
              f"AND status = 'утверждена'), (SELECT material_id FROM material WHERE name = {q(mat)}), {kg});")
    for mark, p in d.PRODUCTS.items():
        w(f"INSERT INTO product_spec VALUES ((SELECT product_id FROM product WHERE mark = {q(mark)}), "
          f"(SELECT material_id FROM material WHERE name = {q(d.REBAR_MATERIAL)}), {p['rebar_kg']});")
    w("INSERT INTO production_line (name, technology) VALUES ('Линия 1', 'агрегатно-поточная');")
    for code, (cnt, _) in d.FORMS.items():
        for i in range(1, cnt + 1):
            w(f"INSERT INTO form (inventory_no, form_type_id, line_id) VALUES ({q(f'{code}-{i:02d}')}, "
              f"(SELECT form_type_id FROM form_type WHERE code = {q(code)}), 1);")
    chambers = 3
    for i in range(1, chambers + 1):
        w(f"INSERT INTO curing_chamber (line_id, name, capacity) VALUES (1, 'ТВО-{i}', "
          f"{d.CHAMBER_CAPACITY // chambers});")
    for full, pos in [("Технолог 1 (ФИО условно)", "технолог"), ("Лаборант 1 (ФИО условно)", "лаборант"),
                      ("Контролёр ОТК 1 (ФИО условно)", "контролёр ОТК"),
                      ("Кладовщик 1 (ФИО условно)", "кладовщик")]:
        w(f"INSERT INTO employee (full_name, position) VALUES ({q(full)}, {q(pos)});")
    for name, inn in CUSTOMERS.items():
        w(f"INSERT INTO customer (inn, name) VALUES ({q(inn)}, {q(name)});")
    for oid, o in d.ORDERS.items():
        w("INSERT INTO customer_order (order_no, customer_id, order_date, due_date, status) VALUES "
          f"({q(oid)}, (SELECT customer_id FROM customer WHERE name = {q(o['customer'])}), "
          f"{q(ORDER_DATES[oid])}, {q(str(o['due']))}, {q(o['status'])});")
    for oid, ln, mark, qty, _ in d.ORDER_ITEMS:
        status = "в производстве" if d.ORDERS[oid]["status"] == "в производстве" else "принята"
        w(f"INSERT INTO order_item VALUES ((SELECT order_id FROM customer_order WHERE order_no = {q(oid)}), "
          f"{ln}, (SELECT product_id FROM product WHERE mark = {q(mark)}), {qty}, {q(status)});")
    # Производственные задания из плана А1
    plan, _ = schedule_edd(d.ORDER_ITEMS, d.PRODUCTS, d.FORMS, d.CHAMBER_CAPACITY, d.PLAN_START)
    used_forms: dict = {}
    used_cham: dict = {}
    per_cham = d.CHAMBER_CAPACITY // chambers
    for row in plan:
        ftype = d.PRODUCTS[row["mark"]]["form_type"]
        places = d.FORMS[ftype][1]
        rest = row["qty"]
        for _ in range(row["forms"]):
            n = used_forms.get((row["day"], ftype), 0) + 1
            used_forms[(row["day"], ftype)] = n
            c = used_cham.get(row["day"], 0)
            used_cham[row["day"]] = c + 1
            qty = min(places, rest)
            rest -= qty
            w("INSERT INTO production_task (order_id, line_no, form_id, chamber_id, recipe_id, shift_date, quantity) "
              f"VALUES ((SELECT order_id FROM customer_order WHERE order_no = {q(row['order'])}), {row['line']}, "
              f"(SELECT form_id FROM form WHERE inventory_no = {q(f'{ftype}-{n:02d}')}), {c // per_cham + 1}, "
              f"(SELECT recipe_id FROM recipe WHERE status = 'утверждена' AND class_code = "
              f"{q(d.PRODUCTS[row['mark']]['concrete_class'])}), {q(str(row['day']))}, {qty});")
    for bno, mark, made, qty in BATCHES:
        st, doc = BATCH_STATUS[bno]
        qc = "(SELECT employee_id FROM employee WHERE position = 'контролёр ОТК')" if st != "на испытании" else "null"
        w("INSERT INTO batch (batch_no, product_id, qc_employee_id, made_on, quantity, status, quality_doc_no) "
          f"VALUES ({q(bno)}, (SELECT product_id FROM product WHERE mark = {q(mark)}), {qc}, {q(made)}, {qty}, "
          f"{q(st)}, {doc});")
    for bno, (mark, kind, values) in d.STRENGTH_SERIES.items():
        made = next(b[2] for b in BATCHES if b[0] == bno)
        age = max(d.PRODUCTS[mark]["release_days"], 1) * 24
        w("INSERT INTO strength_test (batch_id, lab_employee_id, kind, tested_on, age_hours) VALUES "
          f"((SELECT batch_id FROM batch WHERE batch_no = {q(bno)}), "
          f"(SELECT employee_id FROM employee WHERE position = 'лаборант'), {q(kind)}, "
          f"date {q(made)} + {age // 24}, {age});")
        for i, v in enumerate(values, 1):
            w(f"INSERT INTO test_result VALUES ((SELECT max(test_id) FROM strength_test), {i}, {v});")
    for sid, (zone, mark) in d.STACKS.items():
        cap = d.PRODUCTS[mark]["max_stack"] if mark else 8
        prod = f"(SELECT product_id FROM product WHERE mark = {q(mark)})" if mark else "null"
        w(f"INSERT INTO storage_place (zone, stack_no, max_qty, product_id) VALUES ({q(zone)}, {q(sid)}, {cap}, {prod});")
    for bno, sid, qty in PLACEMENTS:
        w(f"INSERT INTO placement VALUES ((SELECT batch_id FROM batch WHERE batch_no = {q(bno)}), "
          f"(SELECT place_id FROM storage_place WHERE stack_no = {q(sid)}), {qty});")
    for plate, cap in d.VEHICLES:
        w(f"INSERT INTO vehicle (plate, capacity_t) VALUES ({q(plate)}, {cap});")
    # Отгрузка 2 блоков ФБС партии П-2611-03 по заказу З-102 (частичная, для демонстрации представлений)
    w("INSERT INTO shipment (waybill_no, order_id, vehicle_id, shipped_on) VALUES ('ТТН-0001', "
      "(SELECT order_id FROM customer_order WHERE order_no = 'З-102'), "
      "(SELECT vehicle_id FROM vehicle WHERE plate = 'Е789ОР50'), '2026-12-03');")
    w("INSERT INTO shipment_item VALUES ((SELECT shipment_id FROM shipment WHERE waybill_no = 'ТТН-0001'), "
      "(SELECT batch_id FROM batch WHERE batch_no = 'П-2611-03'), 2);")
    (ROOT / "db" / "migrations" / "V006__demo_data.sql").write_text("\n".join(out) + "\n", encoding="utf-8")
    print(f"{len(out)} строк; заданий: {sum(r['forms'] for r in plan)}")


if __name__ == "__main__":
    main()
