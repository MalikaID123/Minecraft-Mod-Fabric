package com.custom.keyboardmacro.engine;

import com.custom.keyboardmacro.KeyboardMacroClient;
import com.custom.keyboardmacro.config.KeyboardMacroConfig;
import com.custom.keyboardmacro.config.MacroPreset;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Penghubung tunggal antara event input fisik Minecraft 26.3, tick/frame loop,
 * konfigurasi, dan MacroScheduler.
 */
public final class MacroController {
    private static final int COLOR_GOLD = 0xFFAA00;
    private static final int COLOR_GREEN = 0x55FF55;
    private static final int COLOR_RED = 0xFF5555;
    private static final int COLOR_AQUA = 0x55FFFF;

    private static final MacroController INSTANCE = new MacroController();

    /**
     * Tombol fisik yang diteruskan ke vanilla (tidak dikonsumsi oleh trigger macro),
     * dipakai agar pelepasan tombol virtual macro tidak memutus tombol fisik pemain.
     */
    private final Set<String> physicallyPassedThroughKeys = new HashSet<>();

    private final MinecraftInputSink inputSink;
    private final MacroScheduler scheduler;
    private boolean dispatchingSynthetic = false;

    private MacroController() {
        this.inputSink = new MinecraftInputSink(this::isPhysicallyHeldByPlayer);
        this.scheduler = new MacroScheduler(
            new MacroInputSink() {
                @Override
                public void pressKey(String keyName) {
                    boolean prev = dispatchingSynthetic;
                    dispatchingSynthetic = true;
                    try {
                        inputSink.pressKey(keyName);
                    } finally {
                        dispatchingSynthetic = prev;
                    }
                }

                @Override
                public void releaseKey(String keyName) {
                    boolean prev = dispatchingSynthetic;
                    dispatchingSynthetic = true;
                    try {
                        inputSink.releaseKey(keyName);
                    } finally {
                        dispatchingSynthetic = prev;
                    }
                }

                @Override
                public void releaseAllVirtualKeys() {
                    boolean prev = dispatchingSynthetic;
                    dispatchingSynthetic = true;
                    try {
                        inputSink.releaseAllVirtualKeys();
                    } finally {
                        dispatchingSynthetic = prev;
                    }
                }
            },
            new MacroScheduler.StatusListener() {
                @Override
                public void onToggleLoopChanged(MacroPreset preset, boolean active) {
                    notifyLoopToggle(preset, active);
                }
            }
        );
    }

    public static MacroController getInstance() {
        return INSTANCE;
    }

    /**
     * Dipanggil dari KeyboardHandlerMixin & MouseHandlerMixin pada event PRESS / RELEASE fisik.
     *
     * @return true jika event input asli harus dibatalkan (dikonsumsi oleh trigger preset).
     */
    public boolean handlePhysicalInput(Minecraft client, InputConstants.Key key, boolean pressed) {
        if (dispatchingSynthetic || client == null || key == null || key.equals(InputConstants.UNKNOWN)) {
            return false;
        }

        String keyName = key.getName();
        long nowNanos = System.nanoTime();
        boolean inWorld = client.player != null && client.level != null;
        boolean screenOpen = client.gui.screen() != null;

        if (!pressed) {
            physicallyPassedThroughKeys.remove(keyName);
            scheduler.onPhysicalKeyRelease(keyName, nowNanos);
            return false;
        }

        if (!inWorld || screenOpen) {
            return false;
        }

        KeyboardMacroConfig config = KeyboardMacroClient.getConfig();
        MacroScheduler.TriggerResult result = scheduler.onPhysicalKeyPress(config, keyName, false, nowNanos);
        if (!result.consumeInput()) {
            physicallyPassedThroughKeys.add(keyName);
        }
        return result.consumeInput();
    }

    /**
     * Dipanggil setiap frame render (MinecraftRunTickMixin) untuk akurasi jeda milidetik.
     */
    public void onFrameUpdate(Minecraft client, long nowNanos) {
        if (client == null) {
            return;
        }
        KeyboardMacroConfig config = KeyboardMacroClient.getConfig();
        boolean inWorld = client.player != null && client.level != null;

        if (!inWorld) {
            if (scheduler.hasActiveMacros()) {
                scheduler.stopAll();
            }
            physicallyPassedThroughKeys.clear();
            return;
        }

        if (config == null || !config.enabled) {
            if (scheduler.hasActiveMacros()) {
                scheduler.stopAll();
            }
            return;
        }

        if (config.stopOnScreenOpen && client.gui.screen() != null) {
            if (scheduler.hasActiveMacros()) {
                scheduler.stopAll();
            }
            physicallyPassedThroughKeys.clear();
            return;
        }

        scheduler.update(nowNanos);
    }

    public void onStartClientTick(Minecraft client) {
        onFrameUpdate(client, System.nanoTime());
    }

    public void onEndClientTick(Minecraft client) {
        scheduler.onClientTick();
        onFrameUpdate(client, System.nanoTime());
    }

    public boolean stopAllMacros(boolean showNotice) {
        boolean stopped = scheduler.stopAll();
        if (showNotice) {
            Minecraft client = Minecraft.getInstance();
            KeyboardMacroConfig config = KeyboardMacroClient.getConfig();
            if (config != null && config.showOverlayNotice && client.player != null) {
                Component msg = Component.translatable("overlay.keyboardmacro.panic_stopped")
                    .withStyle(s -> s.withColor(COLOR_RED));
                client.player.sendOverlayMessage(msg);
            }
        }
        return stopped;
    }

    public List<MacroScheduler.ActiveMacroStatus> getActiveStatuses() {
        return scheduler.getActiveStatuses();
    }

    public boolean hasActiveMacros() {
        return scheduler.hasActiveMacros();
    }

    private boolean isPhysicallyHeldByPlayer(String keyName) {
        if (!physicallyPassedThroughKeys.contains(keyName)) {
            return false;
        }
        InputConstants.Key key = MinecraftInputSink.resolveKey(keyName);
        if (key == null) {
            return false;
        }
        if (key.getType() == InputConstants.Type.KEYBOARD) {
            return InputConstants.isKeyDown(key.getValue());
        }
        return true;
    }

    private void notifyLoopToggle(MacroPreset preset, boolean active) {
        KeyboardMacroConfig config = KeyboardMacroClient.getConfig();
        Minecraft client = Minecraft.getInstance();
        if (config == null || !config.showOverlayNotice || client.player == null) {
            return;
        }
        String key = active ? "overlay.keyboardmacro.loop_started" : "overlay.keyboardmacro.loop_stopped";
        int prefixColor = active ? COLOR_GREEN : COLOR_GOLD;
        Component msg = Component.empty()
            .append(Component.translatable(key).withStyle(s -> s.withColor(prefixColor)))
            .append(Component.literal(preset.name).withStyle(s -> s.withColor(COLOR_AQUA)));
        client.player.sendOverlayMessage(msg);
    }
}
