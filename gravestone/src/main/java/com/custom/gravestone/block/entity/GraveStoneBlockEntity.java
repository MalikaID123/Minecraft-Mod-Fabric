package com.custom.gravestone.block.entity;

import com.custom.gravestone.death.DeathRecord;
import com.custom.gravestone.registry.ModRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.Containers;
import net.minecraft.world.Nameable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * BlockEntity penyimpan data kematian (DeathRecord) serta nama kustom untuk blok Gravestone.
 * Menggunakan ValueOutput/ValueInput dan preRemoveSideEffects modern Minecraft 26.3.
 */
public class GraveStoneBlockEntity extends BlockEntity implements Nameable {
    private DeathRecord death = DeathRecord.empty();
    private Component customName;

    public GraveStoneBlockEntity(BlockPos pos, BlockState state) {
        super(ModRegistry.GRAVESTONE_BLOCK_ENTITY, pos, state);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.store("death", DeathRecord.CODEC, this.death);
        output.storeNullable("custom_name", ComponentSerialization.CODEC, this.customName);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.death = input.read("death", DeathRecord.CODEC).orElseGet(DeathRecord::empty);
        this.customName = input.read("custom_name", ComponentSerialization.CODEC).orElse(null);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return this.saveWithoutMetadata(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (this.level != null && !this.level.isClientSide()) {
            NonNullList<ItemStack> remaining = this.death.getAllNonEmptyItems();
            if (!remaining.isEmpty()) {
                for (ItemStack stack : remaining) {
                    if (!stack.isEmpty()) {
                        Containers.dropItemStack(
                            this.level,
                            pos.getX() + 0.5,
                            pos.getY() + 0.5,
                            pos.getZ() + 0.5,
                            stack.copy()
                        );
                    }
                }
                this.death.clearStoredItems();
            }
        }
    }

    public DeathRecord getDeath() {
        return this.death;
    }

    public void setDeath(DeathRecord death) {
        this.death = death != null ? death : DeathRecord.empty();
        syncToClients();
    }

    public void setCustomName(Component customName) {
        this.customName = customName;
        syncToClients();
    }

    private void syncToClients() {
        this.setChanged();
        if (this.level != null && !this.level.isClientSide()) {
            BlockState state = this.getBlockState();
            this.level.sendBlockUpdated(this.worldPosition, state, state, Block.UPDATE_ALL);
        }
    }

    @Override
    public Component getName() {
        return this.customName != null ? this.customName : getDefaultName();
    }

    @Override
    public Component getDisplayName() {
        return getName();
    }

    @Override
    public Component getCustomName() {
        return this.customName;
    }

    protected Component getDefaultName() {
        String playerName = this.death.getPlayerName();
        if (playerName == null || playerName.isEmpty()) {
            return Component.translatable(ModRegistry.GRAVESTONE_BLOCK.getDescriptionId());
        }
        return Component.translatable("message.gravestone.grave_of", playerName);
    }

    /**
     * Nama yang ditampilkan pada permukaan batu nisan dan pesan klik-kanan.
     * Mengembalikan null bila makam dekoratif tanpa nama kustom.
     */
    public Component getGraveName() {
        String playerName = this.death.getPlayerName();
        if (playerName != null && !playerName.isEmpty()) {
            return Component.literal(playerName);
        }
        return this.customName;
    }
}
