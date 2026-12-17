package com.custom.dynamicthirdperson;

import com.custom.dynamicthirdperson.camera.CameraMath;
import com.custom.dynamicthirdperson.config.CameraMode;
import com.custom.dynamicthirdperson.config.CameraPreset;
import com.custom.dynamicthirdperson.config.DynamicCameraConfig;
import com.custom.dynamicthirdperson.config.ShoulderSide;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class CameraMathAndConfigTest {

    @Test
    void testConfigSanitizeAndPresetTransitions(@TempDir Path tempDir) {
        DynamicCameraConfig config = new DynamicCameraConfig();
        assertTrue(config.enabled);
        assertEquals(CameraPreset.OVER_SHOULDER, config.preset);

        // Uji clamping nilai ekstrem di luar batas
        config.cameraDistance = 999.0f;
        config.shoulderOffsetAmount = -5.0f;
        config.verticalOffsetY = 50.0f;
        config.pitchOffset = -100.0f;
        config.cameraSmoothness = 0.99f;
        config.sanitize();

        assertEquals(DynamicCameraConfig.MAX_DISTANCE, config.cameraDistance, 1e-4f);
        assertEquals(DynamicCameraConfig.MIN_SHOULDER_OFFSET, config.shoulderOffsetAmount, 1e-4f);
        assertEquals(DynamicCameraConfig.MAX_VERTICAL_OFFSET, config.verticalOffsetY, 1e-4f);
        assertEquals(DynamicCameraConfig.MIN_PITCH_OFFSET, config.pitchOffset, 1e-4f);
        assertEquals(DynamicCameraConfig.MAX_SMOOTHNESS, config.cameraSmoothness, 1e-4f);

        // Uji perpindahan ke preset ACTION_RPG
        config.applyPreset(CameraPreset.ACTION_RPG);
        assertEquals(CameraPreset.ACTION_RPG, config.preset);
        assertEquals(CameraMode.ACTION_RPG, config.cameraMode);
        assertEquals(CameraPreset.ACTION_RPG.distance(), config.cameraDistance, 1e-3f);

        // Uji perubahan manual mengubah status preset ke CUSTOM
        config.cameraDistance = 5.15f;
        config.syncPresetFromValues();
        assertEquals(CameraPreset.CUSTOM, config.preset);

        // Uji round-trip simpan & muat JSON
        Path jsonFile = tempDir.resolve("dynamicthirdperson.json");
        config.save(jsonFile);

        DynamicCameraConfig reloaded = DynamicCameraConfig.load(jsonFile);
        assertEquals(CameraPreset.CUSTOM, reloaded.preset);
        assertEquals(CameraMode.ACTION_RPG, reloaded.cameraMode);
        assertEquals(5.15f, reloaded.cameraDistance, 1e-3f);
    }

    @Test
    void testShoulderSideCycleAndEffectiveOffset() {
        assertEquals(ShoulderSide.LEFT, ShoulderSide.RIGHT.next());
        assertEquals(ShoulderSide.CENTER, ShoulderSide.LEFT.next());
        assertEquals(ShoulderSide.RIGHT, ShoulderSide.CENTER.next());

        assertEquals(0.75f, CameraMath.computeEffectiveShoulderX(0.75f, ShoulderSide.RIGHT, false), 1e-4f);
        assertEquals(-0.75f, CameraMath.computeEffectiveShoulderX(0.75f, ShoulderSide.LEFT, false), 1e-4f);
        assertEquals(0.0f, CameraMath.computeEffectiveShoulderX(0.75f, ShoulderSide.CENTER, false), 1e-4f);
        assertEquals(-0.75f, CameraMath.computeEffectiveShoulderX(0.75f, ShoulderSide.RIGHT, true), 1e-4f);
    }

    @Test
    void testFrameRateIndependentSmoothingAndAngleWrap() {
        // Smoothness 0 harus langsung snap ke target
        assertEquals(5.0f, CameraMath.smoothApproach(2.0f, 5.0f, 0.0f, 0.016f), 1e-4f);

        // 4 langkah @ 240 FPS (4 * 1/240s) harus ekuivalen dengan 1 langkah @ 60 FPS (1/60s)
        float single60 = CameraMath.smoothApproach(1.0f, 9.0f, 0.65f, 1.0f / 60.0f);
        float multi240 = 1.0f;
        for (int i = 0; i < 4; i++) {
            multi240 = CameraMath.smoothApproach(multi240, 9.0f, 0.65f, 1.0f / 240.0f);
        }
        assertEquals(single60, multi240, 1e-3f);

        // Interpolasi sudut melewati batas -180 / +180 harus mengambil busur terpendek (20 derajat, bukan 340)
        float nextAngle = CameraMath.smoothAngleDegrees(170.0f, -170.0f, 0.50f, 0.05f);
        assertTrue(nextAngle > 170.0f || nextAngle <= -170.0f, "Sudut harus bergerak melewati 180, bukan memutar balik ke 0");
    }

    @Test
    void testSituationalDistanceAndPlayerFadeAlpha() {
        // Aim zoom memiliki prioritas tertinggi walau sedang sprinting / berkuda
        float aimDist = CameraMath.computeSituationalDistance(
            4.0f, true, false, true, true, true, 0.50f, true, 1.50f
        );
        assertEquals(2.0f, aimDist, 1e-4f);

        // Elytra pullback menambah bonus * 1.6
        float elytraDist = CameraMath.computeSituationalDistance(
            4.0f, false, true, false, true, true, 0.50f, true, 1.00f
        );
        assertEquals(5.6f, elytraDist, 1e-4f);

        // Smoothstep alpha fade karakter dekat tembok
        assertEquals(1.0f, CameraMath.computePlayerFadeAlpha(2.0f, 1.35f, 0.42f), 1e-4f);
        assertEquals(0.0f, CameraMath.computePlayerFadeAlpha(0.30f, 1.35f, 0.42f), 1e-4f);
        float midAlpha = CameraMath.computePlayerFadeAlpha((1.35f + 0.42f) * 0.5f, 1.35f, 0.42f);
        assertEquals(0.5f, midAlpha, 1e-3f);
    }

    @Test
    void testRpgMovementYawAndNdcProjection() {
        // Menghadap Selatan (0 derajat): W=0, D=+90, A=-90, S=-180/+180
        assertEquals(0.0f, CameraMath.computeRpgMovementYaw(0.0f, 1.0f, 0.0f), 1e-3f);
        assertEquals(90.0f, CameraMath.computeRpgMovementYaw(0.0f, 0.0f, -1.0f), 1e-3f);
        assertEquals(-90.0f, CameraMath.computeRpgMovementYaw(0.0f, 0.0f, 1.0f), 1e-3f);
        assertEquals(180.0f, Math.abs(CameraMath.computeRpgMovementYaw(0.0f, -1.0f, 0.0f)), 1e-3f);

        // NDC (0, 0) harus tepat berada di tengah layar GUI
        assertEquals(240.0f, CameraMath.ndcToGuiX(0.0, 480, 12), 1e-3f);
        assertEquals(135.0f, CameraMath.ndcToGuiY(0.0, 270, 12), 1e-3f);
    }

    @Test
    void testRpgLevelHeadConfigAndPitchConvergence(@TempDir Path tempDir) {
        DynamicCameraConfig config = new DynamicCameraConfig();
        assertTrue(config.rpgLevelHeadOnWalk, "Default rpgLevelHeadOnWalk harus aktif");

        config.rpgLevelHeadOnWalk = false;
        Path jsonFile = tempDir.resolve("dynamicthirdperson_rpg.json");
        config.save(jsonFile);

        DynamicCameraConfig loaded = DynamicCameraConfig.load(jsonFile);
        assertFalse(loaded.rpgLevelHeadOnWalk, "Nilai rpgLevelHeadOnWalk=false harus tersimpan ke JSON");

        loaded.resetToDefaults();
        assertTrue(loaded.rpgLevelHeadOnWalk, "Reset default harus mengembalikan rpgLevelHeadOnWalk ke true");

        // Simulasi pelurusan kepala dari menunduk (+60°) dan mendongak (-45°) menuju sejajar horizontal (0°)
        float pitchDown = 60.0f;
        float pitchUp = -45.0f;
        for (int tick = 0; tick < 20; tick++) {
            pitchDown = CameraMath.smoothApproach(pitchDown, 0.0f, 0.35f, 0.05f);
            pitchUp = CameraMath.smoothApproach(pitchUp, 0.0f, 0.35f, 0.05f);
        }
        assertTrue(Math.abs(pitchDown) < 0.05f, "Pitch kepala menunduk harus konvergen ke 0° dalam ~1 detik");
        assertTrue(Math.abs(pitchUp) < 0.05f, "Pitch kepala mendongak harus konvergen ke 0° dalam ~1 detik");
    }

    @Test
    void testRpgElytraToggleAndOppositeFacingAngleDelta(@TempDir Path tempDir) {
        DynamicCameraConfig config = new DynamicCameraConfig();
        assertFalse(config.rpgAllowDuringElytra, "Default rpgAllowDuringElytra harus OFF agar Elytra mudah dikemudikan");

        config.rpgAllowDuringElytra = true;
        Path jsonFile = tempDir.resolve("dynamicthirdperson_elytra.json");
        config.save(jsonFile);

        DynamicCameraConfig loaded = DynamicCameraConfig.load(jsonFile);
        assertTrue(loaded.rpgAllowDuringElytra, "Nilai rpgAllowDuringElytra=true harus tersimpan ke JSON");

        loaded.resetToDefaults();
        assertFalse(loaded.rpgAllowDuringElytra, "Reset default harus mengembalikan rpgAllowDuringElytra ke false");

        // Verifikasi deteksi perbedaan sudut hadap karakter vs arah crosshair lintas batas -180/+180
        assertEquals(180.0f, Math.abs(CameraMath.wrapDegrees(180.0f - 0.0f)), 1e-4f);
        assertEquals(10.0f, Math.abs(CameraMath.wrapDegrees(175.0f - (-175.0f))), 1e-4f);
        assertEquals(0.5f, Math.abs(CameraMath.wrapDegrees(-179.75f - 179.75f)), 1e-4f);
    }
}
