# Langkah aman setelah ZIP diekstrak (Termux)

1. Simpan ZIP ke Download. Ekstrak ke folder terpisah, bukan menimpa clone Git yang sedang dipakai:

```bash
pkg update && pkg install git unzip -y
termux-setup-storage
mkdir -p "$HOME/xendroid-import"
unzip -q /sdcard/Download/XenDroid-Mali-Full-G88-Lite.zip -d "$HOME/xendroid-import"
cd "$HOME/xendroid-import/xendroid-mali-main"
```

2. Periksa folder penuh dan manifest:

```bash
cat INTEGRATION-MANIFEST.txt
cat VALIDATION-STATUS.txt
```

3. Untuk mengirim perubahan ke repository GitHub, lakukan pada clone Git yang benar. Buat branch baru dan pastikan `git status --short` tidak berisi perubahan lokal yang belum disimpan. Jangan menimpa file pada clone yang memiliki modifikasi lain; bandingkan dulu file-file pada manifest. Setelah perubahan aman dipindahkan, jalankan `git diff --check`, `git status --short`, lalu commit dan push branch.

4. Setelah push, buka tab Actions pada repository. Workflow `XenDroid Android native build` menjalankan unit test dua varian settings, lalu memakai `lab/xd_build_safe.sh` untuk native NDK + APK build pada runner Linux. APK hanya dianggap berhasil jika workflow hijau dan artefak `xendroid-mali-g88-native-debug` tersedia.

Build Gradle/NDK penuh dari Termux Android ARM64 tidak dilakukan oleh bundle ini. Termux disiapkan sebagai alat Git dan pemeriksaan perubahan; runner GitHub Ubuntu menjalankan native build.


## Pemeriksaan konsistensi sebelum commit
Dari root repository, jalankan:

```bash
python3 lab/check_g88_lite_consistency.py
bash -n lab/xd_build_safe.sh
git diff --check
```

Jika pemeriksaan gagal, jangan lanjut commit/push dahulu. Simpan keluaran error lengkap untuk diperbaiki.
