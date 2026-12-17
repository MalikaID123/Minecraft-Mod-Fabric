package com.custom.durabilityguard.mixin;

import com.custom.durabilityguard.DurabilityGuardLogic;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockBehaviour.BlockStateBase.class)
public abstract class BlockStateBaseMixin {

    /**
     * Jika pemain mengklik-kanan blok sambil memegang tool/weapon terkunci pada durability 1,
     * lewati interaksi berbasis item pada blok (seperti Flint & Steel ke TNT, Shears ke Beehive/Pumpkin)
     * dan kembalikan TRY_WITH_EMPTY_HAND.
     * Hasilnya: Anvil, Chest, Furnace, Door, Crafting Table tetap bisa dibuka normal via useWithoutItem,
     * sedangkan TNT/Beehive/Pumpkin jatuh ke ItemStack.useOn yang kemudian diblokir oleh ItemStackMixin.
     */
    @Inject(method = "useItemOn", at = @At("HEAD"), cancellable = true)
    private void durabilityguard$bypassLockedItemOnBlock(
        ItemStack stack,
        Level level,
        Player player,
        InteractionHand hand,
        BlockHitResult hitResult,
        CallbackInfoReturnable<InteractionResult> cir
    ) {
        if (DurabilityGuardLogic.isExemptCreative(player)) {
            return;
        }
        if (DurabilityGuardLogic.isLockedToolOrWeapon(stack)) {
            cir.setReturnValue(InteractionResult.TRY_WITH_EMPTY_HAND);
        }
    }
}
