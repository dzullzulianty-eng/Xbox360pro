# XenDroid Mali — integrasi G88 Lite

Tanggal integrasi: 5 Desember 2026
Basis: `xendroid-mali-main.zip` yang diunggah.

## Penggabungan tanpa menimpa

Source tree asli dipertahankan. Perubahan bersifat terarah pada dua varian aplikasi settings, satu perbaikan cache native, pengujian, workflow build, dan dokumentasi. Tidak ada source file lama yang sengaja dihapus atau diganti dengan implementasi placeholder.

## Fitur yang dipertahankan dan dirapikan

- Preset per-game `Lite` tersedia di `src/xendroid-src` dan `src/xendroid-ui`.
- Kedua `default_config.toml` diselaraskan untuk cache soft 96 MB, hard 256 MB, lifetime 3 detik; threshold top-mip 256; render-target height cap 768; dan CVar VRS/thermal yang sudah ada. Preset Lite memakai batas cache soft/hard yang sama; lifetime 3 detik berasal dari konfigurasi global. Batas cache bukan batas RAM total emulator.
- Skip top mip untuk tekstur block-compressed yang memenuhi syarat mulai ukuran 512 texel. Render target tidak dikenai pengaturan mip-skip ini.
- Kontrol tinggi render target yang sudah ada kini bisa diubah dari UI; nilai non-nol dibulatkan turun ke kelipatan 16, dan draw yang membutuhkan lebih banyak baris kembali ke ukuran penuh. Karena nilai native dibaca sekali, pengaturan ini global dan perlu restart proses emulator. Nilai ini sengaja tidak dipaksa oleh preset per-game Lite.
- Resolusi render tetap native 1x, anisotropic override 0, post-process AA/sharpening dimatikan.
- `half_pixel_offset=true` dan `clear_memory_page_state=false` dipertahankan demi kompatibilitas.
- Optimasi transfer EDRAM yang sudah ada tetap digunakan; tidak menambah bypass depth/stencil global.
- Fitur VRS/thermal yang sudah ada di native core kini juga dipaparkan pada settings schema legacy. Fitur tersebut tidak dipaksa oleh preset Lite karena dukungan VRS Mali-G52 harus diverifikasi dari feature/extension runtime.
- Perbaikan texture-cache eviction: entri yang masih dipin oleh surface provider dipindah ke ujung LRU dan pemindaian dilanjutkan ke kandidat lain. Pemindaian berhenti setelah satu putaran bila semua tekstur masih dipin, sehingga tidak dapat berputar tanpa akhir.

## Perlindungan render

Tidak ditambahkan saklar untuk mematikan semua bayangan atau depth/stencil. Jalur tersebut juga dipakai untuk occlusion, shadow mapping, dan efek game; pemutusan global berisiko menghasilkan visual rusak. Pengurangan beban di profil Lite menggunakan kontrol yang sudah memiliki dukungan native.

## Build GitHub dan Termux

Workflow `.github/workflows/xendroid-android-build.yml` menguji kedua varian settings, lalu memanggil helper repository `lab/xd_build_safe.sh` untuk membangun ulang native library dan APK debug pada runner Ubuntu dengan Android NDK. Helper itu menyimpan dan memulihkan Gradle/JNI asli menggunakan trap.

Termux digunakan untuk `git status`, `git diff --check`, commit, dan push. Build native utama berjalan di GitHub Actions karena helper repository mengandalkan NDK Linux x86_64, bukan toolchain host Android ARM64 di Termux.

## Status validasi

- ZIP sumber upload: CRC lulus saat diperiksa.
- Struktur proyek dan file target: diperiksa.
- C++/Kotlin perubahan: diterapkan secara tekstual pada source tree.
- Kompilasi Kotlin langsung dengan `kotlinc` untuk dua varian settings dan pemeriksaan count/schema/preset: lulus.
- Sumber test Kotlin berhasil dikompilasi dengan stub JUnit untuk memeriksa sintaks; eksekusi JUnit/Gradle penuh belum dijalankan.
- Gradle unit tests, CMake/NDK, APK dan uji pada Helio G88 belum dijalankan dalam sesi ini.
- Belum ada commit atau push GitHub.

## Pengujian perangkat

Bandingkan preset default dan Lite pada game/save/scene yang sama. Catat FPS dan frame-time, penggunaan RAM, suhu, tekstur hilang, black/green frame, glitch depth/stencil, Vulkan device-lost, dan stabilitas setelah 15–20 menit. Jangan menganggap peningkatan FPS berhasil sebelum pengukuran.
