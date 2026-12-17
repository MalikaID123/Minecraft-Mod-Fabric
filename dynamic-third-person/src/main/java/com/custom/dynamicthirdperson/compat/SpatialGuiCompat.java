package com.custom.dynamicthirdperson.compat;

import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

/**
 * Jembatan kompatibilitas opsional (*soft compat*) untuk mod Spatial GUI.
 * Tidak membutuhkan Spatial GUI saat kompilasi maupun runtime; semua panggilan
 * diamankan menggunakan MethodHandle dengan fallback false bila mod tidak terpasang.
 */
public final class SpatialGuiCompat {
    private static final Logger LOGGER = LoggerFactory.getLogger("DynamicThirdPerson");

    private static final boolean LOADED;
    private static final MethodHandle API_IS_ACTIVE;
    private static final MethodHandle API_IS_CLOSING;
    private static final MethodHandle API_IS_THIRD_PERSON;
    private static final MethodHandle CLIENT_SHOULD_HIDE_CROSSHAIR;
    private static final MethodHandle CLIENT_RENDERER;
    private static final MethodHandle RENDERER_SHOULD_CAPTURE;
    private static final MethodHandle RENDERER_IS_CLOSING_CAMERA;

    static {
        boolean detected = false;
        try {
            FabricLoader loader = FabricLoader.getInstance();
            detected = loader.isModLoaded("spatial_gui") || loader.isModLoaded("spatial-gui");
        } catch (Throwable ignored) {
            detected = false;
        }

        MethodHandle isActive = null;
        MethodHandle isClosing = null;
        MethodHandle isThirdPerson = null;
        MethodHandle shouldHideCrosshair = null;
        MethodHandle rendererGetter = null;
        MethodHandle rendererShouldCapture = null;
        MethodHandle rendererIsClosingCamera = null;

        if (detected) {
            try {
                MethodHandles.Lookup lookup = MethodHandles.publicLookup();
                Class<?> apiClass = Class.forName("org.tastytrash.spatialGUI.api.SpatialGUIAPI");
                isActive = lookup.findStatic(apiClass, "isActive", MethodType.methodType(boolean.class));
                isClosing = lookup.findStatic(apiClass, "isClosingScreen", MethodType.methodType(boolean.class));
                isThirdPerson = lookup.findStatic(apiClass, "isThirdPersonMode", MethodType.methodType(boolean.class));

                Class<?> clientClass = Class.forName("org.tastytrash.spatialGUI.client.SpatialGUIClient");
                shouldHideCrosshair = lookup.findStatic(
                    clientClass, "shouldHideCrosshair", MethodType.methodType(boolean.class)
                );

                Class<?> rendererClass = Class.forName("org.tastytrash.spatialGUI.render.SpatialGUIRenderer");
                rendererGetter = lookup.findStatic(clientClass, "renderer", MethodType.methodType(rendererClass));
                rendererShouldCapture = lookup.findVirtual(
                    rendererClass, "shouldCapture", MethodType.methodType(boolean.class)
                );
                rendererIsClosingCamera = lookup.findVirtual(
                    rendererClass, "isClosingWithCameraTransition", MethodType.methodType(boolean.class)
                );
            } catch (Throwable t) {
                LOGGER.warn("Spatial GUI terdeteksi namun gagal mengikat kompatibilitas penuh: {}", t.getMessage());
            }
        }

        LOADED = detected;
        API_IS_ACTIVE = isActive;
        API_IS_CLOSING = isClosing;
        API_IS_THIRD_PERSON = isThirdPerson;
        CLIENT_SHOULD_HIDE_CROSSHAIR = shouldHideCrosshair;
        CLIENT_RENDERER = rendererGetter;
        RENDERER_SHOULD_CAPTURE = rendererShouldCapture;
        RENDERER_IS_CLOSING_CAMERA = rendererIsClosingCamera;
    }

    private SpatialGuiCompat() {
    }

    public static boolean isLoaded() {
        return LOADED;
    }

    /**
     * Mengembalikan true ketika Spatial GUI sedang aktif mengendalikan kamera
     * (baik saat layar terbuka maupun selama animasi transisi menutup kamera).
     */
    public static boolean isCameraControlledBySpatialGui() {
        if (!LOADED) {
            return false;
        }
        return invokeStaticBoolean(API_IS_ACTIVE)
            || invokeStaticBoolean(API_IS_CLOSING)
            || invokeRendererBoolean(RENDERER_SHOULD_CAPTURE)
            || invokeRendererBoolean(RENDERER_IS_CLOSING_CAMERA);
    }

    /**
     * Mengembalikan true ketika crosshair Third Person harus disembunyikan demi Spatial GUI.
     */
    public static boolean shouldSuppressThirdPersonCrosshair() {
        if (!LOADED) {
            return false;
        }
        return isCameraControlledBySpatialGui()
            || invokeStaticBoolean(API_IS_THIRD_PERSON)
            || invokeStaticBoolean(CLIENT_SHOULD_HIDE_CROSSHAIR);
    }

    private static boolean invokeStaticBoolean(MethodHandle handle) {
        if (handle == null) {
            return false;
        }
        try {
            return (boolean) handle.invoke();
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static boolean invokeRendererBoolean(MethodHandle methodHandle) {
        if (CLIENT_RENDERER == null || methodHandle == null) {
            return false;
        }
        try {
            Object renderer = CLIENT_RENDERER.invoke();
            if (renderer == null) {
                return false;
            }
            return (boolean) methodHandle.invoke(renderer);
        } catch (Throwable ignored) {
            return false;
        }
    }
}
