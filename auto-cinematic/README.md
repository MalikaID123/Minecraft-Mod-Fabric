# Auto Cinematic Camera (Fabric — Minecraft 26.3)

Mod **client-side only** untuk **Minecraft Java Edition 26.3** (Fabric Loader `0.20.1+`) yang otomatis mengaktifkan mode kamera sinematik mengelilingi pemain ketika AFK / tidak bergerak selama durasi tertentu.

## Fitur Utama

- **Deteksi AFK Otomatis**: Default **30 detik** (dapat diatur dari **5 detik hingga 10 menit**).
- **Transisi Kamera Halus**: *Cubic ease-in / ease-out* meluncur mulus dari perspektif pemain ke lintasan sinematik dan kembali lagi.
- **5 Pola Kamera Sinematik**:
  - **Classic Orbit** — orbit melingkar tenang & stabil.
  - **Wave / Breathing Orbit** — orbit naik-turun lembut dengan jarak *breathing* halus.
  - **Aerial Showcase** — sudut pandang tinggi & luas untuk memamerkan bangunan/pemandangan.
  - **Dynamic Showcase** — berpindah halus antar 4 sudut kamera sinematik secara berkala.
  - **Random Cut (Acak Instan)** — berpindah secara instan (*hard cut*) ke posisi acak di sekitar pemain (memprioritaskan pandangan awal ke pemain) lalu meluncur **100% lurus konsisten di satu arah** (*Atas, Bawah, Samping, Serong, Maju, atau Mundur*), lengkap dengan pengaturan **Kecepatan Cut**, **Percepatan Cut** (positif untuk akselerasi *ease-in*, negatif untuk *speed-ramp ease-out*), serta opsi **Fokus Cut** (*Ikuti Pemain*, *Pandangan Lurus / Parallel Pan*, atau *Campuran*).
- **Ruang Lingkup Luas (Termasuk di Bawah Pemain) + Visualisasi 3D Interaktif di Setting**:
  - Pengaturan **Tinggi Dasar (`-6m..+6m`)**, **Lingkup Atas (`+0.5m..+8m`)**, dan **Lingkup Bawah (`-0.5m..-8m` di bawah fokus/kaki pemain)** untuk sudut *low-angle* dramatis di tebing/menara/udara.
  - Dilengkapi **Visualisasi Ruang Lingkup Kamera Interaktif** langsung di layar pengaturan (`3D` putar bebas, `Sisi`, `Atas`, tombol `Cut`, serta mode **Intip Live** di dunia nyata).
- **Smart Anti-Clip (3 Mode)**:
  - **Pass Behind (Tembus Belakang — Default)**: Kamera bebas melewati ruang kosong di belakang dinding/pohon/pilar tanpa *zoom-in* mendadak, namun **dijamin tidak pernah masuk ke dalam blok** (*3D Safe-Space Solver*).
  - **Pull In (Mendekat)**: Raycast 8-sudut agar kamera otomatis mendekat saat ada dinding/atap/pohon di garis pandang.
  - **Off (Mati)**: Bebas tanpa deteksi benturan blok.
- **Efek Layar Sinematik & Keamanan**: Bar hitam *letterbox* 21:9, *auto-hide HUD & hand*, *cinematic FOV* (+ variasi *micro-FOV* per *cut*), keluar instan saat terluka, dan *mouse micro-jitter deadzone*.
- **Bahasa**: Mendukung **English (`en_us`)** dan **Bahasa Indonesia (`id_id`)**.

## Instalasi

1. Pastikan sudah memasang **Minecraft Java Edition 26.3** dengan **Fabric Loader `0.20.1+`** dan **Fabric API `0.167.0+26.3`** (Java 25).
2. Salin `build/libs/autocinematic-1.0.0.jar` ke folder `.minecraft/mods/`.
3. *(Opsional)* Pasang **Mod Menu `21.0.1+`** untuk akses tombol konfigurasi dari daftar mod.

## Kontrol & Perintah

### Keybinds Default *(dapat diubah di Options → Controls → Key Binds)*
- **`F9`** — Masuk / keluar mode cinematic secara manual kapan saja.
- **`F10`** — Buka layar pengaturan **Auto Cinematic Camera** (termasuk tab **Lingkup & Cut** dengan visualisasi 3D).

### Client Commands (`/autocinematic` atau alias `/acc`)
- `/autocinematic toggle` — Toggle mode cinematic manual.
- `/autocinematic config` — Buka layar pengaturan in-game.
- `/autocinematic enable` / `/autocinematic disable` — Aktifkan / nonaktifkan auto-AFK.
- `/autocinematic delay <detik>` — Ubah waktu tunggu AFK (`5`–`600` detik).
- `/autocinematic mode <classic|wave|aerial|dynamic|random>` — Ganti pola gerakan kamera.
- `/autocinematic collision <pass_behind|pull_in|off>` — Ganti mode Smart Anti-Clip.
- `/autocinematic cutdir <all|sideways|vertical|diagonal|depth>` — Pilih kategori arah lurus pada mode Random Cut.
- `/autocinematic cutfocus <track|parallel|mixed>` — Pilih fokus rotasi kamera saat meluncur lurus.
- `/autocinematic cutspeed <0.0..5.0>` — Atur kecepatan dasar gerak lurus Random Cut (blok/detik).
- `/autocinematic cutaccel <-2.5..2.5>` — Atur percepatan gerak lurus Random Cut (blok/detik²).
- `/autocinematic status` — Cek status dan konfigurasi aktif.

File konfigurasi tersimpan otomatis di `config/autocinematic.json`.

## Build dari Source

Membutuhkan **JDK 25**:

```bash
./gradlew test build
```

File JAR hasil build berada di `build/libs/autocinematic-1.0.0.jar`.

## License

CC0-1.0
