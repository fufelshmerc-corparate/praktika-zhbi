package ru.mirea.zhbi.repository;

import java.util.List;
import java.util.Optional;

/**
 * Хранилище объектов одного типа (паттерн «Репозиторий»).
 *
 * <p>Сервисы работают с этим интерфейсом и не знают, где лежат данные: в
 * памяти, как сейчас, или в PostgreSQL, как будет на этапе 4.
 *
 * @param <K> тип ключа
 * @param <T> тип объекта
 */
public interface Repository<K, T> {

  /**
   * Сохраняет объект (добавляет или заменяет).
   *
   * @param entity объект
   * @return сохранённый объект
   */
  T save(T entity);

  /**
   * Ищет объект по ключу.
   *
   * @param id ключ
   * @return объект или пустой {@link Optional}
   */
  Optional<T> findById(K id);

  /**
   * Все объекты в порядке добавления.
   *
   * @return неизменяемый список
   */
  List<T> findAll();
}
