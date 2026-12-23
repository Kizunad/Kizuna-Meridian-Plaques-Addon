package dev.kizuna.meridian.plaques.text;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

/** 依次找有这个字的字体。首选字体缺字时用后面的，每种字体只报一次；全都没有就画空框。 */
public final class GlyphChain {
    private static final int BOX_MARGIN = 10;
    private static final int BOX_STROKE = 16;
    private final Set<String> reported = new HashSet<>();
    private final Consumer<String> warn;

    public GlyphChain(Consumer<String> warn) {
        this.warn = warn;
    }

    /** 找字体；faces 第一个是首选，可能为 null（字体没装上）。 */
    public GlyphFace pick(String fontName, int character, List<GlyphFace> faces) {
        for (int index = 0; index < faces.size(); index++) {
            GlyphFace face = faces.get(index);
            if (face != null && face.has(character)) {
                if (index > 0) {
                    report(fontName, character);
                }
                return face;
            }
        }
        report(fontName, character);
        return HollowBox.INSTANCE;
    }

    private void report(String fontName, int character) {
        if (reported.add(fontName)) {
            warn.accept("字体 " + fontName + " 写不出「" + Character.toString(character) + "」，改用后备字体（此后不再提示）");
        }
    }

    /** 哪种字体都没有的字。 */
    enum HollowBox implements GlyphFace {
        INSTANCE;

        @Override
        public boolean has(int character) {
            return true;
        }

        @Override
        public GlyphInk ink(int character, int emPixels) {
            int side = Math.max(1, emPixels - emPixels / BOX_MARGIN);
            int stroke = Math.max(1, emPixels / BOX_STROKE);
            byte[] coverage = new byte[side * side];
            for (int y = 0; y < side; y++) {
                for (int x = 0; x < side; x++) {
                    if (Math.min(Math.min(x, y), Math.min(side - 1 - x, side - 1 - y)) < stroke) {
                        coverage[y * side + x] = (byte) 0xFF;
                    }
                }
            }
            return new GlyphInk(side, side, coverage);
        }
    }
}
