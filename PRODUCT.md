# Product

<!-- impeccable:product-schema 1 -->

## Platform

android

## Users

Android Mobile Legends: Bang Bang (MLBB) players using rooted devices (`su` via Magisk/KernelSU/APatch) or non-root ADB shell (`Shizuku`) who want to preview, swap, manage, and restore local hero skin asset scripts quickly and safely without corrupting game UI atlases or digging through manual file managers.

## Product Purpose

MLSkinManager (Script Manager) lets players acquire, generate, inspect, install, and 1-tap restore MLBB local asset scripts in one place. Success means installing or switching hero skins takes seconds, backups never corrupt or delete original game assets, and users can choose between downloading community ZIP scripts from SFile or generating patch-safe local skin swaps directly from their own installed MLBB `assets/` folder.

## Positioning

Unlike single-purpose SFile downloaders or manual ZArchiver workflows, MLSkinManager combines dual-source acquisition (multi-source SFile catalog + local on-device MLBB asset scanner and ZIP-to-recipe hash matcher) with verified atomic backups, UI-atlas safety filtering, and 1-tap LIFO restoration over both Root and Shizuku.

## Operating Context

- Used on Android phones (portrait, edge-to-edge, gesture or 3-button navigation) immediately before launching Mobile Legends.
- Interacts with `/storage/emulated/0/Android/data/com.mobile.legends/files/dragon2017/assets` (and regional MLBB variants: VNG, US, `/data/media/0`) through batch POSIX shell scripts executed via `su` or Shizuku UserService.
- Stores backups strictly inside app-private `noBackupFilesDir/.res_state` with owner-only permissions and byte-size verification.
- Distributed via GitHub Actions CI (`assembleDebug` / `assembleRelease`), with stable releases checked via `/releases/latest` and beta builds isolated via GitHub Pre-release (`prerelease: true`) so stable users are not prompted to update to beta builds.

## Capabilities and Constraints

- **Dual Acquisition Modes**:
  1. **SFile Cloud Mode**: Multi-source SFile.mobi scraper/catalog, search, hero auto-detection (`HeroIconRepository`), bookmarks, in-app WebView/direct downloader, and downloaded ZIP library.
  2. **Local Auto-Generator Mode**:
     - Scans local MLBB `Art/android` and `Audio/android` bundles by hero/skin pattern to build instant 0-MB local skin swaps directly from the device's current patch files (skipping shared `UI/` atlases by default to prevent missing hero icons).
     - Converts/inspects any ZIP script against local MLBB `assets/` (size + hash matching) into reusable lightweight JSON local recipes (`LocalSkinRecipe`) and flags outdated/custom files.
- **Installer & Safety**: Batch ZIP/Recipe installation, smart folder unwrapping, optional `UI/` folder exclusion toggle, conflict detection against active skins, verified auto-backup (`originalSizeBytes`, owner/SELinux preservation), 1-tap per-skin or LIFO restore-all, and backup-only cleanup.
- **Technical Stack**: Kotlin, Jetpack Compose, Material Design 3, Coroutines/StateFlow, Kotlinx Serialization, Shizuku API, Haze blur library, Min SDK 26, Target/Compile SDK 35.

## Brand Commitments

- Indonesian primary UI language, concise and direct operational copy.
- Bundled local WebP hero icon assets (`app/src/main/assets/hero_icons/` + `hero_icons.json`).

## Evidence on Hand

- 125+ bundled hero WebP icons in `app/src/main/assets/hero_icons/` and `hero_icons.json`.
- Working Root (`RootShell.kt`), Shizuku (`ShizukuBackend.kt`), SFile parser/repository (`SFileParser.kt`, `SFileRepository.kt`), ZIP analyzer (`ZipStructureAnalyzer.kt`), and verified backup/restore engine (`SkinInstallerEngine.kt`).

## Product Principles

1. **Game Data Safety First**: Never overwrite or delete an MLBB asset without verified backup metadata, and protect shared `UI/` icon atlases from stale third-party files.
2. **Dual-Path Freedom**: Let users seamlessly switch between downloading community SFile ZIPs and generating 0-MB patch-safe swaps from their own local MLBB installation.
3. **Fast Pre-Match Operation**: High scanability, compact one-handed navigation, and minimal taps from choosing a hero skin to launching MLBB.
4. **Clean Beta Isolation**: Beta builds must never trigger auto-update prompts on stable installations.
