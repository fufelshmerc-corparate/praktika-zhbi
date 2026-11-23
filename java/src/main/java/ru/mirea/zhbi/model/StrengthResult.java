package ru.mirea.zhbi.model;

/**
 * Результат оценки прочности партии.
 *
 * @param n число единичных значений
 * @param mean средняя прочность R_m, МПа
 * @param stdDev СКО S_m, МПа
 * @param variation коэффициент вариации V_m, %
 * @param min минимальное единичное значение, МПа
 * @param normStrength нормируемая прочность B_норм, МПа
 * @param scheme схема контроля
 * @param kt коэффициент требуемой прочности K_T или {@code null}
 * @param required требуемая прочность R_T или {@code null}
 * @param accepted партия принимается
 * @param reason пояснение решения
 */
public record StrengthResult(int n, double mean, double stdDev, double variation, double min,
    double normStrength, StrengthScheme scheme, Double kt, Double required, boolean accepted,
    String reason) {
}
