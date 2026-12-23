# Stundenblume (`com.syndicatian.stundenblume`)

A lightweight, 100% offline Android Accessibility Service app that blocks YouTube Shorts, Instagram Reels, and short-form mobile browser feeds (`/shorts`, `/reels`), with time-limited focus blocks, dynamic Flower ↔ Cigar icon switching, and a modular architecture built for active feature development.

## Key Modules

- **Hardened Zero-Network Layer**: `INTERNET` and `ACCESS_NETWORK_STATE` are explicitly removed via `tools:node="remove"` in `AndroidManifest.xml`. `res/xml/accessibility_service_config.xml` restricts event delivery strictly to whitelisted packages.
- **Dynamic Launcher Icon (`AppIconController.kt`)**:
  - Uses two `<activity-alias>` components (`LauncherFlowerAlias` and `LauncherCigarAlias`).
  - Displays your **Stundenblume lotus** (`ic_launcher_flower`) whenever blocking is active, and automatically switches to the **Cigar** (`ic_launcher_cigar`) whenever nothing is blocked (all toggles off, service paused, or focus timer expired).
  - **Swapping in your final Cigar image later**: Drop your final PNG at `app/src/main/res/drawable-nodpi/ic_launcher_cigar_foreground.png` (recommended `432x432` with transparent padding around the 66% center safe zone) and delete the placeholder `app/src/main/res/drawable/ic_launcher_cigar_foreground.xml`.
- **Time-Limited Blocks (`TimerPolicy.kt`)**:
  - Supports **Always On**, quick presets (`15m`, `30m`, `1h`, `2h`), and a **5m–4h custom slider** with live countdown.
- **Hidden Tinder Blocker (`HiddenTriggerDetector.kt`)**:
  - Tap the **"Stundenblume"** title at the top of the screen **7 times within 3 seconds** to unlock (or conceal) the hidden module card.
  - Enabling **Disable Tinder** immediately sends `com.tinder` to the Home screen (`BlockAction.HOME`) whenever blocking is active.
  - Customize the trigger gesture or threshold anytime in `ui/HiddenTriggerDetector.kt`.

## Building & Signing

1. Open `Stundenblume` in **Android Studio**.
2. Run unit tests:
   ```bash
   ./gradlew testDebugUnitTest
   ```
3. Generate one private release keystore (keep it backed up so friends can update over existing installs):
   ```bash
   keytool -genkey -v -keystore release-keystore.jks \
     -keyalg RSA -keysize 2048 -validity 10000 -alias stundenblume
   ```
4. Copy `keystore.properties.example` to `keystore.properties`, fill in your credentials, and build:
   ```bash
   ./gradlew assembleRelease
   ```
