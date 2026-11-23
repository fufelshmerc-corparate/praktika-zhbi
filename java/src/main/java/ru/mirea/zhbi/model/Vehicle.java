package ru.mirea.zhbi.model;

/**
 * Транспортное средство.
 *
 * @param plate госномер
 * @param capacityT грузоподъёмность, т
 */
public record Vehicle(String plate, double capacityT) {
}
