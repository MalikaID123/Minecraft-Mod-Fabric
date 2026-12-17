package com.custom.keyboardmacro.engine;

import com.custom.keyboardmacro.config.MacroStep;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.Component;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.Predicate;

/**
 * Implementasi MacroInputSink native Minecraft 26.3 menggunakan KeyMapping.set() + KeyMapping.click()
 * dengan reference counting serta perlindungan agar tidak memutus tombol fisik yang sedang ditahan pemain.
 */
public class MinecraftInputSink implements MacroInputSink {
    private final Predicate<String> isPhysicallyOwnedByGame;
    private final Map<String, Integer> virtualHoldCounts = new HashMap<>();

    public MinecraftInputSink(Predicate<String> isPhysicallyOwnedByGame) {
        this.isPhysicallyOwnedByGame = isPhysicallyOwnedByGame;
    }

    @Override
    public void pressKey(String keyName) {
        InputConstants.Key key = resolveKey(keyName);
        if (key == null) {
            return;
        }
        virtualHoldCounts.merge(keyName, 1, Integer::sum);
        KeyMapping.set(key, true);
        KeyMapping.click(key);
    }

    @Override
    public void releaseKey(String keyName) {
        Integer count = virtualHoldCounts.get(keyName);
        if (count == null || count <= 0) {
            return;
        }
        int next = count - 1;
        if (next > 0) {
            virtualHoldCounts.put(keyName, next);
            return;
        }

        virtualHoldCounts.remove(keyName);
        InputConstants.Key key = resolveKey(keyName);
        if (key == null) {
            return;
        }

        // Jangan paksa lepas jika pemain sedang menahan tombol fisik tersebut secara normal (mis. W / Shift)
        if (!isPhysicallyOwnedByGame.test(keyName)) {
            KeyMapping.set(key, false);
        }
    }

    @Override
    public void releaseAllVirtualKeys() {
        if (virtualHoldCounts.isEmpty()) {
            return;
        }
        for (String keyName : virtualHoldCounts.keySet()) {
            InputConstants.Key key = resolveKey(keyName);
            if (key != null && !isPhysicallyOwnedByGame.test(keyName)) {
                KeyMapping.set(key, false);
            }
        }
        virtualHoldCounts.clear();
    }

    public static InputConstants.Key resolveKey(String keyName) {
        if (keyName == null || keyName.isBlank() || MacroStep.UNKNOWN_KEY.equals(keyName)) {
            return null;
        }
        try {
            InputConstants.Key key = InputConstants.getKey(keyName);
            if (key == null || key.equals(InputConstants.UNKNOWN)) {
                return null;
            }
            return key;
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    public static Component formatKeyDisplay(String keyName) {
        InputConstants.Key key = resolveKey(keyName);
        if (key == null) {
            return Component.translatable("button.keyboardmacro.unbound");
        }
        return key.getDisplayName();
    }

    /**
     * Format ringkas untuk badge sidebar dan timeline preview (mis. LMB, RMB, M4, SPC, 1, F).
     */
    public static String formatShortKeyLabel(String keyName) {
        if (keyName == null || keyName.isBlank() || MacroStep.UNKNOWN_KEY.equals(keyName)) {
            return "-";
        }
        return switch (keyName) {
            case "key.mouse.left" -> "LMB";
            case "key.mouse.right" -> "RMB";
            case "key.mouse.middle" -> "MMB";
            case "key.mouse.4" -> "M4";
            case "key.mouse.5" -> "M5";
            case "key.mouse.6" -> "M6";
            case "key.mouse.7" -> "M7";
            case "key.mouse.8" -> "M8";
            case "key.keyboard.space" -> "SPACE";
            case "key.keyboard.left.shift" -> "LShift";
            case "key.keyboard.right.shift" -> "RShift";
            case "key.keyboard.left.control" -> "LCtrl";
            case "key.keyboard.right.control" -> "RCtrl";
            case "key.keyboard.left.alt" -> "LAlt";
            case "key.keyboard.right.alt" -> "RAlt";
            case "key.keyboard.enter" -> "Enter";
            case "key.keyboard.tab" -> "Tab";
            case "key.keyboard.caps.lock" -> "Caps";
            default -> {
                InputConstants.Key key = resolveKey(keyName);
                if (key != null) {
                    String raw = key.getDisplayName().getString();
                    if (raw != null && !raw.isBlank()) {
                        yield raw.length() <= 7 ? raw.toUpperCase(Locale.ROOT) : raw.substring(0, 7);
                    }
                }
                int lastDot = keyName.lastIndexOf('.');
                String tail = (lastDot >= 0 && lastDot + 1 < keyName.length())
                    ? keyName.substring(lastDot + 1)
                    : keyName;
                yield tail.toUpperCase(Locale.ROOT);
            }
        };
    }
}
