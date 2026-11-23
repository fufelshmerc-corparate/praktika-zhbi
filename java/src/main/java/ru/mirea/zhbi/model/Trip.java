package ru.mirea.zhbi.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Рейс: машина и уложенные в неё изделия. */
public class Trip {
  private static final double EPS = 1e-9;
  private final Vehicle vehicle;
  private final List<String> items = new ArrayList<>();
  private double used;

  /**
   * Открывает рейс на машине.
   *
   * @param vehicle машина
   */
  public Trip(Vehicle vehicle) {
    this.vehicle = vehicle;
  }

  /**
   * Помещается ли груз в оставшуюся грузоподъёмность.
   *
   * @param massT масса, т
   * @return {@code true}, если помещается
   */
  public boolean fits(double massT) {
    return used + massT <= vehicle.capacityT() + EPS;
  }

  /**
   * Добавляет изделие в рейс.
   *
   * @param mark марка
   * @param massT масса, т
   * @throws IllegalStateException при перегрузе
   */
  public void add(String mark, double massT) {
    if (!fits(massT)) {
      throw new IllegalStateException("Перегруз машины " + vehicle.plate());
    }
    used += massT;
    items.add(mark);
  }

  public Vehicle vehicle() {
    return vehicle;
  }

  public double used() {
    return used;
  }

  public List<String> items() {
    return Collections.unmodifiableList(items);
  }
}
