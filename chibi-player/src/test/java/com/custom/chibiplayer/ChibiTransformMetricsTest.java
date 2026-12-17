package com.custom.chibiplayer;

import com.custom.chibiplayer.config.ChibiConfig;
import com.custom.chibiplayer.config.ChibiPreset;
import com.custom.chibiplayer.config.ChibiTargetMode;
import com.custom.chibiplayer.model.ChibiPartRole;
import com.custom.chibiplayer.model.ChibiTransformMetrics;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.player.PlayerModel;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ChibiTransformMetricsTest {
    private static final float EPS = 1e-4f;

    @ParameterizedTest
    @EnumSource(ChibiPreset.class)
    void allPresetsKeepFeetGroundedAndJointsSeamless(ChibiPreset preset) {
        ChibiConfig cfg = new ChibiConfig();
        cfg.applyPreset(preset);

        ChibiTransformMetrics m = ChibiTransformMetrics.fromConfig(cfg);
        assertGeometricInvariants(m);
    }

    @Test
    void extremeCustomSliderCombinationsKeepFeetGroundedAndJointsSeamless() {
        float[] heads = {ChibiConfig.MIN_HEAD_SCALE, 0.75f, ChibiConfig.MAX_HEAD_SCALE};
        float[] bodies = {ChibiConfig.MIN_BODY_SCALE, 0.50f, ChibiConfig.MAX_BODY_SCALE};
        float[] legs = {ChibiConfig.MIN_LEG_SCALE_Y, 0.40f, ChibiConfig.MAX_LEG_SCALE_Y};
        float[] alls = {ChibiConfig.MIN_OVERALL_SCALE, 1.00f, ChibiConfig.MAX_OVERALL_SCALE};

        for (float h : heads) {
            for (float b : bodies) {
                for (float l : legs) {
                    for (float s : alls) {
                        ChibiTransformMetrics m = ChibiTransformMetrics.compute(h, b, l, s, true, true, true);
                        assertGeometricInvariants(m);
                    }
                }
            }
        }
    }

    @Test
    void realMinecraftPlayerModelVerticesConnectSeamlesslyForClassicAndSlim() {
        for (boolean slim : new boolean[]{false, true}) {
            for (ChibiPreset preset : ChibiPreset.SELECTABLE) {
                ModelPart root = LayerDefinition.create(
                    PlayerModel.createMesh(CubeDeformation.NONE, slim), 64, 64
                ).bakeRoot();
                PlayerModel model = new PlayerModel(root, slim);

                ChibiConfig cfg = new ChibiConfig();
                cfg.applyPreset(preset);
                ChibiTransformMetrics m = ChibiTransformMetrics.fromConfig(cfg);

                ChibiPartRole.HEAD.applyFromVanillaSpace(model.head, m);
                ChibiPartRole.BODY.applyFromVanillaSpace(model.body, m);
                ChibiPartRole.RIGHT_ARM.applyFromVanillaSpace(model.rightArm, m);
                ChibiPartRole.LEFT_ARM.applyFromVanillaSpace(model.leftArm, m);
                ChibiPartRole.RIGHT_LEG.applyFromVanillaSpace(model.rightLeg, m);
                ChibiPartRole.LEFT_LEG.applyFromVanillaSpace(model.leftLeg, m);

                Map<String, float[]> bounds = computePartWorldBounds(root);
                float[] head = bounds.get("head");
                float[] body = bounds.get("body");
                float[] rightArm = bounds.get("right_arm");
                float[] leftArm = bounds.get("left_arm");
                float[] rightLeg = bounds.get("right_leg");
                float[] leftLeg = bounds.get("left_leg");

                String ctx = "slim=" + slim + ", preset=" + preset;
                // Feet rest exactly at y = 24 / 16 = 1.5 blocks
                assertEquals(1.5f, rightLeg[4], EPS, "rightLeg foot bottom (" + ctx + ")");
                assertEquals(1.5f, leftLeg[4], EPS, "leftLeg foot bottom (" + ctx + ")");
                // Torso bottom touches leg top (zero vertical gap)
                assertEquals(rightLeg[1], body[4], EPS, "body bottom == leg top (" + ctx + ")");
                assertEquals(leftLeg[1], body[4], EPS, "body bottom == leftLeg top (" + ctx + ")");
                // Head bottom touches torso top (zero neck gap)
                assertEquals(body[1], head[4], EPS, "head chin == body top (" + ctx + ")");
                // Arms flush with torso top & sides (zero shoulder gap)
                assertEquals(body[1], rightArm[1], EPS, "rightArm top == body top (" + ctx + ")");
                assertEquals(body[1], leftArm[1], EPS, "leftArm top == body top (" + ctx + ")");
                assertEquals(body[0], rightArm[3], EPS, "rightArm inner == body right (" + ctx + ")");
                assertEquals(body[3], leftArm[0], EPS, "leftArm inner == body left (" + ctx + ")");
            }
        }
    }

    @Test
    void overwriteGuardDetectsExternalVanillaResetAndNeverDoubleTransforms() {
        ModelPart root = LayerDefinition.create(
            PlayerModel.createMesh(CubeDeformation.NONE, true), 64, 64
        ).bakeRoot();
        PlayerModel model = new PlayerModel(root, true);

        ChibiConfig cfg = new ChibiConfig();
        cfg.applyPreset(ChibiPreset.KAWAII);
        ChibiTransformMetrics m = ChibiTransformMetrics.fromConfig(cfg);

        // Apply initial chibi transform
        ChibiPartRole.HEAD.applyFromVanillaSpace(model.head, m);
        ChibiPartRole.BODY.applyFromVanillaSpace(model.body, m);
        ChibiPartRole.RIGHT_ARM.applyFromVanillaSpace(model.rightArm, m);
        ChibiPartRole.LEFT_ARM.applyFromVanillaSpace(model.leftArm, m);
        ChibiPartRole.RIGHT_LEG.applyFromVanillaSpace(model.rightLeg, m);
        ChibiPartRole.LEFT_LEG.applyFromVanillaSpace(model.leftLeg, m);

        float appliedHeadX = model.head.x, appliedHeadY = model.head.y;
        float appliedBodyX = model.body.x, appliedBodyY = model.body.y;
        float appliedRightArmX = model.rightArm.x, appliedRightArmY = model.rightArm.y;
        float appliedLeftArmX = model.leftArm.x, appliedLeftArmY = model.leftArm.y;
        float appliedRightLegX = model.rightLeg.x, appliedRightLegY = model.rightLeg.y;
        float appliedLeftLegX = model.leftLeg.x, appliedLeftLegY = model.leftLeg.y;

        // Without external overwrite -> guard MUST return false (zero double-transform!)
        assertFalse(ChibiPartRole.HEAD.looksOverwrittenToVanilla(model.head.x, model.head.y, appliedHeadX, appliedHeadY));
        assertFalse(ChibiPartRole.BODY.looksOverwrittenToVanilla(model.body.x, model.body.y, appliedBodyX, appliedBodyY));
        assertFalse(ChibiPartRole.RIGHT_ARM.looksOverwrittenToVanilla(model.rightArm.x, model.rightArm.y, appliedRightArmX, appliedRightArmY));
        assertFalse(ChibiPartRole.LEFT_ARM.looksOverwrittenToVanilla(model.leftArm.x, model.leftArm.y, appliedLeftArmX, appliedLeftArmY));
        assertFalse(ChibiPartRole.RIGHT_LEG.looksOverwrittenToVanilla(model.rightLeg.x, model.rightLeg.y, appliedRightLegX, appliedRightLegY));
        assertFalse(ChibiPartRole.LEFT_LEG.looksOverwrittenToVanilla(model.leftLeg.x, model.leftLeg.y, appliedLeftLegX, appliedLeftLegY));

        // Simulate EMF / Fresh Moves overwriting x, y back to vanilla coordinates + breathing bob (+0.2f)
        model.head.x = 0.0f; model.head.y = 0.2f;
        model.body.x = 0.0f; model.body.y = 0.2f;
        model.rightArm.x = -5.0f; model.rightArm.y = 2.2f;
        model.leftArm.x = 5.0f; model.leftArm.y = 2.2f;
        model.rightLeg.x = -1.9f; model.rightLeg.y = 12.0f;
        model.leftLeg.x = 1.9f; model.leftLeg.y = 12.0f;

        assertTrue(ChibiPartRole.HEAD.looksOverwrittenToVanilla(model.head.x, model.head.y, appliedHeadX, appliedHeadY));
        assertTrue(ChibiPartRole.BODY.looksOverwrittenToVanilla(model.body.x, model.body.y, appliedBodyX, appliedBodyY));
        assertTrue(ChibiPartRole.RIGHT_ARM.looksOverwrittenToVanilla(model.rightArm.x, model.rightArm.y, appliedRightArmX, appliedRightArmY));
        assertTrue(ChibiPartRole.LEFT_ARM.looksOverwrittenToVanilla(model.leftArm.x, model.leftArm.y, appliedLeftArmX, appliedLeftArmY));
        assertTrue(ChibiPartRole.RIGHT_LEG.looksOverwrittenToVanilla(model.rightLeg.x, model.rightLeg.y, appliedRightLegX, appliedRightLegY));
        assertTrue(ChibiPartRole.LEFT_LEG.looksOverwrittenToVanilla(model.leftLeg.x, model.leftLeg.y, appliedLeftLegX, appliedLeftLegY));

        // Re-applying restores seamless chibi attachment while preserving scaled breathing bob (+0.2 * 0.45 = +0.09)
        ChibiPartRole.HEAD.applyFromVanillaSpace(model.head, m);
        ChibiPartRole.BODY.applyFromVanillaSpace(model.body, m);
        ChibiPartRole.RIGHT_ARM.applyFromVanillaSpace(model.rightArm, m);
        ChibiPartRole.LEFT_ARM.applyFromVanillaSpace(model.leftArm, m);
        ChibiPartRole.RIGHT_LEG.applyFromVanillaSpace(model.rightLeg, m);
        ChibiPartRole.LEFT_LEG.applyFromVanillaSpace(model.leftLeg, m);

        assertEquals(14.4f + 0.09f, model.head.y, EPS);
        assertEquals(14.4f + 0.09f, model.body.y, EPS);
        assertEquals(-2.25f, model.rightArm.x, EPS);
        assertEquals(15.3f + 0.09f, model.rightArm.y, EPS);
        assertEquals(2.25f, model.leftArm.x, EPS);
        assertEquals(19.8f, model.rightLeg.y, EPS);
        assertEquals(-0.855f, model.rightLeg.x, EPS);
    }

    @Test
    void selectablePresetsSwitchCleanlyWithoutGettingStuck() {
        ChibiConfig cfg = new ChibiConfig();
        for (ChibiPreset preset : ChibiPreset.SELECTABLE) {
            cfg.applyPreset(preset);
            assertEquals(preset, cfg.preset);
            assertEquals(preset.getHeadScale(), cfg.headScale, EPS);
            assertEquals(preset.getBodyScale(), cfg.bodyScale, EPS);
            assertEquals(preset.getLegScaleY(), cfg.legScaleY, EPS);
            assertEquals(preset.getOverallScale(), cfg.overallScale, EPS);
        }

        // Switching back from MINI to CLASSIC works cleanly
        cfg.applyPreset(ChibiPreset.MINI);
        assertEquals(ChibiPreset.MINI, cfg.preset);
        cfg.applyPreset(ChibiPreset.CLASSIC);
        assertEquals(ChibiPreset.CLASSIC, cfg.preset);

        // Moving a slider transitions preset to CUSTOM cleanly
        cfg.headScale = 0.91f;
        cfg.syncPresetFromSliders();
        assertEquals(ChibiPreset.CUSTOM, cfg.preset);
    }

    @Test
    void vanillaUnityScalesMatchExactAdultCoordinates() {
        ChibiTransformMetrics m = ChibiTransformMetrics.compute(1.0f, 1.0f, 1.0f, 1.0f, true, true, true);

        assertEquals(12.0f, m.hipY(), EPS);
        assertEquals(0.0f, m.bodyY(), EPS);
        assertEquals(2.0f, m.armY(), EPS);
        assertEquals(0.0f, m.headY(), EPS);
        assertEquals(5.0f, m.armX(), EPS);
        assertEquals(1.9f, m.legX(), EPS);
        assertEquals(1.875f, m.visualHeightBlocks(), EPS);
        assertEquals(0.0, m.crouchCompensationY(), 1e-6);
        assertEquals(0.0, m.passengerOffsetY(), 1e-6);
    }

    @Test
    void classicPresetMatchesVanillaBabyHumanoidProportions() {
        ChibiConfig cfg = new ChibiConfig();
        cfg.applyPreset(ChibiPreset.CLASSIC);
        ChibiTransformMetrics m = ChibiTransformMetrics.fromConfig(cfg);

        assertEquals(0.75f, m.headScale(), EPS);
        assertEquals(0.50f, m.bodyScale(), EPS);
        assertEquals(0.50f, m.legScaleY(), EPS);
        assertEquals(18.0f, m.hipY(), EPS);
        assertEquals(12.0f, m.bodyY(), EPS);
        assertEquals(13.0f, m.armY(), EPS);
        assertEquals(12.0f, m.headY(), EPS);
        assertEquals(2.5f, m.armX(), EPS);
        assertEquals(0.95f, m.legX(), EPS);
        assertEquals(1.0546875f, m.visualHeightBlocks(), EPS);
        assertTrue(m.crouchCompensationY() > 0.0);
        assertTrue(m.passengerOffsetY() > 0.0);
    }

    @Test
    void visualHeightsOrderCleanlyAcrossPresets() {
        float pocket = metricsFor(ChibiPreset.POCKET).visualHeightBlocks();
        float kawaii = metricsFor(ChibiPreset.KAWAII).visualHeightBlocks();
        float classic = metricsFor(ChibiPreset.CLASSIC).visualHeightBlocks();
        float mini = metricsFor(ChibiPreset.MINI).visualHeightBlocks();

        assertTrue(pocket < kawaii, "Pocket should be shorter than Kawaii");
        assertTrue(kawaii < classic, "Kawaii should be shorter than Classic");
        assertTrue(classic < mini, "Classic should be shorter than Mini");
        assertTrue(mini < 1.875f, "Mini should be shorter than Vanilla adult");
    }

    @Test
    void nameTagHeightDropsCleanlyWhenCrouching() {
        ChibiTransformMetrics m = metricsFor(ChibiPreset.CLASSIC);
        double standing = m.computeNameTagY(false, 1.0f);
        double crouching = m.computeNameTagY(true, 1.0f);

        assertTrue(crouching < standing);
        assertTrue(crouching >= 0.35);
        assertEquals(standing * 2.0, m.computeNameTagY(false, 2.0f), 1e-4);
    }

    @Test
    void firstPersonHandScaleStaysWithinSafeVisibleRange() {
        assertEquals(0.50f, metricsFor(ChibiPreset.CLASSIC).computeFirstPersonHandScale(), EPS);
        assertEquals(0.45f, metricsFor(ChibiPreset.KAWAII).computeFirstPersonHandScale(), EPS);
        // Pocket (0.35) is clamped up to 0.40 so the chibi hand stays clearly visible in first-person
        assertEquals(0.40f, metricsFor(ChibiPreset.POCKET).computeFirstPersonHandScale(), EPS);
        assertEquals(0.62f, metricsFor(ChibiPreset.MINI).computeFirstPersonHandScale(), EPS);
        assertEquals(1.00f, ChibiTransformMetrics.compute(1.0f, 1.0f, 1.0f, 1.3f, true, true, true).computeFirstPersonHandScale(), EPS);
    }

    @Test
    void configSanitizesOutOfRangeAndInvalidFloats() {
        ChibiConfig cfg = new ChibiConfig();
        cfg.headScale = 99.0f;
        cfg.bodyScale = -5.0f;
        cfg.legScaleY = Float.NaN;
        cfg.overallScale = Float.POSITIVE_INFINITY;
        cfg.targetMode = null;

        cfg.sanitize();

        assertEquals(ChibiConfig.MAX_HEAD_SCALE, cfg.headScale, EPS);
        assertEquals(ChibiConfig.MIN_BODY_SCALE, cfg.bodyScale, EPS);
        assertEquals(ChibiPreset.CLASSIC.getLegScaleY(), cfg.legScaleY, EPS);
        assertEquals(ChibiPreset.CLASSIC.getOverallScale(), cfg.overallScale, EPS);
        assertEquals(ChibiTargetMode.ALL_PLAYERS, cfg.targetMode);
        assertEquals(ChibiPreset.CUSTOM, cfg.preset);
    }

    @Test
    void configSaveAndLoadRoundTripAndFallback(@TempDir Path tempDir) throws Exception {
        Path configPath = tempDir.resolve("chibiplayer.json");

        ChibiConfig saved = new ChibiConfig();
        saved.enabled = true;
        saved.targetMode = ChibiTargetMode.SELF_ONLY;
        saved.applyPreset(ChibiPreset.KAWAII);
        saved.adjustNameTagHeight = false;
        saved.includeMannequins = true;
        saved.chibiFirstPersonHand = true;
        saved.save(configPath);

        assertTrue(Files.exists(configPath));

        ChibiConfig loaded = ChibiConfig.load(configPath);
        assertTrue(loaded.enabled);
        assertEquals(ChibiTargetMode.SELF_ONLY, loaded.targetMode);
        assertEquals(ChibiPreset.KAWAII, loaded.preset);
        assertEquals(0.85f, loaded.headScale, EPS);
        assertEquals(0.45f, loaded.bodyScale, EPS);
        assertEquals(0.35f, loaded.legScaleY, EPS);
        assertFalse(loaded.adjustNameTagHeight);
        assertTrue(loaded.includeMannequins);
        assertTrue(loaded.chibiFirstPersonHand);

        loaded.resetToDefaults();
        assertFalse(loaded.chibiFirstPersonHand);

        // Corrupted JSON falls back cleanly to defaults
        Path brokenPath = tempDir.resolve("broken.json");
        Files.writeString(brokenPath, "{ invalid json !!!", StandardCharsets.UTF_8);
        ChibiConfig fallback = ChibiConfig.load(brokenPath);
        assertEquals(ChibiPreset.CLASSIC, fallback.preset);
        assertEquals(ChibiTargetMode.ALL_PLAYERS, fallback.targetMode);
    }

    /**
     * Menghitung AABB aktual [minX, minY, minZ, maxX, maxY, maxZ] untuk tiap bagian dasar
     * (tanpa child overlay +0.25/+0.5) memakai matriks PoseStack & ModelPart.translateAndRotate asli MC 26.3.
     */
    private static Map<String, float[]> computePartWorldBounds(ModelPart root) {
        Map<String, float[]> out = new HashMap<>();
        PoseStack poseStack = new PoseStack();
        root.visit(poseStack, (pose, path, cubeIndex, cube) -> {
            // Path format di MC 26.3: "/head", "/body", "/right_arm", dst. (abaikan child seperti "/head/hat")
            String trimmed = path.startsWith("/") ? path.substring(1) : path;
            if (trimmed.isEmpty() || trimmed.contains("/")) {
                return;
            }
            float[] box = out.computeIfAbsent(trimmed, k -> new float[]{
                Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY,
                Float.NEGATIVE_INFINITY, Float.NEGATIVE_INFINITY, Float.NEGATIVE_INFINITY
            });
            for (ModelPart.Polygon poly : cube.polygons) {
                for (ModelPart.Vertex v : poly.vertices()) {
                    Vector3f pos = pose.pose().transformPosition(v.worldX(), v.worldY(), v.worldZ(), new Vector3f());
                    box[0] = Math.min(box[0], pos.x);
                    box[1] = Math.min(box[1], pos.y);
                    box[2] = Math.min(box[2], pos.z);
                    box[3] = Math.max(box[3], pos.x);
                    box[4] = Math.max(box[4], pos.y);
                    box[5] = Math.max(box[5], pos.z);
                }
            }
        });
        return out;
    }

    private static ChibiTransformMetrics metricsFor(ChibiPreset preset) {
        ChibiConfig cfg = new ChibiConfig();
        cfg.applyPreset(preset);
        return ChibiTransformMetrics.fromConfig(cfg);
    }

    private static void assertGeometricInvariants(ChibiTransformMetrics m) {
        float footBottom = m.hipY() + ChibiTransformMetrics.LEG_HEIGHT_UNITS * m.legScaleY();
        assertEquals(ChibiTransformMetrics.GROUND_MODEL_Y, footBottom, EPS, "Feet must rest on y=24.0");

        float torsoBottom = m.bodyY() + ChibiTransformMetrics.BODY_HEIGHT_UNITS * m.bodyScale();
        assertEquals(m.hipY(), torsoBottom, EPS, "Torso bottom must meet hipY");

        float armTop = m.armY() - ChibiTransformMetrics.ARM_PIVOT_Y_FROM_SHOULDER * m.bodyScale();
        assertEquals(m.bodyY(), armTop, EPS, "Arm top must align with shoulder bodyY");

        float armInnerEdge = m.armX() - m.bodyScale();
        assertEquals(4.0f * m.bodyScale(), armInnerEdge, EPS, "Arm inner edge must touch torso edge");

        assertEquals(m.bodyY(), m.headY(), EPS, "Head chin must sit flush on bodyY");

        assertTrue(m.visualHeightBlocks() > 0.2f);
        assertTrue(m.shadowScale() >= 0.30f && m.shadowScale() <= 1.25f);
    }
}
