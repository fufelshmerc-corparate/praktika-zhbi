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

/** Встроенные демо-данные (те же, что в Python). */
public class InMemoryDataProvider implements DataProvider {

  @Override
  public LocalDate planStart() {
    return DemoData.PLAN_START;
  }

  @Override
  public ProductRepository products() {
    return DemoData.products();
  }

  @Override
  public Map<ConcreteClass, Map<String, Double>> recipes() {
    return DemoData.recipes();
  }

  @Override
  public Map<String, Double> materialStock() {
    return DemoData.materialStock();
  }

  @Override
  public String rebarMaterial() {
    return DemoData.REBAR_MATERIAL;
  }

  @Override
  public List<Form> forms() {
    return DemoData.forms();
  }

  @Override
  public List<CuringChamber> chambers() {
    return DemoData.chambers();
  }

  @Override
  public List<OrderItem> orderItems() {
    return DemoData.orderItems();
  }

  @Override
  public Repository<String, Order> orders() {
    return DemoData.orders();
  }

  @Override
  public Map<String, Map.Entry<String, List<Double>>> strengthSeries() {
    return DemoData.strengthSeries();
  }

  @Override
  public List<StorageStack> stacks() {
    return DemoData.stacks();
  }

  @Override
  public List<Vehicle> vehicles() {
    return DemoData.vehicles();
  }

  @Override
  public List<IncomingBatch> warehouseBatches() {
    return DemoData.warehouseBatches();
  }
}
