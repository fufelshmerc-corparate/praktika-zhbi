package ru.mirea.zhbi.model;

/**
 * Класс бетона по прочности на сжатие (ГОСТ 26633-2015).
 *
 * <p>Перечисление (enum) хранит фиксированный набор значений, каждое со своей
 * нормируемой прочностью.
 */
public enum ConcreteClass {
  B15(15.0),
  B25(25.0);

  private final double strengthMpa;

  ConcreteClass(double strengthMpa) {
    this.strengthMpa = strengthMpa;
  }

  /**
   * Возвращает нормируемую прочность класса.
   *
   * @return прочность, МПа
   */
  public double strengthMpa() {
    return strengthMpa;
  }
}
