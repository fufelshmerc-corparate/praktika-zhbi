package ru.mirea.zhbi.model;

import java.time.LocalDate;

/**
 * Итог планирования по позиции.
 *
 * @param item позиция
 * @param ready дата готовности или {@code null}, если не размещена в горизонте
 * @param lateDays опоздание, сут, или {@code null}
 * @param unplaced не размещено, шт
 */
public record ItemSummary(OrderItem item, LocalDate ready, Integer lateDays, int unplaced) {
}
