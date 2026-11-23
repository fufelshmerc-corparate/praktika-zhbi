"""Базовые модульные тесты алгоритмов (полное тестирование — этап 4)."""

import sys
from datetime import date
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "src"))

from zhbi import demo_data as d  # noqa: E402
from zhbi.materials import calc_requirements, check_stock  # noqa: E402
from zhbi.orders import find_order, sort_orders_by_due  # noqa: E402
from zhbi.scheduling import schedule_edd  # noqa: E402
from zhbi.shipping import pack_ffd  # noqa: E402
from zhbi.strength import assess_batch, interpolate, VR_TABLE_3  # noqa: E402
from zhbi.warehouse import pick_units, place_batch  # noqa: E402


def test_edd_respects_form_and_chamber_limits():
    plan, summary = schedule_edd(d.ORDER_ITEMS, d.PRODUCTS, d.FORMS,
                                 d.CHAMBER_CAPACITY, d.PLAN_START)
    per_day, per_type = {}, {}
    for row in plan:
        per_day[row["day"]] = per_day.get(row["day"], 0) + row["forms"]
        ftype = d.PRODUCTS[row["mark"]]["form_type"]
        key = (row["day"], ftype)
        per_type[key] = per_type.get(key, 0) + row["forms"]
    assert max(per_day.values()) <= d.CHAMBER_CAPACITY
    assert all(v <= d.FORMS[k[1]][0] for k, v in per_type.items())
    made = sum(r["qty"] for r in plan)
    assert made == sum(item[3] for item in d.ORDER_ITEMS)
    assert all(s["unplaced"] == 0 for s in summary.values())


def test_edd_earliest_due_first_on_day_one():
    plan, _ = schedule_edd(d.ORDER_ITEMS, d.PRODUCTS, d.FORMS,
                           d.CHAMBER_CAPACITY, d.PLAN_START)
    assert plan[0]["order"] == "З-104" and plan[0]["mark"] == "КС 15.9"


def test_materials_and_deficit():
    need = calc_requirements([("ПК 60.12-8", 10)], d.PRODUCTS, d.RECIPES,
                             d.REBAR_MATERIAL, loss_factor=0.0)
    assert abs(need["Цемент ЦЕМ I 42,5Н"] - 10 * 0.86 * 380) < 1e-6
    assert need[d.REBAR_MATERIAL] == 460.0
    deficits = check_stock(need, {"Цемент ЦЕМ I 42,5Н": 1000.0})
    assert deficits[0][0] in need


def test_strength_scheme_g_accept_and_reject():
    ok = assess_batch([9.8, 10.1, 9.6, 10.4, 9.9], 7.5)
    assert ok["scheme"] == "Г" and abs(ok["R_T"] - 9.6) < 1e-9
    assert ok["accepted"]
    bad = assess_batch([21.4, 20.8, 22.1, 21.0, 20.5, 21.7], 17.5)
    assert not bad["accepted"]
    assert abs(interpolate(VR_TABLE_3, 6) - 6.5) < 1e-9


def test_strength_scheme_v_for_20_values():
    values = [30.0 + (i % 5) * 0.5 for i in range(20)]
    res = assess_batch(values, 25.0)
    assert res["scheme"] == "В" and res["K_T"] == 1.07


def test_warehouse_stack_limits_and_pick():
    stacks = {sid: [] for sid in d.STACKS}
    placed, rest = place_batch(stacks, d.STACKS, "ПК 60.12-8", "P1",
                               date(2026, 12, 2), 10, 8)
    assert rest == 0 and placed[0] == ("A-01", 8)
    assert all(len(s) <= 8 for s in stacks.values())
    picked = pick_units(stacks, "ПК 60.12-8", 3)
    assert len(picked) == 3


def test_ffd_capacity():
    loads, rest = pack_ffd([("X", 2.8)] * 12, [("A", 20.0), ("B", 20.0)])
    assert not rest and all(t["used"] <= t["capacity"] for t in loads)
    assert len(loads) == 2


def test_orders_search():
    ids = sorted(d.ORDERS)
    assert find_order(ids, "З-102") == ids.index("З-102")
    assert find_order(ids, "нет") == -1
    assert sort_orders_by_due(d.ORDERS)[0] == "З-099"
