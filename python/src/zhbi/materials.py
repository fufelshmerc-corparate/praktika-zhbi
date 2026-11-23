"""Алгоритм А2: расчёт потребности в материалах и проверка остатков.

Потребность = объём бетона позиций x норма расхода по рецептуре класса
бетона (с коэффициентом потерь) + расход арматуры на изделие.
"""


def calc_requirements(items: list[tuple], products: dict, recipes: dict,
                      rebar_material: str,
                      loss_factor: float = 0.02) -> dict[str, float]:
    """Суммирует потребность в материалах по позициям.

    Args:
        items: пары (марка, количество штук).
        products: справочник изделий.
        recipes: класс бетона -> {материал: кг на 1 м3}.
        rebar_material: наименование арматурной стали в остатках.
        loss_factor: доля технологических потерь бетонной смеси.

    Returns:
        Словарь материал -> потребность, кг.
    """
    need: dict[str, float] = {}
    for mark, qty in items:
        prod = products[mark]
        volume = qty * prod["volume_m3"] * (1.0 + loss_factor)
        for material, per_m3 in recipes[prod["concrete_class"]].items():
            need[material] = need.get(material, 0.0) + volume * per_m3
        need[rebar_material] = (need.get(rebar_material, 0.0)
                                + qty * prod["rebar_kg"])
    return need


def check_stock(need: dict[str, float],
                stock: dict[str, float]) -> list[tuple[str, float, float,
                                                       float]]:
    """Сравнивает потребность с остатками.

    Returns:
        Список дефицитов (материал, нужно, есть, не хватает),
        отсортированный по убыванию нехватки.
    """
    deficits = []
    for material, amount in need.items():
        have = stock.get(material, 0.0)
        if amount > have:
            deficits.append((material, amount, have, amount - have))
    deficits.sort(key=lambda row: row[3], reverse=True)
    return deficits
