package ru.mirea.zhbi.service;

import java.util.List;
import ru.mirea.zhbi.exception.InsufficientDataException;

/**
 * Статистика серии единичных значений прочности по ГОСТ 18105-2018.
 *
 * @param n число значений
 * @param mean средняя R_m, формула (1)
 * @param stdDev СКО S_m, формула (2)
 * @param variation коэффициент вариации V_m, %, формула (7)
 * @param min минимальное значение
 */
public record SeriesStats(int n, double mean, double stdDev, double variation, double min) {

  /**
   * Считает статистику за один проход по значениям плюс один для СКО.
   *
   * @param values единичные значения, МПа
   * @return статистика
   * @throws InsufficientDataException если значений меньше двух
   */
  public static SeriesStats of(List<Double> values) {
    int n = values.size();
    if (n < 2) {
      throw new InsufficientDataException("нужно не менее двух единичных значений");
    }
    double sum = 0;
    double min = Double.MAX_VALUE;
    for (double v : values) {
      sum += v;
      min = Math.min(min, v);
    }
    double mean = sum / n;
    double sq = 0;
    for (double v : values) {
      sq += (v - mean) * (v - mean);
    }
    double s = Math.sqrt(sq / (n - 1));
    return new SeriesStats(n, mean, s, s / mean * 100.0, min);
  }
}
