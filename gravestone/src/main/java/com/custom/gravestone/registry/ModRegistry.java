package com.custom.gravestone.registry;

import com.custom.gravestone.GravestoneMod;
import com.custom.gravestone.block.GraveStoneBlock;
import com.custom.gravestone.block.entity.GraveStoneBlockEntity;
import com.custom.gravestone.entity.GhostPlayerEntity;
import com.custom.gravestone.item.ObituaryData;
import com.custom.gravestone.item.ObituaryItem;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

import java.util.Set;

/**
 * Registrasi terpusat untuk seluruh Block, Item, DataComponentType, BlockEntityType,
 * EntityType, Creative Mode Tab, dan TagKey mod Gravestone pada Minecraft 26.3.
 */
public final class ModRegistry {
    public static final Identifier GRAVESTONE_ID = id("gravestone");
    public static final Identifier OBITUARY_ID = id("obituary");
    public static final Identifier OBITUARY_DATA_ID = id("obituary_data");
    public static final Identifier PLAYER_GHOST_ID = id("player_ghost");

    public static final ResourceKey<Block> GRAVESTONE_BLOCK_KEY =
        ResourceKey.create(Registries.BLOCK, GRAVESTONE_ID);
    public static final ResourceKey<Item> GRAVESTONE_ITEM_KEY =
        ResourceKey.create(Registries.ITEM, GRAVESTONE_ID);
    public static final ResourceKey<Item> OBITUARY_ITEM_KEY =
        ResourceKey.create(Registries.ITEM, OBITUARY_ID);
    public static final ResourceKey<EntityType<?>> PLAYER_GHOST_KEY =
        ResourceKey.create(Registries.ENTITY_TYPE, PLAYER_GHOST_ID);

    public static final TagKey<Block> GRAVE_REPLACEABLE_TAG =
        TagKey.create(Registries.BLOCK, id("grave_replaceable"));

    public static final DataComponentType<ObituaryData> OBITUARY_DATA = Registry.register(
        BuiltInRegistries.DATA_COMPONENT_TYPE,
        OBITUARY_DATA_ID,
        DataComponentType.<ObituaryData>builder()
            .persistent(ObituaryData.CODEC)
            .networkSynchronized(ObituaryData.STREAM_CODEC)
            .build()
    );

    public static final GraveStoneBlock GRAVESTONE_BLOCK = Registry.register(
        BuiltInRegistries.BLOCK,
        GRAVESTONE_BLOCK_KEY,
        new GraveStoneBlock(
            BlockBehaviour.Properties.of()
                .setId(GRAVESTONE_BLOCK_KEY)
                .mapColor(MapColor.DIRT)
                .strength(0.3F, Float.MAX_VALUE)
                .pushReaction(PushReaction.IMMOVEABLE)
                .noOcclusion()
        )
    );

    public static final BlockItem GRAVESTONE_ITEM = Registry.register(
        BuiltInRegistries.ITEM,
        GRAVESTONE_ITEM_KEY,
        new BlockItem(
            GRAVESTONE_BLOCK,
            new Item.Properties().setId(GRAVESTONE_ITEM_KEY).useBlockDescriptionPrefix()
        )
    );

    public static final ObituaryItem OBITUARY_ITEM = Registry.register(
        BuiltInRegistries.ITEM,
        OBITUARY_ITEM_KEY,
        new ObituaryItem(
            new Item.Properties().setId(OBITUARY_ITEM_KEY).stacksTo(1)
        )
    );

    public static final BlockEntityType<GraveStoneBlockEntity> GRAVESTONE_BLOCK_ENTITY = Registry.register(
        BuiltInRegistries.BLOCK_ENTITY_TYPE,
        GRAVESTONE_ID,
        new BlockEntityType<>(GraveStoneBlockEntity::new, Set.of(GRAVESTONE_BLOCK))
    );

    public static final EntityType<GhostPlayerEntity> PLAYER_GHOST = Registry.register(
        BuiltInRegistries.ENTITY_TYPE,
        PLAYER_GHOST_KEY,
        EntityType.Builder.of(GhostPlayerEntity::new, MobCategory.MONSTER)
            .sized(0.6F, 1.95F)
            .clientTrackingRange(8)
            .build(PLAYER_GHOST_KEY)
    );

    private ModRegistry() {
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(GravestoneMod.MOD_ID, path);
    }

    public static void initialize() {
        FabricDefaultAttributeRegistry.register(PLAYER_GHOST, GhostPlayerEntity.createGhostAttributes());

        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS).register(entries ->
            entries.accept(GRAVESTONE_ITEM)
        );
    }
}
