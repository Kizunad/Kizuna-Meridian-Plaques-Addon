package dev.kizuna.meridian.plaques;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 建筑模板里的一块匾：anchors.json 的 plaque 就是这个格式。
 * 街面上的店招、门匾用深底金字或白字；木底的朱字、石青字 24 格外看不清，只放屋里或贴近看的地方。
 *
 * @param kind 方块名，如 lintel_black、board_wall
 * @param size 几格宽或几格高；不写用最小的
 * @param pos 模板里的格子。3、5 格宽的横匾以它为中心，2、4 格宽的以它和它右手边（看匾的人）那格的缝为中心；竖的从它往上
 */
public record PlaqueTemplate(String kind, Optional<Integer> size, String text, String signature, String body,
                             Optional<Identifier> font, Optional<InkColor> color, Optional<ReadingDirection> direction,
                             boolean old, BlockPos pos, Direction facing, boolean wall) {
    public static final Codec<PlaqueTemplate> CODEC = RecordCodecBuilder.create(fields -> fields.group(
            Codec.STRING.fieldOf("kind").forGetter(PlaqueTemplate::kind),
            Codec.INT.optionalFieldOf("size").forGetter(PlaqueTemplate::size),
            Codec.STRING.optionalFieldOf("text", "").forGetter(PlaqueTemplate::text),
            Codec.STRING.optionalFieldOf("signature", "").forGetter(PlaqueTemplate::signature),
            Codec.STRING.optionalFieldOf("body", "").forGetter(PlaqueTemplate::body),
            Codec.STRING.xmap(PlaqueTemplate::fontId, Identifier::toString).optionalFieldOf("font")
                    .forGetter(PlaqueTemplate::font),
            InkColor.CODEC.optionalFieldOf("color").forGetter(PlaqueTemplate::color),
            ReadingDirection.CODEC.optionalFieldOf("direction").forGetter(PlaqueTemplate::direction),
            Codec.BOOL.optionalFieldOf("old", false).forGetter(PlaqueTemplate::old),
            BlockPos.CODEC.optionalFieldOf("pos", BlockPos.ZERO).forGetter(PlaqueTemplate::pos),
            Direction.CODEC.optionalFieldOf("facing", Direction.NORTH).forGetter(PlaqueTemplate::facing),
            Codec.BOOL.optionalFieldOf("wall", false).forGetter(PlaqueTemplate::wall)
    ).apply(fields, PlaqueTemplate::new));

    private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    /** 贴墙的占位告示牌。悬挂的吊牌是建筑自己的，不拆。 */
    private static boolean isSign(BlockState state) {
        return state.getBlock() instanceof WallSignBlock;
    }

    /** 不写命名空间的字体算本模组的。 */
    private static Identifier fontId(String name) {
        return name.indexOf(':') < 0 ? PlaquesMod.id(name) : Identifier.parse(name);
    }

    /**
     * 落在世界里，并写死（只有创造模式能改）。pos 那格原来的占位方块直接换掉，匾盖到的贴墙告示牌也一起拆掉。
     * 两边放不下就换小一号，横匾只在同单双里换，免得中线挪开；最小的也放不下时什么也不动。
     *
     * @param at pos 在世界里对应的格子，已经按模板转过
     * @param rotation 模板转了多少，朝向跟着转
     * @return 有没有放上
     */
    public boolean place(LevelAccessor level, BlockPos at, Rotation rotation) {
        PlaqueBlock block = PlaquesMod.block(kind);
        if (block == null) {
            throw new IllegalArgumentException("没有这种匾：" + kind);
        }
        if (facing.getAxis().isVertical()) {
            throw new IllegalArgumentException("匾不能朝上朝下：" + kind);
        }
        int wanted = size.orElse(block.sizes().getFirst());
        if (!block.sizes().contains(wanted)) {
            throw new IllegalArgumentException(kind + " 没有 " + wanted + " 格的");
        }
        BlockState state = block.defaultBlockState().setValue(PlaqueBlock.OLD, old)
                .setValue(PlaqueBlock.FACING, rotation.rotate(facing));
        if (state.hasProperty(LanternSignBlock.WALL)) {
            state = state.setValue(LanternSignBlock.WALL, wall);
        }
        List<Integer> sizes = block.sizes().stream()
                .filter(each -> each <= wanted && (block.column() || (wanted - each) % 2 == 0)).toList().reversed();
        for (int each : sizes) {
            BlockState sized = block.withSize(state, each);
            if (block.hasRoom(level, at, sized, PlaqueTemplate::isSign)) {
                block.surroundings(sized, at).filter(spot -> isSign(level.getBlockState(spot)))
                        .forEach(spot -> level.setBlock(spot, Blocks.AIR.defaultBlockState(), QUIET));
                level.setBlock(at, sized, QUIET);
                block.placeExtras(level, at, sized);
                if (level.getBlockEntity(at) instanceof PlaqueBlockEntity entity) {
                    Inscription blank = block.blankInscription();
                    entity.write(new Inscription(text, signature, font.orElse(blank.font()),
                            color.orElse(blank.color()), direction.orElse(blank.direction()), blank.scale(), body));
                    entity.setFixed(true);
                }
                return true;
            }
        }
        return false;
    }
}
