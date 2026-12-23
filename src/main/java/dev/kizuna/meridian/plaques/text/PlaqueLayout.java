package dev.kizuna.meridian.plaques.text;

import java.util.ArrayList;
import java.util.List;

/** 字往哪儿放。单位是贴图像素，左上角为原点。 */
public final class PlaqueLayout {
    private static final float SIGNATURE_STRIP = 0.24F;
    /** 横写超过这么多字就分两行。 */
    private static final int ONE_ROW = 5;

    private PlaqueLayout() {
    }

    /** 一个字：中心和它能占的方格边长。 */
    public record Spot(int character, float x, float y, float cell) {
    }

    /**
     * 正文的位置。所有字同一字号，各占一格，居中。
     *
     * @param signed 有落款时，念完的那一头让出一条
     */
    public static List<Spot> text(String text, int width, int height, boolean column, boolean rightToLeft,
            boolean signed) {
        int[] characters = text.codePoints().toArray();
        if (characters.length == 0) {
            return List.of();
        }
        if (column) {
            float cell = Math.min(width, (float) height / characters.length);
            List<Spot> spots = new ArrayList<>();
            for (int index = 0; index < characters.length; index++) {
                spots.add(new Spot(characters[index], width / 2F,
                        height * (index + 0.5F) / characters.length, cell));
            }
            return spots;
        }
        float strip = signed ? height * SIGNATURE_STRIP : 0;
        float start = signed && rightToLeft ? strip : 0;
        float usable = width - strip;
        int rows = characters.length > ONE_ROW ? 2 : 1;
        int perRow = (characters.length + rows - 1) / rows;
        float cell = Math.min(usable / perRow, (float) height / rows);
        List<Spot> spots = new ArrayList<>();
        for (int index = 0; index < characters.length; index++) {
            int row = index / perRow;
            int inRow = Math.min(perRow, characters.length - row * perRow);
            float along = (index % perRow + 0.5F) / inRow;
            spots.add(new Spot(characters[index], start + usable * (rightToLeft ? 1 - along : along),
                    height * (row + 0.5F) / rows, cell));
        }
        return spots;
    }

    /** 落款：念完的那一头，竖着一小行，靠下。 */
    public static List<Spot> signature(String signature, int width, int height, boolean rightToLeft) {
        int[] characters = signature.codePoints().toArray();
        float strip = height * SIGNATURE_STRIP;
        float x = rightToLeft ? strip / 2 : width - strip / 2;
        List<Spot> spots = new ArrayList<>();
        if (characters.length == 0) {
            return spots;
        }
        float cell = Math.min(strip * 0.8F, (float) height / characters.length);
        float top = height - cell * characters.length;
        for (int index = 0; index < characters.length; index++) {
            spots.add(new Spot(characters[index], x, top + cell * (index + 0.5F), cell));
        }
        return spots;
    }
}
