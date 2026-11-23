package ru.mirea.zhbi.service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.PriorityQueue;
import java.util.Queue;
import java.util.TreeMap;
import ru.mirea.zhbi.model.StorageStack;
import ru.mirea.zhbi.model.StoredUnit;

/**
 * Алгоритм А4: размещение партий по штабелям (first-fit) и отбор изделий с
 * приоритетом самой ранней верхней единицы (куча {@link PriorityQueue}).
 */
public class WarehouseService {
  private final NavigableMap<String, StorageStack> stacks = new TreeMap<>();

  /**
   * Создаёт склад из штабелей; штабели перебираются по номеру ({@link TreeMap}).
   *
   * @param stacks штабели
   */
  public WarehouseService(Collection<StorageStack> stacks) {
    stacks.forEach(s -> this.stacks.put(s.id(), s));
  }

  /**
   * Результат размещения партии.
   *
   * @param placed штабель → штук, в порядке размещения
   * @param rest не размещено, шт
   */
  public record Placement(Map<String, Integer> placed, int rest) {
  }

  /**
   * Размещает партию.
   *
   * @param mark марка
   * @param batchId номер партии
   * @param made дата изготовления
   * @param qty количество, шт
   * @param maxStack предельное число изделий марки в штабеле
   * @return размещение
   * @throws IllegalArgumentException если {@code qty < 0} или {@code maxStack <= 0}
   */
  public Placement place(String mark, String batchId, LocalDate made, int qty, int maxStack) {
    if (qty < 0 || maxStack <= 0) {
      throw new IllegalArgumentException("qty >= 0 и maxStack > 0");
    }
    Map<String, Integer> placed = new LinkedHashMap<>();
    int rest = qty;
    for (StorageStack stack : stacks.values()) {
      if (rest == 0) {
        break;
      }
      if (!stack.accepts(mark)) {
        continue;
      }
      int put = Math.min(Math.max(0, maxStack - stack.size()), rest);
      for (int i = 0; i < put; i++) {
        stack.push(new StoredUnit(mark, batchId, made));
      }
      if (put > 0) {
        placed.put(stack.id(), put);
        rest -= put;
      }
    }
    return new Placement(placed, rest);
  }

  /** Элемент кучи: штабель и дата его верхней единицы. */
  private record Top(LocalDate made, String stackId) {
  }

  /**
   * Отбирает изделия марки, снимая верхние единицы.
   *
   * @param mark марка
   * @param qty сколько нужно, шт
   * @return отобранные единицы (могут быть меньше qty, если не хватает)
   */
  public List<StoredUnit> pick(String mark, int qty) {
    Queue<Top> heap = new PriorityQueue<>(
        Comparator.comparing(Top::made).thenComparing(Top::stackId));
    for (StorageStack s : stacks.values()) {
      offerTop(heap, s, mark);
    }
    List<StoredUnit> picked = new ArrayList<>();
    while (!heap.isEmpty() && picked.size() < qty) {
      StorageStack s = stacks.get(heap.poll().stackId());
      picked.add(s.pop());
      offerTop(heap, s, mark);
    }
    return picked;
  }

  /** Добавляет штабель в кучу, если сверху лежит изделие нужной марки. */
  private static void offerTop(Queue<Top> heap, StorageStack stack, String mark) {
    stack.top()
        .filter(u -> u.mark().equals(mark))
        .ifPresent(u -> heap.add(new Top(u.made(), stack.id())));
  }

  /**
   * Штабели по возрастанию номера.
   *
   * @return коллекция штабелей
   */
  public Collection<StorageStack> stacks() {
    return stacks.values();
  }
}
