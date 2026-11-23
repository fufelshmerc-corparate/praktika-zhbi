package ru.mirea.zhbi.model;

import java.util.List;

/**
 * Результат планирования: строки плана и итоги по позициям.
 *
 * @param rows строки плана
 * @param summaries итоги в порядке исходных позиций
 */
public record Schedule(List<PlanRow> rows, List<ItemSummary> summaries) {
}
