package ru.mirea.zhbi.service;

import ru.mirea.zhbi.model.StrengthResult;

/**
 * Стратегия оценки прочности партии (паттерн «Стратегия»): у каждой схемы
 * контроля ГОСТ 18105-2018 своя реализация с одним и тем же методом.
 */
public interface StrengthEvaluator {

  /**
   * Применима ли стратегия к серии из n значений.
   *
   * @param n число единичных значений
   * @return {@code true}, если применима
   */
  boolean supports(int n);

  /**
   * Оценивает партию.
   *
   * @param stats статистика серии
   * @param normStrength нормируемая прочность B_норм, МПа
   * @return результат оценки
   */
  StrengthResult evaluate(SeriesStats stats, double normStrength);
}
