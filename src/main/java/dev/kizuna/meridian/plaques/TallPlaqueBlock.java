package dev.kizuna.meridian.plaques;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/** 从 MID 那格往上叠，有几格高就占几格。 */
abstract class TallPlaqueBlock extends PlaqueBlock {
    private static final List<PlaquePart> UPWARD = List.of(PlaquePart.UP1, PlaquePart.UP2, PlaquePart.UP3);

    protected TallPlaqueBlock(InkColor ink, Properties properties) {
        super(ink, properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(OLD, false)
                .setValue(height(), sizes().getFirst()).setValue(partProperty(), PlaquePart.MID));
    }

    /** 父类构造时就要用，只能返回静态常量。 */
    protected abstract IntegerProperty height();

    protected abstract EnumProperty<PlaquePart> partProperty();

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, OLD, height(), partProperty());
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = defaultBlockState().setValue(FACING, placedFacing(context));
        return supported(state, context.getLevel(), context.getClickedPos())
                && hasRoom(context.getLevel(), context.getClickedPos(), state) ? state : null;
    }

    protected abstract Direction placedFacing(BlockPlaceContext context);

    @Override
    public int size(BlockState state) {
        return state.getValue(height());
    }

    @Override
    public BlockState withSize(BlockState state, int size) {
        return state.setValue(height(), size);
    }

    @Override
    public boolean canSign() {
        return false;
    }

    @Override
    public boolean column() {
        return true;
    }

    @Override
    public ReadingDirection defaultDirection() {
        return ReadingDirection.RIGHT_TO_LEFT;
    }

    @Override
    public String faceKey(BlockState state) {
        return builtInRegistryHolder().key().identifier().getPath() + "_" + size(state)
                + (state.getValue(OLD) ? "_old" : "");
    }

    @Override
    protected PlaquePart part(BlockState state) {
        return state.getValue(partProperty());
    }

    @Override
    protected BlockState withPart(BlockState state, PlaquePart part) {
        return state.setValue(partProperty(), part);
    }

    @Override
    protected Map<PlaquePart, Step> extras(BlockState state) {
        Map<PlaquePart, Step> steps = new EnumMap<>(PlaquePart.class);
        for (int up = 1; up < size(state); up++) {
            steps.put(UPWARD.get(up - 1), new Step(Direction.UP, up));
        }
        return steps;
    }

    @Override
    protected List<BlockPos> overhang(BlockState state, BlockPos main) {
        return List.of();
    }
}
