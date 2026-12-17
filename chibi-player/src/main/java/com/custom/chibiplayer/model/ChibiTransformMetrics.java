package com.custom.chibiplayer.model;

import com.custom.chibiplayer.config.ChibiConfig;

/**
 * Snapshot imutabel metrik geometri model-space untuk merender player dalam bentuk Chibi.
 *
 * <p>Koordinat model-space Minecraft (16 unit = 1 blok, +Y mengarah ke bawah, tanah di y = 24.0):
 * <ul>
 *   <li>Dasar kaki: {@code hipY + 12.0 * legScaleY == 24.0} (menapak tepat di tanah).</li>
 *   <li>Dasar torso: {@code bodyY + 12.0 * bodyScale == hipY} (menyambung rapat ke pinggul).</li>
 *   <li>Puncak lengan: {@code armY - 2.0 * bodyScale == bodyY} dan sisi dalam lengan pada {@code ±4.0 * bodyScale}.</li>
 *   <li>Dagu kepala: {@code headY == bodyY} (menempel rapat di bahu).</li>
 * </ul>
 *
 * <p>Seluruh nilai di sini murni untuk transformasi visual dan tidak pernah mengubah hitbox atau tinggi mata player.
 */
public record ChibiTransformMetrics(
    float headScale,
    float bodyScale,
    float legScaleY,
    float hipY,
    float bodyY,
    float armY,
    float headY,
    float armX,
    float legX,
    float visualHeightBlocks,
    float shadowScale,
    double crouchCompensationY,
    double passengerOffsetY,
    boolean adjustNameTagHeight,
    boolean adjustShadowSize,
    boolean adjustSittingHeight
) {
    /** Konstanta ground dalam model units (24px = 1.5 blok, dikalikan 0.9375 di AvatarRenderer). */
    public static final float GROUND_MODEL_Y = 24.0f;
    /** Skala dasar AvatarRenderer#scale (15/16). */
    public static final float AVATAR_RENDER_SCALE = 0.9375f;
    /** Tinggi segmen kepala dalam model units (8px). */
    public static final float HEAD_HEIGHT_UNITS = 8.0f;
    /** Tinggi segmen torso dalam model units (12px). */
    public static final float BODY_HEIGHT_UNITS = 12.0f;
    /** Tinggi segmen kaki dalam model units (12px). */
    public static final float LEG_HEIGHT_UNITS = 12.0f;
    /** Offset pivot Y lengan dari bahu dalam model units (2px). */
    public static final float ARM_PIVOT_Y_FROM_SHOULDER = 2.0f;
    /** Offset pivot X lengan vanilla (5px). */
    public static final float VANILLA_ARM_X = 5.0f;
    /** Offset pivot X kaki vanilla (1.9px). */
    public static final float VANILLA_LEG_X = 1.9f;
    /** Offset Y penurunan crouch di AvatarRenderer#getRenderOffset (-2px / 16). */
    public static final double VANILLA_CROUCH_DROP_UNITS = 2.0;

    public static ChibiTransformMetrics fromConfig(ChibiConfig config) {
        return compute(
            config.headScale,
            config.bodyScale,
            config.legScaleY,
            config.overallScale,
            config.adjustNameTagHeight,
            config.adjustShadowSize,
            config.adjustSittingHeight
        );
    }

    public static ChibiTransformMetrics compute(
        float headScale,
        float bodyScale,
        float legScaleY,
        float overallScale,
        boolean adjustNameTagHeight,
        boolean adjustShadowSize,
        boolean adjustSittingHeight
    ) {
        float effHead = clamp(headScale * overallScale, 0.20f, 1.60f);
        float effBody = clamp(bodyScale * overallScale, 0.15f, 1.30f);
        float effLegY = clamp(legScaleY * overallScale, 0.15f, 1.30f);

        float hipY = GROUND_MODEL_Y - LEG_HEIGHT_UNITS * effLegY;
        float bodyY = hipY - BODY_HEIGHT_UNITS * effBody;
        float armY = bodyY + ARM_PIVOT_Y_FROM_SHOULDER * effBody;
        float headY = bodyY;
        float armX = VANILLA_ARM_X * effBody;
        float legX = VANILLA_LEG_X * effBody;

        float totalModelUnits = LEG_HEIGHT_UNITS * effLegY
            + BODY_HEIGHT_UNITS * effBody
            + HEAD_HEIGHT_UNITS * effHead;
        float visualHeightBlocks = (totalModelUnits / 16.0f) * AVATAR_RENDER_SCALE;

        // Radius bayangan visual menyesuaikan lebar terluar karakter (kepala atau badan)
        float shadowScale = clamp(Math.max(effBody, effHead * 0.78f), 0.30f, 1.25f);

        // Vanilla crouch menurunkan model -2/16 blok; untuk chibi cukup -2 * effLegY / 16,
        // sehingga kompensasi = +2 * (1 - effLegY) / 16.
        double crouchCompensationY = VANILLA_CROUCH_DROP_UNITS * (1.0 - effLegY) / 16.0;

        // Saat duduk (boat/kuda/minecart), pinggul dewasa berada ~0.70 blok di atas kaki,
        // sedangkan pinggul chibi lebih rendah sehingga diangkat ringan agar duduk pas di kursi/pelana.
        double passengerOffsetY = Math.max(0.0, (1.0 - effLegY) * 0.52);

        return new ChibiTransformMetrics(
            effHead,
            effBody,
            effLegY,
            hipY,
            bodyY,
            armY,
            headY,
            armX,
            legX,
            visualHeightBlocks,
            shadowScale,
            crouchCompensationY,
            passengerOffsetY,
            adjustNameTagHeight,
            adjustShadowSize,
            adjustSittingHeight
        );
    }

    /**
     * Menghitung tinggi Y visual NameTag (dalam blok, sebelum +0.5 blok bawaan renderer)
     * agar teks nama mengambang rapi tepat di atas kepala chibi.
     */
    public double computeNameTagY(boolean crouching, float entityScale) {
        // Saat jongkok, kepala turun ~4.2 * bodyScale unit model + penurunan render offset 2 * legScaleY unit model
        float crouchDropBlocks = crouching
            ? ((4.2f * bodyScale + 2.0f * legScaleY) / 16.0f) * AVATAR_RENDER_SCALE
            : 0.0f;
        return Math.max(0.35, (visualHeightBlocks - crouchDropBlocks) * entityScale);
    }

    /**
     * Menghitung faktor skala burung parrot di bahu agar proporsional dengan badan chibi.
     */
    public float computeParrotScale() {
        return clamp(bodyScale * 1.15f, 0.45f, 1.00f);
    }

    /**
     * Menghitung faktor skala tangan first-person agar terlihat mungil/chibi saat opsi diaktifkan,
     * namun tetap terbaca jelas di sudut layar (tidak menghilang terlalu kecil).
     */
    public float computeFirstPersonHandScale() {
        return clamp(bodyScale, 0.40f, 1.00f);
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }
}
