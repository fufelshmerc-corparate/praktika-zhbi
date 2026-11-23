package ru.mirea.zhbi.model;

/**
 * Набор характеристик изделия для передачи в конструктор.
 *
 * <p>record — неизменяемый класс данных: компилятор сам создаёт поля,
 * конструктор, методы доступа, equals, hashCode и toString.
 *
 * @param mark марка изделия
 * @param name наименование
 * @param volumeM3 объём бетона, м3
 * @param massT масса, т
 * @param concreteClass класс бетона
 * @param formType тип формы
 * @param rebarKg расход арматуры на штуку, кг
 * @param releasePct отпускная прочность, % от класса
 * @param releaseDays выдержка до отпускной прочности после ТВО, сут
 * @param maxStack предельное число изделий в штабеле
 */
public record ProductSpec(String mark, String name, double volumeM3, double massT,
    ConcreteClass concreteClass, String formType, double rebarKg, int releasePct,
    int releaseDays, int maxStack) {
}
