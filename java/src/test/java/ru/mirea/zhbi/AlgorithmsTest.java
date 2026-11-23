package ru.mirea.zhbi;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import ru.mirea.zhbi.data.DemoData;
import ru.mirea.zhbi.exception.InsufficientDataException;
import ru.mirea.zhbi.exception.UnknownProductException;
import ru.mirea.zhbi.exception.ZhbiException;
import ru.mirea.zhbi.factory.ProductFactory;
import ru.mirea.zhbi.model.ConcreteClass;
import ru.mirea.zhbi.model.Form;
import ru.mirea.zhbi.model.HollowCoreSlab;
import ru.mirea.zhbi.model.PlanRow;
import ru.mirea.zhbi.model.ProductSpec;
import ru.mirea.zhbi.model.Schedule;
import ru.mirea.zhbi.model.StrengthResult;
import ru.mirea.zhbi.model.StrengthScheme;
import ru.mirea.zhbi.model.Vehicle;
import ru.mirea.zhbi.repository.ProductRepository;
import ru.mirea.zhbi.service.BatchVariationEvaluator;
import ru.mirea.zhbi.service.EddScheduler;
import ru.mirea.zhbi.service.FirstFitDecreasingPlanner;
import ru.mirea.zhbi.service.FixedCoefficientEvaluator;
import ru.mirea.zhbi.service.LoadPlanner;
import ru.mirea.zhbi.service.StrengthAssessmentService;
import ru.mirea.zhbi.service.WarehouseService;

/** Базовые тесты алгоритмов (полное тестирование — этап 4). */
class AlgorithmsTest {
  private final ProductRepository products = DemoData.products();

  @Test
  void eddRespectsChamberCapacityAndPlansEverything() {
    Map<String, Integer> count = new HashMap<>();
    Map<String, Integer> places = new HashMap<>();
    for (Form f : DemoData.forms()) {
      count.merge(f.type().code(), 1, Integer::sum);
      places.put(f.type().code(), f.type().places());
    }
    Schedule s = new EddScheduler(products, count, places, 18)
        .schedule(DemoData.orderItems(), DemoData.PLAN_START, 30);
    Map<LocalDate, Integer> perDay = new HashMap<>();
    for (PlanRow r : s.rows()) {
      perDay.merge(r.day(), r.forms(), Integer::sum);
    }
    assertTrue(perDay.values().stream().allMatch(v -> v <= 18));
    int made = s.rows().stream().mapToInt(PlanRow::quantity).sum();
    assertEquals(DemoData.orderItems().stream().mapToInt(i -> i.quantity()).sum(), made);
  }

  @Test
  void strengthStrategiesMatchPythonResults() {
    StrengthAssessmentService service = new StrengthAssessmentService(
        List.of(new BatchVariationEvaluator(), new FixedCoefficientEvaluator()));
    StrengthResult ok = service.assess(List.of(9.8, 10.1, 9.6, 10.4, 9.9), 7.5);
    assertEquals(StrengthScheme.G, ok.scheme());
    assertEquals(9.6, ok.required(), 1e-9);
    assertTrue(ok.accepted());
    StrengthResult bad = service.assess(List.of(21.4, 20.8, 22.1, 21.0, 20.5, 21.7), 17.5);
    assertFalse(bad.accepted());
    assertThrows(InsufficientDataException.class, () -> service.assess(List.of(10.0), 7.5));
  }

  @Test
  void schemeVUsedForTwentyValuesWithInterpolatedKt() {
    StrengthAssessmentService service = new StrengthAssessmentService(
        List.of(new BatchVariationEvaluator(), new FixedCoefficientEvaluator()));
    List<Double> values = new ArrayList<>();
    for (int i = 0; i < 20; i++) {
      values.add(i % 2 == 0 ? 30.0 : 32.0);
    }
    StrengthResult r = service.assess(values, 25.0);
    assertEquals(StrengthScheme.V, r.scheme());
    assertEquals(1.07, r.kt(), 1e-9);
    assertTrue(r.accepted());
  }

  @Test
  void schedulerRejectsUnknownFormType() {
    EddScheduler s = new EddScheduler(products, Map.of(), Map.of(), 18);
    assertThrows(ZhbiException.class,
        () -> s.schedule(DemoData.orderItems(), DemoData.PLAN_START, 30));
  }

  @Test
  void factoryCreatesSubclassByMark() {
    ProductSpec spec = new ProductSpec("ПК 63.15-8", "Плита", 1.0, 3.0, ConcreteClass.B25,
        "Ф-ПК63", 50, 70, 1, 8);
    assertInstanceOf(HollowCoreSlab.class, ProductFactory.create(spec));
    ProductSpec unknown = new ProductSpec("XYZ 1", "?", 1.0, 1.0, ConcreteClass.B15, "Ф", 0, 50,
        0, 1);
    assertThrows(UnknownProductException.class, () -> ProductFactory.create(unknown));
  }

  @Test
  void warehouseRespectsStackLimitAndFfdCapacity() {
    WarehouseService wh = new WarehouseService(DemoData.stacks());
    WarehouseService.Placement p = wh.place("ПК 60.12-8", "П-1", DemoData.PLAN_START, 30, 8);
    assertTrue(wh.stacks().stream().allMatch(s -> s.size() <= 8));
    assertEquals(30, p.placed().values().stream().mapToInt(Integer::intValue).sum() + p.rest());
    LoadPlanner.Result r = new FirstFitDecreasingPlanner().plan(
        List.of(new LoadPlanner.Unit("А", 12), new LoadPlanner.Unit("Б", 9),
            new LoadPlanner.Unit("В", 25)),
        List.of(new Vehicle("М1", 20), new Vehicle("М2", 10)));
    assertTrue(r.trips().stream().allMatch(t -> t.used() <= t.vehicle().capacityT()));
    assertEquals(List.of("В"), r.notLoaded());
  }
}
