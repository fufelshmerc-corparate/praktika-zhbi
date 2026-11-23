package ru.mirea.zhbi.factory;

import ru.mirea.zhbi.exception.UnknownProductException;
import ru.mirea.zhbi.model.FoundationBlock;
import ru.mirea.zhbi.model.HollowCoreSlab;
import ru.mirea.zhbi.model.Lintel;
import ru.mirea.zhbi.model.Pile;
import ru.mirea.zhbi.model.PrecastProduct;
import ru.mirea.zhbi.model.ProductSpec;
import ru.mirea.zhbi.model.WellRing;

/**
 * Фабрика изделий (паттерн «Фабрика»): по марке решает, объект какого
 * подкласса создать. Вызывающему коду не нужно знать все подклассы.
 */
public final class ProductFactory {

  private ProductFactory() {
  }

  /**
   * Создаёт изделие нужного подкласса по буквенному индексу марки.
   *
   * @param spec характеристики изделия
   * @return изделие
   * @throws UnknownProductException если индекс марки не распознан
   */
  public static PrecastProduct create(ProductSpec spec) {
    String prefix = spec.mark().split(" ")[0].replaceAll("\\d", "");
    return switch (prefix) {
      case "ПК" -> new HollowCoreSlab(spec);
      case "ФБС" -> new FoundationBlock(spec);
      case "С" -> new Pile(spec);
      case "КС" -> new WellRing(spec);
      case "ПБ" -> new Lintel(spec);
      default -> throw new UnknownProductException(spec.mark());
    };
  }
}
