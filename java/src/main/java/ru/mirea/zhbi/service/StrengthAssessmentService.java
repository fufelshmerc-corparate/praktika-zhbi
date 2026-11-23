package ru.mirea.zhbi.service;

import java.util.List;
import ru.mirea.zhbi.model.StrengthResult;

/**
 * Алгоритм А3: выбирает подходящую стратегию по числу значений и делегирует
 * ей оценку партии. Новая схема (например, А или Б) добавляется новым классом
 * без изменения этого.
 */
public class StrengthAssessmentService {
  private final List<StrengthEvaluator> strategies;

  /**
   * Создаёт сервис.
   *
   * @param strategies стратегии в порядке приоритета
   */
  public StrengthAssessmentService(List<StrengthEvaluator> strategies) {
    this.strategies = List.copyOf(strategies);
  }

  /**
   * Оценивает партию.
   *
   * @param values единичные значения прочности, МПа
   * @param normStrength нормируемая прочность, МПа
   * @return результат
   */
  public StrengthResult assess(List<Double> values, double normStrength) {
    SeriesStats stats = SeriesStats.of(values);
    for (StrengthEvaluator strategy : strategies) {
      if (strategy.supports(stats.n())) {
        return strategy.evaluate(stats, normStrength);
      }
    }
    throw new IllegalStateException("Нет стратегии для n = " + stats.n());
  }
}
