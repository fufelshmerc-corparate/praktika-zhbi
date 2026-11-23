package ru.mirea.zhbi.exception;

/** Марка изделия не найдена в справочнике или не распознана фабрикой. */
public class UnknownProductException extends ZhbiException {
  private static final long serialVersionUID = 1L;

  /**
   * Создаёт исключение.
   *
   * @param mark марка
   */
  public UnknownProductException(String mark) {
    super("Неизвестная марка изделия: " + mark);
  }
}
