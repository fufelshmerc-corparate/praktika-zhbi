package ru.mirea.zhbi.model;

import java.time.LocalDate;

/**
 * Строка плана формования.
 *
 * @param day дата формования
 * @param item позиция заказа
 * @param forms занято форм
 * @param quantity отформовано, шт
 */
public record PlanRow(LocalDate day, OrderItem item, int forms, int quantity) {
}
