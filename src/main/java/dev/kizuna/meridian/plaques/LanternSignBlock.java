package dev.kizuna.meridian.plaques;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.VoxelShape;

/** 写着字的灯笼：吊在檐下，或者从墙上挑出来。前后两面同样的字，会亮。 */
public final class LanternSignBlock extends SinglePlaqueBlock {
    public static final BooleanProperty WALL = BooleanProperty.create("wall");
    private static final int CHARACTERS = 2;
    private static final int LIGHT = 14;
    private static final int OLD_LIGHT = 10;
    private static final VoxelShape HANGING = Block.box(1.2, 0, 1.2, 14.8, 16, 14.8);
    private static final VoxelShape ON_WALL = Block.box(1.2, 0, 1.2, 14.8, 16, 16);
    private static final MapCodec<LanternSignBlock> CODEC = RecordCodecBuilder.mapCodec(fields -> fields.group(
            InkColor.CODEC.fieldOf("ink").forGetter(LanternSignBlock::ink), propertiesCodec())
            .apply(fields, LanternSignBlock::new));

    public LanternSignBlock(InkColor ink, Properties properties) {
        super(ink, properties);
        registerDefaultState(defaultBlockState().setValue(WALL, false));
    }

    static int light(BlockState state) {
        return state.getValue(OLD) ? OLD_LIGHT : LIGHT;
    }

    @Override
    protected MapCodec<LanternSignBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(WALL);
    }

    /** 点墙面先试挑出来，点别处先试吊着，不成再换另一种。 */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction face = context.getClickedFace();
        boolean onWall = face.getAxis().isHorizontal();
        BlockState state = defaultBlockState().setValue(WALL, onWall)
                .setValue(FACING, onWall ? face : context.getHorizontalDirection().getOpposite());
        if (supported(state, context.getLevel(), context.getClickedPos())) {
            return state;
        }
        BlockState other = state.setValue(WALL, !onWall);
        return supported(other, context.getLevel(), context.getClickedPos()) ? other : null;
    }

    @Override
    protected boolean supported(BlockState state, LevelReader level, BlockPos main) {
        Direction facing = state.getValue(FACING);
        return state.getValue(WALL) ? holds(level, main.relative(facing.getOpposite()), facing)
                : holds(level, main.above(), Direction.DOWN);
    }

    @Override
    public int maxCharacters() {
        return CHARACTERS;
    }

    @Override
    public String faceKey(BlockState state) {
        return builtInRegistryHolder().key().identifier().getPath() + (state.getValue(WALL) ? "_wall" : "_hanging")
                + (state.getValue(OLD) ? "_old" : "");
    }

    @Override
    protected VoxelShape northShape(BlockState state) {
        return state.getValue(WALL) ? ON_WALL : HANGING;
    }
}
