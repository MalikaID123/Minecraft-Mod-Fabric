package com.custom.gravestone.death;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Snapshot lengkap kematian pemain: inventaris per-slot, armor, offhand, item tambahan,
 * snapshot visual equipment (untuk Ghost & preview 3D Obituary), lokasi, dimensi, waktu, dan layer skin.
 */
public final class DeathRecord {
    public static final UUID EMPTY_UUID = new UUID(0L, 0L);
    public static final int MAIN_INVENTORY_SIZE = 36;
    public static final int ARMOR_INVENTORY_SIZE = 4;
    public static final int OFFHAND_INVENTORY_SIZE = 1;

    public static final EquipmentSlot[] ARMOR_SLOTS = {
        EquipmentSlot.FEET,
        EquipmentSlot.LEGS,
        EquipmentSlot.CHEST,
        EquipmentSlot.HEAD
    };

    public static final Codec<DeathRecord> CODEC = RecordCodecBuilder.create(instance -> instance.group(
        UUIDUtil.CODEC.optionalFieldOf("id", EMPTY_UUID).forGetter(DeathRecord::getId),
        UUIDUtil.CODEC.optionalFieldOf("player_uuid", EMPTY_UUID).forGetter(DeathRecord::getPlayerUuid),
        Codec.STRING.optionalFieldOf("player_name", "").forGetter(DeathRecord::getPlayerName),
        ItemStack.OPTIONAL_CODEC.listOf().optionalFieldOf("main_inventory", List.of()).forGetter(r -> List.copyOf(r.mainInventory)),
        ItemStack.OPTIONAL_CODEC.listOf().optionalFieldOf("armor_inventory", List.of()).forGetter(r -> List.copyOf(r.armorInventory)),
        ItemStack.OPTIONAL_CODEC.listOf().optionalFieldOf("offhand_inventory", List.of()).forGetter(r -> List.copyOf(r.offHandInventory)),
        ItemStack.OPTIONAL_CODEC.listOf().optionalFieldOf("additional_items", List.of()).forGetter(r -> List.copyOf(r.additionalItems)),
        Codec.unboundedMap(EquipmentSlot.CODEC, ItemStack.OPTIONAL_CODEC)
            .optionalFieldOf("equipment", Map.of())
            .forGetter(DeathRecord::getEquipmentMapView),
        Codec.LONG.optionalFieldOf("timestamp", 0L).forGetter(DeathRecord::getTimestamp),
        Codec.INT.optionalFieldOf("experience", 0).forGetter(DeathRecord::getExperience),
        Vec3.CODEC.optionalFieldOf("position", Vec3.ZERO).forGetter(DeathRecord::getPosition),
        Codec.STRING.optionalFieldOf("dimension", "").forGetter(DeathRecord::getDimension),
        Codec.BYTE.optionalFieldOf("model", (byte) 0).forGetter(DeathRecord::getModelCustomization)
    ).apply(instance, DeathRecord::fromCodec));

    public static final StreamCodec<RegistryFriendlyByteBuf, DeathRecord> STREAM_CODEC = StreamCodec.of(
        DeathRecord::encodeToBuf,
        DeathRecord::decodeFromBuf
    );

    private final UUID id;
    private final UUID playerUuid;
    private final String playerName;
    private final NonNullList<ItemStack> mainInventory;
    private final NonNullList<ItemStack> armorInventory;
    private final NonNullList<ItemStack> offHandInventory;
    private final NonNullList<ItemStack> additionalItems;
    private final EnumMap<EquipmentSlot, ItemStack> equipment;
    private final long timestamp;
    private final int experience;
    private final Vec3 position;
    private final String dimension;
    private final byte modelCustomization;

    private DeathRecord(
        UUID id,
        UUID playerUuid,
        String playerName,
        NonNullList<ItemStack> mainInventory,
        NonNullList<ItemStack> armorInventory,
        NonNullList<ItemStack> offHandInventory,
        NonNullList<ItemStack> additionalItems,
        EnumMap<EquipmentSlot, ItemStack> equipment,
        long timestamp,
        int experience,
        Vec3 position,
        String dimension,
        byte modelCustomization
    ) {
        this.id = id != null ? id : EMPTY_UUID;
        this.playerUuid = playerUuid != null ? playerUuid : EMPTY_UUID;
        this.playerName = playerName != null ? playerName : "";
        this.mainInventory = mainInventory;
        this.armorInventory = armorInventory;
        this.offHandInventory = offHandInventory;
        this.additionalItems = additionalItems;
        this.equipment = equipment;
        this.timestamp = timestamp;
        this.experience = experience;
        this.position = position != null ? position : Vec3.ZERO;
        this.dimension = dimension != null ? dimension : "";
        this.modelCustomization = modelCustomization;
    }

    public static DeathRecord empty() {
        return new DeathRecord(
            EMPTY_UUID,
            EMPTY_UUID,
            "",
            NonNullList.withSize(MAIN_INVENTORY_SIZE, ItemStack.EMPTY),
            NonNullList.withSize(ARMOR_INVENTORY_SIZE, ItemStack.EMPTY),
            NonNullList.withSize(OFFHAND_INVENTORY_SIZE, ItemStack.EMPTY),
            NonNullList.create(),
            emptyEquipmentMap(),
            0L,
            0,
            Vec3.ZERO,
            "",
            (byte) 0
        );
    }

    public static DeathRecord fromPlayer(ServerPlayer player) {
        Inventory inv = player.getInventory();
        NonNullList<ItemStack> main = NonNullList.withSize(MAIN_INVENTORY_SIZE, ItemStack.EMPTY);
        NonNullList<ItemStack> nonEquip = inv.getNonEquipmentItems();
        for (int i = 0; i < Math.min(MAIN_INVENTORY_SIZE, nonEquip.size()); i++) {
            ItemStack s = nonEquip.get(i);
            main.set(i, s.isEmpty() ? ItemStack.EMPTY : s.copy());
        }

        NonNullList<ItemStack> armor = NonNullList.withSize(ARMOR_INVENTORY_SIZE, ItemStack.EMPTY);
        for (int i = 0; i < ARMOR_SLOTS.length; i++) {
            ItemStack s = player.getItemBySlot(ARMOR_SLOTS[i]);
            armor.set(i, s.isEmpty() ? ItemStack.EMPTY : s.copy());
        }

        NonNullList<ItemStack> offhand = NonNullList.withSize(OFFHAND_INVENTORY_SIZE, ItemStack.EMPTY);
        ItemStack offStack = player.getItemBySlot(EquipmentSlot.OFFHAND);
        offhand.set(0, offStack.isEmpty() ? ItemStack.EMPTY : offStack.copy());

        EnumMap<EquipmentSlot, ItemStack> equip = emptyEquipmentMap();
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            ItemStack s = player.getItemBySlot(slot);
            equip.put(slot, s.isEmpty() ? ItemStack.EMPTY : s.copy());
        }

        byte modelMask = 0;
        for (PlayerModelPart part : PlayerModelPart.values()) {
            if (player.isModelPartShown(part)) {
                modelMask |= (byte) part.getMask();
            }
        }

        String dimId = player.level().dimension().identifier().toString();

        return new DeathRecord(
            UUID.randomUUID(),
            player.getUUID(),
            player.getName().getString(),
            main,
            armor,
            offhand,
            NonNullList.create(),
            equip,
            System.currentTimeMillis(),
            player.experienceLevel,
            player.position(),
            dimId,
            modelMask
        );
    }

    private static DeathRecord fromCodec(
        UUID id,
        UUID playerUuid,
        String playerName,
        List<ItemStack> mainList,
        List<ItemStack> armorList,
        List<ItemStack> offhandList,
        List<ItemStack> additionalList,
        Map<EquipmentSlot, ItemStack> equipMap,
        long timestamp,
        int experience,
        Vec3 position,
        String dimension,
        byte modelCustomization
    ) {
        NonNullList<ItemStack> main = copyFixedSize(mainList, MAIN_INVENTORY_SIZE);
        NonNullList<ItemStack> armor = copyFixedSize(armorList, ARMOR_INVENTORY_SIZE);
        NonNullList<ItemStack> offhand = copyFixedSize(offhandList, OFFHAND_INVENTORY_SIZE);
        NonNullList<ItemStack> additional = NonNullList.create();
        for (ItemStack s : additionalList) {
            if (s != null && !s.isEmpty()) {
                additional.add(s.copy());
            }
        }

        EnumMap<EquipmentSlot, ItemStack> equip = emptyEquipmentMap();
        if (equipMap != null) {
            for (Map.Entry<EquipmentSlot, ItemStack> entry : equipMap.entrySet()) {
                ItemStack v = entry.getValue();
                equip.put(entry.getKey(), (v == null || v.isEmpty()) ? ItemStack.EMPTY : v.copy());
            }
        }

        return new DeathRecord(
            id,
            playerUuid,
            playerName,
            main,
            armor,
            offhand,
            additional,
            equip,
            timestamp,
            experience,
            position,
            dimension,
            modelCustomization
        );
    }

    private static void encodeToBuf(RegistryFriendlyByteBuf buf, DeathRecord record) {
        UUIDUtil.STREAM_CODEC.encode(buf, record.id);
        UUIDUtil.STREAM_CODEC.encode(buf, record.playerUuid);
        buf.writeUtf(record.playerName);
        writeStackList(buf, record.mainInventory);
        writeStackList(buf, record.armorInventory);
        writeStackList(buf, record.offHandInventory);
        writeStackList(buf, record.additionalItems);

        buf.writeVarInt(EquipmentSlot.values().length);
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            EquipmentSlot.STREAM_CODEC.encode(buf, slot);
            ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, record.equipment.getOrDefault(slot, ItemStack.EMPTY));
        }

        buf.writeLong(record.timestamp);
        buf.writeVarInt(record.experience);
        buf.writeDouble(record.position.x);
        buf.writeDouble(record.position.y);
        buf.writeDouble(record.position.z);
        buf.writeUtf(record.dimension);
        buf.writeByte(record.modelCustomization);
    }

    private static DeathRecord decodeFromBuf(RegistryFriendlyByteBuf buf) {
        UUID id = UUIDUtil.STREAM_CODEC.decode(buf);
        UUID playerUuid = UUIDUtil.STREAM_CODEC.decode(buf);
        String playerName = buf.readUtf();
        List<ItemStack> main = readStackList(buf);
        List<ItemStack> armor = readStackList(buf);
        List<ItemStack> offhand = readStackList(buf);
        List<ItemStack> additional = readStackList(buf);

        int equipCount = buf.readVarInt();
        EnumMap<EquipmentSlot, ItemStack> equip = emptyEquipmentMap();
        for (int i = 0; i < equipCount; i++) {
            EquipmentSlot slot = EquipmentSlot.STREAM_CODEC.decode(buf);
            ItemStack stack = ItemStack.OPTIONAL_STREAM_CODEC.decode(buf);
            equip.put(slot, stack == null ? ItemStack.EMPTY : stack);
        }

        long timestamp = buf.readLong();
        int experience = buf.readVarInt();
        double x = buf.readDouble();
        double y = buf.readDouble();
        double z = buf.readDouble();
        String dimension = buf.readUtf();
        byte model = buf.readByte();

        return fromCodec(
            id,
            playerUuid,
            playerName,
            main,
            armor,
            offhand,
            additional,
            equip,
            timestamp,
            experience,
            new Vec3(x, y, z),
            dimension,
            model
        );
    }

    private static void writeStackList(RegistryFriendlyByteBuf buf, List<ItemStack> list) {
        buf.writeVarInt(list.size());
        for (ItemStack stack : list) {
            ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, stack == null ? ItemStack.EMPTY : stack);
        }
    }

    private static List<ItemStack> readStackList(RegistryFriendlyByteBuf buf) {
        int size = buf.readVarInt();
        List<ItemStack> list = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            ItemStack stack = ItemStack.OPTIONAL_STREAM_CODEC.decode(buf);
            list.add(stack == null ? ItemStack.EMPTY : stack);
        }
        return list;
    }

    private static NonNullList<ItemStack> copyFixedSize(List<ItemStack> source, int size) {
        NonNullList<ItemStack> out = NonNullList.withSize(size, ItemStack.EMPTY);
        if (source != null) {
            for (int i = 0; i < Math.min(size, source.size()); i++) {
                ItemStack s = source.get(i);
                out.set(i, (s == null || s.isEmpty()) ? ItemStack.EMPTY : s.copy());
            }
        }
        return out;
    }

    private static EnumMap<EquipmentSlot, ItemStack> emptyEquipmentMap() {
        EnumMap<EquipmentSlot, ItemStack> map = new EnumMap<>(EquipmentSlot.class);
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            map.put(slot, ItemStack.EMPTY);
        }
        return map;
    }

    public DeathRecord copy() {
        EnumMap<EquipmentSlot, ItemStack> equipCopy = emptyEquipmentMap();
        for (Map.Entry<EquipmentSlot, ItemStack> e : this.equipment.entrySet()) {
            equipCopy.put(e.getKey(), e.getValue().isEmpty() ? ItemStack.EMPTY : e.getValue().copy());
        }
        NonNullList<ItemStack> addCopy = NonNullList.create();
        for (ItemStack s : this.additionalItems) {
            if (!s.isEmpty()) {
                addCopy.add(s.copy());
            }
        }
        return new DeathRecord(
            this.id,
            this.playerUuid,
            this.playerName,
            copyFixedSize(this.mainInventory, MAIN_INVENTORY_SIZE),
            copyFixedSize(this.armorInventory, ARMOR_INVENTORY_SIZE),
            copyFixedSize(this.offHandInventory, OFFHAND_INVENTORY_SIZE),
            addCopy,
            equipCopy,
            this.timestamp,
            this.experience,
            this.position,
            this.dimension,
            this.modelCustomization
        );
    }

    public boolean isRealDeath() {
        return !EMPTY_UUID.equals(this.id);
    }

    public UUID getId() {
        return id;
    }

    public UUID getPlayerUuid() {
        return playerUuid;
    }

    public String getPlayerName() {
        return playerName;
    }

    public NonNullList<ItemStack> getMainInventory() {
        return mainInventory;
    }

    public NonNullList<ItemStack> getArmorInventory() {
        return armorInventory;
    }

    public NonNullList<ItemStack> getOffHandInventory() {
        return offHandInventory;
    }

    public NonNullList<ItemStack> getAdditionalItems() {
        return additionalItems;
    }

    public ItemStack getEquipment(EquipmentSlot slot) {
        return equipment.getOrDefault(slot, ItemStack.EMPTY);
    }

    public Map<EquipmentSlot, ItemStack> getEquipmentMapView() {
        return Collections.unmodifiableMap(equipment);
    }

    public long getTimestamp() {
        return timestamp;
    }

    public int getExperience() {
        return experience;
    }

    public Vec3 getPosition() {
        return position;
    }

    public BlockPos getBlockPos() {
        return BlockPos.containing(position.x, position.y, position.z);
    }

    public String getDimension() {
        return dimension;
    }

    public String getDimensionShortName() {
        if (dimension == null || dimension.isEmpty()) {
            return "unknown";
        }
        int colon = dimension.indexOf(':');
        return (colon >= 0 && colon + 1 < dimension.length()) ? dimension.substring(colon + 1) : dimension;
    }

    public byte getModelCustomization() {
        return modelCustomization;
    }

    public boolean isModelPartShown(PlayerModelPart part) {
        return (modelCustomization & part.getMask()) == part.getMask();
    }

    public NonNullList<ItemStack> getAllNonEmptyItems() {
        NonNullList<ItemStack> all = NonNullList.create();
        appendNonEmpty(all, mainInventory);
        appendNonEmpty(all, armorInventory);
        appendNonEmpty(all, offHandInventory);
        appendNonEmpty(all, additionalItems);
        return all;
    }

    public void clearStoredItems() {
        Collections.fill(mainInventory, ItemStack.EMPTY);
        Collections.fill(armorInventory, ItemStack.EMPTY);
        Collections.fill(offHandInventory, ItemStack.EMPTY);
        additionalItems.clear();
    }

    private static void appendNonEmpty(NonNullList<ItemStack> dest, List<ItemStack> src) {
        for (ItemStack stack : src) {
            if (stack != null && !stack.isEmpty()) {
                dest.add(stack);
            }
        }
    }
}
