package ru.mirea.zhbi.service;

import ru.mirea.zhbi.model.StrengthScheme;
import ru.mirea.zhbi.util.GostTables;

/**
 * Стратегия для схемы В ГОСТ 18105-2018: K_T по таблице А.1 по коэффициенту
 * вариации текущей партии (n ≥ 20).
 */
public class BatchVariationEvaluator extends AbstractStrengthEvaluator {

  @Override
  public boolean supports(int n) {
    return n >= 20;
  }

  @Override
  protected StrengthScheme scheme() {
    return StrengthScheme.V;
  }

  @Override
  protected String rejectReason(SeriesStats s) {
    return s.variation() > GostTables.KT_TABLE_A1.lastKey()
        ? "V_m в области недопустимых значений" : null;
  }

  @Override
  protected double kt(SeriesStats s) {
    return GostTables.interpolate(GostTables.KT_TABLE_A1, s.variation());
  }
}
