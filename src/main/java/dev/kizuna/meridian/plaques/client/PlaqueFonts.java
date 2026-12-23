package dev.kizuna.meridian.plaques.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.kizuna.meridian.plaques.PlaquesMod;
import dev.kizuna.meridian.plaques.text.GlyphChain;
import dev.kizuna.meridian.plaques.text.GlyphFace;
import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 匾上能用的字体。每种一个 {@code assets/<命名空间>/plaque_fonts/<名>.json}：
 * file（字体文件）、name（界面上的名字）、order（排序）、listed（界面里列不列）。资源包加一个就多一种。
 */
final class PlaqueFonts {
    private static final Logger LOGGER = LoggerFactory.getLogger("meridian_plaques");
    private static final String FOLDER = "plaque_fonts";
    private static final String SUFFIX = ".json";
    private static final Identifier FALLBACK = PlaquesMod.id("hei");
    private static final Identifier SMALL = PlaquesMod.id("small");
    private static final Identifier UNIFONT = Identifier.withDefaultNamespace("font/unifont.zip");
    private static final Map<Identifier, Font> FONTS = new HashMap<>();
    private static GlyphChain chain = new GlyphChain(LOGGER::warn);
    private static ResourceManager resources;
    private static GlyphFace unifont;

    private PlaqueFonts() {
    }

    private static final class Font {
        private final Identifier file;
        private final Component name;
        private final int order;
        private final boolean listed;
        private GlyphFace face;
        private boolean broken;

        private Font(JsonObject json) {
            file = Identifier.parse(json.get("file").getAsString());
            name = Component.translatable(json.get("name").getAsString());
            order = json.has("order") ? json.get("order").getAsInt() : 0;
            listed = !json.has("listed") || json.get("listed").getAsBoolean();
        }
    }

    /** 资源重载：重读清单，字体文件用到时再开。 */
    static void reload(ResourceManager manager) {
        FONTS.values().forEach(font -> {
            if (font.face != null) {
                font.face.close();
            }
        });
        FONTS.clear();
        unifont = null;
        resources = manager;
        chain = new GlyphChain(LOGGER::warn);
        manager.listResources(FOLDER, id -> id.getPath().endsWith(SUFFIX)).forEach((id, resource) -> {
            String path = id.getPath();
            var name = Identifier.fromNamespaceAndPath(id.getNamespace(),
                    path.substring(FOLDER.length() + 1, path.length() - SUFFIX.length()));
            try (Reader reader = resource.openAsReader()) {
                FONTS.put(name, new Font(JsonParser.parseReader(reader).getAsJsonObject()));
            } catch (IOException | RuntimeException failure) {
                LOGGER.warn("匾的字体清单 {} 读不了，跳过", id, failure);
            }
        });
    }

    /** 界面里列出来的字体，按 order 排。 */
    static List<Identifier> listed() {
        return FONTS.entrySet().stream().filter(entry -> entry.getValue().listed)
                .sorted(Comparator.comparingInt((Map.Entry<Identifier, Font> entry) -> entry.getValue().order)
                        .thenComparing(Map.Entry::getKey))
                .map(Map.Entry::getKey).toList();
    }

    static Component name(Identifier font) {
        Font known = FONTS.get(font);
        return known == null ? Component.literal(font.toString()) : known.name;
    }

    /** 正文用的字体：首选 → 黑体 → 小字体 → 原版点阵字 → 空框。 */
    static GlyphFace forText(Identifier font, int character) {
        return pick(font, character, FALLBACK, SMALL);
    }

    static GlyphFace forSignature(int character) {
        return pick(SMALL, character, FALLBACK);
    }

    private static GlyphFace pick(Identifier font, int character, Identifier... others) {
        GlyphFace preferred = open(font);
        if (preferred != null && preferred.has(character)) {
            return preferred;
        }
        List<GlyphFace> faces = new ArrayList<>();
        faces.add(preferred);
        for (Identifier other : others) {
            faces.add(open(other));
        }
        faces.add(unifont());
        return chain.pick(font.toString(), character, faces);
    }

    private static GlyphFace open(Identifier id) {
        Font font = FONTS.get(id);
        if (font == null || font.broken) {
            return null;
        }
        if (font.face == null) {
            try (var stream = resources.open(font.file)) {
                font.face = new FreeTypeFace(stream.readAllBytes());
            } catch (IOException | RuntimeException failure) {
                font.broken = true;
                LOGGER.warn("字体文件 {} 打不开，改用后备字体", font.file, failure);
            }
        }
        return font.face;
    }

    private static GlyphFace unifont() {
        if (unifont == null) {
            try (var stream = resources.open(UNIFONT)) {
                unifont = UnifontFace.read(stream);
            } catch (IOException | RuntimeException failure) {
                LOGGER.warn("原版点阵字读不了", failure);
                unifont = new UnifontFace();
            }
        }
        return unifont;
    }
}
