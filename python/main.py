"""Точка входа: демонстрация процедурной реализации алгоритмов (этап 2).

Запуск:  python3 main.py --demo        (полный прогон на встроенных данных)
         python3 main.py --demo --db   (те же алгоритмы на данных из БД zhbi_factory)
         python3 main.py               (меню)
"""

import sys
from collections import Counter

sys.path.insert(0, "src")

from zhbi import demo_data as d  # noqa: E402
from zhbi.materials import calc_requirements, check_stock  # noqa: E402
from zhbi.orders import (filter_by_status, find_order,  # noqa: E402
                         sort_orders_by_due)
from zhbi.scheduling import schedule_edd  # noqa: E402
from zhbi.shipping import pack_ffd  # noqa: E402
from zhbi.strength import assess_batch  # noqa: E402
from zhbi.warehouse import pick_units, place_batch  # noqa: E402


def demo_schedule() -> None:
    """А1: план формования EDD."""
    print("\n=== А1. План формования (EDD, формы и камеры ТВО) ===")
    plan, summary = schedule_edd(d.ORDER_ITEMS, d.PRODUCTS, d.FORMS,
                                 d.CHAMBER_CAPACITY, d.PLAN_START)
    for row in plan:
        print(f"{row['day']:%d.%m}  {row['order']}/{row['line']}  "
              f"{row['mark']:<14} форм {row['forms']:>2}  шт {row['qty']:>3}")
    print("Итоги по позициям:")
    for (oid, ln), s in summary.items():
        ready = f"{s['ready']:%d.%m}" if s["ready"] else "—"
        print(f"  {oid}/{ln} {s['mark']:<14} срок {s['due']:%d.%m} "
              f"готово {ready} опоздание {s['late_days']} дн")


def demo_materials() -> None:
    """А2: потребность в материалах."""
    print("\n=== А2. Потребность в материалах по рецептурам ===")
    items = [(mark, qty) for _, _, mark, qty, _ in d.ORDER_ITEMS]
    need = calc_requirements(items, d.PRODUCTS, d.RECIPES, d.REBAR_MATERIAL)
    for material, kg in sorted(need.items()):
        print(f"  {material:<20} {kg:>10.1f} кг (остаток "
              f"{d.MATERIAL_STOCK.get(material, 0):>9.1f})")
    deficits = check_stock(need, d.MATERIAL_STOCK)
    print("Дефицит:" if deficits else "Дефицита нет")
    for material, amount, have, lack in deficits:
        print(f"  {material}: нужно {amount:.1f}, есть {have:.1f}, "
              f"заказать {lack:.1f} кг")


def demo_strength() -> None:
    """А3: оценка прочности партий."""
    print("\n=== А3. Оценка отпускной прочности партий (ГОСТ 18105-2018, "
          "упрощённо) ===")
    for batch, (mark, kind, values) in d.STRENGTH_SERIES.items():
        prod = d.PRODUCTS[mark]
        b_norm = (d.CONCRETE_CLASSES[prod["concrete_class"]]
                  * prod["release_pct"] / 100)
        r = assess_batch(values, b_norm)
        kt = f"{r['K_T']:.2f}" if r["K_T"] else "—"
        rt = f"{r['R_T']:.2f}" if r["R_T"] else "—"
        print(f"  {batch} {mark:<14} {kind}: n={r['n']} R_m={r['R_m']:.2f} "
              f"V_m={r['V_m']:.1f}% схема {r['scheme']} K_T={kt} R_T={rt} "
              f"B_норм={b_norm:.2f} -> {r['reason']}")


def demo_warehouse_and_shipping() -> None:
    """А4 и А5: склад и отгрузка."""
    print("\n=== А4. Размещение на складе ГП (штабели-стеки) ===")
    stacks = {sid: [] for sid in d.STACKS}
    for mark, batch, made, qty in d.WAREHOUSE_BATCHES:
        placed, rest = place_batch(stacks, d.STACKS, mark, batch, made, qty,
                                   d.PRODUCTS[mark]["max_stack"])
        print(f"  {batch} {mark}: {placed}, не размещено {rest}")
    for sid, stack in stacks.items():
        print(f"  штабель {sid}: {len(stack)} шт, верх "
              f"{stack[-1][1] if stack else '—'}")
    picked = pick_units(stacks, "ПК 60.12-8", 12)
    print(f"  Отобрано ПК 60.12-8 под З-101: {len(picked)} шт по партиям "
          f"{dict(Counter(u[1] for u in picked))}")
    print("\n=== А5. Загрузка машин (First-Fit Decreasing) ===")
    units = [("ПК 60.12-8", d.PRODUCTS["ПК 60.12-8"]["mass_t"])] * 12
    units += [("2ПБ 19-3", d.PRODUCTS["2ПБ 19-3"]["mass_t"])] * 60
    loads, rest = pack_ffd(units, d.VEHICLES)
    for load in loads:
        print(f"  {load['vehicle']}: {load['used']:.2f}/{load['capacity']} т,"
              f" {dict(Counter(load['items']))}")
    print(f"  Не вошло: {len(rest)} шт")


def demo_orders() -> None:
    """Поиск и сортировка заказов."""
    print("\n=== Заказы: сортировка по сроку, поиск, фильтр ===")
    print("  По сроку:", sort_orders_by_due(d.ORDERS))
    ids = sorted(d.ORDERS)
    print("  Бинарный поиск З-103 ->", find_order(ids, "З-103"),
          "; З-200 ->", find_order(ids, "З-200"))
    print("  Активные:", filter_by_status(d.ORDERS,
                                          {"принят", "в производстве"}))


MENU = {"1": demo_schedule, "2": demo_materials, "3": demo_strength,
        "4": demo_warehouse_and_shipping, "5": demo_orders}


def main() -> None:
    """Меню или полный демо-прогон."""
    global d  # pylint: disable=global-statement
    if "--db" in sys.argv:
        from zhbi import db  # pylint: disable=import-outside-toplevel
        with db.connect() as conn:
            d = db.load_data(conn)
    print("ЖБИ-Заказ: демонстрация алгоритмов (данные условные)")
    if "--demo" in sys.argv:
        for func in MENU.values():
            func()
        return
    while True:
        print("\n1 План  2 Материалы  3 Прочность  4 Склад/отгрузка  "
              "5 Заказы  0 Выход")
        choice = input("> ").strip()
        if choice == "0":
            break
        MENU.get(choice, lambda: print("Нет такого пункта"))()


if __name__ == "__main__":
    main()
