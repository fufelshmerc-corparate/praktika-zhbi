package ru.mirea.zhbi.model;

/** Изделие вида {@link ProductCategory#PILE}: подкласс {@link PrecastProduct}. */
public class Pile extends PrecastProduct {

  /**
   * Создаёт изделие.
   *
   * @param spec характеристики
   */
  public Pile(ProductSpec spec) {
    super(spec);
  }

  @Override
  public ProductCategory category() {
    return ProductCategory.PILE;
  }

  @Override
  public String storageRule() {
    return "Горизонтально на прокладках у петель, до 6 рядов";
  }
}
