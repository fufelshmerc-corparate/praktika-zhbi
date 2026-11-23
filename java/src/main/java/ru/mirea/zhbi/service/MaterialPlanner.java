package ru.mirea.zhbi.service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.SortedMap;
import java.util.TreeMap;
import ru.mirea.zhbi.model.ConcreteClass;
import ru.mirea.zhbi.model.OrderItem;
import ru.mirea.zhbi.model.PrecastProduct;
import ru.mirea.zhbi.repository.ProductRepository;

/** Алгоритм А2: потребность в материалах по рецептурам и проверка остатков. */
public class MaterialPlanner {
  private final ProductRepository products;
  private final Map<ConcreteClass, Map<String, Double>> recipes;
  private final String rebarMaterial;
  private final double lossFactor;

  /**
   * Дефицит материала.
   *
   * @param material материал
   * @param need потребность, кг
   * @param stock остаток, кг
   * @param lack нехватка, кг
   */
  public record Deficit(String material, double need, double stock, double lack) {
  }

  /**
   * Создаёт планировщик материалов.
   *
   * @param products справочник изделий
   * @param recipes класс бетона → (материал → кг на 1 м3)
   * @param rebarMaterial наименование арматурной стали
   * @param lossFactor доля технологических потерь бетонной смеси
   */
  public MaterialPlanner(ProductRepository products,
      Map<ConcreteClass, Map<String, Double>> recipes, String rebarMaterial, double lossFactor) {
    this.products = products;
    this.recipes = recipes;
    this.rebarMaterial = rebarMaterial;
    this.lossFactor = lossFactor;
  }

  /**
   * Суммирует потребность по позициям.
   *
   * @param items позиции
   * @return материал → потребность, кг (по алфавиту, {@link TreeMap})
   */
  public SortedMap<String, Double> requirements(List<OrderItem> items) {
    SortedMap<String, Double> need = new TreeMap<>();
    for (OrderItem item : items) {
      PrecastProduct p = products.require(item.mark());
      double volume = item.quantity() * p.volumeM3() * (1.0 + lossFactor);
      recipes.get(p.concreteClass())
          .forEach((material, perM3) -> need.merge(material, volume * perM3, Double::sum));
      need.merge(rebarMaterial, item.quantity() * p.rebarKg(), Double::sum);
    }
    return need;
  }

  /**
   * Сравнивает потребность с остатками.
   *
   * @param need потребность
   * @param stock остатки
   * @return дефициты по убыванию нехватки
   */
  public List<Deficit> deficits(Map<String, Double> need, Map<String, Double> stock) {
    List<Deficit> result = new ArrayList<>();
    need.forEach((material, amount) -> {
      double have = stock.getOrDefault(material, 0.0);
      if (amount > have) {
        result.add(new Deficit(material, amount, have, amount - have));
      }
    });
    result.sort(Comparator.comparingDouble(Deficit::lack).reversed());
    return result;
  }
}
