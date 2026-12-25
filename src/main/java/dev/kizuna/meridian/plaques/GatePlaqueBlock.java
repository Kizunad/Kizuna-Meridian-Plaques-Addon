package dev.kizuna.meridian.plaques;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.VoxelShape;

/** 门楼用的斗匾：两格高，3 或 5 格宽，占左中右、上下六格，MID 是下排正中。 */
public final class GatePlaqueBlock extends PlaqueBlock {
    /** 四格宽的中线落在格子缝上，不做。 */
    public static final EnumProperty<Width> WIDTH = EnumProperty.create("width", Width.class);
    public static final EnumProperty<PlaquePart> PART = EnumProperty.create("part", PlaquePart.class,
            PlaquePart.MID, PlaquePart.LEFT, PlaquePart.RIGHT, PlaquePart.UP1, PlaquePart.TOP_LEFT,
            PlaquePart.TOP_RIGHT);
    private static final int CHARACTERS = 5;
    private static final VoxelShape SHAPE = Block.box(0, 0, 11, 16, 16, 16);
    private static final MapCodec<GatePlaqueBlock> CODEC = RecordCodecBuilder.mapCodec(fields -> fields.group(
            InkColor.CODEC.fieldOf("ink").forGetter(GatePlaqueBlock::ink), propertiesCodec())
            .apply(fields, GatePlaqueBlock::new));

    /** 几格宽。 */
    public enum Width implements StringRepresentable {
        THREE(3),
        FIVE(5);

        private final int blocks;

        Width(int blocks) {
            this.blocks = blocks;
        }

        @Override
        public String getSerializedName() {
            return Integer.toString(blocks);
        }
    }

    public GatePlaqueBlock(InkColor ink, Properties properties) {
        super(ink, properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(OLD, false)
                .setValue(WIDTH, Width.THREE).setValue(PART, PlaquePart.MID));
    }

    @Override
    protected MapCodec<GatePlaqueBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, OLD, WIDTH, PART);
    }

    /** 先按三格宽放；五格宽的放好后在编辑界面里改。 */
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
        return List.of(Width.THREE.blocks, Width.FIVE.blocks);
    }

    @Override
    public int size(BlockState state) {
        return state.getValue(WIDTH).blocks;
    }

    @Override
    public BlockState withSize(BlockState state, int size) {
        return state.setValue(WIDTH, size == Width.FIVE.blocks ? Width.FIVE : Width.THREE);
    }

    @Override
    public int maxCharacters() {
        return CHARACTERS;
    }

    @Override
    public boolean canSign() {
        return true;
    }

    @Override
    public boolean column() {
        return false;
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
        Step left = new Step(viewerLeft(state), 1);
        Step right = new Step(viewerLeft(state).getOpposite(), 1);
        return Map.of(PlaquePart.LEFT, left, PlaquePart.RIGHT, right, PlaquePart.UP1, new Step(Direction.UP, 1),
                PlaquePart.TOP_LEFT, left.up(), PlaquePart.TOP_RIGHT, right.up());
    }

    @Override
    protected List<BlockPos> overhang(BlockState state, BlockPos main) {
        if (state.getValue(WIDTH) == Width.THREE) {
            return List.of();
        }
        BlockPos left = main.relative(viewerLeft(state), 2);
        BlockPos right = main.relative(viewerLeft(state), -2);
        return List.of(left, right, left.above(), right.above());
    }

    @Override
    protected VoxelShape northShape(BlockState state) {
        return SHAPE;
    }
}
