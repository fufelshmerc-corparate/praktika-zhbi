"""Алгоритм А1: календарное планирование формования по срокам (EDD).

Жадный алгоритм «самый ранний срок — первым» (Earliest Due Date) с
ограничениями по числу форм каждого типа и вместимости камер ТВО.
Используются очередь с приоритетом (heapq), словари и списки.
"""

import heapq
from datetime import date, timedelta
from math import ceil


def schedule_edd(order_items: list[tuple], products: dict, forms: dict,
                 chamber_capacity: int, start: date,
                 horizon_days: int = 30) -> tuple[list[dict], dict]:
    """Строит посуточный план формования.

    Args:
        order_items: позиции (заказ, № позиции, марка, количество, срок).
        products: справочник изделий (марка -> характеристики).
        forms: тип формы -> (число форм, мест в форме).
        chamber_capacity: сколько форм помещается в камеры ТВО за сутки.
        start: дата начала планирования.
        horizon_days: горизонт планирования, сутки.

    Returns:
        (план, итоги): план — список строк {день, заказ, позиция, марка,
        форм, штук}; итоги — словарь (заказ, позиция) -> {срок, готово,
        опоздание_дн, не_размещено}.
    """
    heap = []
    for order_id, line_no, mark, qty, due in order_items:
        heapq.heappush(heap, (due, order_id, line_no, mark, qty))
    plan = []
    last_day = {}
    day = 0
    while heap and day < horizon_days:
        forms_free = {ftype: cnt for ftype, (cnt, _) in forms.items()}
        chamber_free = chamber_capacity
        postponed = []
        while heap:
            due, order_id, line_no, mark, rest = heapq.heappop(heap)
            ftype = products[mark]["form_type"]
            places = forms[ftype][1]
            need_forms = ceil(rest / places)
            use = min(need_forms, forms_free[ftype], chamber_free)
            if use > 0:
                made = min(rest, use * places)
                forms_free[ftype] -= use
                chamber_free -= use
                rest -= made
                plan.append({"day": start + timedelta(days=day),
                             "order": order_id, "line": line_no,
                             "mark": mark, "forms": use, "qty": made})
                last_day[(order_id, line_no)] = day
            if rest > 0:
                postponed.append((due, order_id, line_no, mark, rest))
        for item in postponed:
            heapq.heappush(heap, item)
        day += 1
    summary = {}
    unplaced = {(o, ln): r for _, o, ln, _, r in heap}
    for order_id, line_no, mark, _, due in order_items:
        key = (order_id, line_no)
        if key in last_day and key not in unplaced:
            # +1 сутки на ТВО, затем выдержка до отпускной прочности.
            ready = start + timedelta(
                days=last_day[key] + 1 + products[mark]["release_days"])
            late = max(0, (ready - due).days)
        else:
            ready, late = None, None
        summary[key] = {"mark": mark, "due": due, "ready": ready,
                        "late_days": late,
                        "unplaced": unplaced.get(key, 0)}
    return plan, summary
