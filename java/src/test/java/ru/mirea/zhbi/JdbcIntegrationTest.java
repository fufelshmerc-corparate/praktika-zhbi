package ru.mirea.zhbi;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import ru.mirea.zhbi.data.DataProvider;
import ru.mirea.zhbi.data.DbConfig;
import ru.mirea.zhbi.data.InMemoryDataProvider;
import ru.mirea.zhbi.data.JdbcDataProvider;
import ru.mirea.zhbi.exception.ZhbiException;
import ru.mirea.zhbi.model.Order;
import ru.mirea.zhbi.model.OrderStatus;
import ru.mirea.zhbi.model.PrecastProduct;
import ru.mirea.zhbi.repository.JdbcOrderRepository;

/**
 * Интеграционные тесты с БД zhbi_factory. Выполняются, только если в окружении
 * заданы параметры подключения ({@link DbConfig#configured()}); изменения
 * откатываются.
 */
class JdbcIntegrationTest {
  private Connection connection;
  private DataProvider db;
  private final DataProvider mem = new InMemoryDataProvider();

  @BeforeEach
  void open() throws SQLException {
    Assumptions.assumeTrue(DbConfig.configured(), "БД не настроена (ZHBI_DB_USER)");
    connection = DbConfig.connect();
    connection.setAutoCommit(false);
    db = new JdbcDataProvider(connection);
  }

  @AfterEach
  void close() throws SQLException {
    if (connection != null) {
      connection.rollback();
      connection.close();
    }
  }

  private static <T> List<String> project(List<T> list, Function<T, String> f) {
    return list.stream().map(f).collect(Collectors.toList());
  }

  @Test
  void referenceDataEqualsInMemory() {
    assertEquals(mem.planStart(), db.planStart());
    Function<PrecastProduct, String> p = x -> x.mark() + "|" + x.category() + "|" + x.volumeM3()
        + "|" + x.massT() + "|" + x.concreteClass() + "|" + x.formType() + "|" + x.rebarKg()
        + "|" + x.releaseDays() + "|" + x.maxStack();
    assertEquals(project(mem.products().findAll(), p), project(db.products().findAll(), p));
    assertEquals(mem.recipes(), db.recipes());
    assertEquals(mem.materialStock(), db.materialStock());
    assertEquals(mem.rebarMaterial(), db.rebarMaterial());
    assertEquals(project(mem.forms(), f -> f.id() + f.type().code() + f.formsPerDay()),
        project(db.forms(), f -> f.id() + f.type().code() + f.formsPerDay()));
    assertEquals(project(mem.chambers(), c -> c.id() + c.formsPerDay()),
        project(db.chambers(), c -> c.id() + c.formsPerDay()));
  }

  @Test
  void operationalDataEqualsInMemory() {
    assertEquals(mem.orderItems(), db.orderItems());
    assertEquals(mem.orders().findAll(), db.orders().findAll());
    assertEquals(mem.strengthSeries(), db.strengthSeries());
    assertEquals(project(mem.stacks(), s -> s.id() + s.zone() + s.size()),
        project(db.stacks(), s -> s.id() + s.zone() + s.size()));
    assertEquals(mem.vehicles(), db.vehicles());
    assertEquals(mem.warehouseBatches(), db.warehouseBatches());
  }

  @Test
  void orderRepositoryUpdateInsertAndUnknownCustomer() {
    JdbcOrderRepository repo = new JdbcOrderRepository(connection);
    Order z101 = repo.findById("З-101").orElseThrow();
    repo.save(new Order("З-101", z101.customer(), z101.due().plusDays(1), OrderStatus.READY));
    assertEquals(OrderStatus.READY, repo.findById("З-101").orElseThrow().status());
    int before = repo.findAll().size();
    repo.save(new Order("З-900", z101.customer(), LocalDate.of(2026, 12, 31),
        OrderStatus.ACCEPTED));
    assertEquals(before + 1, repo.findAll().size());
    assertTrue(repo.findById("З-999").isEmpty());
    assertThrows(ZhbiException.class, () -> repo.save(
        new Order("З-901", "Нет такого заказчика", LocalDate.of(2026, 12, 31),
            OrderStatus.ACCEPTED)));
  }

  @Test
  void databaseRejectsInvalidOrderDate() {
    JdbcOrderRepository repo = new JdbcOrderRepository(connection);
    Order z101 = repo.findById("З-101").orElseThrow();
    assertThrows(ZhbiException.class, () -> repo.save(
        new Order("З-101", z101.customer(), LocalDate.of(2000, 1, 1), z101.status())));
  }

  @Test
  void demoOutputFromDbEqualsInMemory() throws Exception {
    String memory = capture(new String[] {"--demo"});
    String database = capture(new String[] {"--demo", "--db"});
    assertEquals(memory, database);
  }

  private static String capture(String[] args) throws Exception {
    PrintStream old = System.out;
    ByteArrayOutputStream buf = new ByteArrayOutputStream();
    try (PrintStream ps = new PrintStream(buf, true, StandardCharsets.UTF_8)) {
      System.setOut(ps);
      Main.main(args);
    } finally {
      System.setOut(old);
    }
    return buf.toString(StandardCharsets.UTF_8);
  }
}
