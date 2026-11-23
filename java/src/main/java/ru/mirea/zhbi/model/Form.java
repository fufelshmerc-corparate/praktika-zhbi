package ru.mirea.zhbi.model;

/** Металлическая форма для формования изделий (сущность «Форма»). */
public class Form extends Equipment {
  private final FormType type;

  /**
   * Создаёт форму.
   *
   * @param id инвентарный номер
   * @param line технологическая линия
   * @param type тип формы
   */
  public Form(String id, String line, FormType type) {
    super(id, line);
    this.type = type;
  }

  /** Форма делает один оборот в сутки: формование, затем ТВО. */
  @Override
  public int formsPerDay() {
    return 1;
  }

  public FormType type() {
    return type;
  }
}
