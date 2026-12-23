package dev.kizuna.meridian.plaques;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** 匾上的字。字一变就发给看得见的人；敲下来的匾带着字，再挂还在。 */
public final class PlaqueBlockEntity extends BlockEntity {
    private static final String INSCRIPTION = "inscription";
    private static final String FIXED = "fixed";
    private Inscription inscription;
    private boolean fixed;

    public PlaqueBlockEntity(BlockPos pos, BlockState state) {
        super(PlaquesMod.PLAQUE_ENTITY, pos, state);
        inscription = plaque().blankInscription();
    }

    private PlaqueBlock plaque() {
        return (PlaqueBlock) getBlockState().getBlock();
    }

    public Inscription inscription() {
        return inscription;
    }

    /** 建筑自带的匾写死，只有创造模式能改。 */
    public boolean fixed() {
        return fixed;
    }

    public boolean editableBy(Player player) {
        return player.mayBuild() && (!fixed || player.hasInfiniteMaterials());
    }

    public void write(Inscription value) {
        inscription = value.limitedTo(plaque().maxCharacters(), plaque().canSign());
        changed();
    }

    public void setFixed(boolean value) {
        fixed = value;
        changed();
    }

    private void changed() {
        setChanged();
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        inscription = input.read(INSCRIPTION, Inscription.CODEC).orElseGet(plaque()::blankInscription);
        fixed = input.getBooleanOr(FIXED, false);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.store(INSCRIPTION, Inscription.CODEC, inscription);
        if (fixed) {
            output.putBoolean(FIXED, true);
        }
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveCustomOnly(registries);
    }

    @Override
    protected void applyImplicitComponents(DataComponentGetter components) {
        super.applyImplicitComponents(components);
        Inscription written = components.get(PlaquesMod.INSCRIPTION);
        if (written != null) {
            inscription = written.limitedTo(plaque().maxCharacters(), plaque().canSign());
        }
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (!inscription.isBlank()) {
            components.set(PlaquesMod.INSCRIPTION, inscription);
        }
    }

    @Override
    public void removeComponentsFromTag(ValueOutput output) {
        super.removeComponentsFromTag(output);
        output.discard(INSCRIPTION);
    }
}
