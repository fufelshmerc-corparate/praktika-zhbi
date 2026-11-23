package ru.mirea.zhbi.model;

import java.util.Objects;

/**
 * Абстрактное железобетонное изделие (сущность «Изделие»).
 *
 * <p>Общие для всех изделий поля и поведение собраны здесь, а то, что
 * отличается у плит, блоков, свай и т.д., задают подклассы, переопределяя
 * абстрактные методы (полиморфизм).
 */
public abstract class PrecastProduct {
  private final String mark;
  private final String name;
  private final double volumeM3;
  private final double massT;
  private final ConcreteClass concreteClass;
  private final String formType;
  private final double rebarKg;
  private final int releasePct;
  private final int releaseDays;
  private final int maxStack;

  /**
   * Создаёт изделие.
   *
   * @param spec характеристики изделия
   */
  protected PrecastProduct(ProductSpec spec) {
    Objects.requireNonNull(spec, "spec");
    if (spec.volumeM3() <= 0 || spec.massT() <= 0 || spec.maxStack() <= 0) {
      throw new IllegalArgumentException("Объём, масса и высота штабеля должны быть > 0");
    }
    this.mark = spec.mark();
    this.name = spec.name();
    this.volumeM3 = spec.volumeM3();
    this.massT = spec.massT();
    this.concreteClass = spec.concreteClass();
    this.formType = spec.formType();
    this.rebarKg = spec.rebarKg();
    this.releasePct = spec.releasePct();
    this.releaseDays = spec.releaseDays();
    this.maxStack = spec.maxStack();
  }

  /**
   * Вид изделия; у каждого подкласса свой.
   *
   * @return вид изделия
   */
  public abstract ProductCategory category();

  /**
   * Способ складирования изделия (зависит от вида изделия).
   *
   * @return краткое правило складирования
   */
  public abstract String storageRule();

  /**
   * Нормируемая отпускная прочность: класс бетона, умноженный на долю от него.
   *
   * @return прочность, МПа
   */
  public double releaseStrengthMpa() {
    return concreteClass.strengthMpa() * releasePct / 100.0;
  }

  public String mark() {
    return mark;
  }

  public String name() {
    return name;
  }

  public double volumeM3() {
    return volumeM3;
  }

  public double massT() {
    return massT;
  }

  public ConcreteClass concreteClass() {
    return concreteClass;
  }

  public String formType() {
    return formType;
  }

  public double rebarKg() {
    return rebarKg;
  }

  public int releaseDays() {
    return releaseDays;
  }

  public int maxStack() {
    return maxStack;
  }

  @Override
  public String toString() {
    return getClass().getSimpleName() + "[" + mark + ", " + category().title() + "]";
  }
}
