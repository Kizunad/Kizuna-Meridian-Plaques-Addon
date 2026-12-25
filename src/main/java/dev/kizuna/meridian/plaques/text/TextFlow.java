package dev.kizuna.meridian.plaques.text;

/** 一面字怎么排。 */
public enum TextFlow {
    /** 横写一行，字多了分两行。 */
    ROW,
    /** 竖写一列。 */
    COLUMN,
    /** 碑额：四个字排成两列，三个字以内竖写一列。 */
    GRID,
    /** 碑文：小字，竖写，从右往左换列。 */
    BODY
}
