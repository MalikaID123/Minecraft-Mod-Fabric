package com.custom.dynamicthirdperson.camera;

import com.custom.dynamicthirdperson.DynamicThirdPersonClient;
import com.custom.dynamicthirdperson.compat.SpatialGuiCompat;
import com.custom.dynamicthirdperson.config.CameraMode;
import com.custom.dynamicthirdperson.config.CrosshairMode;
import com.custom.dynamicthirdperson.config.DynamicCameraConfig;
import net.minecraft.client.Camera;
import net.minecraft.client.CameraType;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.EggItem;
import net.minecraft.world.item.EnderpearlItem;
import net.minecraft.world.item.ExperienceBottleItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.SnowballItem;
import net.minecraft.world.item.ThrowablePotionItem;
import net.minecraft.world.item.WindChargeItem;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Kontroler utama state kamera orang ketiga dinamis:
 * mengelola rotasi decoupled (Free-Look & 360° Action-RPG), smoothing bebas-FPS,
 * 2-stage raycast anti-tembus tembok, proyeksi crosshair 2D, auto-fade karakter,
 * serta perpindahan perspektif pintar (Mount, Elytra, Ruang Sempit).
 */
public final class DynamicCameraController {
    private static final DynamicCameraController INSTANCE = new DynamicCameraController();

    private static final float SHOULDER_WALL_MARGIN = 0.16f;
    private static final float MAX_SPRING_LAG_BLOCKS = 0.75f;
    private static final double DEFAULT_CROSSHAIR_RAY_DIST = 48.0;
    private static final int INTERACTION_HOLD_TICKS = 6;

    private enum AutoPerspectiveReason {
        NONE,
        MOUNT,
        ELYTRA,
        TIGHT_SPACE
    }

    private boolean initializedInThirdPerson = false;
    private long lastFrameNanos = 0L;

    // Rotasi kamera independen (digunakan pada Free-Look & mode ACTION_RPG)
    private float cameraYaw = 0.0f;
    private float cameraPitch = 0.0f;
    private boolean wasDecoupledLastFrame = false;

    // Nilai kamera yang telah dihaluskan (smoothed)
    private float smoothedDistance = 3.40f;
    private float smoothedShoulderX = 0.70f;
    private float smoothedVerticalY = 0.18f;
    private float smoothedPitchOffset = 0.0f;

    // Cushion pegas kecepatan (velocity spring) bebas stutter partialTick
    private Vec3 lastEntityEyePos = Vec3.ZERO;
    private Vec3 smoothedSpringOffset = Vec3.ZERO;

    // Jarak nyata mata -> kamera setelah raycast tabrakan tembok (untuk auto-fade)
    private float currentActualEyeToCameraDist = 4.0f;

    // Posisi crosshair terproyeksi yang dihaluskan
    private boolean crosshairInitialized = false;
    private long lastCrosshairFrameNanos = 0L;
    private float smoothedCrosshairX = 0.0f;
    private float smoothedCrosshairY = 0.0f;

    // Timer penahan arah hadap karakter singkat setelah klik taruh/serang di mode 360° RPG
    private int interactionHoldTicks = 0;

    // State Auto-Perspective pintar
    private AutoPerspectiveReason autoReason = AutoPerspectiveReason.NONE;
    private CameraType savedPerspectiveBeforeAuto = null;
    private CameraType lastObservedCameraType = null;
    private boolean manualOverrideDuringCondition = false;
    private int tightSpaceTicks = 0;
    private int openSpaceTicks = 0;

    private DynamicCameraController() {
    }

    public static DynamicCameraController getInstance() {
        return INSTANCE;
    }

    public void resetState() {
        initializedInThirdPerson = false;
        wasDecoupledLastFrame = false;
        crosshairInitialized = false;
        lastFrameNanos = 0L;
        lastCrosshairFrameNanos = 0L;
        interactionHoldTicks = 0;
        smoothedSpringOffset = Vec3.ZERO;
        currentActualEyeToCameraDist = 4.0f;
        clearAutoPerspective();
    }

    private void clearAutoPerspective() {
        autoReason = AutoPerspectiveReason.NONE;
        savedPerspectiveBeforeAuto = null;
        manualOverrideDuringCondition = false;
        tightSpaceTicks = 0;
        openSpaceTicks = 0;
    }

    public boolean isInitializedInThirdPerson() {
        return initializedInThirdPerson;
    }

    public float getCameraYaw() {
        return cameraYaw;
    }

    public float getCameraPitch() {
        return cameraPitch;
    }

    /**
     * Menentukan apakah mode 360° Action RPG sedang aktif untuk kondisi player saat ini
     * (menghormati opsi toggle rpgAllowDuringElytra saat terbang dengan Elytra).
     */
    public boolean isActionRpgActiveForPlayer(Minecraft client) {
        DynamicCameraConfig config = DynamicThirdPersonClient.getConfig();
        if (!config.enabled
            || config.cameraMode != CameraMode.ACTION_RPG
            || client.player == null
            || client.options.getCameraType() != CameraType.THIRD_PERSON_BACK
            || client.gui.screen() != null
            || SpatialGuiCompat.isCameraControlledBySpatialGui()) {
            return false;
        }
        if (!config.rpgAllowDuringElytra && client.player.isFallFlying()) {
            return false;
        }
        return true;
    }

    /**
     * Menentukan apakah Minecraft.pick(float) harus melakukan raycast mengikuti (cameraYaw, cameraPitch)
     * agar Block Outline, hitResult, dan penempatan blok selalu 1:1 dengan Dynamic Crosshair.
     */
    public boolean shouldPickAlongCamera(Minecraft client) {
        return isActionRpgActiveForPlayer(client)
            && !DynamicThirdPersonClient.isFreeLookHeld()
            && initializedInThirdPerson
            && wasDecoupledLastFrame;
    }

    /**
     * Menentukan apakah rotasi mouse saat ini memutar kamera secara independen tanpa memutar badan player.
     */
    public boolean isCameraRotationDecoupled(Minecraft client) {
        DynamicCameraConfig config = DynamicThirdPersonClient.getConfig();
        if (!config.enabled || client.player == null) {
            return false;
        }
        if (client.gui.screen() != null || SpatialGuiCompat.isCameraControlledBySpatialGui()) {
            return false;
        }
        CameraType cameraType = client.options.getCameraType();
        if (cameraType.isFirstPerson()) {
            return false;
        }
        if (DynamicThirdPersonClient.isFreeLookHeld()) {
            return true;
        }
        return isActionRpgActiveForPlayer(client);
    }

    /**
     * Menyelaraskan orientasi LocalPlayer tepat ke arah kamera sebelum startUseItem / startAttack /
     * continueAttack / pickBlockOrEntity, termasuk pengiriman ServerboundMovePlayerPacket.Rot
     * bila rotasi berubah > 1° pada penempatan blok berarah.
     */
    public boolean prepareInteractionAlignment(Minecraft client, boolean syncServerRotation) {
        if (!shouldPickAlongCamera(client) || client.player == null) {
            return false;
        }
        LocalPlayer player = client.player;
        float yawDiff = Math.abs(CameraMath.wrapDegrees(cameraYaw - player.getYRot()));
        float pitchDiff = Math.abs(cameraPitch - player.getXRot());

        player.setYRot(cameraYaw);
        player.yRotO = cameraYaw;
        player.setXRot(cameraPitch);
        player.xRotO = cameraPitch;
        player.yHeadRot = cameraYaw;
        player.yHeadRotO = cameraYaw;
        interactionHoldTicks = INTERACTION_HOLD_TICKS;

        if (syncServerRotation && (yawDiff > 1.0f || pitchDiff > 1.0f) && player.connection != null) {
            player.connection.send(new ServerboundMovePlayerPacket.Rot(
                player.getYRot(),
                player.getXRot(),
                player.onGround(),
                player.horizontalCollision
            ));
        }
        return true;
    }

    /**
     * Dipanggil dari MouseHandlerMixin saat LocalPlayer.turn(yRotInput, xRotInput) akan dijalankan.
     * Mengembalikan true bila input rotasi ditangani oleh kamera independen (sehingga tubuh player tidak diputar paksa).
     */
    public boolean handleMouseTurn(LocalPlayer player, double yRotInput, double xRotInput) {
        Minecraft client = Minecraft.getInstance();
        if (!isCameraRotationDecoupled(client)) {
            return false;
        }

        if (!wasDecoupledLastFrame) {
            cameraYaw = player.getYRot();
            cameraPitch = player.getXRot();
            wasDecoupledLastFrame = true;
        }

        float dy = (float) (yRotInput * 0.15);
        float dx = (float) (xRotInput * 0.15);
        cameraYaw = Mth.wrapDegrees(cameraYaw + dy);
        cameraPitch = CameraMath.clamp(cameraPitch + dx, -89.5f, 89.5f);

        // Jika mode ACTION_RPG (tanpa menahan tombol Free-Look) dan player sedang menyerang/membidik,
        // selaraskan arah hadap karakter langsung ke arah bidik kamera agar pukulan & anak panah presisi.
        if (!DynamicThirdPersonClient.isFreeLookHeld() && isCombatOrInteractActive(client, player)) {
            alignPlayerToCamera(player);
        }
        return true;
    }

    /**
     * Dipanggil di awal client tick (START_CLIENT_TICK) agar sebelum Minecraft memproses klik serang/pakai item,
     * orientasi LocalPlayer pada mode ACTION_RPG sudah menghadap tepat ke target kamera.
     */
    public void onStartClientTick(Minecraft client) {
        if (client.player == null || client.level == null) {
            return;
        }
        if (shouldPickAlongCamera(client) && isCombatOrInteractActive(client, client.player)) {
            alignPlayerToCamera(client.player);
            interactionHoldTicks = INTERACTION_HOLD_TICKS;
        }
    }

    /**
     * Dipanggil dari KeyboardInputMixin.tick() untuk menggerakkan karakter 360° relatif terhadap kamera
     * pada mode ACTION_RPG, sekaligus menyejajarkan sudut vertikal kepala ke horizontal (0°)
     * saat berjalan biasa bila opsi rpgLevelHeadOnWalk diaktifkan.
     */
    public Vec2 applyActionRpgMovement(LocalPlayer player, Vec2 currentMoveVector, float forwardImpulse, float leftImpulse) {
        Minecraft client = Minecraft.getInstance();
        DynamicCameraConfig config = DynamicThirdPersonClient.getConfig();
        if (!isActionRpgActiveForPlayer(client) || DynamicThirdPersonClient.isFreeLookHeld()) {
            return currentMoveVector;
        }

        if (!wasDecoupledLastFrame) {
            cameraYaw = player.getYRot();
            cameraPitch = player.getXRot();
            wasDecoupledLastFrame = true;
        }

        // Saat menyerang/membidik/memakai item atau dalam jeda pasca-klik (~0,3 detik),
        // pertahankan arah hadap ke kamera agar penempatan blok beruntun saat berjalan mundur stabil.
        if (isCombatOrInteractActive(client, player) || interactionHoldTicks > 0) {
            alignPlayerToCamera(player);
            return currentMoveVector;
        }

        if (currentMoveVector.lengthSquared() > 1e-4f) {
            float targetYaw = CameraMath.computeRpgMovementYaw(cameraYaw, forwardImpulse, leftImpulse);
            float currentYaw = player.getYRot();
            float deltaYaw = CameraMath.wrapDegrees(targetYaw - currentYaw);
            float alpha = CameraMath.computeSmoothFactor(0.25f, 0.05f);
            // Gunakan penambahan kontinu tanpa menimpa yRotO agar interpolasi sub-tick tetap 100% mulus
            player.setYRot(currentYaw + deltaYaw * alpha);

            if (config.rpgLevelHeadOnWalk
                && !player.isFallFlying()
                && !player.isSwimming()
                && !player.isInWater()) {
                float leveledPitch = CameraMath.smoothApproach(player.getXRot(), 0.0f, 0.35f, 0.05f);
                player.setXRot(leveledPitch);
            }

            float magnitude = Math.min(1.0f, currentMoveVector.length());
            return new Vec2(0.0f, magnitude);
        }

        return currentMoveVector;
    }

    private void alignPlayerToCamera(LocalPlayer player) {
        player.setYRot(cameraYaw);
        player.setXRot(cameraPitch);
        player.yHeadRot = cameraYaw;
    }

    /**
     * Dipanggil di akhir setiap client tick untuk mengelola timer interaksi & Smart Auto-Perspective.
     */
    public void onEndClientTick(Minecraft client) {
        if (client.player == null || client.level == null) {
            resetState();
            return;
        }

        if (interactionHoldTicks > 0) {
            interactionHoldTicks--;
        }

        DynamicCameraConfig config = DynamicThirdPersonClient.getConfig();
        if (!config.enabled) {
            restoreAutoPerspectiveIfNeeded(client);
            lastObservedCameraType = client.options.getCameraType();
            return;
        }

        // Jangan mengganggu pergantian kamera sementara saat layar GUI / Spatial GUI sedang aktif
        if (client.gui.screen() != null || SpatialGuiCompat.isCameraControlledBySpatialGui()) {
            return;
        }

        tickAutoPerspective(client, client.player, client.level, config);
    }

    private void tickAutoPerspective(Minecraft client, LocalPlayer player, Level level, DynamicCameraConfig config) {
        CameraType currentType = client.options.getCameraType();

        // Deteksi jika player menekan F5 manual sehingga kita menghormati pilihan manual mereka
        if (lastObservedCameraType != null && currentType != lastObservedCameraType) {
            if (autoReason != AutoPerspectiveReason.NONE) {
                manualOverrideDuringCondition = true;
                savedPerspectiveBeforeAuto = null;
            }
        }

        boolean wantElytraThird = config.autoThirdPersonOnElytra && player.isFallFlying();
        boolean wantMountThird = config.autoThirdPersonOnMount && player.isPassenger();
        boolean spaceTight = config.autoFirstPersonInTightSpace && isPlayerInTightEnclosure(player, level);

        if (spaceTight) {
            tightSpaceTicks = Math.min(40, tightSpaceTicks + 1);
            openSpaceTicks = 0;
        } else {
            openSpaceTicks = Math.min(40, openSpaceTicks + 1);
            tightSpaceTicks = 0;
        }

        // 1. Cek berakhirnya kondisi auto-perspective aktif
        if (autoReason == AutoPerspectiveReason.ELYTRA && !wantElytraThird) {
            finishAutoCondition(client);
        } else if (autoReason == AutoPerspectiveReason.MOUNT && !wantMountThird) {
            finishAutoCondition(client);
        } else if (autoReason == AutoPerspectiveReason.TIGHT_SPACE && (!config.autoFirstPersonInTightSpace || openSpaceTicks >= 10)) {
            finishAutoCondition(client);
        }

        // 2. Cek pemicu kondisi auto-perspective baru bila tidak sedang dioverride manual
        if (autoReason == AutoPerspectiveReason.NONE && !manualOverrideDuringCondition) {
            if (wantElytraThird) {
                triggerAutoPerspective(client, AutoPerspectiveReason.ELYTRA, CameraType.THIRD_PERSON_BACK);
            } else if (wantMountThird) {
                triggerAutoPerspective(client, AutoPerspectiveReason.MOUNT, CameraType.THIRD_PERSON_BACK);
            } else if (config.autoFirstPersonInTightSpace && tightSpaceTicks >= 8 && !currentType.isFirstPerson()) {
                triggerAutoPerspective(client, AutoPerspectiveReason.TIGHT_SPACE, CameraType.FIRST_PERSON);
            }
        }

        // Reset flag override manual bila semua kondisi pemicu sudah berhenti
        if (!wantElytraThird && !wantMountThird && tightSpaceTicks == 0) {
            manualOverrideDuringCondition = false;
        }

        lastObservedCameraType = client.options.getCameraType();
    }

    private void triggerAutoPerspective(Minecraft client, AutoPerspectiveReason reason, CameraType targetType) {
        CameraType current = client.options.getCameraType();
        autoReason = reason;
        if (current != targetType) {
            savedPerspectiveBeforeAuto = current;
            client.options.setCameraType(targetType);
        } else {
            savedPerspectiveBeforeAuto = null;
        }
    }

    private void finishAutoCondition(Minecraft client) {
        if (!manualOverrideDuringCondition && savedPerspectiveBeforeAuto != null) {
            client.options.setCameraType(savedPerspectiveBeforeAuto);
        }
        autoReason = AutoPerspectiveReason.NONE;
        savedPerspectiveBeforeAuto = null;
        manualOverrideDuringCondition = false;
    }

    private void restoreAutoPerspectiveIfNeeded(Minecraft client) {
        if (autoReason != AutoPerspectiveReason.NONE) {
            finishAutoCondition(client);
        }
    }

    private static boolean isPlayerInTightEnclosure(LocalPlayer player, Level level) {
        if (player.isSpectator() || player.isSleeping()) {
            return false;
        }
        Vec3 eye = player.getEyePosition();
        // Cek apakah atap sangat rendah tepat di atas kepala DAN minimal 2 sisi samping juga tertutup blok solid
        BlockHitResult upHit = level.clip(new ClipContext(
            eye, eye.add(0.0, 0.55, 0.0), ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player
        ));
        if (upHit.getType() == HitResult.Type.MISS) {
            return false;
        }
        int blockedSides = 0;
        double probe = 0.60;
        Vec3[] dirs = {
            new Vec3(probe, 0.0, 0.0),
            new Vec3(-probe, 0.0, 0.0),
            new Vec3(0.0, 0.0, probe),
            new Vec3(0.0, 0.0, -probe)
        };
        for (Vec3 dir : dirs) {
            BlockHitResult hit = level.clip(new ClipContext(
                eye, eye.add(dir), ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player
            ));
            if (hit.getType() != HitResult.Type.MISS) {
                blockedSides++;
            }
        }
        return blockedSides >= 2;
    }

    /**
     * Menghitung dan menerapkan transformasi kamera orang ketiga dinamis pada setiap frame render.
     */
    public void applyThirdPersonCamera(
        Minecraft client,
        Entity entity,
        Level level,
        Vec3 eyeAnchorPos,
        float entityViewYaw,
        float entityViewPitch,
        boolean mirroredFrontView,
        RotationConsumer setRotationFn,
        PositionConsumer setPositionFn,
        ZoomProbe getMaxZoomFn,
        MoveConsumer moveFn
    ) {
        DynamicCameraConfig config = DynamicThirdPersonClient.getConfig();
        float dt = computeFrameDeltaSeconds();
        boolean spatialGuiControlling = SpatialGuiCompat.isCameraControlledBySpatialGui();

        boolean decoupled = isCameraRotationDecoupled(client);
        if (!initializedInThirdPerson) {
            cameraYaw = entityViewYaw;
            cameraPitch = entityViewPitch;
            smoothedDistance = config.cameraDistance;
            smoothedShoulderX = CameraMath.computeEffectiveShoulderX(
                config.shoulderOffsetAmount, config.shoulderSide, mirroredFrontView
            );
            smoothedVerticalY = config.verticalOffsetY;
            smoothedPitchOffset = config.pitchOffset;
            lastEntityEyePos = eyeAnchorPos;
            smoothedSpringOffset = Vec3.ZERO;
            initializedInThirdPerson = true;
        }

        // Selama Spatial GUI sedang terbuka atau transisi menutup, pertahankan sudut terakhir kamera
        // tanpa menarik paksa kembali ke arah kepala player, sehingga saat GUI ditutup kamera
        // kembali tepat ke titik terakhir sebelum membuka GUI.
        if (!spatialGuiControlling) {
            if (!decoupled) {
                if (wasDecoupledLastFrame) {
                    // Transisi mulus kembali ke arah pandang player setelah melepas tombol Free-Look
                    cameraYaw = CameraMath.smoothAngleDegrees(cameraYaw, entityViewYaw, 0.45f, dt);
                    cameraPitch = CameraMath.smoothApproach(cameraPitch, entityViewPitch, 0.45f, dt);
                    if (Math.abs(CameraMath.wrapDegrees(entityViewYaw - cameraYaw)) < 0.25f
                        && Math.abs(entityViewPitch - cameraPitch) < 0.25f) {
                        wasDecoupledLastFrame = false;
                    }
                } else {
                    cameraYaw = entityViewYaw;
                    cameraPitch = entityViewPitch;
                }
            } else {
                wasDecoupledLastFrame = true;
            }
        }

        // Hitung target jarak situasional & offset bahu/vertikal
        boolean aiming = (entity instanceof LocalPlayer lp) && isPlayerAiming(lp);
        boolean fallFlying = (entity instanceof LivingEntity le) && le.isFallFlying();
        boolean passenger = entity.isPassenger();
        boolean sprinting = entity.isSprinting();

        float targetDistance = CameraMath.computeSituationalDistance(
            config.cameraDistance,
            aiming,
            fallFlying,
            passenger,
            sprinting,
            config.dynamicAimZoom,
            config.aimZoomMultiplier,
            config.dynamicSpeedPullback,
            config.speedPullbackBonus
        );

        float targetShoulderX = CameraMath.computeEffectiveShoulderX(
            config.shoulderOffsetAmount, config.shoulderSide, mirroredFrontView
        );
        // Saat membidik di bahu, sedikit rapatkan vertikal agar garis bidik terasa sinematik
        float targetVerticalY = aiming ? config.verticalOffsetY * 0.65f : config.verticalOffsetY;
        float targetPitchOffset = mirroredFrontView ? 0.0f : config.pitchOffset;

        float smooth = config.cameraSmoothness;
        smoothedDistance = CameraMath.smoothApproach(smoothedDistance, targetDistance, smooth, dt);
        smoothedShoulderX = CameraMath.smoothApproach(smoothedShoulderX, targetShoulderX, smooth, dt);
        smoothedVerticalY = CameraMath.smoothApproach(smoothedVerticalY, targetVerticalY, smooth, dt);
        smoothedPitchOffset = CameraMath.smoothApproach(smoothedPitchOffset, targetPitchOffset, smooth, dt);

        // Cushion pegas kecepatan halus (bounded spring lag) tanpa merusak partialTick
        Vec3 frameDeltaPos = eyeAnchorPos.subtract(lastEntityEyePos);
        lastEntityEyePos = eyeAnchorPos;
        if (!spatialGuiControlling && smooth > 0.02f && frameDeltaPos.lengthSqr() < 16.0) {
            double lagStrength = smooth * 0.42;
            Vec3 desiredSpring = smoothedSpringOffset.subtract(frameDeltaPos.scale(lagStrength));
            if (desiredSpring.length() > MAX_SPRING_LAG_BLOCKS) {
                desiredSpring = desiredSpring.normalize().scale(MAX_SPRING_LAG_BLOCKS);
            }
            float decay = CameraMath.computeSmoothFactor(smooth, dt);
            smoothedSpringOffset = smoothedSpringOffset.lerp(desiredSpring, 0.5).scale(1.0 - decay * 0.65);
        } else {
            smoothedSpringOffset = Vec3.ZERO;
        }

        // Terapkan rotasi akhir kamera
        float finalYaw = mirroredFrontView ? (cameraYaw + 180.0f) : cameraYaw;
        float basePitch = mirroredFrontView ? -cameraPitch : cameraPitch;
        float finalPitch = CameraMath.clamp(basePitch + smoothedPitchOffset, -89.5f, 89.5f);
        setRotationFn.accept(finalYaw, finalPitch);

        // Skala entitas / kendaraan (mendukung atribut skala Minecraft 26.3 & Chibi Player)
        float entityScale = computeMaxEntityScale(entity);

        // Tahap 1: Raycast aman dari mata player menuju titik jangkar bahu + vertikal + spring lag
        Quaternionf camRot = new Quaternionf().rotationYXZ(
            (float) Math.PI - finalYaw * ((float) Math.PI / 180.0f),
            -finalPitch * ((float) Math.PI / 180.0f),
            0.0f
        );
        Vector3f localShoulder = new Vector3f(
            smoothedShoulderX * entityScale,
            smoothedVerticalY * entityScale,
            0.0f
        ).rotate(camRot);

        Vec3 desiredAnchor = eyeAnchorPos.add(
            localShoulder.x + smoothedSpringOffset.x,
            localShoulder.y + smoothedSpringOffset.y,
            localShoulder.z + smoothedSpringOffset.z
        );
        Vec3 safeShoulderAnchor = clipAnchorAgainstWalls(level, entity, eyeAnchorPos, desiredAnchor);
        setPositionFn.accept(safeShoulderAnchor);

        // Tahap 2: Raycast 8-sudut vanilla mundur ke belakang sejauh jarak dinamis
        float scaledDesiredDist = Math.max(0.25f, smoothedDistance * entityScale);
        float safeBackDist = getMaxZoomFn.apply(scaledDesiredDist);
        moveFn.accept(-safeBackDist, 0.0f, 0.0f);

        Vec3 finalCameraPos = client.gameRenderer.mainCamera().position();
        currentActualEyeToCameraDist = (float) eyeAnchorPos.distanceTo(finalCameraPos);
    }

    public void notifyFirstPersonFrame() {
        initializedInThirdPerson = false;
        wasDecoupledLastFrame = false;
        crosshairInitialized = false;
        lastCrosshairFrameNanos = 0L;
        interactionHoldTicks = 0;
        currentActualEyeToCameraDist = 4.0f;
    }

    private static Vec3 clipAnchorAgainstWalls(Level level, Entity entity, Vec3 start, Vec3 target) {
        Vec3 delta = target.subtract(start);
        double len = delta.length();
        if (len < 1e-4) {
            return start;
        }
        BlockHitResult hit = level.clip(new ClipContext(
            start, target, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, entity
        ));
        if (hit.getType() == HitResult.Type.MISS) {
            return target;
        }
        double hitDist = start.distanceTo(hit.getLocation());
        double safeDist = Math.max(0.0, hitDist - SHOULDER_WALL_MARGIN);
        return start.add(delta.scale(safeDist / len));
    }

    private static float computeMaxEntityScale(Entity entity) {
        float scale = 1.0f;
        if (entity instanceof LivingEntity living) {
            scale = living.getScale();
            double attrFactor = living.getAttributeValue(Attributes.CAMERA_DISTANCE) / 4.0;
            scale *= (float) Math.max(0.25, attrFactor);
        }
        if (entity.isPassenger() && entity.getVehicle() instanceof LivingEntity mount) {
            float mountScale = mount.getScale() * (float) Math.max(0.25, mount.getAttributeValue(Attributes.CAMERA_DISTANCE) / 4.0);
            scale = Math.max(scale, mountScale);
        }
        return scale;
    }

    /**
     * Menghitung nilai alpha [0.0 .. 1.0] karakter lokal untuk mencegah kepala/badan menutupi layar
     * saat kamera terdesak mendekati tembok.
     */
    public float computeRenderPlayerAlpha() {
        Minecraft client = Minecraft.getInstance();
        DynamicCameraConfig config = DynamicThirdPersonClient.getConfig();
        if (!config.enabled
            || !config.playerFadeWhenClose
            || client.options.getCameraType().isFirstPerson()
            || client.gui.screen() != null
            || SpatialGuiCompat.isCameraControlledBySpatialGui()) {
            return 1.0f;
        }
        return CameraMath.computePlayerFadeAlpha(
            currentActualEyeToCameraDist,
            config.fadeStartDistance,
            DynamicCameraConfig.FADE_MIN_HIDE_DISTANCE
        );
    }

    /**
     * Menghitung koordinat piksel GUI (x, y) tempat crosshair Third Person harus digambar.
     */
    public Vec2 computeCrosshairScreenPosition(Minecraft client, int guiWidth, int guiHeight, DeltaTracker deltaTracker) {
        float centerX = guiWidth * 0.5f;
        float centerY = guiHeight * 0.5f;
        DynamicCameraConfig config = DynamicThirdPersonClient.getConfig();

        if (config.crosshairMode != CrosshairMode.DYNAMIC || client.player == null || client.level == null) {
            crosshairInitialized = false;
            return new Vec2(centerX, centerY);
        }

        float partialTick = deltaTracker.getGameTimeDeltaPartialTick(true);
        Vec3 targetWorldPos = resolveAimTargetWorldPos(client, client.player, client.level, partialTick);

        Camera camera = client.gameRenderer.mainCamera();
        Vec3 camToTarget = targetWorldPos.subtract(camera.position());
        Vec3 camForward = new Vec3(camera.forwardVector());

        float targetX = centerX;
        float targetY = centerY;
        if (camToTarget.dot(camForward) > 0.15) {
            Vec3 ndc = client.gameRenderer.projectPointToScreen(targetWorldPos);
            if (Double.isFinite(ndc.x) && Double.isFinite(ndc.y)) {
                targetX = CameraMath.ndcToGuiX(ndc.x, guiWidth, 12);
                targetY = CameraMath.ndcToGuiY(ndc.y, guiHeight, 12);
            }
        }

        float crosshairDt = computeCrosshairDeltaSeconds();
        if (!crosshairInitialized) {
            smoothedCrosshairX = targetX;
            smoothedCrosshairY = targetY;
            crosshairInitialized = true;
        } else {
            smoothedCrosshairX = CameraMath.smoothApproach(smoothedCrosshairX, targetX, 0.20f, crosshairDt);
            smoothedCrosshairY = CameraMath.smoothApproach(smoothedCrosshairY, targetY, 0.20f, crosshairDt);
        }

        return new Vec2(smoothedCrosshairX, smoothedCrosshairY);
    }

    private Vec3 resolveAimTargetWorldPos(Minecraft client, LocalPlayer player, Level level, float partialTick) {
        // Prioritaskan client.hitResult (yang di mode 360° RPG sudah di-raycast sepanjang cameraYaw/Pitch
        // oleh MinecraftPickMixin) sehingga Dynamic Crosshair 100% sinkron 1:1 dengan Block Outline & penempatan blok.
        HitResult hit = client.hitResult;
        if (hit != null && hit.getType() != HitResult.Type.MISS) {
            return hit.getLocation();
        }

        Vec3 eye = player.getEyePosition(partialTick);
        Vec3 look = shouldPickAlongCamera(client)
            ? Vec3.directionFromRotation(cameraPitch, cameraYaw)
            : player.getViewVector(partialTick);
        Vec3 far = eye.add(look.scale(DEFAULT_CROSSHAIR_RAY_DIST));
        BlockHitResult blockHit = level.clip(new ClipContext(
            eye, far, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player
        ));
        return blockHit.getType() != HitResult.Type.MISS ? blockHit.getLocation() : far;
    }

    private float computeCrosshairDeltaSeconds() {
        long now = System.nanoTime();
        if (lastCrosshairFrameNanos == 0L) {
            lastCrosshairFrameNanos = now;
            return 1.0f / 60.0f;
        }
        long diff = now - lastCrosshairFrameNanos;
        lastCrosshairFrameNanos = now;
        if (diff <= 0L) {
            return 1.0f / 240.0f;
        }
        return Math.min(0.25f, diff / 1_000_000_000.0f);
    }

    public static boolean isPlayerAiming(LocalPlayer player) {
        if (player == null) {
            return false;
        }
        if (player.isUsingItem()) {
            ItemUseAnimation anim = player.getUseItem().getUseAnimation();
            if (anim == ItemUseAnimation.BOW
                || anim == ItemUseAnimation.CROSSBOW
                || anim == ItemUseAnimation.TRIDENT
                || anim == ItemUseAnimation.SPYGLASS
                || anim == ItemUseAnimation.SPEAR) {
                return true;
            }
        }
        ItemStack main = player.getMainHandItem();
        ItemStack off = player.getOffhandItem();
        if (CrossbowItem.isCharged(main) || CrossbowItem.isCharged(off)) {
            return true;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.keyUse.isDown()) {
            return isThrowableOrRangedItem(main) || isThrowableOrRangedItem(off);
        }
        return false;
    }

    private static boolean isThrowableOrRangedItem(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        var item = stack.getItem();
        return item instanceof ProjectileWeaponItem
            || item instanceof EnderpearlItem
            || item instanceof SnowballItem
            || item instanceof EggItem
            || item instanceof ThrowablePotionItem
            || item instanceof ExperienceBottleItem
            || item instanceof WindChargeItem;
    }

    private static boolean isCombatOrInteractActive(Minecraft client, LocalPlayer player) {
        return client.options.keyAttack.isDown()
            || client.options.keyUse.isDown()
            || player.isUsingItem();
    }

    private float computeFrameDeltaSeconds() {
        long now = System.nanoTime();
        if (lastFrameNanos == 0L) {
            lastFrameNanos = now;
            return 1.0f / 60.0f;
        }
        long diff = now - lastFrameNanos;
        lastFrameNanos = now;
        if (diff <= 0L) {
            return 1.0f / 240.0f;
        }
        return Math.min(0.25f, diff / 1_000_000_000.0f);
    }

    public float getCurrentActualDistance() {
        return currentActualEyeToCameraDist;
    }

    public float getSmoothedShoulderX() {
        return smoothedShoulderX;
    }

    public float getSmoothedVerticalY() {
        return smoothedVerticalY;
    }

    @FunctionalInterface
    public interface RotationConsumer {
        void accept(float yaw, float pitch);
    }

    @FunctionalInterface
    public interface PositionConsumer {
        void accept(Vec3 pos);
    }

    @FunctionalInterface
    public interface ZoomProbe {
        float apply(float maxZoom);
    }

    @FunctionalInterface
    public interface MoveConsumer {
        void accept(float forwards, float up, float left);
    }
}
