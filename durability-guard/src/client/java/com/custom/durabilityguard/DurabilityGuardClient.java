package com.custom.durabilityguard;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

public final class DurabilityGuardClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        ItemTooltipCallback.EVENT.register((stack, tooltipContext, tooltipType, lines) -> {
            if (DurabilityGuardLogic.isLockedToolOrWeapon(stack)) {
                lines.add(
                    Component.translatable("tooltip.durabilityguard.tool_locked")
                        .withStyle(ChatFormatting.RED)
                );
            } else if (DurabilityGuardLogic.isDepletedArmor(stack)) {
                lines.add(
                    Component.translatable("tooltip.durabilityguard.armor_depleted")
                        .withStyle(ChatFormatting.RED)
                );
            } else if (DurabilityGuardLogic.isProtectedItem(stack)) {
                lines.add(
                    Component.translatable("tooltip.durabilityguard.protected")
                        .withStyle(ChatFormatting.DARK_GREEN)
                );
            }
        });
    }
}
