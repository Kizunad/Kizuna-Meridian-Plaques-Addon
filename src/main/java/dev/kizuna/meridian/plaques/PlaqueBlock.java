package dev.kizuna.meridian.plaques;

import dev.kizuna.meridian.plaques.text.TextFlow;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SupportType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 各种匾共用的规矩：能不能挂、拆成几格的一起放一起掉、右键写字。
 * 尺寸由子类给；占一格以上的，MID 那格带方块实体，其余几格只管画自己那一截。
 */
public abstract class PlaqueBlock extends BaseEntityBlock {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty OLD = BooleanProperty.create("old");
    /** 一次换好几格时不让半成品互相检查，换完再通知四周。 */
    private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    private final InkColor ink;
    private final Map<BlockState, VoxelShape> shapes = new ConcurrentHashMap<>();

    protected PlaqueBlock(InkColor ink, Properties properties) {
        super(properties);
        this.ink = ink;
    }

    /** 可选的尺寸，从小到大；只有一种的不能改。 */
    public abstract List<Integer> sizes();

    public abstract int size(BlockState state);

    public abstract BlockState withSize(BlockState state, int size);

    public abstract int maxCharacters();

    public abstract boolean canSign();

    /** 竖着写。 */
    public abstract boolean column();

    public TextFlow flow() {
        return column() ? TextFlow.COLUMN : TextFlow.ROW;
    }

    /** 大字之外还能刻一篇小字。 */
    public boolean canEngrave() {
        return false;
    }

    /** 这种颜色写在这种料子上是什么样。 */
    public int rgb(InkColor color, boolean old) {
        return color.rgb(old);
    }

    /** 按这种匾能写多少截短。 */
    public final Inscription fit(Inscription wanted) {
        return wanted.limitedTo(maxCharacters(), canSign(), canEngrave());
    }

    public abstract ReadingDirection defaultDirection();

    /** 模型和写字的面用的名字，对应 text_faces.json。 */
    public abstract String faceKey(BlockState state);

    protected abstract PlaquePart part(BlockState state);

    protected abstract BlockState withPart(BlockState state, PlaquePart part);

    /** 从 MID 走到这一格要挪多少。 */
    protected record Step(Vec3i offset) {
        Step(Direction out, int distance) {
            this(Vec3i.ZERO.relative(out, distance));
        }

        /** 再往上一格。 */
        Step up() {
            return new Step(offset.above());
        }

        BlockPos from(BlockPos main) {
            return main.offset(offset);
        }
    }

    /** MID 以外的几格在哪儿。每一格都要挨着另一格，散不开。 */
    protected abstract Map<PlaquePart, Step> extras(BlockState state);

    /** 不占格子、但画出去要留空的地方。 */
    protected abstract List<BlockPos> overhang(BlockState state, BlockPos main);

    protected abstract VoxelShape northShape(BlockState state);

    public final InkColor ink() {
        return ink;
    }

    public Inscription blankInscription() {
        return Inscription.blank(ink, defaultDirection());
    }

    public final boolean isMain(BlockState state) {
        return part(state) == PlaquePart.MID;
    }

    /** 任一格 → MID 那格。 */
    public final BlockPos mainPos(BlockState state, BlockPos pos) {
        Step step = step(state);
        return step == null ? pos : pos.subtract(step.offset);
    }

    /** 这一格从 MID 怎么走过来；MID 自己是 null。 */
    private Step step(BlockState state) {
        return isMain(state) ? null : extras(withPart(state, PlaquePart.MID)).get(part(state));
    }

    /** 这一侧紧挨着的该是同一块匾的哪一格；那一侧到头了是 null。 */
    private BlockState expected(BlockState state, Direction side) {
        BlockState main = withPart(state, PlaquePart.MID);
        Step own = step(state);
        Vec3i there = (own == null ? Vec3i.ZERO : own.offset).relative(side);
        if (there.equals(Vec3i.ZERO)) {
            return main;
        }
        for (var extra : extras(main).entrySet()) {
            if (extra.getValue().offset.equals(there)) {
                return withPart(state, extra.getKey());
            }
        }
        return null;
    }

    /** 看匾的人的左手边。 */
    protected static Direction viewerLeft(BlockState state) {
        return state.getValue(FACING).getClockWise();
    }

    /** 背后或上方有一处托得住就挂得上。 */
    protected boolean supported(BlockState state, LevelReader level, BlockPos main) {
        Direction back = state.getValue(FACING).getOpposite();
        if (holds(level, main.relative(back), back.getOpposite())
                || holds(level, main.above(), Direction.DOWN)) {
            return true;
        }
        for (Step step : extras(state).values()) {
            if (holds(level, step.from(main).relative(back), back.getOpposite())) {
                return true;
            }
        }
        return false;
    }

    protected static boolean holds(LevelReader level, BlockPos pos, Direction face) {
        return level.getBlockState(pos).isFaceSturdy(level, pos, face, SupportType.CENTER);
    }

    /** 主格以外要用到的地方：占住的和只是伸出去的。 */
    final Stream<BlockPos> surroundings(BlockState state, BlockPos main) {
        return Stream.concat(extras(state).values().stream().map(step -> step.from(main)),
                overhang(state, main).stream());
    }

    /** 这个尺寸在这里放不放得下。自己已经占着的格子不算挡。 */
    public final boolean hasRoom(LevelReader level, BlockPos main, BlockState state) {
        return hasRoom(level, main, state, there -> false);
    }

    /** @param cleared 这些方块反正要拆掉，不算挡 */
    final boolean hasRoom(LevelReader level, BlockPos main, BlockState state, Predicate<BlockState> cleared) {
        for (Step step : extras(state).values()) {
            BlockPos pos = step.from(main);
            if (level.isOutsideBuildHeight(pos)
                    || !level.getBlockState(pos).canBeReplaced() && !cleared.test(level.getBlockState(pos))
                    && !belongsTo(level, pos, main)) {
                return false;
            }
        }
        for (BlockPos pos : overhang(state, main)) {
            BlockState there = level.getBlockState(pos);
            if (cleared.test(there)) {
                continue;
            }
            if (!there.getCollisionShape(level, pos).isEmpty()
                    || there.getBlock() instanceof PlaqueBlock && !belongsTo(level, pos, main)) {
                return false;
            }
        }
        return true;
    }

    private static boolean belongsTo(LevelReader level, BlockPos pos, BlockPos main) {
        BlockState there = level.getBlockState(pos);
        return there.getBlock() instanceof PlaqueBlock plaque && plaque.mainPos(there, pos).equals(main);
    }

    /** 换尺寸、换新旧，字留着。放不下时什么也不动。 */
    public final boolean reshape(Level level, BlockPos main, BlockState wanted) {
        BlockState current = level.getBlockState(main);
        if (!current.is(this) || !isMain(current) || !isMain(wanted) || !hasRoom(level, main, wanted)) {
            return false;
        }
        for (var extra : extras(current).entrySet()) {
            BlockPos pos = extra.getValue().from(main);
            if (belongsTo(level, pos, main) && !extras(wanted).containsKey(extra.getKey())) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), QUIET);
            }
        }
        level.setBlock(main, wanted, QUIET);
        placeExtras(level, main, wanted);
        return true;
    }

    /** 补齐 MID 以外的几格。 */
    public final void placeExtras(net.minecraft.world.level.LevelAccessor level, BlockPos main, BlockState state) {
        extras(state).forEach((part, step) -> level.setBlock(step.from(main), withPart(state, part), QUIET));
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level.isClientSide()) {
            return;
        }
        placeExtras(level, pos, state);
        if (placer instanceof ServerPlayer player && level.getBlockEntity(pos) instanceof PlaqueBlockEntity plaque
                && plaque.inscription().isBlank()) {
            PlaqueNetworking.openEditor(player, pos);
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
            BlockHitResult hit) {
        BlockPos main = mainPos(state, pos);
        if (!(level.getBlockEntity(main) instanceof PlaqueBlockEntity plaque) || !plaque.editableBy(player)) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer writer) {
            PlaqueNetworking.openEditor(writer, main);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return !isMain(state) || supported(state, level, pos);
    }

    /**
     * 只看变动的那一侧：建筑一格一格落的时候别的格还没到，不能当成缺了。
     * 任一格没了，挨着的跟着掉，一格传一格到头；掉落表只有 MID 出东西，所以只掉一块匾。
     */
    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
            Direction side, BlockPos sidePos, BlockState sideState, RandomSource random) {
        BlockState expected = expected(state, side);
        return expected != null && sideState != expected || !canSurvive(state, level, pos)
                ? Blocks.AIR.defaultBlockState() : state;
    }

    /** 创造模式敲边上那格：先悄悄拿掉 MID，免得它跟着掉出一块匾。 */
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide() && player.preventsBlockDrops() && step(state) != null) {
            BlockPos main = mainPos(state, pos);
            BlockState there = level.getBlockState(main);
            if (there == withPart(state, PlaquePart.MID)) {
                level.setBlock(main, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
                level.levelEvent(player, 2001, main, Block.getId(there));
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return isMain(state) ? new PlaqueBlockEntity(pos, state) : null;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shapes.computeIfAbsent(state, each -> Shapes.rotateHorizontal(northShape(each)).get(each.getValue(FACING)));
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    /** 镜像后左右两截对调，匾才接得上。 */
    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        if (mirror == Mirror.NONE) {
            return state;
        }
        BlockState turned = state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
        return switch (part(state)) {
            case LEFT -> withPart(turned, PlaquePart.RIGHT);
            case RIGHT -> withPart(turned, PlaquePart.LEFT);
            case TOP_LEFT -> withPart(turned, PlaquePart.TOP_RIGHT);
            case TOP_RIGHT -> withPart(turned, PlaquePart.TOP_LEFT);
            default -> turned;
        };
    }
}
