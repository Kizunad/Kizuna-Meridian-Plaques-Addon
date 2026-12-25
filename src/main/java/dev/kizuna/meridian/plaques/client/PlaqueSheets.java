package dev.kizuna.meridian.plaques.client;

import com.mojang.blaze3d.GpuFormat;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import dev.kizuna.meridian.plaques.PlaquesMod;
import dev.kizuna.meridian.plaques.text.InkMask;
import dev.kizuna.meridian.plaques.text.SheetPacker;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.Identifier;

/**
 * 所有匾的字拼在几张共用的大图上。一张贴图就要单独画一次，各贴各的话挂满一面墙要画几十次；
 * 拼在一起，同一张大图上的字一次画完。
 */
final class PlaqueSheets {
    private static final int SIZE = 1024;
    /** 字条四周留一圈空，放大取样时不沾到旁边的字。 */
    private static final int MARGIN = 1;
    private static final int OPAQUE_SHIFT = 24;
    private static final List<Sheet> SHEETS = new ArrayList<>();
    /** 大图收掉后名字留着再用，名字总数不会一直涨。 */
    private static final List<Identifier> FREE_NAMES = new ArrayList<>();
    private static int names;

    private PlaqueSheets() {
    }

    /** 大图上的一条字：贴图名和四边的贴图坐标。 */
    record Strip(Identifier texture, float left, float right, float top, float bottom, SheetPacker.Spot spot) {
        float u(float across) {
            return left + (right - left) * across;
        }

        float v(float down) {
            return top + (bottom - top) * down;
        }
    }

    private static final class Sheet extends AbstractTexture {
        private final Identifier name;
        private final int width;
        private final int height;
        private final SheetPacker packer;

        private Sheet(Identifier name, int width, int height) {
            this.name = name;
            this.width = width;
            this.height = height;
            packer = new SheetPacker(width, height);
            var device = RenderSystem.getDevice();
            texture = device.createTexture(name::toString, GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING,
                    GpuFormat.RGBA8_UNORM, width, height, 1, 1);
            textureView = device.createTextureView(texture);
            sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
        }
    }

    static Strip add(InkMask mask, int rgb) {
        int wide = mask.width() + 2 * MARGIN;
        int high = mask.height() + 2 * MARGIN;
        Sheet sheet = null;
        SheetPacker.Spot spot = null;
        for (Sheet candidate : SHEETS) {
            spot = candidate.packer.place(wide, high);
            if (spot != null) {
                sheet = candidate;
                break;
            }
        }
        if (sheet == null) {
            Identifier name = FREE_NAMES.isEmpty() ? PlaquesMod.id("plaque_text/" + names++) : FREE_NAMES.removeLast();
            sheet = new Sheet(name, Math.max(SIZE, wide), Math.max(SIZE, high));
            Minecraft.getInstance().getTextureManager().register(name, sheet);
            SHEETS.add(sheet);
            spot = sheet.packer.place(wide, high);
        }
        try (var image = new NativeImage(wide, high, false)) {
            for (int y = 0; y < high; y++) {
                for (int x = 0; x < wide; x++) {
                    boolean margin = x < MARGIN || y < MARGIN || x >= wide - MARGIN || y >= high - MARGIN;
                    int ink = margin ? 0 : mask.at(x - MARGIN, y - MARGIN);
                    image.setPixel(x, y, ink << OPAQUE_SHIFT | rgb);
                }
            }
            RenderSystem.getDevice().createCommandEncoder().writeToTexture(sheet.getTexture(), image, 0, 0,
                    spot.x(), spot.y());
        }
        return new Strip(sheet.name, (float) (spot.x() + MARGIN) / sheet.width,
                (float) (spot.x() + wide - MARGIN) / sheet.width, (float) (spot.y() + MARGIN) / sheet.height,
                (float) (spot.y() + high - MARGIN) / sheet.height, spot);
    }

    /** 收回一条；整张空了就连大图一起收。 */
    static void remove(Strip strip) {
        SHEETS.removeIf(sheet -> {
            if (!sheet.name.equals(strip.texture())) {
                return false;
            }
            sheet.packer.free(strip.spot());
            if (!sheet.packer.isEmpty()) {
                return false;
            }
            Minecraft.getInstance().getTextureManager().release(sheet.name);
            FREE_NAMES.add(sheet.name);
            return true;
        });
    }

    static int count() {
        return SHEETS.size();
    }
}
