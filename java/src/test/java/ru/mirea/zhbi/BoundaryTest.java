package ru.mirea.zhbi;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import ru.mirea.zhbi.data.DemoData;
import ru.mirea.zhbi.exception.InsufficientDataException;
import ru.mirea.zhbi.exception.UnknownProductException;
import ru.mirea.zhbi.model.ConcreteClass;
import ru.mirea.zhbi.model.Order;
import ru.mirea.zhbi.model.OrderItem;
import ru.mirea.zhbi.model.OrderStatus;
import ru.mirea.zhbi.model.ProductSpec;
import ru.mirea.zhbi.model.Schedule;
import ru.mirea.zhbi.model.StorageStack;
import ru.mirea.zhbi.model.StoredUnit;
import ru.mirea.zhbi.model.Trip;
import ru.mirea.zhbi.model.Vehicle;
import ru.mirea.zhbi.factory.ProductFactory;
import ru.mirea.zhbi.repository.InMemoryRepository;
import ru.mirea.zhbi.repository.ProductRepository;
import ru.mirea.zhbi.service.EddScheduler;
import ru.mirea.zhbi.service.FirstFitDecreasingPlanner;
import ru.mirea.zhbi.service.LoadPlanner;
import ru.mirea.zhbi.service.MaterialPlanner;
import ru.mirea.zhbi.service.OrderService;
import ru.mirea.zhbi.service.SeriesStats;
import ru.mirea.zhbi.service.WarehouseService;
import ru.mirea.zhbi.util.GostTables;

/** Граничные и негативные случаи алгоритмов А1–А5 и заказов (этап 4). */
class BoundaryTest {
  private static final LocalDate D = LocalDate.of(2026, 12, 1);
  private final ProductRepository products = DemoData.products();

  private EddScheduler scheduler(int formsPk, int chamber) {
    return new EddScheduler(products, Map.of("Ф-ПК60", formsPk), Map.of("Ф-ПК60", 1), chamber);
  }

  @Test
  void eddEmptyListGivesEmptyPlan() {
    Schedule s = scheduler(2, 18).schedule(List.of(), D, 30);
    assertTrue(s.rows().isEmpty());
    assertTrue(s.summaries().isEmpty());
  }

  @Test
  void eddReadyDateIncludesCuringDayAndRelease() {
    OrderItem one = new OrderItem("З-1", 1, "ПК 60.12-8", 1, D.plusDays(10));
    Schedule s = scheduler(1, 18).schedule(List.of(one), D, 30);
    int release = products.require("ПК 60.12-8").releaseDays();
    assertEquals(D.plusDays(1 + release), s.summaries().get(0).ready());
    assertEquals(Integer.valueOf(0), s.summaries().get(0).lateDays());
  }

  @Test
  void eddReportsUnplacedWhenHorizonTooShort() {
    OrderItem big = new OrderItem("З-1", 1, "ПК 60.12-8", 5, D);
    Schedule s = scheduler(1, 18).schedule(List.of(big), D, 2);
    assertEquals(3, s.summaries().get(0).unplaced());
  }

  @Test
  void eddZeroChamberCapacityPlansNothing() {
    OrderItem one = new OrderItem("З-1", 1, "ПК 60.12-8", 1, D);
    Schedule s = scheduler(1, 0).schedule(List.of(one), D, 5);
    assertTrue(s.rows().isEmpty());
    assertEquals(1, s.summaries().get(0).unplaced());
  }

  @Test
  void eddUnknownMarkRejected() {
    OrderItem bad = new OrderItem("З-1", 1, "НЕТ-1", 1, D);
    assertThrows(UnknownProductException.class,
        () -> scheduler(1, 18).schedule(List.of(bad), D, 5));
  }

  @Test
  void materialsZeroQuantityAndExactStock() {
    MaterialPlanner mp = new MaterialPlanner(products, DemoData.recipes(), DemoData.REBAR_MATERIAL, 0.02);
    Map<String, Double> need = mp.requirements(List.of(new OrderItem("З", 1, "ПК 60.12-8", 0, D)));
    assertTrue(need.values().stream().allMatch(v -> v == 0.0));
    Map<String, Double> one = mp.requirements(List.of(new OrderItem("З", 1, "ПК 60.12-8", 1, D)));
    assertTrue(mp.deficits(one, one).isEmpty());
    assertEquals(one.size(), mp.deficits(one, Map.of()).size());
  }

  @Test
  void strengthTwoValuesMinimumAndOneValueRejected() {
    assertEquals(2, SeriesStats.of(List.of(10.0, 12.0)).n());
    assertThrows(InsufficientDataException.class, () -> SeriesStats.of(List.of(10.0)));
    assertThrows(InsufficientDataException.class, () -> SeriesStats.of(List.of()));
  }

  @ParameterizedTest
  @CsvSource({"0.0,1.07", "6.0,1.07", "6.5,1.075", "16.0,1.43", "100.0,1.43"})
  void interpolationInsideAndOutsideTable(double x, double expected) {
    assertEquals(expected, GostTables.interpolate(GostTables.KT_TABLE_A1, x), 1e-9);
  }

  @Test
  void warehouseRejectsNegativeQtyAndZeroLimit() {
    WarehouseService wh = new WarehouseService(DemoData.stacks());
    assertThrows(IllegalArgumentException.class, () -> wh.place("ПК 60.12-8", "П", D, -1, 8));
    assertThrows(IllegalArgumentException.class, () -> wh.place("ПК 60.12-8", "П", D, 1, 0));
    assertEquals(0, wh.place("ПК 60.12-8", "П", D, 0, 8).rest());
  }

  @Test
  void warehouseLowerLimitThanCurrentStackNeverNegative() {
    WarehouseService wh = new WarehouseService(DemoData.stacks());
    wh.place("ПК 60.12-8", "П-1", D, 8, 8);
    WarehouseService.Placement p = wh.place("ПК 60.12-8", "П-2", D, 10, 4);
    assertTrue(p.placed().values().stream().allMatch(v -> v > 0));
    assertEquals(10, p.placed().values().stream().mapToInt(Integer::intValue).sum() + p.rest());
  }

  @Test
  void warehousePickFifoAndShortage() {
    WarehouseService wh = new WarehouseService(DemoData.stacks());
    wh.place("ФБС 24.4.6-Т", "П-старая", D, 2, 8);
    wh.place("ФБС 24.4.6-Т", "П-новая", D.plusDays(3), 2, 8);
    List<StoredUnit> got = wh.pick("ФБС 24.4.6-Т", 10);
    assertEquals(4, got.size());
    assertTrue(wh.pick("НЕТ", 1).isEmpty());
  }

  @Test
  void stackRejectsForeignMarkAndEmptyPop() {
    StorageStack s = new StorageStack("X-01", "X", "ПК 60.12-8");
    assertFalse(s.accepts("ФБС 24.4.6-Т"));
    assertThrows(IllegalStateException.class,
        () -> s.push(new StoredUnit("ФБС 24.4.6-Т", "П", D)));
    assertThrows(NoSuchElementException.class, s::pop);
    assertTrue(s.top().isEmpty());
  }

  @Test
  void tripExactCapacityAndOverload() {
    Trip t = new Trip(new Vehicle("М", 10));
    t.add("А", 10.0);
    assertFalse(t.fits(0.01));
    assertThrows(IllegalStateException.class, () -> t.add("Б", 1));
  }

  @Test
  void ffdNoVehiclesLeavesEverythingNotLoaded() {
    LoadPlanner.Result r = new FirstFitDecreasingPlanner().plan(
        List.of(new LoadPlanner.Unit("А", 1)), List.of());
    assertEquals(List.of("А"), r.notLoaded());
    assertTrue(new FirstFitDecreasingPlanner().plan(List.of(), List.of()).trips().isEmpty());
  }

  @Test
  void factoryRejectsNonPositiveVolume() {
    ProductSpec bad = new ProductSpec("ПК 1", "Плита", 0.0, 1.0, ConcreteClass.B25, "Ф", 1, 70,
        1, 8);
    assertThrows(RuntimeException.class, () -> ProductFactory.create(bad));
  }

  @Test
  void ordersBinarySearchAndStatusFilter() {
    InMemoryRepository<String, Order> repo = new InMemoryRepository<>(Order::id);
    repo.save(new Order("З-2", "А", D.plusDays(2), OrderStatus.ACCEPTED));
    repo.save(new Order("З-1", "Б", D.plusDays(5), OrderStatus.IN_PRODUCTION));
    OrderService os = new OrderService(repo);
    List<String> ids = os.sortedIds();
    assertEquals(List.of("З-1", "З-2"), ids);
    assertEquals(-1, OrderService.find(ids, "З-0"));
    assertEquals(-1, OrderService.find(List.of(), "З-1"));
    assertEquals(List.of("З-2", "З-1"), os.sortedByDue());
    assertEquals(List.of("З-1"), os.byStatus(EnumSet.of(OrderStatus.IN_PRODUCTION)));
    assertTrue(os.byStatus(EnumSet.noneOf(OrderStatus.class)).isEmpty());
  }

  @Test
  void orderStatusFromTitle() {
    for (OrderStatus s : OrderStatus.values()) {
      assertEquals(s, OrderStatus.fromTitle(s.title()));
    }
    assertThrows(RuntimeException.class, () -> OrderStatus.fromTitle("нет такого"));
  }
}
