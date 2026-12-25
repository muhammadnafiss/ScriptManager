---
name: MLSkinManager
description: Pre-match hero skin asset vault and local swap generator for Mobile Legends on Android
colors:
  accent-amber: "#ECAE4D"
  accent-on-amber: "#1F1300"
  accent-violet: "#A78BFA"
  accent-jade: "#34D399"
  accent-coral: "#FB7185"
  bg-canvas: "#0E0C14"
  surface-shell: "#171421"
  surface-container: "#1F1B2D"
  surface-container-high: "#29233B"
  border-hairline: "#302945"
  text-primary: "#F6F4FB"
  text-secondary: "#A59FB8"
typography:
  display:
    fontFamily: "Inter, Roboto, sans-serif"
    fontSize: "26px"
    fontWeight: 700
    lineHeight: 1.23
    letterSpacing: "-0.4px"
  headline:
    fontFamily: "Inter, Roboto, sans-serif"
    fontSize: "18px"
    fontWeight: 700
    lineHeight: 1.33
    letterSpacing: "-0.2px"
  title:
    fontFamily: "Inter, Roboto, sans-serif"
    fontSize: "16px"
    fontWeight: 600
    lineHeight: 1.375
    letterSpacing: "-0.2px"
  body:
    fontFamily: "Inter, Roboto, sans-serif"
    fontSize: "12.5px"
    fontWeight: 400
    lineHeight: 1.44
    letterSpacing: "0px"
  label:
    fontFamily: "Inter, Roboto, sans-serif"
    fontSize: "12.5px"
    fontWeight: 600
    lineHeight: 1.28
    letterSpacing: "0px"
rounded:
  xs: "6px"
  sm: "9px"
  md: "10px"
  lg: "12px"
  xl: "14px"
  pill: "20px"
spacing:
  xs: "4px"
  sm: "8px"
  md: "12px"
  lg: "16px"
  xl: "24px"
components:
  button-primary:
    backgroundColor: "{colors.accent-amber}"
    textColor: "{colors.accent-on-amber}"
    rounded: "{rounded.md}"
    height: "48px"
    padding: "0px 16px"
  button-install-safe:
    backgroundColor: "{colors.accent-jade}"
    textColor: "{colors.accent-on-amber}"
    rounded: "{rounded.lg}"
    height: "50px"
    padding: "0px 16px"
  button-outlined:
    backgroundColor: "{colors.surface-shell}"
    textColor: "{colors.text-primary}"
    rounded: "{rounded.md}"
    height: "48px"
    padding: "0px 14px"
  chip-provenance:
    backgroundColor: "{colors.surface-container}"
    textColor: "{colors.accent-jade}"
    rounded: "{rounded.xs}"
    padding: "2px 6px"
  nav-dock:
    backgroundColor: "{colors.surface-shell}"
    textColor: "{colors.text-primary}"
    height: "58px"
---

# Design System: MLSkinManager

## Overview

**Creative North Star: "The Pre-Match Collector Vault"**

MLSkinManager is built for dim-room, pre-match Android phone operation right before launching Mobile Legends. Instead of loud neon gaming HUD frames or stacked card-inside-card boxes, it presents every skin script and local recipe as an inspected asset manifest: edge-to-edge hairline-divided rows anchored by bundled hero portraits and explicit layer provenance tags (`ART`, `SFX`, `UI DILEWATI`).

Depth comes from warm mineral plum-obsidian tonal steps (`#0E0C14` → `#171421` → `#1F1B2D` → `#29233B`) rather than drop shadows on list items. Color carries operational truth: bronze-amber drives primary acquisition and selection, mint-jade certifies verified local MLBB assets and protected UI state, soft violet marks SFile cloud and beta metadata, and coral is reserved strictly for destructive restore or error actions.

**Key Characteristics:**
- Warm mineral plum-obsidian tonal hierarchy with zero nested cards.
- Hairline-divided (`1dp`) edge-to-edge manifest rows led by `44dp` hero avatars.
- Persistent `VaultTopBar` exposing live `Root` / `Shizuku` readiness and 1-tap MLBB launch.
- Dual-mode segmented acquisition switch (`Download SFile` vs `Buat Otomatis`) in the primary workspace.
- Inline `AssetLayerProvenanceRow` (`ART`, `SFX`, `UI DILEWATI`) on queued, local, and installed records.

## Colors

A warm mineral plum-slate dark scheme with four functional semantic accents and tinted mineral-ash secondary text.

### Primary
- **Bronze Foil Amber** (`{colors.accent-amber}`): Primary CTAs (`Pilih File ZIP`, `Pindai MLBB`, `Simpan Path`), active segmented mode fill, active bottom dock indicator, and `ART` bundle counts.
- **Deep Amber Ink** (`{colors.accent-on-amber}`): High-contrast label and icon ink over `{colors.accent-amber}` and `{colors.accent-jade}` filled buttons.

### Secondary
- **Vault Violet** (`{colors.accent-violet}`): Cloud/archive provenance tags, ZIP hash inspection accents, `SFX` audio bundle pills, and `BETA` build markers.

### Tertiary
- **Verified Mint Jade** (`{colors.accent-jade}`): Confirmed Root/Shizuku readiness, 100% hash-matched local MLBB recipes, active `UI DILEWATI` icon-atlas protection, and final batch install execution.
- **Destructive Coral** (`{colors.accent-coral}`): Restore/uninstall actions, failed access states, and unskipped `UI` warning pills.

### Neutral
- **Mineral Obsidian Canvas** (`{colors.bg-canvas}`): Base scroll field behind manifest rows.
- **Slate-Plum Shell** (`{colors.surface-shell}`): Top app shell (`VaultTopBar`), action workbench bands, grouped preference bands, and bottom navigation dock.
- **Tonal Container** (`{colors.surface-container}`): Search inputs, safety toggle banner, and expanded file-manifest drawers.
- **High Tonal Container** (`{colors.surface-container-high}`): Unchecked switch tracks and elevated interactive states.
- **Structural Hairline** (`{colors.border-hairline}`): `1dp` horizontal dividers separating shell bands and manifest rows.
- **Warm Ivory** (`{colors.text-primary}`): Primary titles, filenames, and active labels.
- **Tinted Mineral Ash** (`{colors.text-secondary}`): Supporting metadata, timestamps, and inactive navigation labels (maintaining ≥4.8:1 contrast on canvas and shell).

### Named Rules
**The Provenance Color Rule.** Mint-jade (`{colors.accent-jade}`) is reserved exclusively for verified safety states (ready privileged access, local MLBB hash match, active backup, or protected UI atlas); never spend it on decorative badges.
**The Tinted Ash Rule.** Secondary copy always uses plum-tinted mineral ash (`{colors.text-secondary}`), never neutral achromatic gray.

## Typography

**Display & UI Font:** Inter (`R.font.inter_regular`, `inter_medium`, `inter_semibold`, `inter_bold`) with Android system Roboto fallback.

**Character:** Compact, tabular-friendly, high-x-height UI grotesk tuned for narrow portrait screens where long hyphenated skin filenames and byte counts must remain legible without mid-word wrapping.

### Hierarchy
- **Display** (Bold 700, 26sp, 32sp line-height): Reserved for rare standalone hero figures.
- **Headline** (Bold 700, 18sp–22sp, 24sp–28sp line-height): Modal headlines and major empty-state anchors.
- **Title** (Bold/SemiBold 600–700, 13sp–16sp, 18sp–22sp line-height): `VaultTopBar` title (`16sp`), section headers (`14sp`), and manifest row titles (`13sp`–`13.5sp`).
- **Body** (Regular 400, 11.5sp–13.5sp, 16sp–19sp line-height): Operational descriptions, helper text, and status messages.
- **Label** (Medium/SemiBold 500–600, 10.5sp–12.5sp, 14sp–16sp line-height): Button labels (`12.5sp`), provenance pills (`10.5sp`), and bottom dock captions (`10.5sp`).

### Named Rules
**The Rank-By-Weight Rule.** Row hierarchy comes from weight (`SemiBold` title over `Normal`/`Medium` metadata) and tonal contrast rather than oversized display headings that wrap awkwardly on compact phones.

## Layout

- **Portrait Mobile Shell:** Edge-to-edge layout (`enableEdgeToEdge()`) bounded by a top `VaultTopBar` (respecting `WindowInsets.statusBars`), a full-bleed scrollable workspace (`LazyColumn` with `96dp` bottom clearance), and an edge-to-edge bottom Material 3 dock (`58dp` + `navigationBarsPadding()`).
- **Hairline Manifest Rhythm:** Lists of scripts, recipes, downloads, queued ZIPs, and installed skins render as full-width rows (`16dp` horizontal padding, `11dp`–`12dp` vertical padding) divided by `1dp` `{colors.border-hairline}` rules rather than spaced floating cards.
- **Heading Rhythm:** `VaultSectionHeader` places `14dp` space above and `6dp` below so headings bind tightly to the band they govern.
- **Touch Targets:** Interactive icon buttons, mode tabs, and primary actions maintain `44dp`–`48dp` hit zones.

## Elevation & Depth

Tonal layering carries hierarchy at rest (`#0E0C14` canvas under `#171421` shell bands and `#1F1B2D` containers), bounded by crisp `1dp` `{colors.border-hairline}` rules. Translucent Haze backdrop blur (`20dp` radius, `0.88` tint alpha) is used strictly on the persistent bottom dock and top floating `GlassSnackbar` / modal dialogs so scrolling rows softly recede beneath chrome.

### Named Rules
**The Flat-Row Rule.** Scrollable manifest rows are completely flat (`0dp` shadow) and never nest cards inside cards.

## Shapes

- **Provenance & Beta Stamps:** Tight `6dp` corners (`{rounded.xs}`).
- **Buttons & Segmented Controls:** Crisp `9dp`–`12dp` corners (`{rounded.sm}`–`{rounded.lg}`), avoiding over-rounded full-pill CTAs.
- **Hero Avatars:** `12dp` rounded squares (`44dp × 44dp`) with a subtle `1dp` amber-tinted border when a hero portrait is matched.
- **Floating Notifications & Modals:** `14dp` top snackbar banner and `26dp` confirmation dialogs.

## Components

### Buttons
- **Shape:** Medium-crisp rounded rectangle (`10dp`–`12dp` radius).
- **Primary (`button-primary`):** `{colors.accent-amber}` fill, `{colors.accent-on-amber}` bold `12.5sp` text, `48dp` height.
- **Safe Install (`button-install-safe`):** `{colors.accent-jade}` fill, `{colors.accent-on-amber}` bold text, `50dp` height for committing batch installs; tonal jade (`18%` alpha) for single-row `Pasang` actions.
- **Secondary (`button-outlined`):** Transparent / `{colors.surface-shell}` fill with `1dp` `{colors.border-hairline}` stroke (or `50%` `{colors.accent-coral}` stroke for `Restore`).

### Chips & Provenance Pills
- **Style:** Tinted `14%` alpha background of the semantic hue with `0.75dp` `32%` alpha border, `6dp` radius, `10.5sp` SemiBold text (`ART`, `SFX`, `UI DILEWATI`, `MURNI LOKAL`, `BACKUP AMAN`).

### Containers & Manifest Rows
- **Workbench & Preference Bands:** Full-width `{colors.surface-shell}` bands framed top and bottom by `1dp` `{colors.border-hairline}`.
- **Manifest Rows:** Full-width `{colors.bg-canvas}` rows leading with a `44dp` `HeroAvatar`, central title + provenance stack, and trailing `48dp` icon/button actions.

### Inputs / Fields
- **Search Bar:** `42dp` height, `10dp`–`20dp` radius, `{colors.surface-container}` or `{colors.bg-canvas}` fill, `1dp` `{colors.border-hairline}` shifting to `60%` `{colors.accent-amber}` when active.

### Navigation
- **Bottom Dock (`GlassBottomNavBar`):** Full-width translucent `{colors.surface-shell}` bar (`58dp` inner height + `navigationBarsPadding()`) topped by a `1dp` `{colors.border-hairline}` rule. Four destinations (`Sumber`, `Pasang`, `Koleksi`, `Setelan`), active item highlighted by a `54dp × 28dp` pill (`18%` `{colors.accent-amber}`) and `10.5sp` SemiBold label.
- **Dual-Mode Switch (`AcquisitionModeSwitch`):** `44dp` segmented control inside `VaultTopBar` toggling between `Download SFile` and `Buat Otomatis`.

### Asset-Layer Provenance Strip (`AssetLayerProvenanceRow`)
Signature inline diagnostic strip inspecting every ZIP or local recipe and stamping `ART <n>`, `SFX <n>`, and `UI DILEWATI (<n>)` so users see immediately whether a script touches shared hero icon atlases before installing.

## Do's and Don'ts

### Do:
- **Do** lead every hero skin, download, queued ZIP, local recipe, and installed record row with `HeroAvatar` (`44dp`).
- **Do** separate list items and preference groups with `1dp` `{colors.border-hairline}` dividers on flat tonal bands.
- **Do** surface `AssetLayerProvenanceRow` and respect `skipUiFolder` protection whenever displaying or installing asset packages.
- **Do** keep transient notifications (`GlassSnackbar` and catalog status pills) anchored at `Alignment.TopCenter` below `statusBarsPadding()` so bottom navigation stays unobstructed.

### Don't:
- **Don't** wrap individual list rows in spaced rounded cards or nest cards inside parent containers.
- **Don't** place kickers or uppercase eyebrow labels above section headings; let `VaultSectionHeader` and `VaultTopBar` titles stand on their own.
- **Don't** use untinted gray text on plum-obsidian surfaces; use `{colors.text-secondary}`.
- **Don't** allow pre-release/beta builds (`-beta`, `prerelease: true`) to trigger update prompts on stable client installations.
