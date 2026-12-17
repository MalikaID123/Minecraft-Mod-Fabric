package com.custom.keyboardmacro.engine;

/**
 * Abstraksi pengiriman input virtual dari MacroScheduler ke game (atau mock pada unit test).
 */
public interface MacroInputSink {
    /**
     * Menekan tombol (keyboard atau mouse) berdasarkan nama key Minecraft (mis. "key.keyboard.1", "key.mouse.right").
     */
    void pressKey(String keyName);

    /**
     * Melepas tombol yang sebelumnya ditekan oleh macro.
     */
    void releaseKey(String keyName);

    /**
     * Melepas seluruh tombol virtual yang sedang ditahan oleh macro (untuk Panic Stop / pindah GUI / keluar world).
     */
    void releaseAllVirtualKeys();
}
