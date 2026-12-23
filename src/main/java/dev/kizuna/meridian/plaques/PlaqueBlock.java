package dev.kizuna.meridian.plaques;

import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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

    public abstract ReadingDirection defaultDirection();

    /** 模型和写字的面用的名字，对应 text_faces.json。 */
    public abstract String faceKey(BlockState state);

    protected abstract PlaquePart part(BlockState state);

    protected abstract BlockState withPart(BlockState state, PlaquePart part);

    /** MID 以外的几格，和从 MID 过去的方向。 */
    protected abstract Map<PlaquePart, Direction> extras(BlockState state);

    /** 不占格子、但画出去要留空的地方。 */
    protected abstract List<BlockPos> overhang(BlockState state, BlockPos main);

    protected abstract VoxelShape northShape();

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
        Direction toMain = towardMain(state);
        return toMain == null ? pos : pos.relative(toMain);
    }

    private Direction towardMain(BlockState state) {
        if (isMain(state)) {
            return null;
        }
        Direction out = extras(withPart(state, PlaquePart.MID)).get(part(state));
        return out == null ? null : out.getOpposite();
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
        for (Direction out : extras(state).values()) {
            if (holds(level, main.relative(out).relative(back), back.getOpposite())) {
                return true;
            }
        }
        return false;
    }

    protected static boolean holds(LevelReader level, BlockPos pos, Direction face) {
        return level.getBlockState(pos).isFaceSturdy(level, pos, face, SupportType.CENTER);
    }

    /** 这个尺寸在这里放不放得下。自己已经占着的格子不算挡。 */
    public final boolean hasRoom(LevelReader level, BlockPos main, BlockState state) {
        for (Direction out : extras(state).values()) {
            BlockPos pos = main.relative(out);
            if (level.isOutsideBuildHeight(pos)
                    || !level.getBlockState(pos).canBeReplaced() && !belongsTo(level, pos, main)) {
                return false;
            }
        }
        for (BlockPos pos : overhang(state, main)) {
            BlockState there = level.getBlockState(pos);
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
            BlockPos pos = main.relative(extra.getValue());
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
        extras(state).forEach((part, out) -> level.setBlock(main.relative(out), withPart(state, part), QUIET));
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
     * 任一格没了，MID 跟着掉，其余的再跟着 MID 掉；掉落表只有 MID 出东西，所以只掉一块匾。
     */
    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
            Direction side, BlockPos sidePos, BlockState sideState, RandomSource random) {
        if (isMain(state)) {
            for (var extra : extras(state).entrySet()) {
                if (extra.getValue() == side && sideState != withPart(state, extra.getKey())) {
                    return Blocks.AIR.defaultBlockState();
                }
            }
            return canSurvive(state, level, pos) ? state : Blocks.AIR.defaultBlockState();
        }
        return side == towardMain(state) && sideState != withPart(state, PlaquePart.MID)
                ? Blocks.AIR.defaultBlockState() : state;
    }

    /** 创造模式敲边上那格：先悄悄拿掉 MID，免得它跟着掉出一块匾。 */
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide() && player.preventsBlockDrops() && towardMain(state) != null) {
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
        return shapes().get(state.getValue(FACING));
    }

    private Map<Direction, VoxelShape> shapes;

    private Map<Direction, VoxelShape> shapes() {
        if (shapes == null) {
            shapes = net.minecraft.world.phys.shapes.Shapes.rotateHorizontal(northShape());
        }
        return shapes;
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
            default -> turned;
        };
    }
}
