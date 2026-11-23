package ru.mirea.zhbi.service;

import java.time.LocalDate;
import java.util.List;
import ru.mirea.zhbi.model.OrderItem;
import ru.mirea.zhbi.model.Schedule;

/**
 * Планировщик формования (интерфейс): что умеет делать, без указания как.
 * Реализации можно подменять — сейчас есть {@link EddScheduler}.
 */
public interface Scheduler {

  /**
   * Строит посуточный план формования.
   *
   * @param items позиции заказов
   * @param start дата начала
   * @param horizonDays горизонт планирования, сут
   * @return план и итоги по позициям
   */
  Schedule schedule(List<OrderItem> items, LocalDate start, int horizonDays);
}
