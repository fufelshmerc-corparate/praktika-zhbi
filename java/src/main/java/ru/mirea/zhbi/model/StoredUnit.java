package ru.mirea.zhbi.model;

import java.time.LocalDate;

/**
 * Единица готовой продукции в штабеле.
 *
 * @param mark марка
 * @param batchId номер партии
 * @param made дата изготовления
 */
public record StoredUnit(String mark, String batchId, LocalDate made) {
}
