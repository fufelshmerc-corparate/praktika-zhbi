package ru.mirea.zhbi.model;

import java.time.LocalDate;

/**
 * Партия, поступающая на склад готовой продукции.
 *
 * @param mark марка изделия
 * @param batchId номер партии
 * @param made дата изготовления
 * @param quantity количество, шт
 */
public record IncomingBatch(String mark, String batchId, LocalDate made, int quantity) {
}
