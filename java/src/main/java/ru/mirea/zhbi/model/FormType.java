package ru.mirea.zhbi.model;

/**
 * Тип формы (сущность «Тип формы»).
 *
 * @param code обозначение типа
 * @param places сколько изделий формуется в одной форме
 */
public record FormType(String code, int places) {
  /**
   * Проверка аргументов в компактном конструкторе record.
   *
   * @throws IllegalArgumentException если число мест не положительно
   */
  public FormType {
    if (places <= 0) {
      throw new IllegalArgumentException("Число мест в форме должно быть > 0");
    }
  }
}
