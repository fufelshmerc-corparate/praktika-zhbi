package ru.mirea.zhbi.model;

/** Схема контроля прочности по ГОСТ 18105-2018 (реализованы В и Г). */
public enum StrengthScheme {
  V("В"),
  G("Г");

  private final String letter;

  StrengthScheme(String letter) {
    this.letter = letter;
  }

  /**
   * Обозначение схемы русской буквой.
   *
   * @return буква схемы
   */
  public String letter() {
    return letter;
  }
}
