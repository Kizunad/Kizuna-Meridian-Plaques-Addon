package dev.kizuna.meridian.plaques.client;

import dev.kizuna.meridian.plaques.Inscription;
import dev.kizuna.meridian.plaques.ReadingDirection;
import dev.kizuna.meridian.plaques.text.InkMask;
import dev.kizuna.meridian.plaques.text.PlaqueLayout;
import dev.kizuna.meridian.plaques.text.TextFlow;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 每种写法烘一次字，之后每帧只从共用的大图上取。远处用缩小的几级，用到哪级才传哪级；
 * 哪级一阵子没人看就收回哪级。
 */
final class PlaqueTextures {
    static final int PIXELS_PER_BLOCK = 192;
    /** 每一级加浓多少：近看照字体原样，越远越浓，不然细笔画的书法远看只剩一片灰。 */
    private static final float[] STRENGTH = {1, 1, 1.2F, 1.4F, 1.5F};
    private static final int LEVELS = STRENGTH.length;
    private static final long UNUSED_NANOS = 20_000_000_000L;
    private static final long SWEEP_NANOS = 2_000_000_000L;
    private static final Map<Key, Baked> BAKED = new HashMap<>();
    private static long lastSweep;
    private static long bakes;
    private static long bakeNanos;

    private PlaqueTextures() {
    }

    private record Key(Inscription inscription, int width, int height, TextFlow flow, int rgb) {
    }

    private static final class Baked {
        private final List<InkMask> masks = new ArrayList<>();
        private final PlaqueSheets.Strip[] levels = new PlaqueSheets.Strip[LEVELS];
        private final long[] used = new long[LEVELS];
    }

    /** 字在大图上的位置；level 0 最清楚，每大一级缩一半。没字时返回 null。 */
    static PlaqueSheets.Strip get(Inscription inscription, float width, float height, TextFlow flow, int rgb, int level) {
        if (flow == TextFlow.BODY ? inscription.body().isEmpty()
                : inscription.text().isEmpty() && inscription.signature().isEmpty()) {
            return null;
        }
        long now = System.nanoTime();
        sweep(now);
        Baked baked = BAKED.computeIfAbsent(new Key(inscription, Math.round(width * PIXELS_PER_BLOCK),
                Math.round(height * PIXELS_PER_BLOCK), flow, rgb), PlaqueTextures::bake);
        int wanted = Math.clamp(level, 0, LEVELS - 1);
        baked.used[wanted] = now;
        if (baked.levels[wanted] == null) {
            long start = System.nanoTime();
            while (baked.masks.size() <= wanted) {
                baked.masks.add(baked.masks.getLast().halved());
            }
            baked.levels[wanted] = PlaqueSheets.add(baked.masks.get(wanted).stronger(STRENGTH[wanted]), rgb);
            bakeNanos += System.nanoTime() - start;
        }
        return baked.levels[wanted];
    }

    private static Baked bake(Key key) {
        long start = System.nanoTime();
        Inscription inscription = key.inscription;
        boolean rightToLeft = inscription.direction() == ReadingDirection.RIGHT_TO_LEFT;
        InkMask mask = InkMask.blank(key.width, key.height);
        if (key.flow == TextFlow.BODY) {
            mask.draw(PlaqueLayout.body(inscription.body(), key.width, key.height), PlaqueFonts::forSignature, 1);
        } else {
            mask.draw(key.flow == TextFlow.GRID ? PlaqueLayout.grid(inscription.text(), key.width, key.height)
                            : PlaqueLayout.text(inscription.text(), key.width, key.height,
                                    key.flow == TextFlow.COLUMN, rightToLeft, !inscription.signature().isEmpty()),
                    character -> PlaqueFonts.forText(inscription.font(), character),
                    (float) inscription.scale() / Inscription.FULL_SCALE);
            mask.draw(PlaqueLayout.signature(inscription.signature(), key.width, key.height, rightToLeft),
                    PlaqueFonts::forSignature, 1);
        }
        var baked = new Baked();
        baked.masks.add(mask);
        bakes++;
        bakeNanos += System.nanoTime() - start;
        return baked;
    }

    private static void sweep(long now) {
        if (now - lastSweep < SWEEP_NANOS) {
            return;
        }
        lastSweep = now;
        BAKED.values().removeIf(baked -> release(baked, now - UNUSED_NANOS));
    }

    /** 收回从那时起没再用过的几级；一级不剩时返回 true。 */
    private static boolean release(Baked baked, long since) {
        boolean empty = true;
        for (int level = 0; level < LEVELS; level++) {
            if (baked.levels[level] != null && baked.used[level] - since <= 0) {
                PlaqueSheets.remove(baked.levels[level]);
                baked.levels[level] = null;
            }
            empty &= baked.levels[level] == null;
        }
        return empty;
    }

    /** 换了资源包：字体可能变了，全部重烘。 */
    static void clear() {
        long now = System.nanoTime();
        BAKED.values().forEach(baked -> release(baked, now));
        BAKED.clear();
    }

    static Stats stats() {
        return new Stats(BAKED.size(), PlaqueSheets.count(), bakes, bakeNanos);
    }

    /** 量性能用：现存几种写法、几张大图，一共烘过几次、花了多久。 */
    record Stats(int inscriptions, int sheets, long bakes, long bakeNanos) {
    }
}
