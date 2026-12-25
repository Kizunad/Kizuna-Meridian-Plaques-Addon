package dev.kizuna.meridian.plaques;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.StandingAndWallBlockItem;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;

/** 登记匾、木牌和它们的创造标签页。 */
public final class PlaquesMod implements ModInitializer {
    public static final String MOD_ID = "meridian_plaques";
    public static final Identifier TAB = id("plaques");
    private static final float STRENGTH = 1.0F;
    private static final float STONE_STRENGTH = 2.0F;
    private static final Map<String, PlaqueBlock> BLOCKS = new LinkedHashMap<>();
    private static final Map<String, Item> ITEMS = new LinkedHashMap<>();
    public static BlockEntityType<PlaqueBlockEntity> PLAQUE_ENTITY;
    public static DataComponentType<Inscription> INSCRIPTION;

    @Override
    public void onInitialize() {
        INSCRIPTION = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, id("inscription"),
                DataComponentType.<Inscription>builder().persistent(Inscription.CODEC)
                        .networkSynchronized(ByteBufCodecs.fromCodec(Inscription.CODEC)).build());
        for (var wood : Map.of("black", InkColor.GOLD, "red", InkColor.GOLD, "wood", InkColor.INK).entrySet()
                .stream().sorted(Map.Entry.comparingByKey()).toList()) {
            block("lintel_" + wood.getKey(), properties -> new LintelBlock(wood.getValue(), properties));
            block("hanging_" + wood.getKey(), properties -> new HangingBlock(wood.getValue(), properties));
            block("couplet_" + wood.getKey(), properties -> new CoupletBlock(wood.getValue(), properties));
        }
        block("gate_plaque", properties -> new GatePlaqueBlock(InkColor.GOLD, properties));
        block("board_standing", properties -> new BoardBlock(true, properties));
        block("board_wall", properties -> new BoardBlock(false, properties));
        block("stele", stone(), SteleBlock::new);
        block("milestone", stone(), MilestoneBlock::new);
        for (var cloth : Map.of("white", InkColor.INK, "blue", InkColor.WHITE, "red", InkColor.GOLD).entrySet()
                .stream().sorted(Map.Entry.comparingByKey()).toList()) {
            block("banner_" + cloth.getKey(), hung(SoundType.WOOL).ignitedByLava(),
                    properties -> new BannerSignBlock(cloth.getValue(), properties));
        }
        block("lantern_white", hung(SoundType.LANTERN).lightLevel(LanternSignBlock::light),
                properties -> new LanternSignBlock(InkColor.INK, properties));
        block("lantern_red", hung(SoundType.LANTERN).lightLevel(LanternSignBlock::light),
                properties -> new LanternSignBlock(InkColor.GOLD, properties));
        PLAQUE_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, id("plaque"),
                FabricBlockEntityTypeBuilder.create(PlaqueBlockEntity::new, BLOCKS.values().toArray(Block[]::new))
                        .build());
        for (String name : List.of("lintel_black", "lintel_red", "lintel_wood", "gate_plaque",
                "hanging_black", "hanging_red", "hanging_wood",
                "couplet_black", "couplet_red", "couplet_wood", "stele", "milestone",
                "banner_white", "banner_blue", "banner_red", "lantern_white", "lantern_red")) {
            item(name, properties -> new BlockItem(block(name), properties));
        }
        item("board", properties -> new StandingAndWallBlockItem(block("board_standing"), block("board_wall"),
                Direction.DOWN, properties));
        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, TAB, FabricCreativeModeTab.builder()
                .title(Component.translatable("itemGroup.meridian_plaques"))
                .icon(() -> new ItemStack(item("lintel_black")))
                .displayItems((context, output) -> ITEMS.values().forEach(output::accept))
                .build());
        PlaqueNetworking.register();
    }

    public static PlaqueBlock block(String name) {
        return BLOCKS.get(name);
    }

    public static Item item(String name) {
        return ITEMS.get(name);
    }

    public static List<PlaqueBlock> blocks() {
        return List.copyOf(BLOCKS.values());
    }

    public static List<Item> items() {
        return List.copyOf(ITEMS.values());
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }

    private static void block(String name, Function<BlockBehaviour.Properties, PlaqueBlock> factory) {
        block(name, hung(SoundType.WOOD).ignitedByLava(), factory);
    }

    private static void block(String name, BlockBehaviour.Properties properties,
            Function<BlockBehaviour.Properties, PlaqueBlock> factory) {
        properties.setId(ResourceKey.create(Registries.BLOCK, id(name)));
        BLOCKS.put(name, Registry.register(BuiltInRegistries.BLOCK, id(name), factory.apply(properties)));
    }

    /** 挂着的都不挡人。 */
    private static BlockBehaviour.Properties hung(SoundType sound) {
        return BlockBehaviour.Properties.of().strength(STRENGTH).sound(sound).noCollision().noOcclusion()
                .pushReaction(PushReaction.DESTROY);
    }

    private static BlockBehaviour.Properties stone() {
        return BlockBehaviour.Properties.of().strength(STONE_STRENGTH).sound(SoundType.STONE).noOcclusion()
                .pushReaction(PushReaction.BLOCK);
    }

    private static void item(String name, Function<Item.Properties, Item> factory) {
        String key = "item." + MOD_ID + "." + name;
        var properties = new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id(name)))
                .overrideDescription(key)
                .component(DataComponents.LORE, new ItemLore(List.of(Component.translatable(key + ".description")
                        .withStyle(style -> style.withColor(ChatFormatting.GRAY).withItalic(false)))));
        ITEMS.put(name, Registry.register(BuiltInRegistries.ITEM, id(name), factory.apply(properties)));
    }
}
