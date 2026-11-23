package ru.mirea.zhbi.repository;

import ru.mirea.zhbi.exception.UnknownProductException;
import ru.mirea.zhbi.model.PrecastProduct;

/** Справочник изделий с ключом «марка». */
public class ProductRepository extends InMemoryRepository<String, PrecastProduct> {

  /** Создаёт пустой справочник. */
  public ProductRepository() {
    super(PrecastProduct::mark);
  }

  /**
   * Возвращает изделие по марке или бросает исключение.
   *
   * @param mark марка
   * @return изделие
   * @throws UnknownProductException если марки нет в справочнике
   */
  public PrecastProduct require(String mark) {
    return findById(mark).orElseThrow(() -> new UnknownProductException(mark));
  }
}
