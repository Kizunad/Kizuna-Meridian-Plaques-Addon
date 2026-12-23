package dev.kizuna.meridian.plaques.client;

import dev.kizuna.meridian.plaques.PlaqueBlockEntity;
import dev.kizuna.meridian.plaques.PlaqueNetworking;
import dev.kizuna.meridian.plaques.PlaquesMod;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.BlockEntityRendererRegistry;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;

/** 客户端：画字、编辑界面、字体随资源包重载。 */
public final class PlaquesClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        BlockEntityRendererRegistry.register(PlaquesMod.PLAQUE_ENTITY, context -> new PlaqueRenderer());
        ResourceLoader.get(PackType.CLIENT_RESOURCES).registerReloadListener(PlaquesMod.id("plaque_fonts"),
                (ResourceManagerReloadListener) manager -> {
                    PlaqueFonts.reload(manager);
                    TextFaces.reload(manager);
                    PlaqueTextures.clear();
                });
        ClientPlayNetworking.registerGlobalReceiver(PlaqueNetworking.OpenEditor.TYPE, (payload, context) -> {
            if (context.client().level.getBlockEntity(payload.pos()) instanceof PlaqueBlockEntity plaque) {
                context.client().gui.setScreen(new PlaqueEditScreen(plaque));
            }
        });
    }

    /** 量性能用。 */
    public static String textureStats() {
        return PlaqueTextures.stats().toString();
    }
}
