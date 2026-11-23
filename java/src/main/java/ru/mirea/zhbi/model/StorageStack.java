package ru.mirea.zhbi.model;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Optional;

/**
 * Штабель на складе ГП (сущность «Место хранения»).
 *
 * <p>Штабель — стек: класть и снимать можно только сверху. Внутри используется
 * {@link ArrayDeque}; наружу стек не отдаётся, изменять его можно только
 * методами {@link #push} и {@link #pop} (инкапсуляция).
 */
public class StorageStack {
  private final String id;
  private final String zone;
  private final String allowedMark;
  private final Deque<StoredUnit> units = new ArrayDeque<>();

  /**
   * Создаёт пустой штабель.
   *
   * @param id номер штабеля
   * @param zone зона склада
   * @param allowedMark допустимая марка или {@code null}, если любая
   */
  public StorageStack(String id, String zone, String allowedMark) {
    this.id = id;
    this.zone = zone;
    this.allowedMark = allowedMark;
  }

  /**
   * Можно ли класть в штабель изделия этой марки: марка разрешена и в штабеле
   * лежат только изделия этой марки.
   *
   * @param mark марка
   * @return {@code true}, если можно
   */
  public boolean accepts(String mark) {
    boolean allowed = allowedMark == null || allowedMark.equals(mark);
    boolean uniform = units.stream().allMatch(u -> u.mark().equals(mark));
    return allowed && uniform;
  }

  /**
   * Кладёт единицу на верх штабеля.
   *
   * @param unit единица продукции
   */
  public void push(StoredUnit unit) {
    units.push(unit);
  }

  /**
   * Снимает верхнюю единицу.
   *
   * @return снятая единица
   * @throws java.util.NoSuchElementException если штабель пуст
   */
  public StoredUnit pop() {
    return units.pop();
  }

  /**
   * Верхняя единица, если есть.
   *
   * @return верхняя единица
   */
  public Optional<StoredUnit> top() {
    return Optional.ofNullable(units.peek());
  }

  public int size() {
    return units.size();
  }

  public String id() {
    return id;
  }

  public String zone() {
    return zone;
  }
}
