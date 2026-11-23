package ru.mirea.zhbi.model;

/** Изделие вида {@link ProductCategory#FOUNDATION_BLOCK}: подкласс {@link PrecastProduct}. */
public class FoundationBlock extends PrecastProduct {

  /**
   * Создаёт изделие.
   *
   * @param spec характеристики
   */
  public FoundationBlock(ProductSpec spec) {
    super(spec);
  }

  @Override
  public ProductCategory category() {
    return ProductCategory.FOUNDATION_BLOCK;
  }

  @Override
  public String storageRule() {
    return "Рядами с прокладками, до 4 рядов";
  }
}
