package dev.kizuna.meridian.plaques;

import com.mojang.serialization.MapCodec;
import dev.kizuna.meridian.plaques.text.TextFlow;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** 石碑：圆首方座，2 格或 3 格高。碑额写大字，碑身刻小字，挡人。 */
public final class SteleBlock extends TallPlaqueBlock {
    public static final IntegerProperty HEIGHT = IntegerProperty.create("height", 2, 3);
    public static final EnumProperty<PlaquePart> PART = EnumProperty.create("part", PlaquePart.class,
            PlaquePart.MID, PlaquePart.UP1, PlaquePart.UP2);
    private static final int CHARACTERS = 4;
    private static final VoxelShape FOOT = Shapes.or(Block.box(0, 0, 2, 16, 5, 14), Block.box(1.2, 5, 5.2, 14.8, 16, 10.4));
    private static final VoxelShape SLAB = Block.box(1.2, 0, 5, 14.8, 16, 11);
    private static final VoxelShape HEAD = Block.box(0.5, 0, 4.6, 15.5, 15.3, 11);
    private static final MapCodec<SteleBlock> CODEC = simpleCodec(SteleBlock::new);

    public SteleBlock(Properties properties) {
        super(InkColor.GOLD, properties);
    }

    @Override
    protected MapCodec<SteleBlock> codec() {
        return CODEC;
    }

    @Override
    protected IntegerProperty height() {
        return HEIGHT;
    }

    @Override
    protected EnumProperty<PlaquePart> partProperty() {
        return PART;
    }

    @Override
    protected Direction placedFacing(BlockPlaceContext context) {
        return context.getHorizontalDirection().getOpposite();
    }

    @Override
    protected boolean supported(BlockState state, LevelReader level, BlockPos main) {
        return holds(level, main.below(), Direction.UP);
    }

    @Override
    public List<Integer> sizes() {
        return List.of(2, 3);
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
    public boolean canEngrave() {
        return true;
    }

    @Override
    public TextFlow flow() {
        return TextFlow.GRID;
    }

    @Override
    protected VoxelShape northShape(BlockState state) {
        PlaquePart part = part(state);
        return part == PlaquePart.MID ? FOOT
                : part == (size(state) == 2 ? PlaquePart.UP1 : PlaquePart.UP2) ? HEAD : SLAB;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return getShape(state, level, pos, context);
    }
}
