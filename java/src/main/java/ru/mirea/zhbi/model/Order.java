package ru.mirea.zhbi.model;

import java.time.LocalDate;

/**
 * Заказ (сущность «Заказ»).
 *
 * @param id номер заказа
 * @param customer заказчик
 * @param due срок поставки
 * @param status статус
 */
public record Order(String id, String customer, LocalDate due, OrderStatus status) {
}
