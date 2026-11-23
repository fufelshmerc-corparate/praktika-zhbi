package ru.mirea.zhbi.data;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Map;
import java.util.Properties;

/**
 * Параметры подключения к БД только из переменных окружения (пароли в коде не
 * хранятся): {@code ZHBI_JDBC_URL} или {@code PGHOST}, {@code PGPORT},
 * {@code ZHBI_DB}; пользователь {@code ZHBI_DB_USER}, пароль
 * {@code ZHBI_DB_PASSWORD}.
 */
public final class DbConfig {
  private DbConfig() {
  }

  /**
   * Собирает JDBC URL.
   *
   * @param env переменные окружения
   * @return URL
   */
  static String url(Map<String, String> env) {
    String url = env.get("ZHBI_JDBC_URL");
    if (url != null && !url.isBlank()) {
      return url;
    }
    return "jdbc:postgresql://" + env.getOrDefault("PGHOST", "localhost") + ":"
        + env.getOrDefault("PGPORT", "5432") + "/" + env.getOrDefault("ZHBI_DB", "zhbi_factory");
  }

  /**
   * Есть ли в окружении настройки БД (для пропуска интеграционных тестов).
   *
   * @return {@code true}, если задан пользователь БД
   */
  public static boolean configured() {
    return System.getenv("ZHBI_DB_USER") != null;
  }

  /**
   * Открывает соединение; схема {@code zhbi} ставится первой в search_path.
   *
   * @return соединение
   * @throws SQLException при ошибке подключения
   */
  public static Connection connect() throws SQLException {
    Map<String, String> env = System.getenv();
    Properties props = new Properties();
    props.setProperty("user", env.getOrDefault("ZHBI_DB_USER", "zhbi_app"));
    String password = env.get("ZHBI_DB_PASSWORD");
    if (password != null) {
      props.setProperty("password", password);
    }
    props.setProperty("currentSchema", "zhbi");
    props.setProperty("ApplicationName", "zhbi-order-java");
    return DriverManager.getConnection(url(env), props);
  }
}
