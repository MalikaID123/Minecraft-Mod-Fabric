package com.custom.gravestone.entity;

import com.custom.gravestone.config.GravestoneConfig;
import com.custom.gravestone.death.DeathRecord;
import com.custom.gravestone.registry.ModRegistry;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.cubemob.Slime;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import java.util.UUID;

/**
 * Entitas Hantu Pemain (Player Ghost) yang opsional muncul saat makam dibongkar.
 * Mengenakan skin, outer layers, nama, dan salinan equipment pemain saat mati.
 * - Mode friendly_ghost=true: membela pemain dengan menyerang monster sekitar (kecuali Creeper).
 * - Mode friendly_ghost=false: bersifat hostile terhadap pemain.
 */
public class GhostPlayerEntity extends Monster {
    private static final EntityDataAccessor<String> DATA_PLAYER_UUID =
        SynchedEntityData.defineId(GhostPlayerEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Byte> DATA_PLAYER_MODEL =
        SynchedEntityData.defineId(GhostPlayerEntity.class, EntityDataSerializers.BYTE);

    public GhostPlayerEntity(EntityType<? extends Monster> entityType, Level level) {
        super(entityType, level);
    }

    public static GhostPlayerEntity createFromDeath(Level level, DeathRecord death) {
        GhostPlayerEntity ghost = new GhostPlayerEntity(ModRegistry.PLAYER_GHOST, level);
        ghost.setPlayerUuid(death.getPlayerUuid());
        if (!death.getPlayerName().isEmpty()) {
            ghost.setCustomName(Component.literal(death.getPlayerName()));
        }
        ghost.setModelCustomization(death.getModelCustomization());

        for (EquipmentSlot slot : EquipmentSlot.values()) {
            ghost.setDropChance(slot, 0.0F);
            ItemStack eq = death.getEquipment(slot);
            if (eq != null && !eq.isEmpty()) {
                ghost.setItemSlot(slot, eq.copy());
            }
        }
        return ghost;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_PLAYER_UUID, "");
        builder.define(DATA_PLAYER_MODEL, (byte) 0);
    }

    public static AttributeSupplier.Builder createGhostAttributes() {
        return Monster.createMonsterAttributes()
            .add(Attributes.MAX_HEALTH, 20.0)
            .add(Attributes.ATTACK_DAMAGE, 3.0)
            .add(Attributes.ARMOR, 2.0)
            .add(Attributes.MOVEMENT_SPEED, 0.23)
            .add(Attributes.FOLLOW_RANGE, 35.0);
    }

    @Override
    public boolean shouldDropExperience() {
        return false;
    }

    @Override
    protected boolean shouldDropLoot(ServerLevel level) {
        return false;
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.0, false));
        this.goalSelector.addGoal(5, new MoveTowardsRestrictionGoal(this, 1.0));
        this.goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 1.0));
        this.goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(9, new RandomLookAroundGoal(this));

        if (GravestoneConfig.get().friendlyGhost) {
            this.targetSelector.addGoal(10, new NearestAttackableTargetGoal<>(
                this,
                LivingEntity.class,
                10,
                false,
                true,
                GhostPlayerEntity::isValidFriendlyTarget
            ));
        } else {
            this.targetSelector.addGoal(10, new NearestAttackableTargetGoal<>(this, Player.class, true));
        }
    }

    private static boolean isValidFriendlyTarget(LivingEntity entity, ServerLevel level) {
        if (entity == null || entity.isInvisible()) {
            return false;
        }
        if (!(entity instanceof Monster) && !(entity instanceof Slime)) {
            return false;
        }
        return !(entity instanceof Creeper) && !(entity instanceof GhostPlayerEntity);
    }

    public void setPlayerUuid(UUID uuid) {
        String str = (uuid == null || DeathRecord.EMPTY_UUID.equals(uuid)) ? "" : uuid.toString();
        this.entityData.set(DATA_PLAYER_UUID, str);
    }

    public UUID getPlayerUuid() {
        String str = this.entityData.get(DATA_PLAYER_UUID);
        if (str == null || str.isEmpty()) {
            return DeathRecord.EMPTY_UUID;
        }
        try {
            return UUID.fromString(str);
        } catch (IllegalArgumentException ignored) {
            return DeathRecord.EMPTY_UUID;
        }
    }

    public void setModelCustomization(byte model) {
        this.entityData.set(DATA_PLAYER_MODEL, model);
    }

    public byte getModelCustomization() {
        return this.entityData.get(DATA_PLAYER_MODEL);
    }

    public boolean isWearing(PlayerModelPart part) {
        return (getModelCustomization() & part.getMask()) == part.getMask();
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        UUID uuid = getPlayerUuid();
        if (!DeathRecord.EMPTY_UUID.equals(uuid)) {
            output.putString("player_uuid", uuid.toString());
        }
        output.putByte("model", getModelCustomization());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        input.getString("player_uuid").ifPresent(str -> {
            try {
                setPlayerUuid(UUID.fromString(str));
            } catch (IllegalArgumentException ignored) {
            }
        });
        setModelCustomization(input.getByteOr("model", (byte) 0));
    }
}
