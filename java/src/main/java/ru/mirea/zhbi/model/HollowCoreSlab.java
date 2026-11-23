package ru.mirea.zhbi.model;

/** Изделие вида {@link ProductCategory#SLAB}: подкласс {@link PrecastProduct}. */
public class HollowCoreSlab extends PrecastProduct {

  /**
   * Создаёт изделие.
   *
   * @param spec характеристики
   */
  public HollowCoreSlab(ProductSpec spec) {
    super(spec);
  }

  @Override
  public ProductCategory category() {
    return ProductCategory.SLAB;
  }

  @Override
  public String storageRule() {
    return "Плашмя, на подкладках по краям, до 8 рядов";
  }
}
