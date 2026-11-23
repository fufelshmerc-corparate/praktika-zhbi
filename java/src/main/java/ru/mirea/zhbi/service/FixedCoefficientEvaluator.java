package ru.mirea.zhbi.service;

import java.util.Locale;
import ru.mirea.zhbi.model.StrengthScheme;
import ru.mirea.zhbi.util.GostTables;

/**
 * Стратегия для схемы Г ГОСТ 18105-2018: фиксированный K_T = 1,28 (таблица А.3)
 * при V_m ≤ V_r (таблица 3).
 */
public class FixedCoefficientEvaluator extends AbstractStrengthEvaluator {

  @Override
  public boolean supports(int n) {
    return n < 20;
  }

  @Override
  protected StrengthScheme scheme() {
    return StrengthScheme.G;
  }

  @Override
  protected String rejectReason(SeriesStats s) {
    if (s.n() < 3) {
      return "для схемы Г нужно n >= 3";
    }
    double vr = GostTables.interpolate(GostTables.VR_TABLE_3, s.n());
    if (s.variation() > vr) {
      return String.format(Locale.ROOT,
          "V_m = %.1f %% > V_r = %.1f %%: схема Г неприменима, нужны доп. испытания",
          s.variation(), vr);
    }
    return null;
  }

  @Override
  protected double kt(SeriesStats s) {
    return GostTables.KT_SCHEME_G;
  }
}
