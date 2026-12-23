package dev.kizuna.meridian.plaques.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import dev.kizuna.meridian.plaques.InkColor;
import dev.kizuna.meridian.plaques.Inscription;
import dev.kizuna.meridian.plaques.PlaquesMod;
import dev.kizuna.meridian.plaques.ReadingDirection;
import dev.kizuna.meridian.plaques.text.InkMask;
import dev.kizuna.meridian.plaques.text.PlaqueLayout;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

/**
 * 每种写法烘一次字，之后每帧只贴一张图。远处用缩小的几级，用到哪级才传哪级。
 * 一阵子没人看的收回；贴图名循环用，名字总数不会一直涨。
 */
final class PlaqueTextures {
    static final int PIXELS_PER_BLOCK = 192;
    private static final int LEVELS = 5;
    private static final long UNUSED_NANOS = 20_000_000_000L;
    private static final long SWEEP_NANOS = 2_000_000_000L;
    private static final int OPAQUE_SHIFT = 24;
    private static final Map<Key, Baked> BAKED = new HashMap<>();
    private static final Deque<Identifier> FREE_NAMES = new ArrayDeque<>();
    private static int names;
    private static long lastSweep;
    private static long bakes;
    private static long bakeNanos;

    private PlaqueTextures() {
    }

    private record Key(Inscription inscription, int width, int height, boolean column, boolean old) {
    }

    private static final class Baked {
        private final List<InkMask> masks = new ArrayList<>();
        private final Identifier[] levels = new Identifier[LEVELS];
        private long used;
    }

    /** 字的贴图；level 0 最清楚，每大一级缩一半。没字时返回 null。 */
    static Identifier get(Inscription inscription, float width, float height, boolean column, boolean old, int level) {
        if (inscription.isBlank()) {
            return null;
        }
        long now = System.nanoTime();
        sweep(now);
        Baked baked = BAKED.computeIfAbsent(new Key(inscription, Math.round(width * PIXELS_PER_BLOCK),
                Math.round(height * PIXELS_PER_BLOCK), column, old), PlaqueTextures::bake);
        baked.used = now;
        int wanted = Math.clamp(level, 0, LEVELS - 1);
        if (baked.levels[wanted] == null) {
            long start = System.nanoTime();
            while (baked.masks.size() <= wanted) {
                baked.masks.add(baked.masks.getLast().halved());
            }
            baked.levels[wanted] = upload(baked.masks.get(wanted), inscription.color(), old);
            bakeNanos += System.nanoTime() - start;
        }
        return baked.levels[wanted];
    }

    private static Baked bake(Key key) {
        long start = System.nanoTime();
        Inscription inscription = key.inscription;
        boolean rightToLeft = inscription.direction() == ReadingDirection.RIGHT_TO_LEFT;
        InkMask mask = InkMask.blank(key.width, key.height);
        mask.draw(PlaqueLayout.text(inscription.text(), key.width, key.height, key.column, rightToLeft,
                        !inscription.signature().isEmpty()),
                character -> PlaqueFonts.forText(inscription.font(), character),
                (float) inscription.scale() / Inscription.FULL_SCALE);
        mask.draw(PlaqueLayout.signature(inscription.signature(), key.width, key.height, rightToLeft),
                PlaqueFonts::forSignature, 1);
        var baked = new Baked();
        baked.masks.add(mask);
        bakes++;
        bakeNanos += System.nanoTime() - start;
        return baked;
    }

    private static Identifier upload(InkMask mask, InkColor color, boolean old) {
        var image = new NativeImage(mask.width(), mask.height(), false);
        int rgb = color.rgb(old);
        for (int y = 0; y < mask.height(); y++) {
            for (int x = 0; x < mask.width(); x++) {
                image.setPixel(x, y, mask.at(x, y) << OPAQUE_SHIFT | rgb);
            }
        }
        Identifier name = FREE_NAMES.isEmpty() ? PlaquesMod.id("plaque_text/" + names++) : FREE_NAMES.pop();
        Minecraft.getInstance().getTextureManager().register(name, new SmoothTexture(name, image));
        return name;
    }

    private static final class SmoothTexture extends DynamicTexture {
        private SmoothTexture(Identifier name, NativeImage image) {
            super(name::toString, image);
            sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
        }
    }

    private static void sweep(long now) {
        if (now - lastSweep < SWEEP_NANOS) {
            return;
        }
        lastSweep = now;
        BAKED.values().removeIf(baked -> {
            if (now - baked.used < UNUSED_NANOS) {
                return false;
            }
            release(baked);
            return true;
        });
    }

    private static void release(Baked baked) {
        for (Identifier name : baked.levels) {
            if (name != null) {
                Minecraft.getInstance().getTextureManager().release(name);
                FREE_NAMES.push(name);
            }
        }
    }

    /** 换了资源包：字体可能变了，全部重烘。 */
    static void clear() {
        BAKED.values().forEach(PlaqueTextures::release);
        BAKED.clear();
    }

    static Stats stats() {
        return new Stats(BAKED.size(), names - FREE_NAMES.size(), bakes, bakeNanos);
    }

    /** 量性能用：现存几种写法、几张贴图，一共烘过几次、花了多久。 */
    record Stats(int inscriptions, int textures, long bakes, long bakeNanos) {
    }
}
