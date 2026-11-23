package ru.mirea.zhbi.model;

/** Изделие вида {@link ProductCategory#LINTEL}: подкласс {@link PrecastProduct}. */
public class Lintel extends PrecastProduct {

  /**
   * Создаёт изделие.
   *
   * @param spec характеристики
   */
  public Lintel(ProductSpec spec) {
    super(spec);
  }

  @Override
  public ProductCategory category() {
    return ProductCategory.LINTEL;
  }

  @Override
  public String storageRule() {
    return "Пакетами на поддонах";
  }
}
