package dev.kizuna.meridian.plaques.clienttest;

import dev.kizuna.meridian.plaques.InkColor;
import dev.kizuna.meridian.plaques.Inscription;
import dev.kizuna.meridian.plaques.LanternSignBlock;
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
import java.util.Arrays;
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
import net.minecraft.world.level.block.entity.SignBlockEntity;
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
    private static final int MEASURED_TICKS = 100;
    private static final int ROUNDS = 3;
    private static final Inscription STELE = new Inscription("忠义千秋", "", PlaquesMod.id("kai"), InkColor.GOLD,
            ReadingDirection.RIGHT_TO_LEFT, 100, "雁门关外三十里有古战场\n昔镖师七人护粮至此遇雪\n力战三日尽没于谷中乡人\n收其骨葬于道左立石志之\n丙午年冬月里人公立");

    @Override
    public void runTest(ClientGameTestContext context) {
        // 客栈、镇门换匾的样板单拍一趟：-PplaquesSample。街架在半空，样板要落在平地上，就不搭街。
        boolean sample = Boolean.getBoolean("plaques.sample");
        try (var world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            world.getServer().runOnServer(server -> {
                var player = server.getPlayerList().getPlayers().getFirst();
                player.setGameMode(GameType.CREATIVE);
                player.getAbilities().flying = true;
                player.onUpdateAbilities();
                if (!sample) {
                    buildStreet(server.overworld());
                }
            });
            context.runOnClient(client -> {
                client.gui.setScreen(null);
                client.gui.hud.toggle();
            });
            if (sample) {
                TownSample.film(context, world);
                Files.writeString(Path.of("..", "plaques-client-results.txt"), "success=true\n");
                return;
            }
            // 只改了画法、没动模型时用 -PplaquesBrief 短拍：不拍夜里。
            boolean brief = Boolean.getBoolean("plaques.brief");
            for (var time : brief ? new int[] {NOON} : new int[] {NOON, NIGHT}) {
                String part = time == NOON ? "day" : "night";
                world.getServer().runCommand("time set " + time);
                look(context, world, -9, 104.5, -7, 0, 0, part + "-near-left");
                look(context, world, 3, 104.5, -7, 0, 0, part + "-near-mid");
                look(context, world, 14, 104, -7, 0, 0, part + "-near-right");
                look(context, world, -14, 103, -8, -50, 0, part + "-along");
                look(context, world, 0, 104, -24, 0, 0, part + "-24");
                // 720 行的画面太粗，按玩家常用的 1080 行再拍一张。
                context.takeScreenshot(TestScreenshotOptions.of("plaques-" + part + "-24-1080").withSize(1920, 1080)
                        .disableCounterPrefix());
                look(context, world, 0, 104, -48, 0, 0, part + "-48");
                context.takeScreenshot(TestScreenshotOptions.of("plaques-" + part + "-48-1080").withSize(1920, 1080)
                        .disableCounterPrefix());
                look(context, world, -30, 103.5, -7, 0, 0, part + "-more-front");
                look(context, world, -23, 103.5, -6, 55, 0, part + "-more-side");
                look(context, world, -36, 102.6, -5.5, 0, 5, part + "-more-stone");
            }
            world.getServer().runCommand("time set " + NOON);
            look(context, world, -9, 104.6, -2, 0, 0, "close");
            // 三格外看小碑：长文、短文各一块，再看大碑，认不认得出碑文。
            look(context, world, -39, 102.3, -5, 0, 5, "stele-small-long");
            look(context, world, -32, 102.3, -5, 0, 5, "stele-small-short");
            look(context, world, -37, 102.6, -5, 0, 5, "stele-large");
            flags(context, world);
            editor(context, world);
            steleEditor(context, world);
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
            level.setBlock(new BlockPos(x, GROUND + 1, WALL_Z - 1), Blocks.LANTERN.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        // 从左往右看是 x 从大到小。
        hang(level, 14, 5, "lintel_black", 4, false, text("悦来客栈", "癸卯年春", "kai", InkColor.GOLD));
        hang(level, 8, 5, "lintel_red", 3, false, text("济世堂", "", "kai", InkColor.GOLD));
        hang(level, 2, 5, "lintel_wood", 4, true, text("威远镖局", "", "kai", InkColor.INK));
        hang(level, -4, 5, "lintel_black", 3, true, text("聚贤庄", "", "xing", InkColor.GOLD));
        hang(level, -10, 5, "lintel_black", 5, false, text("天下第一庄", "", "hei", InkColor.WHITE));
        hang(level, 17, 2, "hanging_black", 3, false, text("雁门关", "", "kai", InkColor.GOLD));
        hang(level, 11, 2, "hanging_red", 2, false, text("酒肆", "", "kai", InkColor.GOLD));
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
        // 斗匾两格高，48 格外要认得出。
        hang(level, 20, 7, "gate_plaque", 5, false, text("雁门关", "", "kai", InkColor.GOLD));
        hang(level, 12, 7, "gate_plaque", 5, true, text("青石镇", "", "kai", InkColor.GOLD));
        hang(level, 5, 7, "gate_plaque", 3, false, text("武当", "", "xing", InkColor.GOLD));
        // 往右再一段：楹联夹着门、酒旗、灯笼、碑。
        hang(level, -24, 1, "couplet_black", 4, false, text("座上客常满来自天涯", "", "kai", InkColor.GOLD));
        hang(level, -28, 1, "couplet_black", 4, false, text("樽中酒不空醉卧长街", "", "kai", InkColor.GOLD));
        hang(level, -22, 1, "couplet_red", 3, true, text("药石医百病", "", "xing", InkColor.GOLD));
        hang(level, -30, 4, "banner_white", 1, false, text("酒", "", "kai", InkColor.INK));
        hang(level, -32, 4, "banner_blue", 1, true, text("茶", "", "xing", InkColor.WHITE));
        hang(level, -34, 4, "banner_red", 1, false, text("镖局", "", "kai", InkColor.GOLD));
        lantern(level, -25, "lantern_white", "客栈", false);
        lantern(level, -27, "lantern_red", "福", true);
        put(level, new BlockPos(-37, GROUND + 1, WALL_Z - 2), "stele", 3, false, STELE);
        put(level, new BlockPos(-39, GROUND + 1, WALL_Z - 2), "stele", 2, true, STELE);
        put(level, new BlockPos(-32, GROUND + 1, WALL_Z - 2), "stele", 2, false,
                STELE.withBody("镖师七人\n护粮殉此\n里人立石"));
        put(level, new BlockPos(-35, GROUND + 1, WALL_Z - 2), "milestone", 1, false, text("雁门界", "", "kai", InkColor.VERMILION));
        put(level, new BlockPos(-34, GROUND + 1, WALL_Z - 2), "milestone", 1, true, text("青石镇十里", "", "kai", InkColor.INK));
    }

    private static void lantern(ServerLevel level, int x, String name, String words, boolean old) {
        BlockPos pos = new BlockPos(x, GROUND + 4, WALL_Z - 1);
        level.setBlock(pos, PlaquesMod.block(name).defaultBlockState().setValue(PlaqueBlock.OLD, old)
                .setValue(LanternSignBlock.WALL, true), Block.UPDATE_ALL);
        PlaqueBlockEntity entity = (PlaqueBlockEntity) level.getBlockEntity(pos);
        entity.write(entity.inscription().withText(words));
    }

    /** 酒旗摆动：隔几刻拍一张，看布和字是不是一起弯、有没有裂缝。 */
    private static void flags(ClientGameTestContext context, TestSingleplayerContext world) {
        world.getServer().runCommand("tp @a -29.0 102.4 -3.2 55 0");
        context.waitTicks(SETTLE);
        for (int shot = 0; shot < 6; shot++) {
            shoot(context, "flag-" + shot);
            context.waitTicks(8);
        }
    }

    /** 石碑的编辑界面多一栏碑文，单拍一张。 */
    private static void steleEditor(ClientGameTestContext context, TestSingleplayerContext world) {
        BlockPos pos = new BlockPos(-37, GROUND + 1, WALL_Z - 2);
        world.getServer().runCommand("tp @a -36.5 101 -5 0 0");
        context.waitTicks(SETTLE);
        world.getServer().runOnServer(server -> ServerPlayNetworking.send(
                server.getPlayerList().getPlayers().getFirst(), new PlaqueNetworking.OpenEditor(pos)));
        String title = Component.translatable("screen.meridian_plaques.title").getString();
        context.waitFor(client -> client.gui.screen() != null
                && client.gui.screen().getTitle().getString().equals(title));
        context.waitTicks(2);
        shoot(context, "editor-stele");
        context.runOnClient(client -> client.gui.setScreen(null));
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

    /**
     * 同一面墙挂 64 块：空白木牌、写了各不相同的字的木牌、写了同样字的原版牌子，轮着量每帧用多久（不含等刻、限帧）。
     * 轮着量是为了不把机器忽快忽慢算到字头上；原版牌子是对照，画面靠软件渲染时只看和它的差距。
     */
    private static String crowded(ClientGameTestContext context, TestSingleplayerContext world) {
        world.getServer().runCommand("tp @a 28.5 103.4 -9 0 0");
        StringBuilder report = new StringBuilder();
        for (int round = 1; round <= ROUNDS; round++) {
            for (String kind : new String[] {"blank", "vanilla", "written"}) {
                world.getServer().runOnServer(server -> crowd(server.overworld(), kind));
                context.waitTicks(SETTLE);
                report.append(kind).append("FrameMs").append(round).append('=')
                        .append(medianFrameNanos(context) / 1e6).append('\n');
                if (round == 1) {
                    shoot(context, "crowded-" + kind);
                }
            }
        }
        return report.append(context.computeOnClient(client -> PlaquesClient.textureStats()).toString()).append('\n')
                .toString();
    }

    private static void crowd(ServerLevel level, String kind) {
        String characters = "天地玄黄宇宙洪荒日月盈昃辰宿列张寒来暑往秋收冬藏闰余成岁律吕调阳云腾致雨露结为霜金生丽水玉出昆冈剑号巨阙珠称夜光";
        for (int index = 0; index < 64; index++) {
            String words = characters.substring(index % 50, index % 50 + 4) + (index >= 50 ? "也" : "");
            BlockPos pos = new BlockPos(24 + index % 8, GROUND + 1 + index / 8, WALL_Z - 1);
            if (kind.equals("vanilla")) {
                level.setBlock(pos, Blocks.OAK_WALL_SIGN.defaultBlockState(), Block.UPDATE_ALL);
                SignBlockEntity sign = (SignBlockEntity) level.getBlockEntity(pos);
                sign.setText(sign.getFrontText().setMessage(1, Component.literal(words)), true);
            } else {
                put(level, pos, "board_wall", 1, false, board(kind.equals("blank") ? "" : words, InkColor.INK));
            }
        }
    }

    /** 客户端自己记的每帧用时，取中位数。客户端测试每刻只画一帧，用墙上时间量出来永远是一刻 50 毫秒。 */
    private static long medianFrameNanos(ClientGameTestContext context) {
        long[] frames = new long[MEASURED_TICKS];
        for (int tick = 0; tick < MEASURED_TICKS; tick++) {
            context.waitTick();
            frames[tick] = context.computeOnClient(client -> client.getFrameTimeNs());
        }
        Arrays.sort(frames);
        return frames[MEASURED_TICKS / 2];
    }
}
