package dev.kizuna.meridian.plaques.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.kizuna.meridian.plaques.PlaquesMod;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.server.packs.resources.ResourceManager;
import org.joml.Vector3f;

/** 每款匾上写字的那一面，由模型脚本量好写在 text_faces.json 里（朝北时的方块像素）。 */
final class TextFaces {
    private static final float BLOCK = 16;
    private static final Map<String, Face> FACES = new HashMap<>();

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

    static void reload(ResourceManager manager) {
        FACES.clear();
        try (var reader = manager.openAsReader(PlaquesMod.id("text_faces.json"))) {
            for (var entry : JsonParser.parseReader(reader).getAsJsonObject().entrySet()) {
                JsonObject json = entry.getValue().getAsJsonObject();
                JsonArray quad = json.getAsJsonArray("quad");
                FACES.put(entry.getKey(), new Face(corner(quad, 0), corner(quad, 1), corner(quad, 2), corner(quad, 3)));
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

    static Face get(String key) {
        return FACES.get(key);
    }
}
