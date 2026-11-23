package ru.mirea.zhbi.model;

/** Изделие вида {@link ProductCategory#WELL_RING}: подкласс {@link PrecastProduct}. */
public class WellRing extends PrecastProduct {

  /**
   * Создаёт изделие.
   *
   * @param spec характеристики
   */
  public WellRing(ProductSpec spec) {
    super(spec);
  }

  @Override
  public ProductCategory category() {
    return ProductCategory.WELL_RING;
  }

  @Override
  public String storageRule() {
    return "Вертикально, в 2-3 яруса";
  }
}
