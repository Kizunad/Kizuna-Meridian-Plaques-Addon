package dev.kizuna.meridian.plaques;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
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
import net.minecraft.world.phys.shapes.VoxelShape;

/** 竖匾：2 格或 3 格高，从 MID 那格往上。3 格高的占两格。 */
public final class HangingBlock extends PlaqueBlock {
    public static final IntegerProperty HEIGHT = IntegerProperty.create("height", 2, 3);
    public static final EnumProperty<PlaquePart> PART =
            EnumProperty.create("part", PlaquePart.class, PlaquePart.MID, PlaquePart.TOP);
    private static final int SPLIT_FROM = 3;
    private static final int DEFAULT_HEIGHT = 2;
    private static final int CHARACTERS = 4;
    private static final VoxelShape SHAPE = Block.box(1, 0, 10.4, 15, 16, 16);
    private static final MapCodec<HangingBlock> CODEC = RecordCodecBuilder.mapCodec(fields -> fields.group(
            InkColor.CODEC.fieldOf("ink").forGetter(HangingBlock::ink), propertiesCodec())
            .apply(fields, HangingBlock::new));

    public HangingBlock(InkColor ink, Properties properties) {
        super(ink, properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(OLD, false)
                .setValue(HEIGHT, DEFAULT_HEIGHT).setValue(PART, PlaquePart.MID));
    }

    @Override
    protected MapCodec<HangingBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, OLD, HEIGHT, PART);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction face = context.getClickedFace();
        Direction facing = face.getAxis().isHorizontal() ? face : context.getHorizontalDirection().getOpposite();
        BlockState state = defaultBlockState().setValue(FACING, facing);
        return supported(state, context.getLevel(), context.getClickedPos())
                && hasRoom(context.getLevel(), context.getClickedPos(), state) ? state : null;
    }

    @Override
    public List<Integer> sizes() {
        return List.of(2, 3);
    }

    @Override
    public int size(BlockState state) {
        return state.getValue(HEIGHT);
    }

    @Override
    public BlockState withSize(BlockState state, int size) {
        return state.setValue(HEIGHT, size);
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
        return state.getValue(PART);
    }

    @Override
    protected BlockState withPart(BlockState state, PlaquePart part) {
        return state.setValue(PART, part);
    }

    @Override
    protected Map<PlaquePart, Step> extras(BlockState state) {
        return size(state) < SPLIT_FROM ? Map.of() : Map.of(PlaquePart.TOP, new Step(Direction.UP, 1));
    }

    @Override
    protected List<BlockPos> overhang(BlockState state, BlockPos main) {
        return List.of(main.above(size(state) - 1));
    }

    @Override
    protected VoxelShape northShape(BlockState state) {
        return SHAPE;
    }
}
