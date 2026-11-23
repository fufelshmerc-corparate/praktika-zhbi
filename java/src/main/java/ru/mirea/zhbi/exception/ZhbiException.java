package ru.mirea.zhbi.exception;

/**
 * Базовое исключение предметной области.
 *
 * <p>Непроверяемое (наследник {@link RuntimeException}): его не обязательно
 * объявлять в {@code throws}, но можно перехватить одним {@code catch}.
 */
public class ZhbiException extends RuntimeException {
  private static final long serialVersionUID = 1L;

  /**
   * Создаёт исключение.
   *
   * @param message сообщение
   */
  public ZhbiException(String message) {
    super(message);
  }
}
