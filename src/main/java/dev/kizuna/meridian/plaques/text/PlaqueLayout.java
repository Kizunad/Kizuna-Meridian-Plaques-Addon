package dev.kizuna.meridian.plaques.text;

import java.util.ArrayList;
import java.util.List;

/** 字往哪儿放。单位是贴图像素，左上角为原点。 */
public final class PlaqueLayout {
    private static final float SIGNATURE_STRIP = 0.24F;
    /** 横写超过这么多字就分两行。 */
    private static final int ONE_ROW = 5;
    private static final float COLUMN_PITCH = 1.12F;
    private static final float WIDEST_PITCH = 1.7F;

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

    /** 碑额：四个字从右往左两列，三个字以内一列。 */
    public static List<Spot> grid(String text, int width, int height) {
        int[] characters = text.codePoints().toArray();
        if (characters.length < 4) {
            return text(text, width, height, true, true, false);
        }
        float cell = Math.min(width, height) / 2F;
        List<Spot> spots = new ArrayList<>();
        for (int index = 0; index < characters.length; index++) {
            spots.add(new Spot(characters[index], width * (index < 2 ? 0.75F : 0.25F),
                    height * (index % 2 == 0 ? 0.25F : 0.75F), cell));
        }
        return spots;
    }

    /**
     * 碑文：挑放得下的最大字号，一行一列从右往左；一列写不完的接到下一列。
     * 列距比字距宽一点，看得出是竖着念。
     */
    public static List<Spot> body(String body, int width, int height) {
        List<int[]> lines = body.lines().map(line -> line.codePoints().toArray()).toList();
        int longest = lines.stream().mapToInt(line -> line.length).max().orElse(0);
        if (longest == 0) {
            return List.of();
        }
        int bestRows = longest;
        float best = 0;
        for (int rows = 1; rows <= longest; rows++) {
            float cell = Math.min((float) height / rows, width / (columns(lines, rows) * COLUMN_PITCH));
            if (cell > best) {
                best = cell;
                bestRows = rows;
            }
        }
        int columns = columns(lines, bestRows);
        float pitch = Math.min((float) width / columns, best * WIDEST_PITCH);
        float left = (width + pitch * columns) / 2;
        List<Spot> spots = new ArrayList<>();
        int column = 0;
        for (int[] line : lines) {
            for (int index = 0; index < line.length; index++) {
                if (index > 0 && index % bestRows == 0) {
                    column++;
                }
                spots.add(new Spot(line[index], left - pitch * (column + 0.5F),
                        best * (index % bestRows + 0.5F), best));
            }
            column++;
        }
        return spots;
    }

    private static int columns(List<int[]> lines, int rows) {
        return lines.stream().mapToInt(line -> (line.length + rows - 1) / rows).sum();
    }
}
