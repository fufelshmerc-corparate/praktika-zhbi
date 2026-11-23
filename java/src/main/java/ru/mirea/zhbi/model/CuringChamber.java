package ru.mirea.zhbi.model;

/** Камера тепловлажностной обработки (сущность «Камера ТВО»). */
public class CuringChamber extends Equipment {
  private final int capacityForms;

  /**
   * Создаёт камеру.
   *
   * @param id номер камеры
   * @param line технологическая линия
   * @param capacityForms вместимость, форм за цикл (цикл = сутки)
   */
  public CuringChamber(String id, String line, int capacityForms) {
    super(id, line);
    this.capacityForms = capacityForms;
  }

  @Override
  public int formsPerDay() {
    return capacityForms;
  }
}
