package com.custom.durabilityguard;

import net.minecraft.SharedConstants;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentInitializers;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.Bootstrap;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.tags.TagLoader;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class DurabilityGuardLogicTest {

    private static HolderLookup.RegistryLookup<Enchantment> enchantmentLookup;

    @BeforeAll
    static void bootstrapMinecraft() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();

        HolderLookup.Provider worldLookup = VanillaRegistries.createWorldLookup();
        enchantmentLookup = worldLookup.lookupOrThrow(Registries.ENCHANTMENT);

        // Bind data-driven item components (MC 26.3)
        BuiltInRegistries.DATA_COMPONENT_INITIALIZERS
            .build(worldLookup)
            .forEach(DataComponentInitializers.PendingComponents::apply);

        // Bind vanilla item tags for tools, weapons, spears, and armor
        Map<TagKey<Item>, List<Holder<Item>>> tagMap = Map.ofEntries(
            Map.entry(ItemTags.AXES, holders(Items.WOODEN_AXE, Items.STONE_AXE, Items.COPPER_AXE, Items.IRON_AXE, Items.GOLDEN_AXE, Items.DIAMOND_AXE, Items.NETHERITE_AXE)),
            Map.entry(ItemTags.PICKAXES, holders(Items.WOODEN_PICKAXE, Items.STONE_PICKAXE, Items.COPPER_PICKAXE, Items.IRON_PICKAXE, Items.GOLDEN_PICKAXE, Items.DIAMOND_PICKAXE, Items.NETHERITE_PICKAXE)),
            Map.entry(ItemTags.SHOVELS, holders(Items.WOODEN_SHOVEL, Items.STONE_SHOVEL, Items.COPPER_SHOVEL, Items.IRON_SHOVEL, Items.GOLDEN_SHOVEL, Items.DIAMOND_SHOVEL, Items.NETHERITE_SHOVEL)),
            Map.entry(ItemTags.HOES, holders(Items.WOODEN_HOE, Items.STONE_HOE, Items.COPPER_HOE, Items.IRON_HOE, Items.GOLDEN_HOE, Items.DIAMOND_HOE, Items.NETHERITE_HOE)),
            Map.entry(ItemTags.SPEARS, holders(Items.WOODEN_SPEAR, Items.STONE_SPEAR, Items.COPPER_SPEAR, Items.IRON_SPEAR, Items.GOLDEN_SPEAR, Items.DIAMOND_SPEAR, Items.NETHERITE_SPEAR)),
            Map.entry(ItemTags.SWORDS, holders(Items.WOODEN_SWORD, Items.STONE_SWORD, Items.COPPER_SWORD, Items.IRON_SWORD, Items.GOLDEN_SWORD, Items.DIAMOND_SWORD, Items.NETHERITE_SWORD)),
            Map.entry(ItemTags.HEAD_ARMOR, holders(Items.LEATHER_HELMET, Items.COPPER_HELMET, Items.CHAINMAIL_HELMET, Items.IRON_HELMET, Items.GOLDEN_HELMET, Items.DIAMOND_HELMET, Items.NETHERITE_HELMET, Items.TURTLE_HELMET)),
            Map.entry(ItemTags.CHEST_ARMOR, holders(Items.LEATHER_CHESTPLATE, Items.COPPER_CHESTPLATE, Items.CHAINMAIL_CHESTPLATE, Items.IRON_CHESTPLATE, Items.GOLDEN_CHESTPLATE, Items.DIAMOND_CHESTPLATE, Items.NETHERITE_CHESTPLATE)),
            Map.entry(ItemTags.LEG_ARMOR, holders(Items.LEATHER_LEGGINGS, Items.COPPER_LEGGINGS, Items.CHAINMAIL_LEGGINGS, Items.IRON_LEGGINGS, Items.GOLDEN_LEGGINGS, Items.DIAMOND_LEGGINGS, Items.NETHERITE_LEGGINGS)),
            Map.entry(ItemTags.FOOT_ARMOR, holders(Items.LEATHER_BOOTS, Items.COPPER_BOOTS, Items.CHAINMAIL_BOOTS, Items.IRON_BOOTS, Items.GOLDEN_BOOTS, Items.DIAMOND_BOOTS, Items.NETHERITE_BOOTS))
        );
        BuiltInRegistries.ITEM.prepareTagReload(new TagLoader.LoadResult<>(Registries.ITEM, tagMap)).apply();
    }

    private static List<Holder<Item>> holders(Item... items) {
        return java.util.Arrays.stream(items)
            .<Holder<Item>>map(BuiltInRegistries.ITEM::wrapAsHolder)
            .toList();
    }

    private static Holder<Enchantment> ench(ResourceKey<Enchantment> key) {
        return enchantmentLookup.getOrThrow(key);
    }

    @Test
    void clampDamageValueProtectsAgainstSingleAndBulkDamageIncludingFtbUltimine() {
        int diamondMax = 1561;

        assertEquals(0, DurabilityGuardLogic.clampDamageValue(0, diamondMax));
        assertEquals(100, DurabilityGuardLogic.clampDamageValue(100, diamondMax));
        assertEquals(1559, DurabilityGuardLogic.clampDamageValue(1559, diamondMax)); // sisa 2
        assertEquals(1560, DurabilityGuardLogic.clampDamageValue(1560, diamondMax)); // sisa 1

        // Single & multi-durability overflows (sword mining 2, crossbow 3, carrot 7, shield 15, brush 16, FTB Ultimine 64!)
        assertEquals(1560, DurabilityGuardLogic.clampDamageValue(1561, diamondMax));
        assertEquals(1560, DurabilityGuardLogic.clampDamageValue(1560 + 2, diamondMax));
        assertEquals(1560, DurabilityGuardLogic.clampDamageValue(1560 + 3, diamondMax));
        assertEquals(1560, DurabilityGuardLogic.clampDamageValue(1558 + 7, diamondMax));
        assertEquals(1560, DurabilityGuardLogic.clampDamageValue(1550 + 15, diamondMax));
        assertEquals(1560, DurabilityGuardLogic.clampDamageValue(1550 + 16, diamondMax));
        assertEquals(1560, DurabilityGuardLogic.clampDamageValue(1550 + 64, diamondMax));

        // Edge cases
        assertEquals(0, DurabilityGuardLogic.clampDamageValue(1, 1));
        assertEquals(0, DurabilityGuardLogic.clampDamageValue(50, 1));
        assertEquals(5, DurabilityGuardLogic.clampDamageValue(5, 0));
    }

    @Test
    void durabilityLockThresholdAndUnlockAfterRepair() {
        int max = 1561;

        assertFalse(DurabilityGuardLogic.isDurabilityAtOrBelowOne(0, max));
        assertFalse(DurabilityGuardLogic.isDurabilityAtOrBelowOne(1559, max)); // sisa 2 -> aktif
        assertTrue(DurabilityGuardLogic.isDurabilityAtOrBelowOne(1560, max));  // sisa 1 -> terkunci
        assertTrue(DurabilityGuardLogic.isDurabilityAtOrBelowOne(1561, max));  // sisa 0 -> terkunci

        // Perbaikan Mending 1 XP -> +2 durability (1560 -> 1558) -> otomatis terbuka
        assertFalse(DurabilityGuardLogic.isDurabilityAtOrBelowOne(1558, max));
        assertFalse(DurabilityGuardLogic.isDurabilityAtOrBelowOne(0, 0));
    }

    @Test
    void protectionEnchantmentMatchesMendingOrUnbreakingAtAnyLevel() {
        assertTrue(DurabilityGuardLogic.hasProtectionEnchantmentMap(Map.of(Enchantments.MENDING, 1)));
        assertTrue(DurabilityGuardLogic.hasProtectionEnchantmentMap(Map.of(Enchantments.MENDING, 5)));
        assertTrue(DurabilityGuardLogic.hasProtectionEnchantmentMap(Map.of(Enchantments.UNBREAKING, 1)));
        assertTrue(DurabilityGuardLogic.hasProtectionEnchantmentMap(Map.of(Enchantments.UNBREAKING, 3)));
        assertTrue(DurabilityGuardLogic.hasProtectionEnchantmentMap(Map.of(Enchantments.UNBREAKING, 255)));
        assertTrue(DurabilityGuardLogic.hasProtectionEnchantmentMap(Map.of(
            Enchantments.MENDING, 1,
            Enchantments.UNBREAKING, 3
        )));

        assertFalse(DurabilityGuardLogic.hasProtectionEnchantmentMap(Map.of()));
        assertFalse(DurabilityGuardLogic.hasProtectionEnchantmentMap(Map.of(
            Enchantments.EFFICIENCY, 5,
            Enchantments.FORTUNE, 3
        )));
        assertFalse(DurabilityGuardLogic.hasProtectionEnchantmentMap(Map.of(
            Enchantments.PROTECTION, 4,
            Enchantments.FEATHER_FALLING, 4,
            Enchantments.THORNS, 3
        )));
        assertFalse(DurabilityGuardLogic.hasProtectionEnchantmentMap(Map.of(Enchantments.MENDING, 0)));
        assertFalse(DurabilityGuardLogic.hasProtectionEnchantmentMap(Map.of(Enchantments.UNBREAKING, 0)));
    }

    @Test
    void all18ToolAndWeaponCategoriesLockAtOneAndUnlockAfterMendingRepair() {
        List<Item> all18Categories = List.of(
            Items.DIAMOND_AXE,
            Items.NETHERITE_PICKAXE,
            Items.IRON_SHOVEL,
            Items.GOLDEN_HOE,
            Items.DIAMOND_SPEAR,
            Items.COPPER_SPEAR,
            Items.NETHERITE_SWORD,
            Items.FISHING_ROD,
            Items.CARROT_ON_A_STICK,
            Items.WARPED_FUNGUS_ON_A_STICK,
            Items.FLINT_AND_STEEL,
            Items.BOW,
            Items.TRIDENT,
            Items.ELYTRA,
            Items.SHIELD,
            Items.CROSSBOW,
            Items.BRUSH,
            Items.SHEARS,
            Items.MACE
        );

        Holder<Enchantment> mending = ench(Enchantments.MENDING);
        Holder<Enchantment> unbreaking = ench(Enchantments.UNBREAKING);
        Holder<Enchantment> efficiency = ench(Enchantments.EFFICIENCY);

        for (Item item : all18Categories) {
            // Tanpa Mending/Unbreaking -> TIDAK dilindungi
            ItemStack plain = new ItemStack(item);
            plain.enchant(efficiency, 5);
            plain.setDamageValue(plain.getMaxDamage() - 1);
            assertTrue(DurabilityGuardLogic.isSupportedToolOrWeapon(plain), "Should support tool/weapon: " + item);
            assertFalse(DurabilityGuardLogic.isArmor(plain), "Tool/weapon must not be classified as armor: " + item);
            assertFalse(DurabilityGuardLogic.isProtectedItem(plain), "Without Mending/Unbreaking must not be protected: " + item);
            assertFalse(DurabilityGuardLogic.isLockedToolOrWeapon(plain));

            // Dengan Mending atau Unbreaking (level berapapun) -> dilindungi & terkunci di durability 1
            ItemStack guarded = new ItemStack(item);
            guarded.enchant(mending, 1);
            guarded.enchant(unbreaking, 5);
            assertTrue(DurabilityGuardLogic.isProtectedToolOrWeapon(guarded));
            assertFalse(DurabilityGuardLogic.isLockedToolOrWeapon(guarded));

            guarded.setDamageValue(guarded.getMaxDamage() - 1); // durability = 1
            assertTrue(DurabilityGuardLogic.isLockedToolOrWeapon(guarded), "Must lock at durability 1: " + item);

            // Simulasi perbaikan XP orb Mending (+2 durability -> sisa 3) -> otomatis terbuka
            guarded.setDamageValue(guarded.getMaxDamage() - 3);
            assertFalse(DurabilityGuardLogic.isLockedToolOrWeapon(guarded), "Must unlock when repaired >= 2: " + item);
        }

        // Khusus interaksi entitas: Brush, Flint & Steel, Shears terkunci; Pickaxe/Sword tetap boleh trade Villager
        ItemStack brush = new ItemStack(Items.BRUSH);
        brush.enchant(mending, 1);
        brush.setDamageValue(brush.getMaxDamage() - 1);
        assertTrue(DurabilityGuardLogic.isLockedForEntityInteract(brush));

        ItemStack shears = new ItemStack(Items.SHEARS);
        shears.enchant(unbreaking, 1);
        shears.setDamageValue(shears.getMaxDamage() - 1);
        assertTrue(DurabilityGuardLogic.isLockedForEntityInteract(shears));

        ItemStack flint = new ItemStack(Items.FLINT_AND_STEEL);
        flint.enchant(mending, 1);
        flint.setDamageValue(flint.getMaxDamage() - 1);
        assertTrue(DurabilityGuardLogic.isLockedForEntityInteract(flint));

        ItemStack pickaxe = new ItemStack(Items.DIAMOND_PICKAXE);
        pickaxe.enchant(mending, 1);
        pickaxe.setDamageValue(pickaxe.getMaxDamage() - 1);
        assertFalse(DurabilityGuardLogic.isLockedForEntityInteract(pickaxe));

        // Elytra klik-kanan equip tidak diblokir; Bow diblokir
        ItemStack elytra = new ItemStack(Items.ELYTRA);
        elytra.enchant(mending, 1);
        elytra.setDamageValue(elytra.getMaxDamage() - 1);
        assertFalse(DurabilityGuardLogic.isLockedForRightClickUse(elytra, null));

        ItemStack bow = new ItemStack(Items.BOW);
        bow.enchant(unbreaking, 1);
        bow.setDamageValue(bow.getMaxDamage() - 1);
        assertTrue(DurabilityGuardLogic.isLockedForRightClickUse(bow, null));
    }

    @Test
    void armorDepletesAtOneDisablingAllEnchantmentsExceptMendingAndUnbreaking() {
        List<Item> armorPieces = List.of(
            Items.DIAMOND_HELMET,
            Items.NETHERITE_CHESTPLATE,
            Items.IRON_LEGGINGS,
            Items.COPPER_BOOTS,
            Items.TURTLE_HELMET
        );

        List<ResourceKey<Enchantment>> defenseEnchantKeys = List.of(
            Enchantments.PROTECTION,
            Enchantments.FIRE_PROTECTION,
            Enchantments.BLAST_PROTECTION,
            Enchantments.PROJECTILE_PROTECTION,
            Enchantments.FEATHER_FALLING,
            Enchantments.THORNS,
            Enchantments.RESPIRATION,
            Enchantments.AQUA_AFFINITY,
            Enchantments.DEPTH_STRIDER,
            Enchantments.FROST_WALKER,
            Enchantments.SOUL_SPEED,
            Enchantments.SWIFT_SNEAK
        );

        Holder<Enchantment> mending = ench(Enchantments.MENDING);
        Holder<Enchantment> unbreaking = ench(Enchantments.UNBREAKING);
        Holder<Enchantment> protection = ench(Enchantments.PROTECTION);

        for (Item armorItem : armorPieces) {
            // Armor tanpa Mending/Unbreaking -> tidak dilindungi
            ItemStack plainArmor = new ItemStack(armorItem);
            plainArmor.enchant(protection, 4);
            plainArmor.setDamageValue(plainArmor.getMaxDamage() - 1);
            assertTrue(DurabilityGuardLogic.isArmor(plainArmor));
            assertFalse(DurabilityGuardLogic.isProtectedArmor(plainArmor));
            assertFalse(DurabilityGuardLogic.isDepletedArmor(plainArmor));
            assertFalse(DurabilityGuardLogic.shouldSuppressArmorEnchantment(plainArmor, protection));

            // Armor dengan Mending + Protection IV pada durability 1 -> dilindungi, nonaktif kecuali Mending/Unbreaking
            ItemStack guardedArmor = new ItemStack(armorItem);
            guardedArmor.enchant(mending, 1);
            guardedArmor.enchant(unbreaking, 3);
            guardedArmor.enchant(protection, 4);

            assertTrue(DurabilityGuardLogic.isProtectedItem(guardedArmor));
            assertTrue(DurabilityGuardLogic.isProtectedArmor(guardedArmor));
            assertFalse(DurabilityGuardLogic.isLockedToolOrWeapon(guardedArmor));
            assertFalse(DurabilityGuardLogic.isDepletedArmor(guardedArmor));

            // Turun ke durability 1
            guardedArmor.setDamageValue(guardedArmor.getMaxDamage() - 1);
            assertTrue(DurabilityGuardLogic.isDepletedArmor(guardedArmor));
            // Armor tetap boleh di-klik kanan untuk dipakai/dilepas
            assertFalse(DurabilityGuardLogic.isLockedForRightClickUse(guardedArmor, null));

            // Semua enchantment pertahanan/pasif HARUS ditiadakan
            for (ResourceKey<Enchantment> key : defenseEnchantKeys) {
                assertTrue(
                    DurabilityGuardLogic.shouldSuppressArmorEnchantment(guardedArmor, ench(key)),
                    "Depleted armor must suppress " + key.identifier()
                );
            }
            // Mending & Unbreaking WAJIB tetap aktif!
            assertFalse(DurabilityGuardLogic.shouldSuppressArmorEnchantment(guardedArmor, mending));
            assertFalse(DurabilityGuardLogic.shouldSuppressArmorEnchantment(guardedArmor, unbreaking));

            // Setelah XP orb Mending memperbaiki durability ke >= 2 -> aktif kembali!
            guardedArmor.setDamageValue(guardedArmor.getMaxDamage() - 2);
            assertFalse(DurabilityGuardLogic.isDepletedArmor(guardedArmor));
            assertFalse(DurabilityGuardLogic.shouldSuppressArmorEnchantment(guardedArmor, protection));
        }
    }

    @Test
    void nonTargetItemsAreNeverProtected() {
        for (Item item : List.of(Items.STONE, Items.APPLE, Items.STICK, Items.COMPASS)) {
            ItemStack stack = new ItemStack(item);
            assertFalse(DurabilityGuardLogic.isArmor(stack));
            assertFalse(DurabilityGuardLogic.isSupportedToolOrWeapon(stack));
            assertFalse(DurabilityGuardLogic.isProtectedItem(stack));
        }
        assertFalse(DurabilityGuardLogic.isProtectedItem(ItemStack.EMPTY));
        assertFalse(DurabilityGuardLogic.isProtectedItem(null));
    }

    @Test
    void feedbackCooldownPreventsSpamAndResetsAfterInterval() {
        Map<UUID, Long> store = new HashMap<>();
        UUID playerId = UUID.randomUUID();

        assertTrue(DurabilityGuardFeedback.tryAcquireCooldown(playerId, 10_000L, 1_500L, store));
        assertFalse(DurabilityGuardFeedback.tryAcquireCooldown(playerId, 10_500L, 1_500L, store));
        assertFalse(DurabilityGuardFeedback.tryAcquireCooldown(playerId, 11_499L, 1_500L, store));
        assertTrue(DurabilityGuardFeedback.tryAcquireCooldown(playerId, 11_500L, 1_500L, store));
    }
}
