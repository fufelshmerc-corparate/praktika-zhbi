package ru.mirea.zhbi.model;

import java.time.LocalDate;

/**
 * Позиция заказа (сущность «Позиция заказа»).
 *
 * @param orderId номер заказа
 * @param lineNo номер позиции
 * @param mark марка изделия
 * @param quantity количество, шт
 * @param due срок поставки
 */
public record OrderItem(String orderId, int lineNo, String mark, int quantity, LocalDate due) {
  /**
   * Ключ позиции вида «З-101/1».
   *
   * @return ключ
   */
  public String key() {
    return orderId + "/" + lineNo;
  }
}
