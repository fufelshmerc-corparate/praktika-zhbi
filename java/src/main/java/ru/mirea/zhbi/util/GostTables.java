package ru.mirea.zhbi.util;

import java.util.Collections;
import java.util.Map;
import java.util.NavigableMap;
import java.util.TreeMap;

/**
 * Таблицы ГОСТ 18105-2018 и линейная интерполяция по ним.
 *
 * <p>Таблицы хранятся в {@link TreeMap} — упорядоченном словаре на основе
 * красно-чёрного дерева: методы {@code floorEntry}/{@code ceilingEntry}
 * находят соседние узлы интерполяции за O(log n).
 */
public final class GostTables {
  /** Таблица А.1 (все виды бетонов, кроме плотных силикатных и ячеистых): V_m, % → K_T. */
  public static final NavigableMap<Double, Double> KT_TABLE_A1 = table(
      6, 1.07, 7, 1.08, 8, 1.09, 9, 1.11, 10, 1.14, 11, 1.18, 12, 1.23, 13, 1.28, 14, 1.33,
      15, 1.38, 16, 1.43);
  /** Таблица 3: число единичных значений n → граничный коэффициент вариации V_r, %. */
  public static final NavigableMap<Double, Double> VR_TABLE_3 = table(
      3, 4.0, 5, 6.0, 8, 7.5, 10, 8.0, 15, 9.0, 20, 10.0, 30, 12.0);
  /** Таблица А.3: K_T для схемы Г. */
  public static final double KT_SCHEME_G = 1.28;
  /** Таблица 2: коэффициент α для оценки СКО по размаху. */
  public static final Map<Integer, Double> ALPHA = Map.of(
      2, 1.13, 3, 1.69, 4, 2.06, 5, 2.33, 6, 2.53, 7, 2.70, 8, 2.84);

  private GostTables() {
  }

  private static NavigableMap<Double, Double> table(double... pairs) {
    NavigableMap<Double, Double> map = new TreeMap<>();
    for (int i = 0; i < pairs.length; i += 2) {
      map.put(pairs[i], pairs[i + 1]);
    }
    return Collections.unmodifiableNavigableMap(map);
  }

  /**
   * Линейная интерполяция; за пределами таблицы — крайнее значение.
   *
   * @param table таблица x → y
   * @param x аргумент
   * @return значение y
   */
  public static double interpolate(NavigableMap<Double, Double> table, double x) {
    Map.Entry<Double, Double> lo = table.floorEntry(x);
    Map.Entry<Double, Double> hi = table.ceilingEntry(x);
    if (lo == null) {
      return hi.getValue();
    }
    if (hi == null || lo.getKey().equals(hi.getKey())) {
      return lo.getValue();
    }
    double t = (x - lo.getKey()) / (hi.getKey() - lo.getKey());
    return lo.getValue() + (hi.getValue() - lo.getValue()) * t;
  }
}
