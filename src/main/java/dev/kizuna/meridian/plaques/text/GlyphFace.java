package dev.kizuna.meridian.plaques.text;

/** 一种字体：有没有这个字，画成多大。 */
public interface GlyphFace extends AutoCloseable {
    boolean has(int character);

    /** 墨迹较长的一边画成 size 像素时的墨迹；画不出来返回 null。 */
    GlyphInk ink(int character, int emPixels);

    /** 字身 em 像素时，这个字墨迹较长的一边有几像素。 */
    default int extent(int character, int emPixels) {
        GlyphInk ink = ink(character, emPixels);
        return ink == null ? 0 : Math.max(ink.width(), ink.height());
    }

    @Override
    default void close() {
    }
}
