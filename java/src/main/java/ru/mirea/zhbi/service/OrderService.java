package ru.mirea.zhbi.service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import ru.mirea.zhbi.model.Order;
import ru.mirea.zhbi.model.OrderStatus;
import ru.mirea.zhbi.repository.Repository;

/** Сортировка, бинарный поиск и фильтрация заказов. */
public class OrderService {
  private final Repository<String, Order> orders;

  /**
   * Создаёт сервис.
   *
   * @param orders репозиторий заказов
   */
  public OrderService(Repository<String, Order> orders) {
    this.orders = orders;
  }

  /**
   * Номера заказов по возрастанию срока, при равенстве — по номеру.
   *
   * @return список номеров
   */
  public List<String> sortedByDue() {
    return orders.findAll().stream()
        .sorted(Comparator.comparing(Order::due).thenComparing(Order::id))
        .map(Order::id)
        .toList();
  }

  /**
   * Номера заказов по алфавиту (для бинарного поиска).
   *
   * @return отсортированный список номеров
   */
  public List<String> sortedIds() {
    List<String> ids = new ArrayList<>(orders.findAll().stream().map(Order::id).toList());
    Collections.sort(ids);
    return ids;
  }

  /**
   * Бинарный поиск номера в отсортированном списке.
   *
   * @param sortedIds отсортированные номера
   * @param id искомый номер
   * @return индекс или -1
   */
  public static int find(List<String> sortedIds, String id) {
    int pos = Collections.binarySearch(sortedIds, id);
    return pos >= 0 ? pos : -1;
  }

  /**
   * Заказы с указанными статусами (проверка по {@link Set} — O(1)).
   *
   * @param statuses допустимые статусы
   * @return номера заказов
   */
  public List<String> byStatus(Set<OrderStatus> statuses) {
    return orders.findAll().stream()
        .filter(o -> statuses.contains(o.status()))
        .map(Order::id)
        .toList();
  }
}
