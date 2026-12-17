# Chibi Player (Fabric — Minecraft 26.3)

Mod **client-side only** untuk Minecraft Java Edition **26.3** (Fabric Loader) yang mengubah tampilan visual karakter/skin player menjadi versi **Chibi** imut **tanpa mengubah ketinggian player, hitbox (`0.6 × 1.8` blok), maupun tinggi mata kamera (`1.62` blok)**.

## Fitur Utama

- **100% Visual Client-Side:** Aman digunakan di Singleplayer, LAN, Realms, maupun server Multiplayer tanpa perlu memasang mod di server.
- **Ketinggian & Hitbox Tidak Berubah:** Hitbox berdiri (`1.80m`), jongkok (`1.50m`), tinggi mata kamera (`1.62m`), dan fisika gameplay tetap 100% vanilla.
- **Kompatibilitas Visual Penuh:**
  - Mendukung skin **Classic (Steve 4px)** dan **Slim (Alex 3px)** beserta seluruh outer skin layer (`hat`, `jacket`, `sleeve`, `pants`).
  - **4 Slot Armor** (Helmet, Chestplate, Leggings, Boots + Armor Trim & Dye), **Cape**, **Elytra**, **Item di Tangan**, **Pumpkin / Mob Skulls**, **Deadmau5 Ears**, **Parrot di Bahu**, dan **Arrow tertancap** ikut menyesuaikan proporsi chibi secara otomatis.
  - Pose berdiri, berjalan, berlari, jongkok (Shift), berenang, tidur, hingga duduk di perahu/kuda/minecart tetap rapi dan kaki selalu menapak tanah.
- **Menu Pengaturan + Live 3D Preview:**
  - Keybind **`V`**: Toggle Chibi ON/OFF cepat.
  - Keybind **`K`** (atau lewat **Mod Menu**): Buka layar pengaturan dengan **Pratinjau 3D Langsung**, 4 tombol preset langsung (**Classic**, **Kawaii**, **Pocket**, **Mini**), 4 slider kustom (**Head Scale**, **Body & Arms**, **Leg Length**, **Overall Scale**), toggle **Tangan First-Person Chibi (ON/OFF)**, serta pilihan target (**Semua Player** / **Diri Sendiri**).

## Build & Pengujian

Prasyarat: **Java 25**.

```powershell
.\gradlew.bat test build
```

File `.jar` hasil build berada di:
`build/libs/chibi-player-mc26.3-1.0.0.jar`

## Menjalankan Client Dev

```powershell
.\gradlew.bat runClient
```
