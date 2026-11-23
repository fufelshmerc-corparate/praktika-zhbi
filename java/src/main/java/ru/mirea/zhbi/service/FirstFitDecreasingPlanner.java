package ru.mirea.zhbi.service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedList;
import java.util.List;
import ru.mirea.zhbi.model.Trip;
import ru.mirea.zhbi.model.Vehicle;

/** Алгоритм А5: First-Fit Decreasing — изделия по убыванию массы в первый подходящий рейс. */
public class FirstFitDecreasingPlanner implements LoadPlanner {

  @Override
  public Result plan(List<Unit> units, List<Vehicle> vehicles) {
    List<Unit> sorted = new ArrayList<>(units);
    sorted.sort(Comparator.comparingDouble(Unit::massT).reversed());
    List<Vehicle> free = new LinkedList<>(vehicles);
    List<Trip> trips = new ArrayList<>();
    List<String> rest = new ArrayList<>();
    for (Unit u : sorted) {
      Trip target = trips.stream().filter(t -> t.fits(u.massT())).findFirst().orElse(null);
      if (target == null) {
        Vehicle v = free.stream().filter(x -> x.capacityT() >= u.massT()).findFirst().orElse(null);
        if (v == null) {
          rest.add(u.mark());
          continue;
        }
        free.remove(v);
        target = new Trip(v);
        trips.add(target);
      }
      target.add(u.mark(), u.massT());
    }
    return new Result(trips, rest);
  }
}
