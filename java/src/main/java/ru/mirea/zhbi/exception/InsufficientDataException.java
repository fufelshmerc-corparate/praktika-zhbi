package ru.mirea.zhbi.exception;

/** Недостаточно исходных данных для расчёта (например, мало образцов). */
public class InsufficientDataException extends ZhbiException {
  private static final long serialVersionUID = 1L;

  /**
   * Создаёт исключение.
   *
   * @param message сообщение
   */
  public InsufficientDataException(String message) {
    super(message);
  }
}
