package ru.mirea.zhbi.data;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import ru.mirea.zhbi.model.ConcreteClass;
import ru.mirea.zhbi.model.CuringChamber;
import ru.mirea.zhbi.model.Form;
import ru.mirea.zhbi.model.IncomingBatch;
import ru.mirea.zhbi.model.Order;
import ru.mirea.zhbi.model.OrderItem;
import ru.mirea.zhbi.model.StorageStack;
import ru.mirea.zhbi.model.Vehicle;
import ru.mirea.zhbi.repository.ProductRepository;
import ru.mirea.zhbi.repository.Repository;

/**
 * Источник исходных данных для алгоритмов А1–А5: встроенные демо-данные
 * ({@link InMemoryDataProvider}) или БД PostgreSQL ({@link JdbcDataProvider}).
 */
public interface DataProvider {

  /**
   * Дата начала планирования.
   *
   * @return дата
   */
  LocalDate planStart();

  /**
   * Справочник изделий.
   *
   * @return репозиторий изделий
   */
  ProductRepository products();

  /**
   * Утверждённые рецептуры: класс бетона → материал → кг на 1 м3.
   *
   * @return рецептуры
   */
  Map<ConcreteClass, Map<String, Double>> recipes();

  /**
   * Остатки материалов, кг.
   *
   * @return материал → остаток
   */
  Map<String, Double> materialStock();

  /**
   * Наименование арматурной стали.
   *
   * @return материал
   */
  String rebarMaterial();

  /**
   * Исправные формы.
   *
   * @return формы
   */
  List<Form> forms();

  /**
   * Камеры ТВО.
   *
   * @return камеры
   */
  List<CuringChamber> chambers();

  /**
   * Позиции активных заказов.
   *
   * @return позиции
   */
  List<OrderItem> orderItems();

  /**
   * Заказы.
   *
   * @return репозиторий заказов
   */
  Repository<String, Order> orders();

  /**
   * Серии испытаний отпускной прочности: партия → (марка, значения, МПа).
   *
   * @return серии
   */
  Map<String, Map.Entry<String, List<Double>>> strengthSeries();

  /**
   * Штабели склада ГП (пустые).
   *
   * @return штабели
   */
  List<StorageStack> stacks();

  /**
   * Транспорт.
   *
   * @return машины
   */
  List<Vehicle> vehicles();

  /**
   * Партии для размещения на складе (демо А4).
   *
   * @return партии
   */
  List<IncomingBatch> warehouseBatches();
}
