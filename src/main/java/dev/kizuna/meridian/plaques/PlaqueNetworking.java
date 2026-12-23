package dev.kizuna.meridian.plaques;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;

/** 编辑界面的一来一回。写什么由客户端报，能不能写、放不放得下由服务端定。 */
public final class PlaqueNetworking {
    private static final double EXTRA_REACH = 4;

    private PlaqueNetworking() {
    }

    /** 服务端 → 客户端：打开这块匾的编辑界面。 */
    public record OpenEditor(BlockPos pos) implements CustomPacketPayload {
        public static final Type<OpenEditor> TYPE = new Type<>(PlaquesMod.id("open_editor"));
        public static final StreamCodec<RegistryFriendlyByteBuf, OpenEditor> CODEC =
                StreamCodec.composite(BlockPos.STREAM_CODEC, OpenEditor::pos, OpenEditor::new);

        @Override
        public Type<OpenEditor> type() {
            return TYPE;
        }
    }

    /** 客户端 → 服务端：写成这样。 */
    public record Write(BlockPos pos, Inscription inscription, int size, boolean old) implements CustomPacketPayload {
        public static final Type<Write> TYPE = new Type<>(PlaquesMod.id("write"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Write> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Write::pos,
                ByteBufCodecs.fromCodec(Inscription.CODEC), Write::inscription,
                ByteBufCodecs.VAR_INT, Write::size,
                ByteBufCodecs.BOOL, Write::old, Write::new);

        @Override
        public Type<Write> type() {
            return TYPE;
        }
    }

    static void register() {
        PayloadTypeRegistry.clientboundPlay().register(OpenEditor.TYPE, OpenEditor.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Write.TYPE, Write.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Write.TYPE,
                (payload, context) -> handle(context.player(), payload));
    }

    static void openEditor(ServerPlayer player, BlockPos pos) {
        if (ServerPlayNetworking.canSend(player, OpenEditor.TYPE)) {
            ServerPlayNetworking.send(player, new OpenEditor(pos));
        }
    }

    /** 收到一次写字。够不着、没权限、不是匾的一概不理；尺寸放不下时字照写，尺寸不变并提示。 */
    public static boolean handle(ServerPlayer player, Write request) {
        var level = player.level();
        BlockPos pos = request.pos();
        if (!level.isLoaded(pos) || !player.isWithinBlockInteractionRange(pos, EXTRA_REACH)
                || !level.mayInteract(player, pos)
                || !(level.getBlockEntity(pos) instanceof PlaqueBlockEntity entity) || !entity.editableBy(player)) {
            return false;
        }
        BlockState state = entity.getBlockState();
        PlaqueBlock block = (PlaqueBlock) state.getBlock();
        BlockState wanted = state.setValue(PlaqueBlock.OLD, request.old());
        if (block.sizes().contains(request.size())) {
            wanted = block.withSize(wanted, request.size());
        }
        if (wanted != state && !block.reshape(level, pos, wanted)) {
            player.sendOverlayMessage(Component.translatable("message.meridian_plaques.no_room"));
        }
        entity.write(request.inscription());
        return true;
    }
}
