# SFile Script Downloader

Aplikasi Android (Kotlin + Jetpack Compose) untuk menjelajah, mencari secara instan, melihat detail/isi arsip, dan mengunduh file script dari profil SFile seperti **Ryuu's Files** (`https://sfile.co/user/6926871705141054/files`).

## Fitur Utama
- **Default Sumber Ryuu + Multi-Sumber**: Langsung siap pakai dengan link Ryuu (`5.278+` file / `212` halaman) dan mendukung penambahan link user SFile lainnya.
- **Sinkronisasi & Pencarian Instan**:
  - **Sync Semua**: Mengindeks seluruh halaman ke cache lokal di HP (dengan progress bar, checkpoint otomatis setiap 25 halaman, dan tombol Stop) agar pencarian multi-kata (misal: `kadita avatar`, `fredrinn neobeast`) berjalan instan.
  - **Update Terbaru**: Sinkronisasi cepat untuk mengambil file-file terbaru saja dari halaman awal.
  - **Filter Cepat**: Chip kategori skin (`Starlight`, `Collector`, `Legend`, `Epic`, `Special`, `Neobeast`, `KOF`, dll.).
- **Preview Detail & Isi Arsip ZIP**: Menampilkan ukuran, tanggal upload, jumlah unduhan, SHA-256, dan daftar file `.unity3d` di dalam arsip sebelum mengunduh.
- **In-App WebView Downloader**: Membuka halaman download SFile langsung di dalam aplikasi dengan pemblokiran redirect/popunder iklan eksternal, lalu otomatis menyerahkan file ke Android `DownloadManager` ke folder `Download/SFileScripts/`.
- **Tab Unduhan**: Menampilkan daftar script yang sudah diunduh lengkap dengan tombol Bagikan/Buka.

## Cara Build APK
1. **Via GitHub Actions (Otomatis)**: Push folder ini ke GitHub, lalu jalankan/cek workflow **Build SFileDownloader APK** di tab **Actions** untuk mengunduh artifact `SFileDownloader-release-apk`.
2. **Via Android Studio / Gradle Lokal**:
   ```bash
   cd SFileDownloader
   gradle assembleRelease
   ```
   Output APK: `SFileDownloader/app/build/outputs/apk/release/app-release.apk`
