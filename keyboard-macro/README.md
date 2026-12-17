# Keyboard Macro (Minecraft 26.3 — Fabric)

Mod client-side **Keyboard & Mouse Macro** untuk **Minecraft Java Edition 26.3** dengan **Fabric Loader 0.20.1** dan **Fabric API 0.167.0+26.3**.

## Fitur Utama
- **Mod Settings Native & Integrasi Mod Menu**: Atur semua preset langsung di dalam game lewat **Mods → Keyboard Macro → Config** atau keybind **`M`**.
- **Banyak Preset Kustom**: Buat, duplikat, hapus, dan aktif/nonaktifkan (ON/OFF) masing-masing preset secara terpisah.
- **Konfigurasi per Preset**:
  - **Nama Preset** bebas.
  - **Key Trigger** (1-klik rekam tombol keyboard atau mouse seperti `R`, `F6`, `Mouse 4`, `Mouse 5`).
  - **Maksimal 6 Key Macro** per preset — mendukung tombol keyboard maupun tombol mouse (`Klik Kiri`, `Klik Kanan`, `Klik Tengah`, dst.).
  - **Jeda (`Delay ms`)** per langkah (`0–60000 ms`) & **Durasi Tahan (`Hold ms`)** per langkah (`0–10000 ms`).
- **3 Mode Eksekusi**:
  - **Once (Sekali Jalan)**: tekan trigger 1× untuk menjalankan urutan sekali.
  - **Hold Repeat (Tahan Ulang)**: mengulang urutan selama tombol trigger ditahan.
  - **Toggle Loop (Saklar ON/OFF)**: tekan trigger 1× untuk mulai loop, tekan lagi untuk berhenti (dengan pengaturan jeda antar-loop).
- **Fitur Pengaman & Kenyamanan**:
  - Otomatis nonaktif saat Chat / Sign / Anvil / Inventory / GUI terbuka (*Auto-Stop GUI*).
  - Opsi **Blokir Aksi Asli Trigger** per preset.
  - **Master Toggle ON/OFF (`F8`)** & **Emergency Stop Semua Macro (`F9`)**.
  - **Live Timeline Preview**, **Deteksi Konflik Trigger**, **Mini HUD Status**, dan penyimpanan otomatis di `config/keyboardmacro.json`.
  - Mendukung Bahasa Indonesia (`id_id`) & Bahasa Inggris (`en_us`).

## Build & Test

```powershell
.\gradlew.bat test build
```

File JAR hasil build berada di:
`build/libs/keyboard-macro-mc26.3-1.0.0+mc26.3.jar`
