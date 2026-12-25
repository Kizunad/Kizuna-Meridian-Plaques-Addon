package dev.kizuna.meridian.plaques.text;

import java.util.List;
import java.util.function.IntFunction;

/** 一整块匾的字：只有浓淡，颜色画的时候再上。 */
public record InkMask(int width, int height, byte[] coverage) {
    /** 量墨迹用的字身大小。 */
    private static final int PROBE = 128;
    private static final float FILL = 0.97F;
    private static final int OPAQUE = 0xFF;

    public static InkMask blank(int width, int height) {
        return new InkMask(width, height, new byte[width * height]);
    }

    /** 按墨迹撑满各自的方格，一行字用同一字号，再按墨迹居中。 */
    public void draw(List<PlaqueLayout.Spot> spots, IntFunction<GlyphFace> faces, float scale) {
        int widest = 1;
        for (var spot : spots) {
            widest = Math.max(widest, faces.apply(spot.character()).extent(spot.character(), PROBE));
        }
        for (var spot : spots) {
            int em = Math.max(1, (int) (PROBE * spot.cell() * FILL * scale / widest));
            GlyphInk ink = faces.apply(spot.character()).ink(spot.character(), em);
            if (ink != null) {
                stamp(ink, Math.round(spot.x() - ink.width() / 2F), Math.round(spot.y() - ink.height() / 2F));
            }
        }
    }

    private void stamp(GlyphInk ink, int left, int top) {
        for (int y = Math.max(0, -top); y < ink.height() && top + y < height; y++) {
            for (int x = Math.max(0, -left); x < ink.width() && left + x < width; x++) {
                int target = (top + y) * width + left + x;
                int value = Math.max(coverage[target] & OPAQUE, ink.coverage()[y * ink.width() + x] & OPAQUE);
                coverage[target] = (byte) value;
            }
        }
    }

    /** 缩小一半，给远处用：四点平均，免得远看笔画时有时无。 */
    public InkMask halved() {
        int halfWidth = Math.max(1, width / 2);
        int halfHeight = Math.max(1, height / 2);
        byte[] half = new byte[halfWidth * halfHeight];
        for (int y = 0; y < halfHeight; y++) {
            for (int x = 0; x < halfWidth; x++) {
                int sum = at(2 * x, 2 * y) + at(2 * x + 1, 2 * y) + at(2 * x, 2 * y + 1) + at(2 * x + 1, 2 * y + 1);
                half[y * halfWidth + x] = (byte) (sum / 4);
            }
        }
        return new InkMask(halfWidth, halfHeight, half);
    }

    /** 墨色加浓：细笔画缩小后只剩淡淡一层，补回来；全黑的不变，空白的仍是空白。 */
    public InkMask stronger(float gain) {
        byte[] strong = new byte[coverage.length];
        for (int index = 0; index < strong.length; index++) {
            strong[index] = (byte) Math.min(OPAQUE, Math.round((coverage[index] & OPAQUE) * gain));
        }
        return new InkMask(width, height, strong);
    }

    public int at(int x, int y) {
        return coverage[Math.min(y, height - 1) * width + Math.min(x, width - 1)] & OPAQUE;
    }
}
