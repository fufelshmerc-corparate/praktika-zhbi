package ru.mirea.zhbi.model;

/** Статус заказа. */
public enum OrderStatus {
  ACCEPTED("принят"),
  IN_PRODUCTION("в производстве"),
  SHIPPED("отгружен");

  private final String title;

  OrderStatus(String title) {
    this.title = title;
  }

  /**
   * Название статуса по-русски.
   *
   * @return название
   */
  public String title() {
    return title;
  }
}
