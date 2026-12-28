package dev.kizuna.meridian.plaques.clienttest;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import dev.kizuna.meridian.plaques.PlaqueTemplate;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.phys.Vec3;

/**
 * 样板：客栈和镇门的告示牌换成匾。同一处先放原来的模板、再放换了匾的，各沿同一条机位走一遍，两段画面逐帧对得上。
 * 模板抄自城镇仓；要换哪些匾写在 town_sample.json，就是 anchors.json 里 plaque 的写法。
 */
final class TownSample {
    private static final int WIDTH = 1280;
    private static final int HEIGHT = 720;
    private static final int SETTLE = 40;
    private static final int MORNING = 3000;
    private static final int DUSK = 13200;
    private static final int APART = 200;

    /** 机位：站在哪儿、看哪儿，走到下一个机位用几刻。坐标从模板原点算。 */
    private record Key(Vec3 eye, Vec3 target, int ticks) {
    }

    private record Site(String name, int x, List<Key> path) {
    }

    private static final List<Site> SITES = List.of(
            new Site("inn_a", 0, List.of(
                    key(20, 2.62, -34, 20, 4.5, 0, 100), key(20, 2.62, -6, 20, 4.2, 0, 25),
                    key(20, 2.62, -6, 20, 4.2, 0, 50), key(6.5, 2.62, -3.5, 13.5, 7.6, 3.6, 40),
                    key(6.5, 2.62, -3.5, 13.5, 7.6, 3.6, 0))),
            new Site("archway", APART, List.of(
                    key(7.5, 2.62, -48, 7.5, 7.5, 1, 110), key(7.5, 2.62, -8, 7.5, 7.8, 1, 25),
                    key(7.5, 2.62, -8, 7.5, 7.8, 1, 0))),
            new Site("inn_b", APART * 2, List.of(
                    key(16, 2.62, -24, 16, 4.5, 0, 60), key(16, 2.62, -6, 16, 4.2, 0, 20),
                    key(16, 2.62, -6, 16, 4.2, 0, 0))));

    private TownSample() {
    }

    private static Key key(double x, double y, double z, double toX, double toY, double toZ, int ticks) {
        return new Key(new Vec3(x, y, z), new Vec3(toX, toY, toZ), ticks);
    }

    static void film(ClientGameTestContext context, TestSingleplayerContext world) throws IOException {
        // 从空目录拍：上一趟留下的帧混进来，片子就不对了。
        Path out = Path.of("..", "plaques-sample").toAbsolutePath().normalize();
        world.getServer().runCommand("difficulty peaceful");
        var plaques = JsonParser.parseReader(new InputStreamReader(
                TownSample.class.getResourceAsStream("/town_sample.json"), StandardCharsets.UTF_8)).getAsJsonObject();
        for (Site site : SITES) {
            // 先把区块读进来再量地面：没读进来的区块量出来是世界最低处，房子会落进地底。
            BlockPos origin = world.getServer().computeOnServer(server -> {
                server.overworld().getChunkAt(new BlockPos(site.x, 0, 0));
                return new BlockPos(site.x, server.overworld().getHeight(Heightmap.Types.WORLD_SURFACE, site.x, 0) - 1, 0);
            });
            Vec3 start = site.path.getFirst().eye.add(Vec3.atLowerCornerOf(origin));
            world.getServer().runCommand("tp @a " + start.x + " " + (start.y - 1.62) + " " + start.z + " 0 0");
            context.waitTicks(SETTLE);
            for (String version : List.of("before", "after")) {
                world.getServer().runOnServer(server -> {
                    build(server.overworld(), site.name, origin);
                    if (version.equals("after")) {
                        for (JsonElement each : plaques.getAsJsonArray(site.name)) {
                            var plaque = PlaqueTemplate.CODEC.parse(JsonOps.INSTANCE, each).getOrThrow();
                            if (!plaque.place(server.overworld(), origin.offset(plaque.pos()), Rotation.NONE)) {
                                throw new AssertionError(site.name + " 放不下 " + each);
                            }
                        }
                    }
                    clear(server.overworld(), site, origin);
                });
                world.getServer().runCommand("time set " + MORNING);
                walk(context, world, site, origin, Files.createDirectories(out.resolve(site.name + "-" + version)));
                world.getServer().runCommand("time set " + DUSK);
                // 傍晚这张从正面近处拍，门上的匾和联都在画面里。
                stand(context, site.path.get(1), origin);
                context.waitTicks(SETTLE);
                stand(context, site.path.get(1), origin);
                context.takeScreenshot(TestScreenshotOptions.of("sample-" + site.name + "-" + version + "-dusk")
                        .withSize(1920, 1080).disableCounterPrefix());
            }
        }
    }

    private static void build(ServerLevel level, String name, BlockPos origin) {
        var template = level.getStructureManager()
                .get(Identifier.fromNamespaceAndPath("meridian_plaques_clienttest", name)).orElseThrow();
        template.placeInWorld(level, origin, origin, new StructurePlaceSettings().setKnownShape(true),
                RandomSource.create(0), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
    }

    /** 镜头一路都得在空气里，不然拍出来是黑的。 */
    private static void clear(ServerLevel level, Site site, BlockPos origin) {
        for (Key step : steps(site.path)) {
            BlockPos eye = BlockPos.containing(step.eye.add(Vec3.atLowerCornerOf(origin)));
            if (!level.getBlockState(eye).isAir()) {
                throw new AssertionError(site.name + " 的镜头在方块里：" + eye + " " + level.getBlockState(eye));
            }
        }
    }

    private static void walk(ClientGameTestContext context, TestSingleplayerContext world, Site site, BlockPos origin,
            Path frames) {
        List<Key> steps = steps(site.path);
        for (int index = 0; index < steps.size(); index++) {
            Path file = frames.resolve(String.format(Locale.ROOT, "frame-%05d.png", index));
            if (index == 0) {
                stand(context, steps.get(index), origin);
                context.waitTicks(SETTLE);
                world.getConnection().waitForChunksRender();
            }
            stand(context, steps.get(index), origin);
            context.runOnClient(client -> ClientFrames.capture(client, file, WIDTH, HEIGHT));
            context.waitTick();
        }
    }

    private static void stand(ClientGameTestContext context, Key key, BlockPos origin) {
        Vec3 eye = key.eye.add(Vec3.atLowerCornerOf(origin));
        Vec3 way = key.target.subtract(key.eye);
        float yaw = (float) Math.toDegrees(Math.atan2(-way.x, way.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance()));
        context.runOnClient(client -> {
            client.player.setDeltaMovement(Vec3.ZERO);
            client.player.snapTo(eye.x, eye.y - client.player.getEyeHeight(), eye.z, yaw, pitch);
            client.player.setYHeadRot(yaw);
        });
    }

    /** 机位之间一刻一步，起步和停下都放缓。 */
    private static List<Key> steps(List<Key> path) {
        List<Key> steps = new ArrayList<>();
        for (int leg = 0; leg + 1 < path.size(); leg++) {
            Key from = path.get(leg);
            Key to = path.get(leg + 1);
            for (int tick = 0; tick < from.ticks; tick++) {
                double part = (double) tick / from.ticks;
                double eased = part * part * (3 - 2 * part);
                steps.add(new Key(from.eye.lerp(to.eye, eased), from.target.lerp(to.target, eased), 0));
            }
        }
        return steps;
    }
}
