package com.custom.durabilityguard;

import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class DurabilityGuardMod implements ModInitializer {
    public static final String MOD_ID = "durabilityguard";
    public static final Logger LOGGER = LoggerFactory.getLogger("DurabilityGuard");

    @Override
    public void onInitialize() {
        DurabilityGuardEvents.register();
        LOGGER.info("Durability Guard initialized (MC 26.3): protecting 18 tool/weapon categories and all armor with Mending/Unbreaking.");
    }
}
