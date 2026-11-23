import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;
import ru.mirea.zhbi.data.DemoData;
import ru.mirea.zhbi.model.Form;
import ru.mirea.zhbi.model.ItemSummary;
import ru.mirea.zhbi.model.OrderItem;
import ru.mirea.zhbi.model.Schedule;
import ru.mirea.zhbi.model.Vehicle;
import ru.mirea.zhbi.service.EddScheduler;
import ru.mirea.zhbi.service.FirstFitDecreasingPlanner;
import ru.mirea.zhbi.service.LoadPlanner;

/** Замер времени ООП-реализации (Java) на тех же синтетических данных. */
public final class Bench {
  private Bench() {
  }

  private static <T> Object[] best(Supplier<T> f) {
    for (int i = 0; i < 3; i++) {
      f.get(); // прогрев JIT
    }
    double min = Double.MAX_VALUE;
    T res = null;
    for (int i = 0; i < 3; i++) {
      long t0 = System.nanoTime();
      res = f.get();
      min = Math.min(min, (System.nanoTime() - t0) / 1e6);
    }
    return new Object[] {min, res};
  }

  /**
   * Запуск: a1:n или a5:n.
   *
   * @param args размеры
   * @throws Exception при ошибке чтения
   */
  public static void main(String[] args) throws Exception {
    for (String arg : args) {
      String[] p = arg.split(":");
      int n = Integer.parseInt(p[1]);
      if (p[0].equals("a1")) {
        List<OrderItem> items = new ArrayList<>();
        for (String l : Files.readAllLines(Path.of("data/items_" + n + ".csv"),
            StandardCharsets.UTF_8)) {
          String[] c = l.split(";");
          items.add(new OrderItem(c[0], Integer.parseInt(c[1]), c[2], Integer.parseInt(c[3]),
              LocalDate.parse(c[4])));
        }
        int k = Math.max(1, n / 100);
        Map<String, Integer> count = new HashMap<>();
        Map<String, Integer> places = new HashMap<>();
        for (Form f : DemoData.forms()) {
          count.merge(f.type().code(), k, Integer::sum);
          places.put(f.type().code(), f.type().places());
        }
        EddScheduler s = new EddScheduler(DemoData.products(), count, places, 18 * k);
        Object[] r = best(() -> s.schedule(items, DemoData.PLAN_START, 60));
        Schedule sc = (Schedule) r[1];
        int late = sc.summaries().stream()
            .mapToInt(x -> x.lateDays() == null ? 0 : x.lateDays()).sum();
        System.out.println(String.format(Locale.ROOT, "java;A1;%d;%.1f;rows=%d;late=%d", n,
            (double) r[0], sc.rows().size(), late));
      } else {
        List<LoadPlanner.Unit> units = new ArrayList<>();
        for (String l : Files.readAllLines(Path.of("data/units_" + n + ".csv"),
            StandardCharsets.UTF_8)) {
          String[] c = l.split(";");
          units.add(new LoadPlanner.Unit(c[0], Double.parseDouble(c[1])));
        }
        List<Vehicle> vehicles = new ArrayList<>();
        for (int i = 0; i < n; i++) {
          vehicles.add(new Vehicle("ТС" + i, 20.0));
        }
        Object[] r = best(() -> new FirstFitDecreasingPlanner().plan(units, vehicles));
        LoadPlanner.Result res = (LoadPlanner.Result) r[1];
        System.out.println(String.format(Locale.ROOT, "java;A5;%d;%.1f;trips=%d;rest=%d", n,
            (double) r[0], res.trips().size(), res.notLoaded().size()));
      }
    }
  }
}
