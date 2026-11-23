package ru.mirea.zhbi.data;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import ru.mirea.zhbi.exception.ZhbiException;
import ru.mirea.zhbi.factory.ProductFactory;
import ru.mirea.zhbi.model.ConcreteClass;
import ru.mirea.zhbi.model.CuringChamber;
import ru.mirea.zhbi.model.Form;
import ru.mirea.zhbi.model.FormType;
import ru.mirea.zhbi.model.IncomingBatch;
import ru.mirea.zhbi.model.Order;
import ru.mirea.zhbi.model.OrderItem;
import ru.mirea.zhbi.model.ProductSpec;
import ru.mirea.zhbi.model.StorageStack;
import ru.mirea.zhbi.model.Vehicle;
import ru.mirea.zhbi.repository.JdbcOrderRepository;
import ru.mirea.zhbi.repository.ProductRepository;
import ru.mirea.zhbi.repository.Repository;

/**
 * Исходные данные из БД {@code zhbi_factory} (JDBC). Каждый метод выполняет
 * один запрос; заказы читаются и сохраняются через {@link JdbcOrderRepository}.
 */
public class JdbcDataProvider implements DataProvider {
  private static final String ITEMS = "SELECT o.order_no, i.line_no, p.mark, i.quantity, "
      + "coalesce(i.due_date, o.due_date) FROM order_item i JOIN customer_order o USING (order_id) "
      + "JOIN product p USING (product_id) "
      + "WHERE o.status IN ('принят', 'в производстве') ORDER BY o.order_id, i.line_no";
  private final Connection connection;

  /**
   * Создаёт поставщика данных.
   *
   * @param connection открытое соединение
   */
  public JdbcDataProvider(Connection connection) {
    this.connection = connection;
  }

  /** Преобразование строки результата запроса. */
  @FunctionalInterface
  private interface RowMapper<T> {
    T map(ResultSet rs) throws SQLException;
  }

  private <T> List<T> query(String sql, RowMapper<T> mapper) {
    List<T> rows = new ArrayList<>();
    try (PreparedStatement st = connection.prepareStatement(sql);
        ResultSet rs = st.executeQuery()) {
      while (rs.next()) {
        rows.add(mapper.map(rs));
      }
      return rows;
    } catch (SQLException e) {
      throw new ZhbiException("Ошибка запроса к БД: " + e.getMessage(), e);
    }
  }

  @Override
  public LocalDate planStart() {
    return query("SELECT min(shift_date) FROM production_task WHERE status = 'запланировано'",
        rs -> rs.getDate(1).toLocalDate()).get(0);
  }

  @Override
  public ProductRepository products() {
    ProductRepository repo = new ProductRepository();
    query("SELECT p.mark, p.name, p.volume_m3, p.mass_t, p.class_code, ft.code, "
        + "coalesce((SELECT sum(ps.per_unit) FROM product_spec ps JOIN material m "
        + "USING (material_id) WHERE ps.product_id = p.product_id AND m.kind = 'арматура'), 0), "
        + "p.release_pct, p.release_days, p.max_stack "
        + "FROM product p JOIN form_type ft USING (form_type_id) ORDER BY p.product_id",
        rs -> new ProductSpec(rs.getString(1), rs.getString(2), rs.getDouble(3), rs.getDouble(4),
            ConcreteClass.valueOf(rs.getString(5)), rs.getString(6), rs.getDouble(7),
            rs.getInt(8), rs.getInt(9), rs.getInt(10)))
        .forEach(spec -> repo.save(ProductFactory.create(spec)));
    return repo;
  }

  @Override
  public Map<ConcreteClass, Map<String, Double>> recipes() {
    Map<ConcreteClass, Map<String, Double>> result = new EnumMap<>(ConcreteClass.class);
    for (String[] row : query("SELECT r.class_code, m.name, rc.per_m3::text FROM recipe r "
        + "JOIN recipe_component rc USING (recipe_id) JOIN material m USING (material_id) "
        + "WHERE r.status = 'утверждена' ORDER BY r.class_code, m.material_id",
        rs -> new String[] {rs.getString(1), rs.getString(2), rs.getString(3)})) {
      result.computeIfAbsent(ConcreteClass.valueOf(row[0]), k -> new LinkedHashMap<>())
          .put(row[1], Double.parseDouble(row[2]));
    }
    return result;
  }

  @Override
  public Map<String, Double> materialStock() {
    Map<String, Double> result = new LinkedHashMap<>();
    for (Map.Entry<String, Double> e : query("SELECT name, stock FROM material "
        + "ORDER BY material_id", rs -> Map.entry(rs.getString(1), rs.getDouble(2)))) {
      result.put(e.getKey(), e.getValue());
    }
    return result;
  }

  @Override
  public String rebarMaterial() {
    return query("SELECT name FROM material WHERE kind = 'арматура' ORDER BY material_id LIMIT 1",
        rs -> rs.getString(1)).get(0);
  }

  @Override
  public List<Form> forms() {
    return query("SELECT f.inventory_no, l.name, ft.code, ft.places FROM form f "
        + "JOIN form_type ft USING (form_type_id) JOIN production_line l USING (line_id) "
        + "WHERE f.state = 'исправна' ORDER BY f.form_id",
        rs -> new Form(rs.getString(1), rs.getString(2),
            new FormType(rs.getString(3), rs.getInt(4))));
  }

  @Override
  public List<CuringChamber> chambers() {
    return query("SELECT c.name, l.name, c.capacity FROM curing_chamber c "
        + "JOIN production_line l USING (line_id) ORDER BY c.chamber_id",
        rs -> new CuringChamber(rs.getString(1), rs.getString(2), rs.getInt(3)));
  }

  @Override
  public List<OrderItem> orderItems() {
    return query(ITEMS, rs -> new OrderItem(rs.getString(1), rs.getInt(2), rs.getString(3),
        rs.getInt(4), rs.getDate(5).toLocalDate()));
  }

  @Override
  public Repository<String, Order> orders() {
    return new JdbcOrderRepository(connection);
  }

  @Override
  public Map<String, Map.Entry<String, List<Double>>> strengthSeries() {
    Map<String, String> marks = new LinkedHashMap<>();
    Map<String, List<Double>> values = new LinkedHashMap<>();
    for (String[] row : query("SELECT b.batch_no, p.mark, r.strength_mpa::text "
        + "FROM strength_test t JOIN batch b USING (batch_id) JOIN product p USING (product_id) "
        + "JOIN test_result r USING (test_id) WHERE t.kind = 'отпускная' "
        + "ORDER BY b.batch_no, t.test_id, r.sample_no",
        rs -> new String[] {rs.getString(1), rs.getString(2), rs.getString(3)})) {
      marks.putIfAbsent(row[0], row[1]);
      values.computeIfAbsent(row[0], k -> new ArrayList<>()).add(Double.parseDouble(row[2]));
    }
    Map<String, Map.Entry<String, List<Double>>> result = new LinkedHashMap<>();
    marks.forEach((batch, mark) -> result.put(batch,
        Map.entry(mark, List.copyOf(values.get(batch)))));
    return result;
  }

  @Override
  public List<StorageStack> stacks() {
    return query("SELECT sp.stack_no, sp.zone, p.mark FROM storage_place sp "
        + "LEFT JOIN product p USING (product_id) ORDER BY sp.stack_no",
        rs -> new StorageStack(rs.getString(1), rs.getString(2), rs.getString(3)));
  }

  @Override
  public List<Vehicle> vehicles() {
    return query("SELECT plate, capacity_t FROM vehicle ORDER BY vehicle_id",
        rs -> new Vehicle(rs.getString(1), rs.getDouble(2)));
  }

  @Override
  public List<IncomingBatch> warehouseBatches() {
    return query("SELECT p.mark, b.batch_no, b.made_on, b.quantity FROM batch b "
        + "JOIN product p USING (product_id) WHERE EXISTS (SELECT 1 FROM placement pm "
        + "WHERE pm.batch_id = b.batch_id) ORDER BY b.batch_id",
        rs -> new IncomingBatch(rs.getString(1), rs.getString(2),
            rs.getDate(3).toLocalDate(), rs.getInt(4)));
  }
}
