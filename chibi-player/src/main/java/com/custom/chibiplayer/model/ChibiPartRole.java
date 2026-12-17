package com.custom.chibiplayer.model;

import net.minecraft.client.model.geom.ModelPart;

/**
 * Anchor koordinat vanilla (dalam model units, 16 unit = 1 blok) dan aturan transformasi Chibi
 * untuk 6 bagian utama {@code PlayerModel}.
 *
 * <p>Menggunakan konstanta anchor vanilla eksplisit (bukan bergantung pada {@code initialPose}
 * yang bisa diubah oleh mod CEM/EMF pihak ketiga) agar sambungan kepala, badan, lengan, dan kaki
 * selalu presisi tanpa celah.
 */
public enum ChibiPartRole {
    HEAD(0.0f, 0.0f, 0.0f),
    BODY(0.0f, 0.0f, 0.0f),
    RIGHT_ARM(-5.0f, 2.0f, 0.0f),
    LEFT_ARM(5.0f, 2.0f, 0.0f),
    RIGHT_LEG(-1.9f, 12.0f, 0.0f),
    LEFT_LEG(1.9f, 12.0f, 0.0f);

    private static final float EPS = 1e-4f;

    private final float vanillaX;
    private final float vanillaY;
    private final float vanillaZ;

    ChibiPartRole(float vanillaX, float vanillaY, float vanillaZ) {
        this.vanillaX = vanillaX;
        this.vanillaY = vanillaY;
        this.vanillaZ = vanillaZ;
    }

    public float vanillaX() {
        return vanillaX;
    }

    public float vanillaY() {
        return vanillaY;
    }

    public float vanillaZ() {
        return vanillaZ;
    }

    public float targetBaseX(ChibiTransformMetrics m) {
        return switch (this) {
            case HEAD, BODY -> 0.0f;
            case RIGHT_ARM -> -m.armX();
            case LEFT_ARM -> m.armX();
            case RIGHT_LEG -> -m.legX();
            case LEFT_LEG -> m.legX();
        };
    }

    public float targetBaseY(ChibiTransformMetrics m) {
        return switch (this) {
            case HEAD -> m.headY();
            case BODY -> m.bodyY();
            case RIGHT_ARM, LEFT_ARM -> m.armY();
            case RIGHT_LEG, LEFT_LEG -> m.hipY();
        };
    }

    public float deltaScaleXZ(ChibiTransformMetrics m) {
        return m.bodyScale();
    }

    public float deltaScaleY(ChibiTransformMetrics m) {
        return switch (this) {
            case RIGHT_LEG, LEFT_LEG -> m.legScaleY();
            default -> m.bodyScale();
        };
    }

    public float scaleX(ChibiTransformMetrics m) {
        return this == HEAD ? m.headScale() : m.bodyScale();
    }

    public float scaleY(ChibiTransformMetrics m) {
        return switch (this) {
            case HEAD -> m.headScale();
            case RIGHT_LEG, LEFT_LEG -> m.legScaleY();
            default -> m.bodyScale();
        };
    }

    public float scaleZ(ChibiTransformMetrics m) {
        return this == HEAD ? m.headScale() : m.bodyScale();
    }

    /**
     * Mengonversi posisi vanilla (termasuk delta animasi seperti crouch/walk/breathing)
     * menjadi posisi & skala ruang Chibi pada {@link ModelPart}.
     */
    public void applyFromVanillaSpace(ModelPart part, ChibiTransformMetrics m) {
        float dx = part.x - this.vanillaX;
        float dy = part.y - this.vanillaY;
        float dz = part.z - this.vanillaZ;

        float dXZ = deltaScaleXZ(m);
        float dY = deltaScaleY(m);

        part.x = targetBaseX(m) + dx * dXZ;
        part.y = targetBaseY(m) + dy * dY;
        part.z = dz * dXZ;

        part.xScale = scaleX(m);
        part.yScale = scaleY(m);
        part.zScale = scaleZ(m);
    }

    /**
     * Mendeteksi apakah mod animasi eksternal (seperti EMF / Fresh Moves / Not Enough Animations)
     * menimpa koordinat {@link ModelPart} kembali ke ruang vanilla setelah {@code setupAnim}.
     */
    public boolean looksOverwrittenToVanilla(
        float currentX,
        float currentY,
        float appliedX,
        float appliedY
    ) {
        boolean xShifted = Math.abs(appliedX - this.vanillaX) > 0.05f;
        boolean yShifted = Math.abs(appliedY - this.vanillaY) > 0.05f;

        if (xShifted && Math.abs(currentX - appliedX) > EPS) {
            if (Math.abs(currentX - this.vanillaX) < Math.abs(currentX - appliedX)) {
                return true;
            }
        }
        if (yShifted && Math.abs(currentY - appliedY) > EPS) {
            if (Math.abs(currentY - this.vanillaY) < Math.abs(currentY - appliedY)) {
                return true;
            }
        }
        return false;
    }
}
