package dev.kizuna.meridian.plaques;

import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import com.mojang.serialization.JsonOps;
import dev.kizuna.meridian.technique.fabric.testing.RecordingConnection;
import dev.kizuna.meridian.technique.fabric.testing.TestPlayers;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** 匾挂得上、写得进、存得住、发得到，拆一格整块掉、只掉一块。墙在南面，匾朝北。 */
public final class PlaqueGameTest {
    private static final BlockPos MAIN = new BlockPos(3, 3, 4);
    private static final int WALL_Z = 5;
    private static final int EDGE = 7;
    private static final double AROUND = 4;
    private static final Inscription INN = new Inscription("悦来客栈", "癸卯春", PlaquesMod.id("xing"),
            InkColor.GOLD, ReadingDirection.RIGHT_TO_LEFT, 80);

    @GameTest
    public void playerHangsAPlaqueOnlyWhereItHoldsAndFits(GameTestHelper test) {
        ServerPlayer player = visitor(test);
        wall(test);
        place(test, player, "lintel_black");
        test.assertBlockProperty(MAIN, LintelBlock.WIDTH, 3);
        test.assertBlockProperty(MAIN, PlaqueBlock.FACING, Direction.NORTH);
        test.setBlock(MAIN, Blocks.AIR);
        // 左手边挡着：放两格宽的，往右手边伸；右手边也挡着就放不下。
        test.setBlock(MAIN.east(), Blocks.STONE);
        place(test, player, "lintel_black");
        test.assertBlockProperty(MAIN, LintelBlock.WIDTH, 2);
        test.assertBlockProperty(MAIN, LintelBlock.SEAM, true);
        test.setBlock(MAIN, Blocks.AIR);
        test.setBlock(MAIN.west(), Blocks.STONE);
        place(test, player, "lintel_black");
        test.assertBlockPresent(Blocks.AIR, MAIN);
        test.setBlock(MAIN.east(), Blocks.AIR);
        test.setBlock(MAIN.west(), Blocks.AIR);
        // 竖匾上头要空一格。
        test.setBlock(MAIN.above(), Blocks.STONE);
        place(test, player, "hanging_red");
        test.assertBlockPresent(Blocks.AIR, MAIN);
        test.setBlock(MAIN.above(), Blocks.AIR);
        place(test, player, "hanging_red");
        test.assertBlockPresent(PlaquesMod.block("hanging_red"), MAIN);
        test.setBlock(MAIN, Blocks.AIR);
        place(test, player, "board");
        test.assertBlockPresent(PlaquesMod.block("board_wall"), MAIN);
        leave(player);
        test.succeed();
    }

    @GameTest
    public void losingTheWallDropsThePlaque(GameTestHelper test) {
        wall(test);
        test.setBlock(MAIN, PlaquesMod.block("hanging_wood").defaultBlockState());
        test.setBlock(MAIN.south(), Blocks.AIR);
        test.succeedWhen(() -> {
            test.assertBlockPresent(Blocks.AIR, MAIN);
            test.assertItemEntityCountIs(PlaquesMod.item("hanging_wood"), MAIN, AROUND, 1);
        });
    }

    /** 五格宽和三格高的，从每一格敲一遍：整块都没了，只掉一块，字还在上面。 */
    @GameTest(maxTicks = 100)
    public void breakingAnyPartTakesTheWholePlaqueAndDropsOne(GameTestHelper test) {
        ServerPlayer player = visitor(test);
        for (var each : List.of(PlaquesMod.block("lintel_red"), PlaquesMod.block("hanging_black"),
                PlaquesMod.block("couplet_black"), PlaquesMod.block("stele"), PlaquesMod.block("gate_plaque"))) {
            BlockState state = each.withSize(each.defaultBlockState(), each.sizes().getLast());
            List<BlockPos> parts = each instanceof LintelBlock
                    ? List.of(MAIN, MAIN.east(), MAIN.west())
                    : each instanceof GatePlaqueBlock ? List.of(MAIN, MAIN.east(), MAIN.west(), MAIN.above(),
                            MAIN.above().east(), MAIN.above().west())
                    : IntStream.range(0, each instanceof HangingBlock ? 2 : each.size(state)).mapToObj(MAIN::above).toList();
            for (GameType mode : List.of(GameType.SURVIVAL, GameType.CREATIVE)) {
                player.setGameMode(mode);
                for (BlockPos hit : parts) {
                    wall(test);
                    test.setBlock(MAIN.below(), Blocks.STONE);
                    hang(test, state, INN);
                    for (BlockPos part : parts) {
                        test.assertBlockPresent(each, part);
                    }
                    player.gameMode.destroyBlock(test.absolutePos(hit));
                    for (BlockPos part : parts) {
                        test.assertBlockPresent(Blocks.AIR, part);
                    }
                    List<ItemEntity> drops = test.getEntities(EntityTypes.ITEM, MAIN, AROUND);
                    int expected = mode == GameType.SURVIVAL ? 1 : 0;
                    test.assertTrue(drops.size() == expected, each + " " + mode + " 敲 " + hit + " 掉了 " + drops.size());
                    for (ItemEntity drop : drops) {
                        var written = drop.getItem().get(PlaquesMod.INSCRIPTION);
                        test.assertTrue(written != null && written.text().equals("悦来客栈"), "掉的匾没带字：" + written);
                        drop.discard();
                    }
                }
            }
        }
        leave(player);
        test.succeed();
    }

    @GameTest
    public void writingChecksReachRoomAndLimits(GameTestHelper test) {
        ServerPlayer player = visitor(test);
        wall(test);
        BlockPos pos = test.absolutePos(MAIN);
        hang(test, PlaquesMod.block("lintel_black").defaultBlockState(), Inscription.blank(InkColor.GOLD,
                ReadingDirection.RIGHT_TO_LEFT));
        player.snapTo(Vec3.atCenterOf(pos.north(2)));
        var write = new PlaqueNetworking.Write(pos, INN.withText("一二三四五六七八"), 5, true);
        test.assertTrue(PlaqueNetworking.handle(player, write), "站在跟前写不了");
        test.assertBlockProperty(MAIN, LintelBlock.WIDTH, 5);
        test.assertBlockProperty(MAIN, PlaqueBlock.OLD, true);
        test.assertBlockProperty(MAIN.east(), LintelBlock.PART, PlaquePart.LEFT);
        test.assertBlockProperty(MAIN.west(), LintelBlock.PART, PlaquePart.RIGHT);
        test.assertTrue(entity(test).inscription().text().equals("一二三四五"), "没按五个字截");
        // 改窄：两边收走，字留着。
        PlaqueNetworking.handle(player, new PlaqueNetworking.Write(pos, INN, 2, true));
        test.assertBlockPresent(Blocks.AIR, MAIN.east());
        test.assertTrue(entity(test).inscription().equals(INN), "改窄后字不对：" + entity(test).inscription());
        // 放不下：字照改，尺寸不变。
        test.setBlock(MAIN.east(2), Blocks.STONE);
        PlaqueNetworking.handle(player, new PlaqueNetworking.Write(pos, INN.withText("药铺"), 5, true));
        test.assertBlockProperty(MAIN, LintelBlock.WIDTH, 2);
        test.assertTrue(entity(test).inscription().text().equals("药铺"), "字没改");
        // 建筑自带的，生存模式改不了。
        entity(test).setFixed(true);
        test.assertFalse(PlaqueNetworking.handle(player, new PlaqueNetworking.Write(pos, INN, 2, true)), "写死的匾被改了");
        entity(test).setFixed(false);
        player.snapTo(Vec3.atCenterOf(pos.north(40)));
        test.assertFalse(PlaqueNetworking.handle(player, new PlaqueNetworking.Write(pos, INN, 2, true)), "隔着四十格也能写");
        leave(player);
        test.succeed();
    }

    @GameTest
    public void writingSurvivesSaveAndLoad(GameTestHelper test) {
        wall(test);
        hang(test, PlaquesMod.block("lintel_wood").defaultBlockState(), INN);
        entity(test).setFixed(true);
        var registries = test.getLevel().registryAccess();
        var saved = entity(test).saveWithFullMetadata(registries);
        var loaded = BlockEntity.loadStatic(test.absolutePos(MAIN), test.getBlockState(MAIN), saved, registries);
        test.assertTrue(loaded instanceof PlaqueBlockEntity plaque && plaque.inscription().equals(INN)
                && plaque.fixed(), "存读后不一样：" + saved);
        // 不认识的字体名原样留着，等装回资源包还能用。
        var foreign = new Inscription("茶", "", Identifier.parse("other_pack:seal"), InkColor.WHITE,
                ReadingDirection.LEFT_TO_RIGHT, 100);
        entity(test).write(foreign);
        test.assertTrue(entity(test).inscription().font().equals(foreign.font()), "字体名丢了");
        test.succeed();
    }

    /** 两个人都在场：一个人写，另一个人收到新字；后来的人随区块拿到。 */
    @GameTest(maxTicks = 200)
    public void everyoneNearbyReceivesTheWriting(GameTestHelper test) {
        wall(test);
        hang(test, PlaquesMod.block("lintel_black").defaultBlockState(), Inscription.blank(InkColor.GOLD,
                ReadingDirection.RIGHT_TO_LEFT));
        BlockPos pos = test.absolutePos(MAIN);
        var connection = new RecordingConnection(List.of());
        ServerPlayer writer = visitor(test);
        ServerPlayer reader = visitor(test, connection);
        writer.snapTo(Vec3.atCenterOf(pos.north(2)));
        reader.snapTo(Vec3.atCenterOf(pos.north(3)));
        test.getLevel().getChunkSource().move(reader);
        test.runAfterDelay(40, () -> {
            connection.packets().clear();
            PlaqueNetworking.handle(writer, new PlaqueNetworking.Write(pos, INN, 3, false));
        });
        test.runAfterDelay(60, () -> {
            boolean told = connection.packets().stream().anyMatch(packet ->
                    packet instanceof ClientboundBlockEntityDataPacket data && data.getPos().equals(pos)
                            && data.getTag().toString().contains("悦来客栈"));
            test.assertTrue(told, "旁边的人没收到新字");
            test.assertTrue(entity(test).getUpdateTag(test.getLevel().registryAccess()).toString().contains("悦来客栈"),
                    "随区块发的数据里没有字");
            leave(writer);
            leave(reader);
            test.succeed();
        });
    }

    /** 建筑模板一格一格落，次序不定，中途不能自己散架；转向、镜像后左右还接得上。 */
    @GameTest
    public void partsPlacedOneByOneHoldTogether(GameTestHelper test) {
        LintelBlock block = (LintelBlock) PlaquesMod.block("lintel_red");
        BlockState mid = block.defaultBlockState().setValue(LintelBlock.WIDTH, 5);
        BlockState left = mid.setValue(LintelBlock.PART, PlaquePart.LEFT);
        BlockState right = mid.setValue(LintelBlock.PART, PlaquePart.RIGHT);
        for (var order : List.of(List.of(0, 1, 2), List.of(1, 2, 0), List.of(2, 0, 1))) {
            wall(test);
            for (BlockPos part : List.of(MAIN, MAIN.east(), MAIN.west())) {
                test.setBlock(part, Blocks.AIR);
            }
            for (int step : order) {
                test.setBlock(step == 0 ? MAIN : step == 1 ? MAIN.east() : MAIN.west(),
                        step == 0 ? mid : step == 1 ? left : right);
            }
            test.assertBlockState(MAIN, mid);
            test.assertBlockState(MAIN.east(), left);
            test.assertBlockState(MAIN.west(), right);
            BlockPos main = test.absolutePos(MAIN);
            test.assertTrue(block.mainPos(left, main.east()).equals(main) && block.mainPos(right, main.west()).equals(main),
                    "左右认错了主格");
        }
        BlockState mirrored = left.mirror(Mirror.FRONT_BACK);
        test.assertTrue(mirrored.getValue(LintelBlock.PART) == PlaquePart.RIGHT, "镜像后左右没对调");
        BlockState corner = PlaquesMod.block("gate_plaque").defaultBlockState()
                .setValue(GatePlaqueBlock.PART, PlaquePart.TOP_LEFT);
        test.assertTrue(corner.mirror(Mirror.FRONT_BACK).getValue(GatePlaqueBlock.PART) == PlaquePart.TOP_RIGHT,
                "斗匾镜像后上排左右没对调");
        test.succeed();
    }

    @GameTest
    public void everyItemHasARecipeAndAGuideEntry(GameTestHelper test) {
        var server = test.getLevel().getServer();
        for (Item item : PlaquesMod.items()) {
            Identifier id = item.builtInRegistryHolder().key().identifier();
            test.assertTrue(server.getRecipeManager().byKey(ResourceKey.create(Registries.RECIPE, id)).isPresent(),
                    id + " 没有配方");
            test.assertTrue(new ItemStack(item).has(DataComponents.LORE), id + " 没有说明");
        }
        try (var reader = new InputStreamReader(server.getResourceManager()
                .open(PlaquesMod.id("dialog/plaque_guide.json")), StandardCharsets.UTF_8)) {
            String guide = JsonParser.parseReader(reader).toString();
            for (Item item : PlaquesMod.items()) {
                String id = item.builtInRegistryHolder().key().identifier().toString();
                test.assertTrue(guide.contains("\"" + id + "\""), "图鉴里没有 " + id);
            }
        } catch (IOException broken) {
            throw new UncheckedIOException(broken);
        }
        test.assertTrue(test.getLevel().registryAccess().lookupOrThrow(Registries.DIALOG)
                .get(PlaquesMod.id("plaque_guide")).isPresent(), "图鉴没有登记");
        test.succeed();
    }

    /** 五种新的各放一次：该有墙的要墙，该有地的要地，酒旗下面要空一格。 */
    @GameTest
    public void eachKindStandsOnlyOnItsOwnSupport(GameTestHelper test) {
        wall(test);
        BlockPos ground = MAIN.below();
        for (String name : List.of("couplet_red", "banner_blue", "lantern_white")) {
            PlaqueBlock block = PlaquesMod.block(name);
            BlockState state = block.defaultBlockState();
            if (state.hasProperty(LanternSignBlock.WALL)) {
                state = state.setValue(LanternSignBlock.WALL, true);
            }
            BlockPos at = test.absolutePos(MAIN);
            test.assertTrue(state.canSurvive(test.getLevel(), at), name + " 靠墙挂不上");
            test.assertFalse(state.canSurvive(test.getLevel(), at.north()), name + " 悬空也挂得上");
        }
        BlockState hung = PlaquesMod.block("lantern_red").defaultBlockState();
        test.assertFalse(hung.canSurvive(test.getLevel(), test.absolutePos(MAIN)), "头顶没东西也吊得住");
        test.setBlock(MAIN.above(), Blocks.OAK_FENCE);
        test.assertTrue(hung.canSurvive(test.getLevel(), test.absolutePos(MAIN)), "栅栏下吊不住");
        test.setBlock(MAIN.above(), Blocks.AIR);
        for (String name : List.of("stele", "milestone")) {
            BlockState state = PlaquesMod.block(name).defaultBlockState();
            test.setBlock(ground, Blocks.AIR);
            test.assertFalse(state.canSurvive(test.getLevel(), test.absolutePos(MAIN)), name + " 不落地也立得住");
            test.setBlock(ground, Blocks.STONE);
            test.assertTrue(state.canSurvive(test.getLevel(), test.absolutePos(MAIN)), name + " 落地立不住");
            test.assertFalse(state.getCollisionShape(test.getLevel(), test.absolutePos(MAIN)).isEmpty(), name + " 不挡人");
        }
        PlaqueBlock flag = PlaquesMod.block("banner_red");
        test.assertFalse(flag.hasRoom(test.getLevel(), test.absolutePos(MAIN), flag.defaultBlockState()), "旗布穿进石头里了");
        test.succeed();
    }

    /** 碑文只有石碑留得住，存读不丢；换成三格高字还在。 */
    @GameTest
    public void steleKeepsItsBody(GameTestHelper test) {
        ServerPlayer player = visitor(test);
        test.setBlock(MAIN.below(), Blocks.STONE);
        BlockPos pos = test.absolutePos(MAIN);
        var words = INN.withText("忠义千秋").withSignature("").withBody("昔镖师七人\n护粮至此");
        hang(test, PlaquesMod.block("stele").defaultBlockState(), words);
        PlaqueNetworking.handle(player, new PlaqueNetworking.Write(pos, words, 3, true));
        test.assertBlockProperty(MAIN.above(2), SteleBlock.PART, PlaquePart.UP2);
        var registries = test.getLevel().registryAccess();
        var loaded = BlockEntity.loadStatic(pos, test.getBlockState(MAIN),
                entity(test).saveWithFullMetadata(registries), registries);
        test.assertTrue(loaded instanceof PlaqueBlockEntity stele && stele.inscription().equals(words), "碑文丢了");
        PlaqueNetworking.handle(player, new PlaqueNetworking.Write(pos, words, 2, true));
        test.assertBlockPresent(Blocks.AIR, MAIN.above(2));
        wall(test);
        test.assertTrue(PlaquesMod.block("lintel_red").fit(words).body().isEmpty(), "横匾也留了碑文");
        leave(player);
        test.succeed();
    }

    /** 旧档里的 2、4 格横匾：状态里没有 seam，读出来留在原处；改字、在 2、4 格之间改都不挪中线。 */
    @GameTest
    public void lintelsFromOlderSavesStayWhereTheyWere(GameTestHelper test) {
        wall(test);
        BlockState old = BlockState.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("""
                {"Name":"meridian_plaques:lintel_black","Properties":{"facing":"north","old":"false","part":"mid","width":"4"}}
                """)).getOrThrow();
        test.assertFalse(old.getValue(LintelBlock.SEAM), "旧档的横匾读成了居中的摆法");
        LintelBlock block = (LintelBlock) old.getBlock();
        test.assertTrue(block.faceKey(old).equals("lintel_black_4"), "旧匾的字面不对：" + block.faceKey(old));
        ServerPlayer player = visitor(test);
        BlockPos pos = test.absolutePos(MAIN);
        player.snapTo(Vec3.atCenterOf(pos.north(2)));
        hang(test, old, INN);
        PlaqueNetworking.handle(player, new PlaqueNetworking.Write(pos, INN.withText("药铺"), 4, false));
        test.assertBlockState(MAIN, old);
        PlaqueNetworking.handle(player, new PlaqueNetworking.Write(pos, INN, 2, false));
        test.assertBlockProperty(MAIN, LintelBlock.WIDTH, 2);
        test.assertBlockProperty(MAIN, LintelBlock.SEAM, false);
        // 先改成单数宽，再改回来，算新挂的。
        PlaqueNetworking.handle(player, new PlaqueNetworking.Write(pos, INN, 3, false));
        PlaqueNetworking.handle(player, new PlaqueNetworking.Write(pos, INN, 4, false));
        test.assertBlockProperty(MAIN, LintelBlock.SEAM, true);
        test.assertBlockProperty(MAIN.east(), LintelBlock.SEAM, true);
        test.assertTrue(block.faceKey(test.getBlockState(MAIN)).equals("lintel_black_4_seam"), "新挂的字面不对");
        leave(player);
        test.succeed();
    }

    /** 建筑入口：读 anchors.json 的写法，换掉占位告示牌，跟着模板转，放不下换小一号，写死。 */
    @GameTest
    public void templatesPlaceWrittenPlaques(GameTestHelper test) {
        wall(test);
        test.setBlock(MAIN, Blocks.OAK_SIGN);
        test.setBlock(MAIN.east(2), Blocks.STONE);
        var spec = PlaqueTemplate.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("""
                {"kind":"lintel_black","size":5,"text":"清风茶馆","font":"xing","color":"gold","pos":[3,3,4],"facing":"east"}
                """)).getOrThrow();
        test.assertTrue(spec.place(test.getLevel(), test.absolutePos(MAIN), Rotation.COUNTERCLOCKWISE_90), "没放上");
        test.assertBlockProperty(MAIN, PlaqueBlock.FACING, Direction.NORTH);
        test.assertBlockProperty(MAIN, LintelBlock.WIDTH, 3);
        var placed = entity(test);
        test.assertTrue(placed.fixed() && placed.inscription().text().equals("清风茶馆")
                && placed.inscription().font().equals(PlaquesMod.id("xing")), "字不对：" + placed.inscription());
        test.setBlock(MAIN, Blocks.AIR);
        test.setBlock(MAIN.east(), Blocks.STONE);
        test.assertFalse(spec.place(test.getLevel(), test.absolutePos(MAIN), Rotation.COUNTERCLOCKWISE_90), "挤着也放上了");
        test.assertBlockPresent(Blocks.AIR, MAIN);
        // 双开门：四格宽的正好占门上四格，紧挨着的灯笼不碍事，盖到的第二块占位牌也拆掉。
        for (int x = 1; x <= 6; x++) {
            test.setBlock(new BlockPos(x, MAIN.getY(), MAIN.getZ()), Blocks.AIR);
        }
        test.setBlock(MAIN, Blocks.OAK_WALL_SIGN);
        test.setBlock(MAIN.west(), Blocks.OAK_WALL_SIGN);
        test.setBlock(MAIN.east(2), Blocks.STONE);
        test.setBlock(MAIN.west(3), Blocks.STONE);
        var doubleDoor = PlaqueTemplate.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("""
                {"kind":"lintel_black","size":4,"text":"青石客栈","pos":[3,3,4]}
                """)).getOrThrow();
        test.assertTrue(doubleDoor.place(test.getLevel(), test.absolutePos(MAIN), Rotation.NONE), "双开门上没放下");
        test.assertBlockProperty(MAIN, LintelBlock.WIDTH, 4);
        test.assertBlockProperty(MAIN, LintelBlock.SEAM, true);
        test.assertBlockProperty(MAIN.west(), LintelBlock.PART, PlaquePart.RIGHT);
        test.assertBlockPresent(Blocks.AIR, MAIN.west(2));
        test.assertBlockPresent(Blocks.STONE, MAIN.east(2));
        test.assertBlockPresent(Blocks.STONE, MAIN.west(3));
        test.succeed();
    }

    private static void wall(GameTestHelper test) {
        for (int x = 0; x <= EDGE; x++) {
            for (int y = 1; y <= EDGE; y++) {
                test.setBlock(new BlockPos(x, y, WALL_Z), Blocks.STONE);
            }
        }
    }

    private static void hang(GameTestHelper test, BlockState state, Inscription inscription) {
        test.setBlock(MAIN, state);
        ((PlaqueBlock) state.getBlock()).placeExtras(test.getLevel(), test.absolutePos(MAIN), test.getBlockState(MAIN));
        entity(test).write(inscription);
    }

    private static PlaqueBlockEntity entity(GameTestHelper test) {
        return test.getBlockEntity(MAIN, PlaqueBlockEntity.class);
    }

    /** 点墙的北面，和玩家手持右键同一条路。 */
    private static void place(GameTestHelper test, ServerPlayer player, String item) {
        var stack = new ItemStack(PlaquesMod.item(item));
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockPos wall = test.absolutePos(MAIN.south());
        stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(
                Vec3.atCenterOf(wall).add(0, 0, -0.5), Direction.NORTH, wall, false)));
    }

    private static ServerPlayer visitor(GameTestHelper test) {
        return visitor(test, new RecordingConnection(List.of()));
    }

    private static ServerPlayer visitor(GameTestHelper test, RecordingConnection connection) {
        var level = test.getLevel();
        var id = UUID.randomUUID();
        var player = new ServerPlayer(level.getServer(), level,
                new GameProfile(id, "plaq_" + id.toString().substring(0, 8)), ClientInformation.createDefault());
        TestPlayers.logIn(player, connection);
        player.setGameMode(GameType.SURVIVAL);
        player.snapTo(Vec3.atCenterOf(test.absolutePos(MAIN.north(2))));
        return player;
    }

    private static void leave(ServerPlayer player) {
        player.level().getServer().getPlayerList().remove(player);
    }
}
