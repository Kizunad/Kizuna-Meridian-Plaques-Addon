package dev.kizuna.meridian.plaques.clienttest;

import dev.kizuna.meridian.plaques.InkColor;
import dev.kizuna.meridian.plaques.Inscription;
import dev.kizuna.meridian.plaques.PlaqueBlock;
import dev.kizuna.meridian.plaques.PlaqueBlockEntity;
import dev.kizuna.meridian.plaques.PlaqueNetworking;
import dev.kizuna.meridian.plaques.PlaquesMod;
import dev.kizuna.meridian.plaques.ReadingDirection;
import dev.kizuna.meridian.plaques.client.PlaquesClient;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.lwjgl.glfw.GLFW;

/** 一条街：各式匾和木牌，白天夜里、近看和 48 格外；再开编辑界面写一次，最后一面墙挂满量快慢。 */
public final class PlaqueScenes implements FabricClientGameTest {
    private static final int GROUND = 100;
    private static final int WALL_Z = 0;
    private static final int STREET = 40;
    private static final int WALL_TOP = 9;
    private static final int NOON = 6000;
    private static final int NIGHT = 18000;
    private static final int SETTLE = 40;
    private static final int MEASURED_TICKS = 200;

    @Override
    public void runTest(ClientGameTestContext context) {
        try (var world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            world.getServer().runOnServer(server -> {
                var player = server.getPlayerList().getPlayers().getFirst();
                player.setGameMode(GameType.CREATIVE);
                player.getAbilities().flying = true;
                player.onUpdateAbilities();
                buildStreet(server.overworld());
            });
            context.runOnClient(client -> {
                client.gui.setScreen(null);
                client.gui.hud.toggle();
            });
            for (var time : new int[] {NOON, NIGHT}) {
                String part = time == NOON ? "day" : "night";
                world.getServer().runCommand("time set " + time);
                look(context, world, -9, 104.5, -7, 0, 0, part + "-near-left");
                look(context, world, 3, 104.5, -7, 0, 0, part + "-near-mid");
                look(context, world, 14, 104, -7, 0, 0, part + "-near-right");
                look(context, world, -14, 103, -8, -50, 0, part + "-along");
                look(context, world, 0, 104, -48, 0, 0, part + "-48");
            }
            world.getServer().runCommand("time set " + NOON);
            look(context, world, -9, 104.6, -2, 0, 0, "close");
            editor(context, world);
            String speed = crowded(context, world);
            Files.writeString(Path.of("..", "plaques-client-results.txt"), "success=true\n" + speed);
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }

    private static void buildStreet(ServerLevel level) {
        for (int x = -STREET; x <= STREET; x++) {
            for (int z = -50; z <= WALL_Z; z++) {
                level.setBlock(new BlockPos(x, GROUND, z), Blocks.STONE_BRICKS.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            for (int y = 1; y <= WALL_TOP; y++) {
                level.setBlock(new BlockPos(x, GROUND + y, WALL_Z), Blocks.CALCITE.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        for (int x = -STREET; x <= STREET; x += 6) {
            level.setBlock(new BlockPos(x, GROUND + 2, WALL_Z - 1), Blocks.LANTERN.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        // 从左往右看是 x 从大到小。
        hang(level, 14, 5, "lintel_black", 4, false, text("悦来客栈", "癸卯年春", "kai", InkColor.GOLD));
        hang(level, 8, 5, "lintel_red", 3, false, text("济世堂", "", "xing", InkColor.GOLD));
        hang(level, 2, 5, "lintel_wood", 4, true, text("威远镖局", "", "kai", InkColor.INK));
        hang(level, -4, 5, "lintel_black", 3, true, text("聚贤庄", "", "cao", InkColor.GOLD));
        hang(level, -10, 5, "lintel_black", 5, false, text("天下第一庄", "", "hei", InkColor.WHITE));
        hang(level, 17, 2, "hanging_black", 3, false, text("雁门关", "", "kai", InkColor.GOLD));
        hang(level, 11, 2, "hanging_red", 2, false, text("酒肆", "", "cao", InkColor.GOLD));
        hang(level, 5, 2, "hanging_wood", 2, true, text("当铺", "", "xing", InkColor.INK));
        hang(level, -1, 2, "hanging_wood", 3, false, text("长生库", "", "kai", InkColor.VERMILION));
        hang(level, -7, 2, "board_wall", 1, false, board("闲人免进", InkColor.INK));
        hang(level, -13, 2, "board_wall", 1, true, board("前方山路多虎狼", InkColor.INK));
        // 缺字和没装的字体：都要写得出来。
        hang(level, -16, 5, "lintel_wood", 3, false, text("龘龘囍", "", "cao", InkColor.AZURITE));
        hang(level, -19, 2, "hanging_black", 2, false, new Inscription("无体", "", Identifier.parse("gone:gone"),
                InkColor.WHITE, ReadingDirection.RIGHT_TO_LEFT, 100));
        stand(level, 3, "往雁门", false);
        stand(level, -5, "乱葬岗", true);
    }

    private static Inscription text(String words, String signature, String font, InkColor color) {
        return new Inscription(words, signature, PlaquesMod.id(font), color, ReadingDirection.RIGHT_TO_LEFT, 100);
    }

    private static Inscription board(String words, InkColor color) {
        return new Inscription(words, "", PlaquesMod.id("kai"), color, ReadingDirection.LEFT_TO_RIGHT, 100);
    }

    private static void hang(ServerLevel level, int x, int up, String name, int size, boolean old, Inscription words) {
        put(level, new BlockPos(x, GROUND + up, WALL_Z - 1), name, size, old, words);
    }

    private static void stand(ServerLevel level, int x, String words, boolean old) {
        put(level, new BlockPos(x, GROUND + 1, WALL_Z - 3), "board_standing", 1, old, board(words, InkColor.INK));
    }

    private static void put(ServerLevel level, BlockPos pos, String name, int size, boolean old, Inscription words) {
        PlaqueBlock block = PlaquesMod.block(name);
        BlockState state = block.withSize(block.defaultBlockState().setValue(PlaqueBlock.OLD, old)
                .setValue(PlaqueBlock.FACING, Direction.NORTH), size);
        level.setBlock(pos, state, Block.UPDATE_ALL);
        block.placeExtras(level, pos, state);
        ((PlaqueBlockEntity) level.getBlockEntity(pos)).write(words);
    }

    private static void look(ClientGameTestContext context, TestSingleplayerContext world, double x, double eye,
            double z, float yaw, float pitch, String name) {
        world.getServer().runCommand("tp @a " + (x + 0.5) + " " + (eye - 1.62) + " " + z + " " + yaw + " " + pitch);
        context.waitTicks(SETTLE);
        world.getConnection().waitForChunksRender();
        shoot(context, name);
    }

    private static void shoot(ClientGameTestContext context, String name) {
        context.takeScreenshot(TestScreenshotOptions.of("plaques-" + name).disableCounterPrefix());
    }

    /** 打开编辑界面，打字，点完成；字从服务端回来才算写上。 */
    private static void editor(ClientGameTestContext context, TestSingleplayerContext world) {
        BlockPos pos = new BlockPos(8, GROUND + 5, WALL_Z - 1);
        world.getServer().runCommand("tp @a 8.5 103.4 -4 0 0");
        context.waitTicks(SETTLE);
        world.getServer().runOnServer(server -> ServerPlayNetworking.send(
                server.getPlayerList().getPlayers().getFirst(), new PlaqueNetworking.OpenEditor(pos)));
        String title = Component.translatable("screen.meridian_plaques.title").getString();
        context.waitFor(client -> client.gui.screen() != null
                && client.gui.screen().getTitle().getString().equals(title));
        context.waitTicks(2);
        shoot(context, "editor");
        context.runOnClient(client -> client.gui.screen().children().stream()
                .filter(EditBox.class::isInstance).map(EditBox.class::cast).findFirst().orElseThrow()
                .setValue("回春堂"));
        context.waitTicks(2);
        shoot(context, "editor-typed");
        context.runOnClient(client -> client.gui.screen().children().stream()
                .filter(AbstractButton.class::isInstance).map(AbstractButton.class::cast)
                .filter(button -> button.getMessage().equals(CommonComponents.GUI_DONE)).findFirst().orElseThrow()
                .onPress(new KeyEvent(GLFW.GLFW_KEY_ENTER, 0, 0)));
        context.waitFor(client -> client.level.getBlockEntity(pos) instanceof PlaqueBlockEntity plaque
                && plaque.inscription().text().equals("回春堂"));
        context.waitTicks(SETTLE);
        shoot(context, "editor-written");
    }

    /** 同一面墙挂 64 块写法各不相同的木牌：先空白，再写字，比同样多刻要多久，并记烘字花的时间。 */
    private static String crowded(ClientGameTestContext context, TestSingleplayerContext world) {
        world.getServer().runOnServer(server -> crowd(server.overworld(), false));
        world.getServer().runCommand("tp @a 28.5 103.4 -9 0 0");
        context.waitTicks(SETTLE);
        long blank = frameNanos(context);
        world.getServer().runOnServer(server -> crowd(server.overworld(), true));
        context.waitTicks(SETTLE);
        long written = frameNanos(context);
        shoot(context, "crowded");
        return "blankFrameMs=" + blank / 1e6 + "\nwrittenFrameMs=" + written / 1e6 + "\n"
                + context.computeOnClient(client -> PlaquesClient.textureStats()) + "\n";
    }

    private static void crowd(ServerLevel level, boolean written) {
        String characters = "天地玄黄宇宙洪荒日月盈昃辰宿列张寒来暑往秋收冬藏闰余成岁律吕调阳云腾致雨露结为霜金生丽水玉出昆冈剑号巨阙珠称夜光";
        for (int index = 0; index < 64; index++) {
            String words = !written ? "" : characters.substring(index % 50, index % 50 + 4) + (index >= 50 ? "也" : "");
            put(level, new BlockPos(24 + index % 8, GROUND + 1 + index / 8, WALL_Z - 1), "board_wall", 1, false,
                    board(words, InkColor.INK));
        }
    }

    /** 每帧平均耗时，由客户端自己的帧计数算。 */
    private static long frameNanos(ClientGameTestContext context) {
        int[] frames = new int[1];
        long start = System.nanoTime();
        for (int tick = 0; tick < MEASURED_TICKS; tick++) {
            context.waitTick();
            frames[0]++;
        }
        return (System.nanoTime() - start) / frames[0];
    }
}
