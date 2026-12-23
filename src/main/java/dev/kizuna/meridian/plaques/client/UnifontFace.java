package dev.kizuna.meridian.plaques.client;

import dev.kizuna.meridian.plaques.text.GlyphFace;
import dev.kizuna.meridian.plaques.text.GlyphInk;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.ZipInputStream;

/** 最后的后备：原版自带的点阵字，几乎什么字都有。 */
final class UnifontFace implements GlyphFace {
    private static final int ROWS = 16;
    private static final int BITS_PER_DIGIT = 4;
    private static final int HEX = 16;
    private final Map<Integer, String> rows = new HashMap<>();

    /** 读原版的 unifont.zip：每行「码位:点阵」。 */
    static UnifontFace read(InputStream archive) throws IOException {
        var face = new UnifontFace();
        try (var zip = new ZipInputStream(archive)) {
            for (var entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                if (!entry.getName().endsWith(".hex")) {
                    continue;
                }
                var lines = new BufferedReader(new InputStreamReader(zip, StandardCharsets.US_ASCII));
                for (String line = lines.readLine(); line != null; line = lines.readLine()) {
                    int colon = line.indexOf(':');
                    if (colon > 0) {
                        face.rows.put(Integer.parseInt(line, 0, colon, HEX), line.substring(colon + 1));
                    }
                }
            }
        }
        return face;
    }

    @Override
    public boolean has(int character) {
        return rows.containsKey(character);
    }

    @Override
    public GlyphInk ink(int character, int emPixels) {
        String dots = rows.get(character);
        if (dots == null) {
            return null;
        }
        int digits = dots.length() / ROWS;
        int columns = digits * BITS_PER_DIGIT;
        int left = columns;
        int right = -1;
        int top = ROWS;
        int bottom = -1;
        for (int y = 0; y < ROWS; y++) {
            for (int x = 0; x < columns; x++) {
                if (dot(dots, digits, x, y)) {
                    left = Math.min(left, x);
                    right = Math.max(right, x);
                    top = Math.min(top, y);
                    bottom = Math.max(bottom, y);
                }
            }
        }
        if (right < 0) {
            return null;
        }
        int width = Math.max(1, (right - left + 1) * emPixels / ROWS);
        int height = Math.max(1, (bottom - top + 1) * emPixels / ROWS);
        byte[] coverage = new byte[width * height];
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                if (dot(dots, digits, left + x * (right - left + 1) / width, top + y * (bottom - top + 1) / height)) {
                    coverage[y * width + x] = (byte) 0xFF;
                }
            }
        }
        return new GlyphInk(width, height, coverage);
    }

    private static boolean dot(String dots, int digits, int x, int y) {
        int digit = Character.digit(dots.charAt(y * digits + x / BITS_PER_DIGIT), HEX);
        return (digit >> BITS_PER_DIGIT - 1 - x % BITS_PER_DIGIT & 1) != 0;
    }
}
