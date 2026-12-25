package dev.kizuna.meridian.plaques;

import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;

/** 只占一格、尺寸不能改、竖着写的。 */
abstract class SinglePlaqueBlock extends PlaqueBlock {
    protected SinglePlaqueBlock(InkColor ink, Properties properties) {
        super(ink, properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(OLD, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, OLD);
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
}
