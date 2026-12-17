package com.custom.durabilityguard.mixin;

import com.custom.durabilityguard.DurabilityGuardFeedback;
import com.custom.durabilityguard.DurabilityGuardLogic;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.function.Consumer;

@Mixin(ItemStack.class)
public abstract class ItemStackMixin {

    /**
     * Lapis 1 (Hard Safety Net): menahan damageValue agar sisa durability minimal 1
     * untuk seluruh 18 tool/weapon + semua Armor yang memiliki Mending dan/atau Unbreaking.
     * Menjamin isBroken() selalu false, item tidak pernah shrink(1), dan hurtAndConvertOnBreak
     * (Carrot / Warped Fungus on a Stick) tidak pernah mengonversi item menjadi Fishing Rod.
     */
    @ModifyVariable(method = "applyDamage", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private int durabilityguard$clampDamage(int newDamage) {
        ItemStack self = (ItemStack) (Object) this;
        if (DurabilityGuardLogic.isProtectedItem(self)) {
            return DurabilityGuardLogic.clampDamageValue(newDamage, self.getMaxDamage());
        }
        return newDamage;
    }

    /**
     * Memberi notifikasi langsung kepada pemain saat item baru menyentuh durability 1
     * (misalnya di tengah loop 64 blok FTB Ultimine atau saat armor menerima serangan).
     */
    @Inject(method = "applyDamage", at = @At("TAIL"))
    private void durabilityguard$notifyIfAtOne(
        int newDamage,
        @Nullable ServerPlayer player,
        Consumer<ItemStack> onBreak,
        CallbackInfo ci
    ) {
        if (player == null) {
            return;
        }
        ItemStack self = (ItemStack) (Object) this;
        if (DurabilityGuardLogic.isLockedToolOrWeapon(self) || DurabilityGuardLogic.isDepletedArmor(self)) {
            DurabilityGuardFeedback.notifyItemProtectedAtOne(player, self);
        }
    }

    /**
     * Memotong ServerPlayerGameMode.destroyBlock & MultiPlayerGameMode.destroyBlock di baris paling awal.
     * Krusial agar FTB Ultimine langsung menghentikan loop penghancuran blok begitu durability menyentuh 1.
     */
    @Inject(method = "canDestroyBlock", at = @At("HEAD"), cancellable = true)
    private void durabilityguard$blockDestroy(
        BlockState state,
        Level level,
        BlockPos pos,
        Player player,
        CallbackInfoReturnable<Boolean> cir
    ) {
        if (DurabilityGuardLogic.isExemptCreative(player)) {
            return;
        }
        ItemStack self = (ItemStack) (Object) this;
        if (DurabilityGuardLogic.isLockedToolOrWeapon(self)) {
            DurabilityGuardFeedback.notifyToolLocked(player, self);
            cir.setReturnValue(false);
        }
    }

    /**
     * Memblokir penggunaan klik-kanan (Bow, Crossbow, Trident, Shield, Spear charge,
     * Fishing Rod cast, Carrot/Warped Fungus on a Stick).
     * Klik-kanan equip Elytra & Armor serta menarik kail Fishing Rod yang sudah terlempar tetap diizinkan.
     */
    @Inject(method = "use", at = @At("HEAD"), cancellable = true)
    private void durabilityguard$blockUse(
        Level level,
        Player player,
        InteractionHand hand,
        CallbackInfoReturnable<InteractionResult> cir
    ) {
        if (DurabilityGuardLogic.isExemptCreative(player)) {
            return;
        }
        ItemStack self = (ItemStack) (Object) this;
        if (DurabilityGuardLogic.isLockedForRightClickUse(self, player)) {
            DurabilityGuardFeedback.notifyToolLocked(player, self);
            cir.setReturnValue(InteractionResult.FAIL);
        }
    }

    /**
     * Memblokir klik-kanan pada blok (Axe strip/scrape, Shovel path/campfire, Hoe till,
     * Flint & Steel nyalakan api, Brush suspicious sand/gravel, Shears potong tumbuhan)
     * tanpa mengganggu membuka Chest/Anvil/Furnace/Door.
     */
    @Inject(method = "useOn", at = @At("HEAD"), cancellable = true)
    private void durabilityguard$blockUseOn(
        UseOnContext context,
        CallbackInfoReturnable<InteractionResult> cir
    ) {
        Player player = context.getPlayer();
        if (DurabilityGuardLogic.isExemptCreative(player)) {
            return;
        }
        ItemStack self = (ItemStack) (Object) this;
        if (DurabilityGuardLogic.isLockedToolOrWeapon(self)) {
            if (player != null) {
                DurabilityGuardFeedback.notifyToolLocked(player, self);
            }
            cir.setReturnValue(InteractionResult.FAIL);
        }
    }

    /**
     * Memblokir ItemStack.interactLivingEntity jika item adalah tool/weapon terkunci.
     */
    @Inject(method = "interactLivingEntity", at = @At("HEAD"), cancellable = true)
    private void durabilityguard$blockInteractLivingEntity(
        Player player,
        LivingEntity target,
        InteractionHand hand,
        CallbackInfoReturnable<InteractionResult> cir
    ) {
        if (DurabilityGuardLogic.isExemptCreative(player)) {
            return;
        }
        ItemStack self = (ItemStack) (Object) this;
        if (DurabilityGuardLogic.isLockedToolOrWeapon(self)) {
            DurabilityGuardFeedback.notifyToolLocked(player, self);
            cir.setReturnValue(InteractionResult.FAIL);
        }
    }
}
