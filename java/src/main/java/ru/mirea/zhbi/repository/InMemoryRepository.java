package ru.mirea.zhbi.repository;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

/**
 * Репозиторий в памяти на основе хеш-таблицы {@link LinkedHashMap}: поиск по
 * ключу за O(1), порядок обхода совпадает с порядком добавления.
 *
 * @param <K> тип ключа
 * @param <T> тип объекта
 */
public class InMemoryRepository<K, T> implements Repository<K, T> {
  private final Map<K, T> storage = new LinkedHashMap<>();
  private final Function<T, K> keyExtractor;

  /**
   * Создаёт репозиторий.
   *
   * @param keyExtractor функция, извлекающая ключ из объекта
   */
  public InMemoryRepository(Function<T, K> keyExtractor) {
    this.keyExtractor = keyExtractor;
  }

  @Override
  public T save(T entity) {
    storage.put(keyExtractor.apply(entity), entity);
    return entity;
  }

  @Override
  public Optional<T> findById(K id) {
    return Optional.ofNullable(storage.get(id));
  }

  @Override
  public List<T> findAll() {
    return List.copyOf(storage.values());
  }
}
