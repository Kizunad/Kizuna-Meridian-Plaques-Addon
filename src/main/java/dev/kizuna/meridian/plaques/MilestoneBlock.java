package dev.kizuna.meridian.plaques;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** 界碑、里程碑：半人高，尖顶，立在地上，挡人。 */
public final class MilestoneBlock extends SinglePlaqueBlock {
    private static final int CHARACTERS = 6;
    private static final VoxelShape SHAPE = Block.box(3.8, 0, 5.6, 12.2, 15, 10);
    private static final MapCodec<MilestoneBlock> CODEC = simpleCodec(MilestoneBlock::new);

    public MilestoneBlock(Properties properties) {
        super(InkColor.VERMILION, properties);
    }

    @Override
    protected MapCodec<MilestoneBlock> codec() {
        return CODEC;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
        return supported(state, context.getLevel(), context.getClickedPos()) ? state : null;
    }

    @Override
    protected boolean supported(BlockState state, LevelReader level, BlockPos main) {
        return holds(level, main.below(), Direction.UP);
    }

    @Override
    public int rgb(InkColor color, boolean old) {
        return color.onStone(old);
    }

    @Override
    public int maxCharacters() {
        return CHARACTERS;
    }

    @Override
    protected VoxelShape northShape(BlockState state) {
        return SHAPE;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return getShape(state, level, pos, context);
    }
}
