"""Модульные тесты: граничные значения и негативные сценарии алгоритмов А1–А5."""

import sys
from datetime import date
from pathlib import Path

import pytest

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "src"))

from zhbi import demo_data as d  # noqa: E402
from zhbi.materials import calc_requirements, check_stock  # noqa: E402
from zhbi.orders import filter_by_status, find_order  # noqa: E402
from zhbi.scheduling import schedule_edd  # noqa: E402
from zhbi.shipping import pack_ffd  # noqa: E402
from zhbi.strength import (KT_TABLE_A1, VR_TABLE_3, assess_batch,  # noqa: E402
                           interpolate, std_dev)
from zhbi.warehouse import pick_units, place_batch  # noqa: E402

START = date(2026, 12, 1)


# ---------- А1 ----------
def test_a1_empty_order_list_gives_empty_plan():
    plan, summary = schedule_edd([], d.PRODUCTS, d.FORMS, 18, START)
    assert plan == [] and summary == {}


def test_a1_exact_form_capacity_in_one_day():
    # 6 форм Ф-ПК60 по 1 месту: ровно 6 плит за сутки, готово через 1+1 сут.
    items = [("З-1", 1, "ПК 60.12-8", 6, date(2026, 12, 3))]
    plan, summary = schedule_edd(items, d.PRODUCTS, d.FORMS, 18, START)
    assert len(plan) == 1 and plan[0]["forms"] == 6
    assert summary[("З-1", 1)]["ready"] == date(2026, 12, 3)
    assert summary[("З-1", 1)]["late_days"] == 0


def test_a1_one_more_unit_needs_second_day():
    items = [("З-1", 1, "ПК 60.12-8", 7, date(2026, 12, 3))]
    plan, summary = schedule_edd(items, d.PRODUCTS, d.FORMS, 18, START)
    assert [r["qty"] for r in plan] == [6, 1]
    assert summary[("З-1", 1)]["late_days"] == 1


def test_a1_horizon_exceeded_leaves_unplaced():
    items = [("З-1", 1, "С 90.30-8", 100, date(2026, 12, 3))]
    _, summary = schedule_edd(items, d.PRODUCTS, d.FORMS, 18, START,
                              horizon_days=3)
    s = summary[("З-1", 1)]
    assert s["unplaced"] == 100 - 3 * 2 * 4 and s["ready"] is None


def test_a1_chamber_capacity_is_binding():
    items = [("З-1", 1, "2ПБ 19-3", 20, date(2026, 12, 9))]
    plan, _ = schedule_edd(items, d.PRODUCTS, d.FORMS, 1, START)
    assert all(r["forms"] <= 1 for r in plan) and len(plan) == 2


def test_a1_unknown_mark_raises():
    with pytest.raises(KeyError):
        schedule_edd([("З-1", 1, "XX 1", 1, START)], d.PRODUCTS, d.FORMS, 18,
                     START)


# ---------- А2 ----------
def test_a2_empty_items_no_need():
    assert not calc_requirements([], d.PRODUCTS, d.RECIPES, d.REBAR_MATERIAL)


def test_a2_stock_exactly_equal_is_not_deficit():
    assert not check_stock({"Песок": 100.0}, {"Песок": 100.0})


def test_a2_missing_material_is_full_deficit():
    deficits = check_stock({"Песок": 100.0}, {})
    assert deficits == [("Песок", 100.0, 0.0, 100.0)]


# ---------- А3 ----------
def test_a3_single_value_rejected_with_error():
    with pytest.raises(ValueError):
        assess_batch([20.0], 17.5)


def test_a3_two_values_scheme_g_needs_three():
    res = assess_batch([20.0, 21.0], 17.5)
    assert res["scheme"] == "Г" and not res["accepted"]


def test_a3_boundary_19_and_20_values():
    v19 = [30.0 + (i % 5) * 0.5 for i in range(19)]
    v20 = v19 + [30.0]
    assert assess_batch(v19, 25.0)["scheme"] == "Г"
    assert assess_batch(v20, 25.0)["scheme"] == "В"


def test_a3_scheme_v_inadmissible_variation():
    values = [10.0, 30.0] * 10
    res = assess_batch(values, 15.0)
    assert res["scheme"] == "В" and res["K_T"] is None and not res["accepted"]


def test_a3_min_below_norm_rejects():
    res = assess_batch([20.0, 20.2, 20.4, 17.4, 20.1, 20.3], 17.5)
    assert not res["accepted"]


def test_a3_interpolation_bounds():
    assert interpolate(KT_TABLE_A1, 1.0) == KT_TABLE_A1[0][1]
    assert interpolate(KT_TABLE_A1, 99.0) == KT_TABLE_A1[-1][1]
    assert interpolate(VR_TABLE_3, 4) == pytest.approx(5.0)


def test_a3_std_dev_by_range():
    assert std_dev([10.0, 12.0], use_range=True) == pytest.approx(2 / 1.13)


# ---------- А4 ----------
def _stacks():
    return {sid: [] for sid in d.STACKS}


def test_a4_zero_quantity_places_nothing():
    placed, rest = place_batch(_stacks(), d.STACKS, "ПК 60.12-8", "P", START,
                               0, 8)
    assert placed == [] and rest == 0


def test_a4_negative_quantity_rejected():
    with pytest.raises(ValueError):
        place_batch(_stacks(), d.STACKS, "ПК 60.12-8", "P", START, -3, 8)


def test_a4_stack_over_new_limit_gets_no_units():
    # Штабель B-02 (универсальный) уже содержит 8 плит; лимит партии — 4.
    stacks = _stacks()
    stacks["B-02"] = [("ПК 60.12-8", "P0", START)] * 8
    stacks["A-01"] = [("ПК 60.12-8", "P0", START)] * 8
    stacks["A-02"] = [("ПК 60.12-8", "P0", START)] * 8
    placed, rest = place_batch(stacks, d.STACKS, "ПК 60.12-8", "P1", START,
                               2, 4)
    assert all(q > 0 for _, q in placed)
    assert rest + sum(q for _, q in placed) == 2
    assert len(stacks["B-02"]) == 8


def test_a4_overflow_returns_rest():
    placed, rest = place_batch(_stacks(), d.STACKS, "С 90.30-8", "P", START,
                               20, 6)
    # штабели перебираются по номеру: B-02 (универсальный) раньше C-01
    assert placed == [("B-02", 6), ("C-01", 6), ("C-02", 6)] and rest == 2


def test_a4_pick_more_than_available():
    stacks = _stacks()
    place_batch(stacks, d.STACKS, "КС 15.9", "P", START, 2, 3)
    assert len(pick_units(stacks, "КС 15.9", 5)) == 2
    assert pick_units(stacks, "КС 15.9", 1) == []


# ---------- А5 ----------
def test_a5_unit_heavier_than_any_vehicle():
    loads, rest = pack_ffd([("X", 25.0)], [("A", 20.0)])
    assert loads == [] and rest == [("X", 25.0)]


def test_a5_exact_fill_with_float_masses():
    loads, rest = pack_ffd([("Y", 0.1)] * 200, [("A", 20.0)])
    assert not rest and len(loads[0]["items"]) == 200


def test_a5_no_vehicles():
    loads, rest = pack_ffd([("X", 1.0)], [])
    assert loads == [] and len(rest) == 1


# ---------- Заказы ----------
def test_orders_find_in_empty_and_edges():
    assert find_order([], "З-1") == -1
    ids = ["З-099", "З-101", "З-104"]
    assert find_order(ids, "З-099") == 0 and find_order(ids, "З-104") == 2
    assert find_order(ids, "З-100") == -1


def test_orders_filter_empty_set():
    assert not filter_by_status(d.ORDERS, set())
