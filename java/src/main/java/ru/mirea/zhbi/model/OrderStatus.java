package ru.mirea.zhbi.model;

/** Статус заказа. */
public enum OrderStatus {
  ACCEPTED("принят"),
  IN_PRODUCTION("в производстве"),
  SHIPPED("отгружен"),
  /** Готов к отгрузке (используется в БД). */
  READY("готов к отгрузке"),
  /** Отменён (используется в БД). */
  CANCELLED("отменён");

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

  /**
   * Статус по русскому названию (значению типа {@code zhbi.order_status} в БД).
   *
   * @param title название
   * @return статус
   * @throws IllegalArgumentException если название неизвестно
   */
  public static OrderStatus fromTitle(String title) {
    for (OrderStatus s : values()) {
      if (s.title.equals(title)) {
        return s;
      }
    }
    throw new IllegalArgumentException("Неизвестный статус заказа: " + title);
  }
}
