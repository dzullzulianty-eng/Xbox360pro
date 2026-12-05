# Laporan audit ulang — XenDroid Mali G88 Lite

Tanggal: 5 Desember 2026
Basis: `XenDroid-Mali-Full-G88-Lite.zip` dan source asli `xendroid-mali-main.zip`

## Temuan dan perbaikan

1. **Bug lintasan eviction cache tekstur.** Implementasi sebelumnya menghitung batas putaran menggunakan `textures_.size()`. Jumlah itu juga mencakup objek yang tidak berada di daftar LRU. Selain itu, `MarkAsUsed()` dapat tidak memindahkan node apabila submission index belum berubah, sehingga node pinned yang sama bisa diperiksa berkali-kali. Perbaikan sekarang menyimpan pointer `used_next_` sebelum kemungkinan penghapusan, melewati tekstur dengan `surface_provider_refs` tanpa mengubah timestamp/urutan LRU, lalu melanjutkan ke kandidat berikutnya. `TextureCache` diberi akses friend ke tautan privat pada kelas `Texture`.
2. **Komentar budget cache tidak sinkron.** Deskripsi CVar masih memakai contoh lama soft budget 384 MB. Deskripsi telah dihitung ulang agar sesuai soft 96 MB, reserve render-to-texture 24 MB, hard 256 MB, dan rumus scaling resolusi.
3. **Pencegahan drift antarvarian.** Ditambahkan `lab/check_g88_lite_consistency.py` dan dipanggil di workflow GitHub Actions. Script mem-parsing kedua TOML, memastikan bagian GPU/Vulkan identik, memeriksa nilai CVar native, menyamakan nilai preset Lite, memvalidasi kunci schema pada dua UI, dan memastikan implementasi eviction menggunakan traversal yang dibatasi pointer.

## Hasil pemeriksaan lokal

- ZIP sumber asli dan ZIP integrasi sebelumnya terbaca tanpa CRC error.
- Tidak ada file asli yang hilang pada integrasi sebelumnya; tidak ada path file duplikat/case-collision yang ditemukan.
- Kedua `default_config.toml` valid sebagai TOML; bagian GPU dan Vulkan sama persis.
- Nilai native CVar dan default TOML diperiksa: cache soft 96 MB, hard 256 MB, lifetime 3 detik; skip top mip default 256; render-target height cap 768; VRS dynamic/thermal aktif dengan rate default full (0), alpha-tested false.
- Nilai preset Lite sama pada dua varian aplikasi dan semua key-nya tersedia di masing-masing `SettingsSchema`.
- Kedua set kelas Kotlin settings/preset dikompilasi langsung dengan `kotlinc`.
- File `PerGamePresetsTest.kt` pada kedua varian berhasil dikompilasi; empat metode tes per varian dijalankan lewat harness assertion lokal yang kompatibel secara minimal dengan pola JUnit. Validasi mencakup 15 nilai Lite, jenis/rentang/opsi, default global, dan duplikasi key. Ini bukan pengganti Gradle/JUnit penuh.
- Pemeriksaan script konsistensi lulus setelah perbaikan.
- YAML workflow diperiksa secara struktural; shell helper yang dipanggil lulus `bash -n`.
- ZIP akhir lulus CRC check; tidak ada file asli yang dihapus.

## Belum diverifikasi

- Tes Gradle/JUnit penuh.
- Kompilasi C++ / CMake / Android NDK.
- APK hasil build.
- Runtime Vulkan/VRS, thermal governor, dan cache eviction pada Helio G88 / Mali-G52.
- FPS, stabilitas frame-time, konsumsi RAM, artefak grafis, crash, atau device-lost pada perangkat nyata.
- Eksekusi GitHub Actions, commit, atau push.

**Catatan:** VRS hanya bekerja jika driver dan perangkat menyediakan fitur yang dibutuhkan. Pengaturan Lite tidak mematikan depth/stencil atau menjanjikan peningkatan FPS. `render_target_height_cap` tetap pengaturan global yang dibaca saat proses native mulai, bukan saklar per-game.
