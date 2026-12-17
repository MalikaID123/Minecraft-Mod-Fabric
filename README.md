# Minecraft Mod Fabric (Minecraft 26.3)

Kumpulan proyek mod **Fabric** untuk **Minecraft Java Edition 26.3** (Java 25, Fabric Loader 0.20.1) beserta paket `.jar` siap pasang di folder `dist/`.

## Struktur Folder

```text
Minecraft-Mod-Fabric/
├── dist/                       # Paket .jar siap pasang: dist/<namaMod>/<versiMinecraftMod>/<file>.jar
├── auto-cinematic/             # Auto Cinematic Camera (mod id: autocinematic)
├── auto-place/                 # Auto Place & Random Block Place (mod id: autoplace)
├── auto-refill/                # Auto Refill & Totem (mod id: autorefill)
├── chibi-player/               # Chibi Player (mod id: chibiplayer)
├── coords-hud/                 # Coordinates HUD (mod id: coordshud)
├── durability-guard/           # Durability Guard (mod id: durabilityguard)
├── dynamic-third-person/       # Dynamic Third Person (mod id: dynamicthirdperson)
├── gravestone/                 # Gravestone (mod id: gravestone)
└── keyboard-macro/             # Keyboard Macro (mod id: keyboardmacro)
```

## Daftar Mod & Paket `dist/`

| Folder Source | Nama Mod | Mod ID | Versi | Lisensi | Lokasi `.jar` di `dist/` |
| --- | --- | --- | --- | --- | --- |
| `auto-cinematic/` | Auto Cinematic Camera | `autocinematic` | `1.0.0` | CC0-1.0 | `dist/auto-cinematic/26.3/autocinematic-1.0.0.jar` |
| `auto-place/` | Auto Place | `autoplace` | `1.0.0+mc26.3` | MIT | `dist/auto-place/26.3/auto-place-mc26.3-1.0.0+mc26.3.jar` |
| `auto-refill/` | Auto Refill & Totem | `autorefill` | `1.0.0` | MIT | `dist/auto-refill/26.3/auto-refill-mc26.3-1.0.0.jar` |
| `chibi-player/` | Chibi Player | `chibiplayer` | `1.0.0` | MIT | `dist/chibi-player/26.3/chibi-player-mc26.3-1.0.0.jar` |
| `coords-hud/` | Coordinates HUD | `coordshud` | `1.0.0` | MIT | `dist/coords-hud/26.3/coords-hud-mc26.3-1.0.0.jar` |
| `durability-guard/` | Durability Guard | `durabilityguard` | `1.0.0` | MIT | `dist/durability-guard/26.3/durability-guard-mc26.3-1.0.0.jar` |
| `dynamic-third-person/` | Dynamic Third Person | `dynamicthirdperson` | `1.0.0+mc26.3` | MIT | `dist/dynamic-third-person/26.3/dynamic-third-person-mc26.3-1.0.0+mc26.3.jar` |
| `gravestone/` | Gravestone | `gravestone` | `1.0.0+mc26.3` | MIT | `dist/gravestone/26.3/gravestone-mc26.3-1.0.0+mc26.3.jar` |
| `keyboard-macro/` | Keyboard Macro | `keyboardmacro` | `1.0.0+mc26.3` | MIT | `dist/keyboard-macro/26.3/keyboard-macro-mc26.3-1.0.0+mc26.3.jar` |

## Mod Pendukung Eksternal (Opsional)

Mod berikut berlisensi **All Rights Reserved** oleh pemilik aslinya sehingga tidak didistribusikan ulang di repository ini. Silakan unduh langsung dari sumber resminya:

- **FTB Library** (`ftblibrary`) — https://github.com/FTBTeam/FTB-Library
- **FTB Ultimine** (`ftbultimine`) — https://github.com/FTBTeam/FTB-Ultimine
- **Flow** (`flow`) oleh IMB11 — https://github.com/IMB11/Flow

## Cara Build Masing-Masing Mod

Setiap folder mod berdiri sendiri dengan Gradle wrapper masing-masing (membutuhkan **Java 25**):

```powershell
cd coords-hud
.\gradlew.bat test build
```

Setelah build ulang, salin file `.jar` baru (selain `*-sources.jar`) dari `<namaMod>\build\libs\` ke `dist\<namaMod>\26.3\`.
