package com.custom.gravestone.block;

import com.custom.gravestone.block.entity.GraveStoneBlockEntity;
import com.custom.gravestone.config.GravestoneConfig;
import com.custom.gravestone.death.DeathRecord;
import com.custom.gravestone.death.InventoryRestoreLogic;
import com.custom.gravestone.entity.GhostPlayerEntity;
import com.custom.gravestone.registry.ModRegistry;
import com.custom.gravestone.util.GraveUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;

/**
 * Blok Gravestone 4-arah dengan dukungan waterlogging, proteksi ledakan/piston/owner,
 * penamaan Anvil, sneak-pickup, break-pickup per slot, penghapusan Obituary opsional, dan spawn Ghost opsional.
 */
public class GraveStoneBlock extends Block implements EntityBlock, SimpleWaterloggedBlock {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;

    private static final VoxelShape BASE_1 = Block.box(0.0, 0.0, 0.0, 16.0, 1.0, 16.0);
    private static final VoxelShape BASE_2 = Block.box(1.0, 1.0, 1.0, 15.0, 2.0, 15.0);
    private static final Map<Direction, VoxelShape> SHAPES = buildDirectionalShapes();

    public GraveStoneBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(
            this.stateDefinition.any()
                .setValue(FACING, Direction.NORTH)
                .setValue(WATERLOGGED, false)
        );
    }

    private static Map<Direction, VoxelShape> buildDirectionalShapes() {
        EnumMap<Direction, VoxelShape> map = new EnumMap<>(Direction.class);
        map.put(Direction.NORTH, Shapes.or(
            BASE_1, BASE_2,
            Block.box(1.0, 2.0, 1.0, 15.0, 12.0, 2.0),
            Block.box(2.0, 12.0, 1.0, 14.0, 14.0, 2.0),
            Block.box(3.0, 14.0, 1.0, 13.0, 15.0, 2.0)
        ));
        map.put(Direction.SOUTH, Shapes.or(
            BASE_1, BASE_2,
            Block.box(1.0, 2.0, 14.0, 15.0, 12.0, 15.0),
            Block.box(2.0, 12.0, 14.0, 14.0, 14.0, 15.0),
            Block.box(3.0, 14.0, 14.0, 13.0, 15.0, 15.0)
        ));
        map.put(Direction.EAST, Shapes.or(
            BASE_1, BASE_2,
            Block.box(14.0, 2.0, 1.0, 15.0, 12.0, 15.0),
            Block.box(14.0, 12.0, 2.0, 15.0, 14.0, 14.0),
            Block.box(14.0, 14.0, 3.0, 15.0, 15.0, 13.0)
        ));
        map.put(Direction.WEST, Shapes.or(
            BASE_1, BASE_2,
            Block.box(1.0, 2.0, 1.0, 2.0, 12.0, 15.0),
            Block.box(1.0, 12.0, 2.0, 2.0, 14.0, 14.0),
            Block.box(1.0, 14.0, 3.0, 2.0, 15.0, 13.0)
        ));
        return map;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, WATERLOGGED);
    }

    @Override
    protected FluidState getFluidState(BlockState state) {
        return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
    }

    @Override
    protected BlockState updateShape(
        BlockState state,
        LevelReader level,
        ScheduledTickAccess scheduledTickAccess,
        BlockPos pos,
        Direction direction,
        BlockPos neighborPos,
        BlockState neighborState,
        RandomSource random
    ) {
        if (state.getValue(WATERLOGGED)) {
            scheduledTickAccess.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        }
        return super.updateShape(state, level, scheduledTickAccess, pos, direction, neighborPos, neighborState, random);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        FluidState fluid = context.getLevel().getFluidState(context.getClickedPos());
        return this.defaultBlockState()
            .setValue(FACING, context.getHorizontalDirection())
            .setValue(WATERLOGGED, fluid.getType() == Fluids.WATER);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        if (stack.has(DataComponents.CUSTOM_NAME)) {
            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof GraveStoneBlockEntity grave) {
                grave.setCustomName(stack.getHoverName());
            }
        }
        super.setPlacedBy(level, pos, state, placer, stack);
    }

    @Override
    protected void onExplosionHit(
        BlockState state,
        ServerLevel level,
        BlockPos pos,
        Explosion explosion,
        BiConsumer<ItemStack, BlockPos> dropConsumer
    ) {
        // Makam 100% kebal terhadap ledakan
    }

    @Override
    public void wasExploded(ServerLevel level, BlockPos pos, Explosion explosion) {
        // Tidak melakukan apa-apa
    }

    @Override
    public boolean dropFromExplosion(Explosion explosion) {
        return false;
    }

    @Override
    protected float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        if (!GraveUtils.canBreakGrave(level, player, pos)) {
            return 0.0F;
        }
        return super.getDestroyProgress(state, player, level, pos);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.getOrDefault(state.getValue(FACING), SHAPES.get(Direction.NORTH));
    }

    @Override
    protected InteractionResult useWithoutItem(
        BlockState state,
        Level level,
        BlockPos pos,
        Player player,
        BlockHitResult hitResult
    ) {
        BlockEntity be = level.getBlockEntity(pos);
        if (!(be instanceof GraveStoneBlockEntity grave)) {
            return InteractionResult.PASS;
        }
        Component name = grave.getGraveName();
        if (name == null) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide()) {
            MutableComponent date = GraveUtils.formatDate(grave.getDeath().getTimestamp());
            if (date == null) {
                player.sendSystemMessage(name);
            } else {
                player.sendSystemMessage(Component.translatable("message.gravestone.died", name, date));
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected void entityInside(
        BlockState state,
        Level level,
        BlockPos pos,
        Entity entity,
        InsideBlockEffectApplier effectApplier,
        boolean inside
    ) {
        super.entityInside(state, level, pos, entity, effectApplier, inside);
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        if (!(entity instanceof ServerPlayer serverPlayer) || !serverPlayer.isAlive()) {
            return;
        }
        if (!GravestoneConfig.get().sneakPickup) {
            return;
        }
        if (!serverPlayer.isShiftKeyDown() || serverPlayer.getAbilities().instabuild) {
            return;
        }
        if (!GraveUtils.canBreakGrave(serverLevel, serverPlayer, pos)) {
            return;
        }

        BlockEntity be = serverLevel.getBlockEntity(pos);
        if (!(be instanceof GraveStoneBlockEntity grave)) {
            return;
        }
        if (!grave.getDeath().isRealDeath()) {
            return;
        }

        handlePlayerGravePickup(serverLevel, pos, serverPlayer, grave, true);
        serverLevel.destroyBlock(pos, true);
    }

    /**
     * Menjalankan logika pemulihan makam (hapus obituary opsional, spawn ghost opsional,
     * dan pengembalian item ke slot asli) sebelum blok dihancurkan.
     */
    public static void handlePlayerGravePickup(
        ServerLevel level,
        BlockPos pos,
        ServerPlayer player,
        GraveStoneBlockEntity grave,
        boolean forceSortPickup
    ) {
        removeMatchingObituary(player, grave);
        spawnGhostIfEnabled(level, pos, grave);

        if (grave.getDeath().isRealDeath() && (forceSortPickup || GravestoneConfig.get().breakPickup)) {
            sortItemsToPlayer(level, pos, player, grave);
        }
    }

    public static void sortItemsToPlayer(
        ServerLevel level,
        BlockPos pos,
        Player player,
        GraveStoneBlockEntity grave
    ) {
        NonNullList<ItemStack> overflow = InventoryRestoreLogic.restoreIntoPlayerInventory(player, grave.getDeath());
        dropItems(level, pos, overflow);
        level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 1.0F, 1.0F);
        grave.setChanged();
    }

    public static void dropItems(Level level, BlockPos pos, NonNullList<ItemStack> items) {
        for (ItemStack stack : items) {
            if (!stack.isEmpty()) {
                Containers.dropItemStack(
                    level,
                    pos.getX() + 0.5,
                    pos.getY() + 0.5,
                    pos.getZ() + 0.5,
                    stack
                );
            }
        }
    }

    private static void removeMatchingObituary(ServerPlayer player, GraveStoneBlockEntity grave) {
        if (!GravestoneConfig.get().removeObituary) {
            return;
        }
        UUID graveDeathId = grave.getDeath().getId();
        if (DeathRecord.EMPTY_UUID.equals(graveDeathId)) {
            return;
        }

        Inventory inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack stack = inv.getItem(i);
            if (stack.is(ModRegistry.OBITUARY_ITEM)) {
                UUID stackDeathId = ModRegistry.OBITUARY_ITEM.getDeathId(stack);
                if (graveDeathId.equals(stackDeathId)) {
                    inv.setItem(i, ItemStack.EMPTY);
                }
            }
        }
        // Cek juga slot offhand secara eksplisit
        ItemStack offhand = player.getItemBySlot(EquipmentSlot.OFFHAND);
        if (offhand.is(ModRegistry.OBITUARY_ITEM) && graveDeathId.equals(ModRegistry.OBITUARY_ITEM.getDeathId(offhand))) {
            player.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
        }
        inv.setChanged();
    }

    private static void spawnGhostIfEnabled(ServerLevel level, BlockPos pos, GraveStoneBlockEntity grave) {
        if (!GravestoneConfig.get().spawnGhost) {
            return;
        }
        if (!level.isEmptyBlock(pos.above())) {
            return;
        }
        DeathRecord death = grave.getDeath();
        UUID playerUuid = death.getPlayerUuid();
        if (DeathRecord.EMPTY_UUID.equals(playerUuid)) {
            return;
        }

        GhostPlayerEntity ghost = GhostPlayerEntity.createFromDeath(level, death);
        ghost.setPos(pos.getX() + 0.5, pos.getY() + 0.1, pos.getZ() + 0.5);
        level.addFreshEntity(ghost);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new GraveStoneBlockEntity(pos, state);
    }
}
