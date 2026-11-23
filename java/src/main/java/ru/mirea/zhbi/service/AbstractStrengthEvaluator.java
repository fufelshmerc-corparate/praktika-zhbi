package ru.mirea.zhbi.service;

import ru.mirea.zhbi.model.StrengthResult;
import ru.mirea.zhbi.model.StrengthScheme;

/**
 * Общая часть стратегий: расчёт R_T = K_T · B_норм (9) и проверка условий
 * приёмки (11)–(12). Подклассы определяют только схему и K_T
 * (паттерн «Шаблонный метод»).
 */
public abstract class AbstractStrengthEvaluator implements StrengthEvaluator {

  /**
   * Схема контроля.
   *
   * @return схема
   */
  protected abstract StrengthScheme scheme();

  /**
   * Возвращает отказ, если схема к серии неприменима, иначе {@code null}.
   *
   * @param stats статистика серии
   * @return текст причины отказа или {@code null}
   */
  protected abstract String rejectReason(SeriesStats stats);

  /**
   * Коэффициент требуемой прочности K_T.
   *
   * @param stats статистика серии
   * @return K_T
   */
  protected abstract double kt(SeriesStats stats);

  @Override
  public final StrengthResult evaluate(SeriesStats s, double normStrength) {
    String reject = rejectReason(s);
    if (reject != null) {
      return new StrengthResult(s.n(), s.mean(), s.stdDev(), s.variation(), s.min(),
          normStrength, scheme(), null, null, false, reject);
    }
    double kt = kt(s);
    double required = kt * normStrength;
    boolean okMean = s.mean() >= required;
    boolean okMin = s.min() >= normStrength;
    String reason = okMean && okMin ? "партия принимается"
        : !okMean ? "R_m < R_T" : "R_min < B_норм";
    return new StrengthResult(s.n(), s.mean(), s.stdDev(), s.variation(), s.min(),
        normStrength, scheme(), kt, required, okMean && okMin, reason);
  }
}
