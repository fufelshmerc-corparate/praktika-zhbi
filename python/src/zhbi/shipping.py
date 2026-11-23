"""Алгоритм А5: распределение изделий по машинам (First-Fit Decreasing).

Задача упаковки в контейнеры: изделия сортируются по убыванию массы и
помещаются в первую машину, где хватает остатка грузоподъёмности.
"""


def pack_ffd(units: list[tuple[str, float]],
             vehicles: list[tuple[str, float]]) -> tuple[list[dict],
                                                         list[tuple]]:
    """Распределяет изделия по машинам.

    Args:
        units: изделия (марка, масса, т).
        vehicles: машины (госномер, грузоподъёмность, т) в порядке
            приоритета использования.

    Returns:
        (рейсы [{машина, вместимость, загрузка, изделия}], не вошедшие).
    """
    loads = []
    free_vehicles = list(vehicles)
    rest = []
    for mark, mass in sorted(units, key=lambda u: u[1], reverse=True):
        for load in loads:
            if load["used"] + mass <= load["capacity"] + 1e-9:
                load["used"] += mass
                load["items"].append(mark)
                break
        else:
            fit = next((v for v in free_vehicles if v[1] >= mass), None)
            if fit is None:
                rest.append((mark, mass))
                continue
            free_vehicles.remove(fit)
            loads.append({"vehicle": fit[0], "capacity": fit[1],
                          "used": mass, "items": [mark]})
    return loads, rest
