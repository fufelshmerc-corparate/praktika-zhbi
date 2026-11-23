package ru.mirea.zhbi.service;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Queue;
import ru.mirea.zhbi.exception.ZhbiException;
import ru.mirea.zhbi.model.ItemSummary;
import ru.mirea.zhbi.model.OrderItem;
import ru.mirea.zhbi.model.PlanRow;
import ru.mirea.zhbi.model.PrecastProduct;
import ru.mirea.zhbi.model.Schedule;
import ru.mirea.zhbi.repository.ProductRepository;

/**
 * Алгоритм А1: планирование формования по правилу EDD (раньше срок — раньше
 * в работу) с ограничениями по формам каждого типа и вместимости камер ТВО.
 *
 * <p>Очередь позиций — {@link PriorityQueue} (двоичная куча), упорядоченная
 * по сроку, номеру заказа и номеру позиции.
 */
public class EddScheduler implements Scheduler {
  private static final Comparator<Task> EDD_ORDER = Comparator
      .comparing((Task t) -> t.item.due())
      .thenComparing(t -> t.item.orderId())
      .thenComparingInt(t -> t.item.lineNo());

  private final ProductRepository products;
  private final Map<String, Integer> formsByType;
  private final Map<String, Integer> placesByType;
  private final int chamberCapacity;

  /**
   * Создаёт планировщик.
   *
   * @param products справочник изделий
   * @param formsByType тип формы → число форм
   * @param placesByType тип формы → мест в форме
   * @param chamberCapacity суммарная вместимость камер ТВО, форм в сутки
   */
  public EddScheduler(ProductRepository products, Map<String, Integer> formsByType,
      Map<String, Integer> placesByType, int chamberCapacity) {
    this.products = products;
    this.formsByType = Map.copyOf(formsByType);
    this.placesByType = Map.copyOf(placesByType);
    this.chamberCapacity = chamberCapacity;
  }

  /** Позиция с ещё не отформованным остатком (изменяемый объект очереди). */
  private static final class Task {
    private final OrderItem item;
    private int rest;

    Task(OrderItem item) {
      this.item = item;
      this.rest = item.quantity();
    }
  }

  /**
   * {@inheritDoc}
   *
   * @throws IllegalArgumentException если горизонт не положительный
   * @throws ZhbiException если для изделия не задан парк форм его типа
   */
  @Override
  public Schedule schedule(List<OrderItem> items, LocalDate start, int horizonDays) {
    if (horizonDays <= 0) {
      throw new IllegalArgumentException("Горизонт планирования должен быть > 0");
    }
    for (OrderItem item : items) {
      String type = products.require(item.mark()).formType();
      if (!formsByType.containsKey(type) || !placesByType.containsKey(type)) {
        throw new ZhbiException("Нет форм типа " + type + " для изделия " + item.mark());
      }
    }
    Queue<Task> heap = new PriorityQueue<>(EDD_ORDER);
    items.forEach(i -> heap.add(new Task(i)));
    List<PlanRow> plan = new ArrayList<>();
    Map<String, Integer> lastDay = new HashMap<>();
    int day = 0;
    while (!heap.isEmpty() && day < horizonDays) {
      Map<String, Integer> formsFree = new HashMap<>(formsByType);
      int chamberFree = chamberCapacity;
      List<Task> postponed = new ArrayList<>();
      while (!heap.isEmpty()) {
        Task task = heap.poll();
        String type = products.require(task.item.mark()).formType();
        int places = placesByType.get(type);
        int needForms = (task.rest + places - 1) / places;
        int use = Math.min(needForms, Math.min(formsFree.get(type), chamberFree));
        if (use > 0) {
          int made = Math.min(task.rest, use * places);
          formsFree.merge(type, -use, Integer::sum);
          chamberFree -= use;
          task.rest -= made;
          plan.add(new PlanRow(start.plusDays(day), task.item, use, made));
          lastDay.put(task.item.key(), day);
        }
        if (task.rest > 0) {
          postponed.add(task);
        }
      }
      heap.addAll(postponed);
      day++;
    }
    Map<String, Integer> unplaced = new LinkedHashMap<>();
    heap.forEach(t -> unplaced.put(t.item.key(), t.rest));
    List<ItemSummary> summaries = new ArrayList<>();
    for (OrderItem item : items) {
      Integer last = lastDay.get(item.key());
      if (last != null && !unplaced.containsKey(item.key())) {
        PrecastProduct product = products.require(item.mark());
        LocalDate ready = start.plusDays(last + 1L + product.releaseDays());
        int late = (int) Math.max(0, ChronoUnit.DAYS.between(item.due(), ready));
        summaries.add(new ItemSummary(item, ready, late, 0));
      } else {
        summaries.add(new ItemSummary(item, null, null, unplaced.getOrDefault(item.key(), 0)));
      }
    }
    return new Schedule(plan, summaries);
  }
}
