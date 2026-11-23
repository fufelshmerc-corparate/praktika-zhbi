package ru.mirea.zhbi.model;

/** Вид железобетонного изделия (сущность «Вид изделия» логической модели). */
public enum ProductCategory {
  SLAB("Плиты перекрытия", "ГОСТ 9561-2016"),
  FOUNDATION_BLOCK("Фундаментные блоки", "ГОСТ 13579-2018"),
  PILE("Сваи", "ГОСТ 19804-2012"),
  WELL_RING("Кольца колодцев", "ГОСТ 8020-2016"),
  LINTEL("Перемычки", "ГОСТ 948-2016");

  private final String title;
  private final String standard;

  ProductCategory(String title, String standard) {
    this.title = title;
    this.standard = standard;
  }

  /**
   * Название вида.
   *
   * @return название по-русски
   */
  public String title() {
    return title;
  }

  /**
   * Основной нормативный документ на изделия вида.
   *
   * @return обозначение стандарта
   */
  public String standard() {
    return standard;
  }
}
