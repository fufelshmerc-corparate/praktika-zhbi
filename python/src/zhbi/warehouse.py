"""Алгоритм А4: размещение партий на складе ГП и отбор изделий.

Штабель моделируется стеком (list: append/pop — верх штабеля).
Размещение — first-fit по штабелям той же марки (или свободным
универсальным) с ограничением высоты. Отбор — жадный: каждый раз
снимается верхнее изделие штабеля с самой ранней датой изготовления
наверху (очередь с приоритетом), что приближает FIFO без перекладок.
"""

import heapq
from datetime import date


def place_batch(stacks: dict[str, list], stack_rules: dict, mark: str,
                batch_id: str, made: date, qty: int,
                max_stack: int) -> tuple[list[tuple[str, int]], int]:
    """Размещает qty изделий партии по штабелям (first-fit).

    Args:
        stacks: штабель -> стек единиц (марка, партия, дата).
        stack_rules: штабель -> (зона, допустимая марка или None).
        mark, batch_id, made: марка, партия, дата изготовления.
        qty: количество изделий.
        max_stack: предельное число изделий в штабеле для марки.

    Returns:
        (размещение [(штабель, штук)], не размещено штук).

    Raises:
        ValueError: если qty < 0 или max_stack <= 0.
    """
    if qty < 0 or max_stack <= 0:
        raise ValueError("qty >= 0 и max_stack > 0")
    placed = []
    for stack_id in sorted(stacks):
        if qty == 0:
            break
        allowed = stack_rules[stack_id][1]
        stack = stacks[stack_id]
        same_mark = all(unit[0] == mark for unit in stack)
        if (allowed not in (None, mark)) or not same_mark:
            continue
        free = max(0, max_stack - len(stack))
        put = min(free, qty)
        for _ in range(put):
            stack.append((mark, batch_id, made))
        if put:
            placed.append((stack_id, put))
            qty -= put
    return placed, qty


def pick_units(stacks: dict[str, list], mark: str,
               qty: int) -> list[tuple[str, str, date]]:
    """Отбирает qty изделий марки, снимая верхние единицы штабелей.

    Returns:
        Список отобранных единиц (штабель, партия, дата).
    """
    heap = [(stack[-1][2], sid) for sid, stack in stacks.items()
            if stack and stack[-1][0] == mark]
    heapq.heapify(heap)
    picked = []
    while heap and len(picked) < qty:
        _, sid = heapq.heappop(heap)
        unit = stacks[sid].pop()
        picked.append((sid, unit[1], unit[2]))
        if stacks[sid] and stacks[sid][-1][0] == mark:
            heapq.heappush(heap, (stacks[sid][-1][2], sid))
    return picked
