package ru.mirea.zhbi.service;

import java.util.List;
import ru.mirea.zhbi.model.Trip;
import ru.mirea.zhbi.model.Vehicle;

/** Раскладка изделий отгрузки по машинам. */
public interface LoadPlanner {

  /**
   * Результат раскладки.
   *
   * @param trips рейсы
   * @param notLoaded не вошедшие изделия (марки)
   */
  record Result(List<Trip> trips, List<String> notLoaded) {
  }

  /**
   * Раскладывает изделия.
   *
   * @param units изделия: марка и масса, т
   * @param vehicles машины в порядке приоритета
   * @return рейсы и не вошедшие изделия
   */
  Result plan(List<Unit> units, List<Vehicle> vehicles);

  /**
   * Изделие к отгрузке.
   *
   * @param mark марка
   * @param massT масса, т
   */
  record Unit(String mark, double massT) {
  }
}
