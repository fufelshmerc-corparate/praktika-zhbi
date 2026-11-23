package ru.mirea.zhbi.repository;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import ru.mirea.zhbi.exception.ZhbiException;
import ru.mirea.zhbi.model.Order;
import ru.mirea.zhbi.model.OrderStatus;

/**
 * Репозиторий заказов поверх таблиц {@code zhbi.customer_order} и
 * {@code zhbi.customer} (JDBC). Реализует тот же интерфейс, что и хранилище в
 * памяти, поэтому {@code OrderService} работает с ним без изменений.
 */
public class JdbcOrderRepository implements Repository<String, Order> {
  private static final String SELECT = "SELECT o.order_no, c.name, o.due_date, o.status::text "
      + "FROM customer_order o JOIN customer c USING (customer_id) ";
  private final Connection connection;

  /**
   * Создаёт репозиторий.
   *
   * @param connection открытое соединение (схема zhbi в search_path)
   */
  public JdbcOrderRepository(Connection connection) {
    this.connection = connection;
  }

  /**
   * Сохраняет заказ: обновляет срок и статус существующего или добавляет
   * новый для уже известного заказчика.
   *
   * @param order заказ
   * @return тот же заказ
   * @throws ZhbiException если заказчик не найден или произошла ошибка БД
   */
  @Override
  public Order save(Order order) {
    try (PreparedStatement upd = connection.prepareStatement(
        "UPDATE customer_order SET due_date = ?, status = ?::order_status WHERE order_no = ?")) {
      upd.setDate(1, Date.valueOf(order.due()));
      upd.setString(2, order.status().title());
      upd.setString(3, order.id());
      if (upd.executeUpdate() == 1) {
        return order;
      }
      try (PreparedStatement ins = connection.prepareStatement(
          "INSERT INTO customer_order (order_no, customer_id, due_date, status) "
              + "SELECT ?, customer_id, ?, ?::order_status FROM customer WHERE name = ?")) {
        ins.setString(1, order.id());
        ins.setDate(2, Date.valueOf(order.due()));
        ins.setString(3, order.status().title());
        ins.setString(4, order.customer());
        if (ins.executeUpdate() != 1) {
          throw new ZhbiException("Заказчик не найден: " + order.customer());
        }
      }
      return order;
    } catch (SQLException e) {
      throw new ZhbiException(
          "Ошибка сохранения заказа " + order.id() + ": " + e.getMessage(), e);
    }
  }

  @Override
  public Optional<Order> findById(String id) {
    try (PreparedStatement st = connection.prepareStatement(SELECT + "WHERE o.order_no = ?")) {
      st.setString(1, id);
      try (ResultSet rs = st.executeQuery()) {
        return rs.next() ? Optional.of(map(rs)) : Optional.empty();
      }
    } catch (SQLException e) {
      throw new ZhbiException("Ошибка чтения заказа " + id + ": " + e.getMessage(), e);
    }
  }

  @Override
  public List<Order> findAll() {
    List<Order> result = new ArrayList<>();
    try (PreparedStatement st = connection.prepareStatement(SELECT + "ORDER BY o.order_id");
        ResultSet rs = st.executeQuery()) {
      while (rs.next()) {
        result.add(map(rs));
      }
      return result;
    } catch (SQLException e) {
      throw new ZhbiException("Ошибка чтения заказов: " + e.getMessage(), e);
    }
  }

  private static Order map(ResultSet rs) throws SQLException {
    return new Order(rs.getString(1), rs.getString(2), rs.getDate(3).toLocalDate(),
        OrderStatus.fromTitle(rs.getString(4)));
  }
}
