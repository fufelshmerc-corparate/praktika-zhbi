"""Алгоритм А3: оценка прочности бетона партии (упрощённо по ГОСТ 18105-2018).

Реализовано по тексту ГОСТ 18105-2018 (официальная редакция):
  * средняя прочность R_m — формула (1);
  * СКО S_m — формула (2), при n = 2..8 допускается S_m = W / alpha,
    формулы (3)-(4), коэффициент alpha — таблица 2;
  * коэффициент вариации V_m = S_m / R_m * 100 % — формула (7);
  * требуемая прочность R_T = K_T * B_норм — формула (9);
  * K_T: схема В — таблица А.1 (тяжёлый бетон, интерполяция),
    схема Г — таблица А.3 (K_T = 1,28) при V_m <= V_r по таблице 3;
  * приёмка: R_m >= R_T и R_min >= B_норм — п. 7.5.2, условия (11)-(12).
Упрощения: схемы А и Б (по статистике предыдущих партий) не
реализованы; схема В выбирается при n >= 20, иначе схема Г; число
образцов в серии и правила отбора проб не проверяются.
"""

from itertools import pairwise
from math import sqrt

ALPHA = {2: 1.13, 3: 1.69, 4: 2.06, 5: 2.33, 6: 2.53, 7: 2.70, 8: 2.84}
# Таблица А.1, первый столбец: V_m, % -> K_T (до 16 %, далее недопустимо).
KT_TABLE_A1 = [(6, 1.07), (7, 1.08), (8, 1.09), (9, 1.11), (10, 1.14),
               (11, 1.18), (12, 1.23), (13, 1.28), (14, 1.33), (15, 1.38),
               (16, 1.43)]
# Таблица 3: n -> граничный коэффициент вариации V_r, %.
VR_TABLE_3 = [(3, 4.0), (5, 6.0), (8, 7.5), (10, 8.0), (15, 9.0),
              (20, 10.0), (30, 12.0)]
KT_SCHEME_G = 1.28


def interpolate(table: list[tuple[float, float]], x: float) -> float:
    """Линейная интерполяция по упорядоченной таблице (x, y)."""
    if x <= table[0][0]:
        return table[0][1]
    for (x0, y0), (x1, y1) in pairwise(table):
        if x <= x1:
            return y0 + (y1 - y0) * (x - x0) / (x1 - x0)
    return table[-1][1]


def std_dev(values: list[float], use_range: bool = False) -> float:
    """СКО по формуле (2) или по размаху (3) при 2 <= n <= 8."""
    n = len(values)
    mean = sum(values) / n
    if use_range and 2 <= n <= 8:
        return (max(values) - min(values)) / ALPHA[n]
    return sqrt(sum((v - mean) ** 2 for v in values) / (n - 1))


def assess_batch(values: list[float], b_norm: float) -> dict:
    """Оценивает партию по единичным значениям прочности, МПа.

    Args:
        values: единичные значения прочности бетона, МПа (n >= 2).
        b_norm: нормируемая прочность (например, отпускная), МПа.

    Returns:
        Словарь с R_m, S_m, V_m, схемой, K_T, R_T и решением.
    """
    n = len(values)
    if n < 2:
        raise ValueError("нужно не менее двух единичных значений")
    r_m = sum(values) / n
    s_m = std_dev(values)
    v_m = s_m / r_m * 100.0
    result = {"n": n, "R_m": r_m, "S_m": s_m, "V_m": v_m, "R_min":
              min(values), "B_norm": b_norm}
    if n >= 20:
        scheme = "В"
        if v_m > KT_TABLE_A1[-1][0]:
            result.update(scheme=scheme, K_T=None, R_T=None, accepted=False,
                          reason="V_m в области недопустимых значений")
            return result
        k_t = interpolate(KT_TABLE_A1, v_m)
    else:
        scheme = "Г"
        if n < 3:
            result.update(scheme=scheme, K_T=None, R_T=None, accepted=False,
                          reason="для схемы Г нужно n >= 3")
            return result
        v_r = interpolate(VR_TABLE_3, n)
        result["V_r"] = v_r
        if v_m > v_r:
            result.update(scheme=scheme, K_T=None, R_T=None, accepted=False,
                          reason=f"V_m = {v_m:.1f} % > V_r = {v_r:.1f} %: "
                                 "схема Г неприменима, нужны доп. испытания")
            return result
        k_t = KT_SCHEME_G
    r_t = k_t * b_norm
    ok_mean = r_m >= r_t
    ok_min = min(values) >= b_norm
    reason = "партия принимается" if ok_mean and ok_min else (
        "R_m < R_T" if not ok_mean else "R_min < B_норм")
    result.update(scheme=scheme, K_T=k_t, R_T=r_t,
                  accepted=ok_mean and ok_min, reason=reason)
    return result
