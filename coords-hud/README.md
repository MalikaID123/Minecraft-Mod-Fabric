# Coordinates HUD (Fabric — Minecraft 26.3)

Client-only Fabric mod untuk **Minecraft Java Edition 26.3** yang menampilkan koordinat `XYZ`, arah mata angin (8 arah), dan waktu in-game bergaya **Vanilla Tweaks**, dilengkapi menu **Mod Settings** (integrasi **Mod Menu** + keybind fallback **`J`**).

## Fitur Utama
- **Preset Default Persis Vanilla Tweaks:** `XYZ: 78 70 -215  E    07:21` rata tengah di atas hotbar (`y = height - 68`).
- **Kontrol Cepat:**
  - **`H`** — Toggle HUD ON/OFF disertai notifikasi action bar & jeda anti-tumpang tindih.
  - **`J`** — Buka layar **Coordinates HUD Settings** dari dalam game (berfungsi meskipun Mod Menu tidak terpasang).
  - Otomatis sembunyi saat `F1` (`hideGui`) dan opsi auto-hide saat layar debug `F3` aktif.
- **Menu Pengaturan Lengkap (4 Tab + Live Preview):**
  1. **Umum & Tick:** Toggle ON/OFF, interval update HUD (`1–20` tick), jeda notifikasi toggle (`0–100` tick), toggle notifikasi, auto-hide saat F3.
  2. **Posisi & Urutan:** 6 preset posisi layar (`ABOVE_HOTBAR`, `TOP_LEFT`, `TOP_CENTER`, `TOP_RIGHT`, `BOTTOM_LEFT`, `BOTTOM_RIGHT`), 6 permutasi urutan elemen (`XYZ`/`Arah`/`Jam`), dan slider offset X/Y (`-200` s/d `+200` px).
  3. **Elemen & Info:** Toggle tiap bagian (`XYZ`, Arah, Jam), format 24H/12H, penghitung hari (`Day X`), konversi koordinat Nether/Overworld otomatis, dan nama bioma.
  4. **Warna & Gaya:** 16 warna resmi Minecraft untuk Label, Koordinat, Arah, dan Waktu/Info, preset tema warna, toggle Drop Shadow, serta kotak latar transparan + slider opasitas.
- **Konfigurasi Permanen:** Tersimpan otomatis di `config/coordshud.json`.

## Build & Pemasangan
```powershell
.\gradlew.bat build
```
Salin `build/libs/coords-hud-mc26.3-1.0.0.jar` bersama **Fabric API 26.3** (dan opsional **Mod Menu 26.3**) ke folder `.minecraft/mods`.
