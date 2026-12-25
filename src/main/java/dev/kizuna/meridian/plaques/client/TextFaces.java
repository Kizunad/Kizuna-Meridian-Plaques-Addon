package dev.kizuna.meridian.plaques.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.kizuna.meridian.plaques.PlaquesMod;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import org.joml.Vector3f;

/** 每款匾上写字的那一面，由模型脚本量好写在 text_faces.json 里（朝北时的方块像素）。 */
final class TextFaces {
    private static final float BLOCK = 16;
    private static final Map<String, Sides> SIDES = new HashMap<>();

    private TextFaces() {
    }

    /** 四角按看匾的人的左上、右上、右下、左下排，单位是格。 */
    record Face(Vector3f topLeft, Vector3f topRight, Vector3f bottomRight, Vector3f bottomLeft) {
        float width() {
            return topLeft.distance(topRight);
        }

        float height() {
            return topLeft.distance(bottomLeft);
        }
    }

    /** 一块匾上要写字的几面。back 是背面同一段字，body 是碑文，cloth 是会摆的布；没有的是 null 或空。 */
    record Sides(Face front, Face back, Face body, List<Strip> cloth) {
        /** 布从哪儿垂下来。 */
        float clothTop() {
            return (float) cloth.stream().mapToDouble(Strip::top).max().orElse(0);
        }
    }

    /** 布的一块：在 x = 0.5 的平面上，front、back 是 z。 */
    record Strip(Identifier texture, float front, float back, float top, float bottom) {
    }

    static void reload(ResourceManager manager) {
        SIDES.clear();
        try (var reader = manager.openAsReader(PlaquesMod.id("text_faces.json"))) {
            for (var entry : JsonParser.parseReader(reader).getAsJsonObject().entrySet()) {
                JsonObject json = entry.getValue().getAsJsonObject();
                List<Strip> cloth = new ArrayList<>();
                if (json.has("cloth")) {
                    json.getAsJsonArray("cloth").forEach(each -> cloth.add(strip(each.getAsJsonObject())));
                }
                SIDES.put(entry.getKey(), new Sides(face(json), json.has("back") ? quad(json.getAsJsonArray("back")) : null,
                        json.has("body") ? face(json.getAsJsonObject("body")) : null, List.copyOf(cloth)));
            }
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }

    private static Vector3f corner(JsonArray quad, int index) {
        JsonArray point = quad.get(index).getAsJsonArray();
        return new Vector3f(point.get(0).getAsFloat(), point.get(1).getAsFloat(), point.get(2).getAsFloat())
                .div(BLOCK);
    }

    private static Face face(JsonObject json) {
        return quad(json.getAsJsonArray("quad"));
    }

    private static Face quad(JsonArray quad) {
        return new Face(corner(quad, 0), corner(quad, 1), corner(quad, 2), corner(quad, 3));
    }

    private static Strip strip(JsonObject json) {
        return new Strip(PlaquesMod.id("textures/block/" + json.get("texture").getAsString() + ".png"),
                json.get("front").getAsFloat() / BLOCK, json.get("back").getAsFloat() / BLOCK,
                json.get("top").getAsFloat() / BLOCK, json.get("bottom").getAsFloat() / BLOCK);
    }

    static Sides get(String key) {
        return SIDES.get(key);
    }
}
