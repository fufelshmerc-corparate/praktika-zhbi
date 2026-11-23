package ru.mirea.zhbi.data;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import ru.mirea.zhbi.factory.ProductFactory;
import ru.mirea.zhbi.model.ConcreteClass;
import ru.mirea.zhbi.model.CuringChamber;
import ru.mirea.zhbi.model.Form;
import ru.mirea.zhbi.model.FormType;
import ru.mirea.zhbi.model.IncomingBatch;
import ru.mirea.zhbi.model.Order;
import ru.mirea.zhbi.model.OrderItem;
import ru.mirea.zhbi.model.OrderStatus;
import ru.mirea.zhbi.model.ProductSpec;
import ru.mirea.zhbi.model.StorageStack;
import ru.mirea.zhbi.model.Vehicle;
import ru.mirea.zhbi.repository.InMemoryRepository;
import ru.mirea.zhbi.repository.ProductRepository;
import ru.mirea.zhbi.repository.Repository;

/**
 * Демонстрационные данные завода ЖБИ — те же, что в Python-версии (этап 2).
 *
 * <p>ВНИМАНИЕ: все численные значения условные и служат только для
 * демонстрации алгоритмов.
 */
public final class DemoData {
  /** Дата начала планирования. */
  public static final LocalDate PLAN_START = LocalDate.of(2026, 12, 1);
  /** Арматурная сталь в остатках. */
  public static final String REBAR_MATERIAL = "Арматура А500С";

  private DemoData() {
  }

  /**
   * Справочник изделий; объекты создаются фабрикой.
   *
   * @return репозиторий изделий
   */
  public static ProductRepository products() {
    ProductRepository repo = new ProductRepository();
    List.of(
        new ProductSpec("ПК 60.12-8", "Плита перекрытия пустотная", 0.86, 2.80,
            ConcreteClass.B25, "Ф-ПК60", 46.0, 70, 1, 8),
        new ProductSpec("ФБС 24.4.6-Т", "Блок фундаментный стеновой", 0.54, 1.30,
            ConcreteClass.B15, "Ф-ФБС24", 1.5, 50, 0, 4),
        new ProductSpec("С 90.30-8", "Свая забивная сплошная", 0.81, 2.03,
            ConcreteClass.B25, "Ф-С90", 68.0, 70, 2, 6),
        new ProductSpec("КС 15.9", "Кольцо стеновое колодца", 0.38, 0.95,
            ConcreteClass.B15, "Ф-КС15", 12.0, 50, 0, 3),
        new ProductSpec("2ПБ 19-3", "Перемычка брусковая", 0.033, 0.081,
            ConcreteClass.B15, "Ф-ПБ19", 2.1, 70, 0, 20))
        .forEach(spec -> repo.save(ProductFactory.create(spec)));
    return repo;
  }

  /**
   * Рецептуры на 1 м3 бетонной смеси, кг.
   *
   * @return класс бетона → (материал → кг)
   */
  public static Map<ConcreteClass, Map<String, Double>> recipes() {
    return Map.of(
        ConcreteClass.B15, Map.of("Цемент ЦЕМ I 42,5Н", 290.0, "Песок", 780.0,
            "Щебень 5-20", 1120.0, "Вода", 180.0, "Пластификатор", 2.3),
        ConcreteClass.B25, Map.of("Цемент ЦЕМ I 42,5Н", 380.0, "Песок", 700.0,
            "Щебень 5-20", 1100.0, "Вода", 175.0, "Пластификатор", 3.8));
  }

  /**
   * Остатки материалов, кг.
   *
   * @return материал → остаток
   */
  public static Map<String, Double> materialStock() {
    return Map.of("Цемент ЦЕМ I 42,5Н", 30_000.0, "Песок", 90_000.0, "Щебень 5-20", 120_000.0,
        "Вода", 50_000.0, "Пластификатор", 250.0, REBAR_MATERIAL, 3_500.0);
  }

  /**
   * Парк форм: (тип, число форм) — Ф-ПК60 6×1, Ф-ФБС24 4×2, Ф-С90 2×4,
   * Ф-КС15 3×1, Ф-ПБ19 2×10 мест.
   *
   * @return список форм
   */
  public static List<Form> forms() {
    Object[][] park = {{"Ф-ПК60", 6, 1}, {"Ф-ФБС24", 4, 2}, {"Ф-С90", 2, 4},
        {"Ф-КС15", 3, 1}, {"Ф-ПБ19", 2, 10}};
    List<Form> forms = new ArrayList<>();
    for (Object[] row : park) {
      FormType type = new FormType((String) row[0], (Integer) row[2]);
      for (int i = 1; i <= (Integer) row[1]; i++) {
        forms.add(new Form(String.format("%s-%02d", type.code(), i), "Линия 1", type));
      }
    }
    return forms;
  }

  /**
   * Камеры ТВО: 3 камеры по 6 форм.
   *
   * @return список камер
   */
  public static List<CuringChamber> chambers() {
    return List.of(new CuringChamber("ТВО-1", "Линия 1", 6),
        new CuringChamber("ТВО-2", "Линия 1", 6), new CuringChamber("ТВО-3", "Линия 1", 6));
  }

  /**
   * Позиции заказов.
   *
   * @return позиции
   */
  public static List<OrderItem> orderItems() {
    return List.of(
        new OrderItem("З-101", 1, "ПК 60.12-8", 18, LocalDate.of(2026, 12, 7)),
        new OrderItem("З-101", 2, "2ПБ 19-3", 60, LocalDate.of(2026, 12, 7)),
        new OrderItem("З-102", 1, "ФБС 24.4.6-Т", 40, LocalDate.of(2026, 12, 5)),
        new OrderItem("З-103", 1, "С 90.30-8", 24, LocalDate.of(2026, 12, 6)),
        new OrderItem("З-104", 1, "КС 15.9", 9, LocalDate.of(2026, 12, 3)),
        new OrderItem("З-104", 2, "ПК 60.12-8", 6, LocalDate.of(2026, 12, 4)));
  }

  /**
   * Заказы.
   *
   * @return репозиторий заказов
   */
  public static Repository<String, Order> orders() {
    Repository<String, Order> repo = new InMemoryRepository<>(Order::id);
    repo.save(new Order("З-101", "ООО «СтройМонтаж»", LocalDate.of(2026, 12, 7),
        OrderStatus.ACCEPTED));
    repo.save(new Order("З-102", "АО «ФундаментПроект»", LocalDate.of(2026, 12, 5),
        OrderStatus.IN_PRODUCTION));
    repo.save(new Order("З-103", "ООО «СвайСтрой»", LocalDate.of(2026, 12, 6),
        OrderStatus.ACCEPTED));
    repo.save(new Order("З-104", "МУП «Водоканал»", LocalDate.of(2026, 12, 3),
        OrderStatus.IN_PRODUCTION));
    repo.save(new Order("З-099", "ООО «СтройМонтаж»", LocalDate.of(2026, 11, 28),
        OrderStatus.SHIPPED));
    return repo;
  }

  /**
   * Серии испытаний: партия → (марка, значения прочности, МПа).
   *
   * @return серии в порядке партий
   */
  public static Map<String, Map.Entry<String, List<Double>>> strengthSeries() {
    Map<String, Map.Entry<String, List<Double>>> m = new LinkedHashMap<>();
    m.put("П-2611-01", Map.entry("ПК 60.12-8", List.of(21.4, 20.8, 22.1, 21.0, 20.5, 21.7)));
    m.put("П-2611-02", Map.entry("С 90.30-8", List.of(18.9, 19.6, 17.2, 20.4, 18.1, 16.9)));
    m.put("П-2611-03", Map.entry("ФБС 24.4.6-Т", List.of(9.8, 10.1, 9.6, 10.4, 9.9)));
    return m;
  }

  /**
   * Штабели склада ГП.
   *
   * @return новые пустые штабели
   */
  public static List<StorageStack> stacks() {
    return List.of(new StorageStack("A-01", "A", "ПК 60.12-8"),
        new StorageStack("A-02", "A", "ПК 60.12-8"), new StorageStack("B-01", "B", "ФБС 24.4.6-Т"),
        new StorageStack("B-02", "B", null), new StorageStack("C-01", "C", "С 90.30-8"),
        new StorageStack("C-02", "C", null));
  }

  /**
   * Машины.
   *
   * @return машины в порядке приоритета
   */
  public static List<Vehicle> vehicles() {
    return List.of(new Vehicle("А123ВС77", 20.0), new Vehicle("К456МН77", 20.0),
        new Vehicle("Е789ОР50", 10.0));
  }

  /**
   * Партии, поступающие на склад ГП в демо А4.
   *
   * @return партии в порядке поступления
   */
  public static List<IncomingBatch> warehouseBatches() {
    return List.of(new IncomingBatch("ПК 60.12-8", "П-2611-01", LocalDate.of(2026, 12, 2), 10),
        new IncomingBatch("ПК 60.12-8", "П-2612-04", LocalDate.of(2026, 12, 4), 9),
        new IncomingBatch("ФБС 24.4.6-Т", "П-2611-03", LocalDate.of(2026, 12, 2), 6));
  }
}
