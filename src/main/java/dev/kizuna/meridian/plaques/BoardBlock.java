package dev.kizuna.meridian.plaques;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.VoxelShape;

/** 木牌：插在地上或挂在墙上，一格。 */
public final class BoardBlock extends PlaqueBlock {
    private static final int CHARACTERS = 8;
    private static final VoxelShape STANDING = Block.box(1, 0, 5.6, 15, 16, 11);
    private static final VoxelShape WALL = Block.box(0.3, 4, 13, 15.9, 15.4, 16);
    private static final MapCodec<BoardBlock> CODEC = RecordCodecBuilder.mapCodec(fields -> fields.group(
            Codec.BOOL.fieldOf("standing").forGetter(block -> block.standing), propertiesCodec())
            .apply(fields, BoardBlock::new));

    private final boolean standing;

    public BoardBlock(boolean standing, Properties properties) {
        super(InkColor.INK, properties);
        this.standing = standing;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(OLD, false));
    }

    @Override
    protected MapCodec<BoardBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, OLD);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction face = context.getClickedFace();
        Direction facing = !standing && face.getAxis().isHorizontal()
                ? face : context.getHorizontalDirection().getOpposite();
        BlockState state = defaultBlockState().setValue(FACING, facing);
        return supported(state, context.getLevel(), context.getClickedPos()) ? state : null;
    }

    @Override
    protected boolean supported(BlockState state, LevelReader level, BlockPos main) {
        Direction support = standing ? Direction.DOWN : state.getValue(FACING).getOpposite();
        return holds(level, main.relative(support), support.getOpposite());
    }

    @Override
    public List<Integer> sizes() {
        return List.of(1);
    }

    @Override
    public int size(BlockState state) {
        return 1;
    }

    @Override
    public BlockState withSize(BlockState state, int size) {
        return state;
    }

    @Override
    public int maxCharacters() {
        return CHARACTERS;
    }

    @Override
    public boolean canSign() {
        return false;
    }

    @Override
    public boolean column() {
        return false;
    }

    @Override
    public ReadingDirection defaultDirection() {
        return ReadingDirection.LEFT_TO_RIGHT;
    }

    @Override
    public String faceKey(BlockState state) {
        return builtInRegistryHolder().key().identifier().getPath() + (state.getValue(OLD) ? "_old" : "");
    }

    @Override
    protected PlaquePart part(BlockState state) {
        return PlaquePart.MID;
    }

    @Override
    protected BlockState withPart(BlockState state, PlaquePart part) {
        return state;
    }

    @Override
    protected Map<PlaquePart, Step> extras(BlockState state) {
        return Map.of();
    }

    @Override
    protected List<BlockPos> overhang(BlockState state, BlockPos main) {
        return List.of();
    }

    @Override
    protected VoxelShape northShape(BlockState state) {
        return standing ? STANDING : WALL;
    }
}
