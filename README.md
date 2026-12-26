# Color Sort Mania

A 100% offline, mobile-first color-sorting puzzle game built with HTML5 Canvas 2D, procedural Web Audio API sound effects, and a clean Android WebView wrapper prepared for Google AdMob integration.

## Game Modes & Skins (4 × 2)

1. **Classic Ball Sort**
   - *Glossy Marbles* (free): Clear glass tubes with reflections and shiny 3D marbles on a deep blue stage.
   - *Candy Pop* (300 coins or rewarded ad): Rounded candy jars and swirl candy spheres on a pastel pink-and-mint backdrop.
2. **Water Sort (Liquid Pour)**
   - *Neon Lab* (free): Test tubes with glowing neon liquids, rising bubbles, and smooth pouring streams.
   - *Fresh Juice* (300 coins or rewarded ad): Tapered juice glasses with fruity layers and wavy liquid surfaces.
3. **Mystery Sort**
   - *Royal Gems* (free): Faceted cut gemstones (unique polygon cut per color) hidden under dark `?` orbs until revealed.
   - *Galaxy Orbs* (300 coins or rewarded ad): Glowing ringed planet orbs against an animated starfield.
4. **Time Rush**
   - *Arcade Neon* (free): Synthwave sunset grid, neon-outlined tubes, countdown bar, `+3s` bonuses, and combo multipliers.
   - *Gold Rush* (300 coins or rewarded ad): Gold-rimmed tubes and coin-style balls on a warm shimmering dark backdrop.

## Configuration (`app/src/main/assets/www/config.js`)

All easy-to-change settings live in one file:
- `GAME_NAME`, `APP_VERSION`, `PRIVACY_URL`, `SAVE_KEY` (`"csm_save_v1"`)
- `ITEM_COLORS` (12 high-contrast colors + color-blind symbols + gem shapes)
- `DIFFICULTY_TABLE` (levels 1–1000 scaling from 3 colors + 2 empty tubes up to 12 colors + 2 empty tubes)
- `COIN_PRICES` (win rewards, daily reward, skin unlock, undos, extra tube, hint, skip, reveal all)
- `TIME_RUSH` (starting time scaling, bonus seconds, combo window, star thresholds)
- `AD_DEFAULTS` (`adsEnabled`, `interstitialEvery`, `interstitialMinGapSec`, `firstInterstitialLevel`)

## `window.GameBridge` Ads & Lifecycle Contract

- **Game-side integration**: `app/src/main/assets/www/bridge.js`
  - Reads `window.GameBridge.config` dynamically.
  - Installs a browser-preview mock (`createMockBridge()`) only when no native wrapper is present.
  - Calls `showBanner()` once on Home screen appearance and syncs `--ad-h` from `gamebridge:banner`.
  - Gates `showInterstitial()` strictly between levels after `NEXT`, honoring `firstInterstitialLevel`, `interstitialEvery`, and `interstitialMinGapSec`.
  - Wraps `showRewarded()` for +1 tube, +5 undos, hint, skip level, x2 win coins, skin unlock, +15s in Time Rush, Reveal All in Mystery, and x3 daily reward.
  - Hides all rewarded-ad buttons when `adsEnabled` is `false` and offers coin alternatives.
- **UI lifecycle listeners**: `app/src/main/assets/www/app.js`
  - Handles `gamebridge:back`, `gamebridge:pause`, `gamebridge:resume`, and `visibilitychange`.
- **Android wrapper host**: `app/src/main/java/com/example/MainActivity.kt`
  - Injects `window.GameBridge` backed by `@JavascriptInterface` (`NativeGameBridge`).
  - Forwards safe-area insets (`--safe-top`, `--safe-bottom`, `--safe-left`, `--safe-right`), back presses, pause/resume, and device haptics.
  - Displays placeholder native test banner/interstitial/rewarded overlays that can be swapped directly with the Google AdMob SDK when publishing.
