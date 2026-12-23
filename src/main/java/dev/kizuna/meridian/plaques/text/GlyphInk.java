package dev.kizuna.meridian.plaques.text;

/** 一个字的墨迹，四周没有空边；coverage 逐行存，0～255。 */
public record GlyphInk(int width, int height, byte[] coverage) {
    public GlyphInk {
        if (coverage.length != width * height) {
            throw new IllegalArgumentException("墨迹大小不对：" + width + "×" + height + " / " + coverage.length);
        }
    }
}
