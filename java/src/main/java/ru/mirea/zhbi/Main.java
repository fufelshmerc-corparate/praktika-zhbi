package ru.mirea.zhbi;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Scanner;
import java.util.Set;
import java.util.SortedMap;
import ru.mirea.zhbi.data.DemoData;
import ru.mirea.zhbi.model.CuringChamber;
import ru.mirea.zhbi.model.Form;
import ru.mirea.zhbi.model.ItemSummary;
import ru.mirea.zhbi.model.OrderStatus;
import ru.mirea.zhbi.model.PlanRow;
import ru.mirea.zhbi.model.PrecastProduct;
import ru.mirea.zhbi.model.Schedule;
import ru.mirea.zhbi.model.StorageStack;
import ru.mirea.zhbi.model.StoredUnit;
import ru.mirea.zhbi.model.StrengthResult;
import ru.mirea.zhbi.model.Trip;
import ru.mirea.zhbi.repository.ProductRepository;
import ru.mirea.zhbi.service.EddScheduler;
import ru.mirea.zhbi.service.FirstFitDecreasingPlanner;
import ru.mirea.zhbi.service.LoadPlanner;
import ru.mirea.zhbi.service.MaterialPlanner;
import ru.mirea.zhbi.service.OrderService;
import ru.mirea.zhbi.service.FixedCoefficientEvaluator;
import ru.mirea.zhbi.service.BatchVariationEvaluator;
import ru.mirea.zhbi.service.StrengthAssessmentService;
import ru.mirea.zhbi.service.WarehouseService;

/**
 * Точка входа: демонстрация объектно-ориентированной реализации (этап 3).
 *
 * <p>Запуск: {@code java -jar zhbi-order.jar --demo} — полный прогон, без
 * аргументов — меню.
 */
public final class Main {
  private static final DateTimeFormatter DM = DateTimeFormatter.ofPattern("dd.MM");
  private static final ProductRepository PRODUCTS = DemoData.products();

  private Main() {
  }

  private static void out(String format, Object... args) {
    System.out.println(String.format(Locale.ROOT, format, args));
  }

  static void demoSchedule() {
    out("%n=== А1. План формования (EDD, формы и камеры ТВО) ===");
    Map<String, Integer> count = new HashMap<>();
    Map<String, Integer> places = new HashMap<>();
    for (Form f : DemoData.forms()) {
      count.merge(f.type().code(), f.formsPerDay(), Integer::sum);
      places.put(f.type().code(), f.type().places());
    }
    int chamber = DemoData.chambers().stream().mapToInt(CuringChamber::formsPerDay).sum();
    Schedule s = new EddScheduler(PRODUCTS, count, places, chamber)
        .schedule(DemoData.orderItems(), DemoData.PLAN_START, 30);
    for (PlanRow r : s.rows()) {
      out("%s  %-7s  %-14s форм %2d  шт %3d", DM.format(r.day()), r.item().key(),
          r.item().mark(), r.forms(), r.quantity());
    }
    out("Итоги по позициям:");
    for (ItemSummary i : s.summaries()) {
      out("  %s %-14s срок %s готово %s опоздание %s дн", i.item().key(), i.item().mark(),
          DM.format(i.item().due()), i.ready() == null ? "—" : DM.format(i.ready()),
          i.lateDays() == null ? "—" : i.lateDays());
    }
  }

  static void demoMaterials() {
    out("%n=== А2. Потребность в материалах по рецептурам ===");
    MaterialPlanner planner = new MaterialPlanner(PRODUCTS, DemoData.recipes(),
        DemoData.REBAR_MATERIAL, 0.02);
    SortedMap<String, Double> need = planner.requirements(DemoData.orderItems());
    Map<String, Double> stock = DemoData.materialStock();
    need.forEach((m, kg) -> out("  %-20s %10.1f кг (остаток %9.1f)", m, kg,
        stock.getOrDefault(m, 0.0)));
    List<MaterialPlanner.Deficit> deficits = planner.deficits(need, stock);
    out(deficits.isEmpty() ? "Дефицита нет" : "Дефицит:");
    deficits.forEach(d -> out("  %s: нужно %.1f, есть %.1f, заказать %.1f кг", d.material(),
        d.need(), d.stock(), d.lack()));
  }

  static void demoStrength() {
    out("%n=== А3. Оценка отпускной прочности партий (ГОСТ 18105-2018, упрощённо) ===");
    StrengthAssessmentService service = new StrengthAssessmentService(
        List.of(new BatchVariationEvaluator(), new FixedCoefficientEvaluator()));
    DemoData.strengthSeries().forEach((batch, series) -> {
      PrecastProduct p = PRODUCTS.require(series.getKey());
      StrengthResult r = service.assess(series.getValue(), p.releaseStrengthMpa());
      out("  %s %-14s отпускная: n=%d R_m=%.2f V_m=%.1f%% схема %s K_T=%s R_T=%s B_норм=%.2f"
          + " -> %s", batch, p.mark(), r.n(), r.mean(), r.variation(), r.scheme().letter(),
          r.kt() == null ? "—" : String.format(Locale.ROOT, "%.2f", r.kt()),
          r.required() == null ? "—" : String.format(Locale.ROOT, "%.2f", r.required()),
          r.normStrength(), r.reason());
    });
  }

  static void demoWarehouseAndShipping() {
    out("%n=== А4. Размещение на складе ГП (штабели-стеки) ===");
    WarehouseService wh = new WarehouseService(DemoData.stacks());
    Object[][] batches = {{"ПК 60.12-8", "П-2611-01", 2, 10}, {"ПК 60.12-8", "П-2612-04", 4, 9},
        {"ФБС 24.4.6-Т", "П-2611-03", 2, 6}};
    for (Object[] b : batches) {
      String mark = (String) b[0];
      WarehouseService.Placement pl = wh.place(mark, (String) b[1],
          DemoData.PLAN_START.withDayOfMonth((Integer) b[2]), (Integer) b[3],
          PRODUCTS.require(mark).maxStack());
      out("  %s %s: %s, не размещено %d", b[1], mark, pl.placed(), pl.rest());
    }
    for (StorageStack st : wh.stacks()) {
      out("  штабель %s: %d шт, верх %s", st.id(), st.size(),
          st.top().map(StoredUnit::batchId).orElse("—"));
    }
    List<StoredUnit> picked = wh.pick("ПК 60.12-8", 12);
    Map<String, Integer> byBatch = new LinkedHashMap<>();
    picked.forEach(u -> byBatch.merge(u.batchId(), 1, Integer::sum));
    out("  Отобрано ПК 60.12-8 под З-101: %d шт по партиям %s", picked.size(), byBatch);

    out("%n=== А5. Загрузка машин (First-Fit Decreasing) ===");
    List<LoadPlanner.Unit> units = new ArrayList<>();
    for (int i = 0; i < 12; i++) {
      units.add(new LoadPlanner.Unit("ПК 60.12-8", PRODUCTS.require("ПК 60.12-8").massT()));
    }
    for (int i = 0; i < 60; i++) {
      units.add(new LoadPlanner.Unit("2ПБ 19-3", PRODUCTS.require("2ПБ 19-3").massT()));
    }
    LoadPlanner.Result res = new FirstFitDecreasingPlanner().plan(units, DemoData.vehicles());
    for (Trip t : res.trips()) {
      Map<String, Integer> cnt = new LinkedHashMap<>();
      t.items().forEach(m -> cnt.merge(m, 1, Integer::sum));
      out("  %s: %.2f/%.1f т, %s", t.vehicle().plate(), t.used(), t.vehicle().capacityT(), cnt);
    }
    out("  Не вошло: %d шт", res.notLoaded().size());
  }

  static void demoOrders() {
    out("%n=== Заказы: сортировка по сроку, поиск, фильтр ===");
    OrderService service = new OrderService(DemoData.orders());
    out("  По сроку: %s", service.sortedByDue());
    List<String> ids = service.sortedIds();
    out("  Бинарный поиск З-103 -> %d ; З-200 -> %d", OrderService.find(ids, "З-103"),
        OrderService.find(ids, "З-200"));
    Set<OrderStatus> active = new HashSet<>(List.of(OrderStatus.ACCEPTED,
        OrderStatus.IN_PRODUCTION));
    out("  Активные: %s", service.byStatus(active));
  }

  /**
   * Запускает демо или меню.
   *
   * @param args {@code --demo} для полного прогона
   */
  public static void main(String[] args) {
    out("ЖБИ-Заказ (Java, ООП): демонстрация алгоритмов (данные условные)");
    Map<String, Runnable> menu = new LinkedHashMap<>();
    menu.put("1", Main::demoSchedule);
    menu.put("2", Main::demoMaterials);
    menu.put("3", Main::demoStrength);
    menu.put("4", Main::demoWarehouseAndShipping);
    menu.put("5", Main::demoOrders);
    if (List.of(args).contains("--demo")) {
      menu.values().forEach(Runnable::run);
      return;
    }
    try (Scanner in = new Scanner(System.in, "UTF-8")) {
      while (true) {
        out("%n1 План  2 Материалы  3 Прочность  4 Склад/отгрузка  5 Заказы  0 Выход");
        System.out.print("> ");
        if (!in.hasNextLine()) {
          return;
        }
        String choice = in.nextLine().trim();
        if ("0".equals(choice)) {
          return;
        }
        menu.getOrDefault(choice, () -> out("Нет такого пункта")).run();
      }
    }
  }
}
