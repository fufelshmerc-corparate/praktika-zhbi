package ru.mirea.zhbi.model;

/**
 * Абстрактная единица технологического оборудования (форма, камера ТВО).
 *
 * <p>Поля закрыты (private), доступ к ним только через методы — инкапсуляция.
 */
public abstract class Equipment {
  private final String id;
  private final String line;

  /**
   * Создаёт единицу оборудования.
   *
   * @param id инвентарный номер
   * @param line технологическая линия
   */
  protected Equipment(String id, String line) {
    this.id = id;
    this.line = line;
  }

  /**
   * Сколько форм это оборудование обслуживает за сутки.
   *
   * @return число форм в сутки
   */
  public abstract int formsPerDay();

  public String id() {
    return id;
  }

  public String line() {
    return line;
  }
}
