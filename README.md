# ML Skin Manager (Root)

Aplikasi Android native (**Kotlin + Jetpack Compose**) untuk mengekstrak dan memasang script skin Mobile Legends (`.zip`) secara massal langsung ke direktori `Android/data/com.mobile.legends/files/dragon2017/assets/` menggunakan akses **Root (`su`)**.

## Fitur Utama

1. **Multi-ZIP Batch Installer**
   - Pilih 1 atau banyak file `.zip` script skin sekaligus dari file picker Android (tanpa perlu izin penyimpanan rumit).
   - Ekstrak otomatis dan salin semua file dalam satu eksekusi `su` per skin (cepat & tanpa bolak-balik file manager).
2. **Smart-Detect Struktur Folder ZIP**
   - Otomatis mendeteksi folder `assets/` atau folder standar MLBB (`Art`, `Audio`, `UI`, `Document`, `Scenes`, `Any`, `Com`, `Version`, dll.) meski pembuat script membungkusnya di dalam folder tambahan.
3. **Auto-Backup & 1-Tap Restore**
   - Sebelum file asli MLBB ditimpa, aplikasi otomatis mem-backup file asli ke penyimpanan internal aplikasi.
   - Bisa **Restore per skin** atau **Restore Semua** (berurutan dari skin terbaru ke terlama agar file asli paling awal kembali utuh).
4. **Riwayat Skin Terpasang**
   - Lihat daftar skin yang sedang aktif, tanggal pasang, jumlah file, dan rincian file apa saja yang ditimpa atau ditambahkan.
5. **Dukungan Preset Path & Global Mount Namespace (`su -mm`)**
   - Preset langsung untuk MLBB Global (`com.mobile.legends`), `/data/media/0/...`, MLBB VNG, MLBB US, atau path custom.
   - Opsi `su -mm` untuk kompatibilitas penuh dengan Magisk / KernelSU di Android 11–15.

---

## Cara Build APK Otomatis via GitHub Actions (Tanpa Install Android SDK)

1. Buat repository baru di GitHub (boleh **Private** atau **Public**).
2. Upload/push seluruh isi folder `MLSkinManager` ini ke branch `main`:
   ```bash
   git init
   git add .
   git commit -m "Initial commit: ML Skin Manager"
   git branch -M main
   git remote add origin https://github.com/<username>/<nama-repo>.git
   git push -u origin main
   ```
3. Buka tab **Actions** di repository GitHub kamu, lalu tunggu workflow **Build Android APK** selesai (±2–3 menit).
4. Klik run yang sudah hijau (✅), scroll ke bagian **Artifacts**, lalu download **`MLSkinManager-release-apk`** (lebih kecil & sudah dioptimasi) atau **`MLSkinManager-debug-apk`**.
5. Ekstrak file `.zip` artifact tersebut, pindahkan file `.apk` ke HP Android kamu, lalu install.

> Kamu juga bisa memicu build manual kapan saja dari tab **Actions → Build Android APK → Run workflow**.

---

## Cara Menggunakan Aplikasi di HP (Rooted)

1. Buka **ML Skin Manager** dan **izinkan permintaan akses Root (Superuser)** dari Magisk / KernelSU / APatch.
2. Pastikan kartu status di bagian atas berwarna hijau: **Root Aktif & Folder MLBB Siap**.
   - Jika folder tidak terdeteksi di Android 13/14/15, coba buka tab **Pengaturan** lalu pilih preset **`MLBB Global (/data/media/0)`** atau pastikan **Global Mount Namespace (`su -mm`)** aktif.
3. Ketuk **Pilih File ZIP Skin**, pilih satu atau beberapa file `.zip` sekaligus, lalu ketuk **Install Semua**.
4. Untuk mengembalikan skin ke bawaan asli, buka tab **Terpasang** → ketuk **Restore** pada skin tertentu atau **Restore Semua**.
