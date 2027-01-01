# StudioLite — Design & Architecture Documentation

StudioLite is a lightweight, data-saving Android browser crafted specifically for **Google AI Studio** on mobile connections. Its visual system follows **Apple iOS latest Human Interface Guidelines**: grouped inset cards, crisp hairline dividers, SF-style `Inter` typography paired with `JetBrains Mono` for byte metrics, vibrant system blue/emerald accents, pill controls, and OLED true-black dark mode.

---

## Core Features

### 1. Dedicated Google AI Studio Browser (`Browse` tab)
- Full-bleed hardware-accelerated Android `WebView` defaulting to `https://aistudio.google.com/`.
- Compact Safari-inspired top toolbar featuring Back, Forward, HTTPS Lock + host pill with a live green **Saved Data Badge** (tap to jump to Traffic), instant **Dark Mode Toggle** (moon/sun icon), and Reload/Stop button.
- Subtle `2.dp` animated loading progress hairline across the bottom edge of the toolbar.
- Quick-launch **AI Studio Shortcuts** sheet (Studio Home, Prompts, Build, API Keys, Gemini Docs) accessible from the address pill long-action / shortcut chip.
- OAuth-safe passthrough: Google Sign-In (`accounts.google.com`), OAuth endpoints, POST requests, and live Gemini streaming RPCs bypass custom proxy interception so authentication and generation always work reliably.
- Resilient offline/error overlay displaying a custom shield illustration and one-tap retry.
- Zero-permission **File Upload Support** via Android's Storage Access Framework (`OpenDocument` / `OpenMultipleDocuments`), supporting single and multi-file reference uploads (PDFs, images, code, text, audio, video) with MIME filtering and safe callback cancellation.
- Low-light page adaptation injecting `color-scheme: dark` and gentle contrast dimming when Dark Mode is enabled (alongside `FORCE_DARK_ON` on supported Android versions).

### 2. Real-Time Traffic Compression & Optimization Engine
Implemented via `WebViewClient.shouldInterceptRequest` backed by a tuned `OkHttpClient` with a **50 MB disk HTTP cache** and explicit gzip header inspection:
- **Gzip Wire Compression**: Requests static assets (`.js`, `.css`, `.svg`, `.json`, `.woff2`, fonts, images) with `Accept-Encoding: gzip`, comparing true compressed wire bytes (`rawEncodedBytes`) against uncompressed payload bytes (`deliveredBytes`).
- **Disk Cache Acceleration**: Caches immutable static bundles locally. Repeat loads consume **0 bytes** of mobile data and appear as `CACHED` hits.
- **Ad, Analytics & Tracker Blocker**: Blocks known ad networks, telemetry beacons, Google Tag Manager, analytics scripts, YouTube embeds, and heavy trackers using an instant empty response. Blocked entries record category (`Ad`, `Tracker`, `Heavy Media`) and an estimated avoided payload size clearly marked as `est.`.
- **Ultra Saver Mode**: Additionally blocks heavy video payloads (`.mp4`, `.webm`, `.m3u8`), non-essential third-party webfonts, and injects DOM optimizations (disabling video autoplay, enabling native `loading="lazy"`, reducing heavy CSS transitions).
- **Custom Domain Rules**: Users can whitelist (`ALLOW`) or block (`BLOCK`) specific hosts, persisted in Room.

### 3. Real-Time Data Savings Counter & Traffic Log (`Traffic` tab)
- Hero **Data Savings Gauge** (custom Compose `Canvas` arc) displaying real-time bandwidth reduction percentage, Total Saved, Mobile Data Used, Cache Hits, and Blocked Requests.
- Four breakdown metric pills: **Compressed**, **Cached**, **Blocked**, and **Avg Speed** (`ms`).
- **Top Data Consumers** card with a 4-way segmented selector (`Section`, `Type`, `Host`, `Assets`):
  - Ranks where mobile data goes using animated proportional bars across AI Studio sections (*Build Preview*, *Build Apps*, *Prompts*, *Studio Home*, *API Keys*, *Docs*), resource types (`JS`, `IMG`, `FONT`, `CSS`, `VIDEO`), hosts, and heaviest individual assets.
  - Tapping a **Section / Type / Host** row filters the live Traffic Log below; tapping an **Asset** opens its inspector sheet.
  - Includes an **Unproxied API, Sign-In & Streaming** footer powered by Android `TrafficStats` UID byte deltas so POST/WebSocket/Gemini stream usage is surfaced transparently.
- Filterable & searchable live **Traffic Log** persisted in Room (`traffic_logs` table, v2 schema with `pageSection`, auto-capped at the latest 500 entries for low memory footprint):
  - Filter chips: `All`, `Compressed`, `Cached`, `Blocked`, `Direct`.
  - Tap any row to open an iOS-style **Request Inspector Sheet** showing full URL, resource type, original vs transferred bytes, saved bytes, latency, and one-tap **Block / Allow Domain** actions.
  - One-tap **Clear Log** action in the top bar.

### 4. Optimization & Preferences (`Settings` tab)
- **Data Saver Preset** iOS-style segmented control (`Off`, `Balanced`, `Ultra`).
- Grouped toggles:
  - Ad & Tracker Blocker
  - Gzip Compression & Disk Cache
  - Block Heavy Videos & Autoplay
  - Block Non-Essential Web Fonts
  - Disable App Preview (skips live Build preview `*.run.app` / `*.usercontent.goog` iframes & reloads, replacing iframes with a lightweight paused card; also accessible from the address bar Quick Bar sheet and enabled in `Ultra` mode)
  - Dark Mode (Low-Light UI + Web Dimming)
- **Storage & Counters** grouped actions showing live HTTP disk cache usage (`MB`) with **Clear HTTP Cache** and **Reset Savings Statistics**.
- **Custom Domain Rules** editor to add/remove custom `BLOCK` or `ALLOW` rules.
- **AI Studio Quick Links** card for instant navigation inside the browser.

---

## Visual System

| Token | Light Mode | Dark Mode (OLED) | Usage |
| :--- | :--- | :--- | :--- |
| Background | `#F2F2F7` | `#000000` | Grouped page canvas |
| Surface | `#FFFFFF` | `#1C1C1E` | Inset rounded cards & bars |
| Elevated Surface | `#FFFFFF` | `#2C2C2E` | Sheets, pills, active segments |
| Primary Accent | `#007AFF` | `#0A84FF` | Links, progress, active tab |
| Savings Accent | `#059669` | `#34D399` | Data saved badges & gauge |
| Cache Accent | `#0284C7` | `#38BDF8` | Disk cache hit badges |
| Blocked Accent | `#DC2626` | `#FF453A` | Blocked tracker/ad indicators |
| Hairline Border | `#D1D1D6` | `#38383A` | `0.5.dp` grouped separators |

- **Typography**: `Inter` (UI chrome & headings) + `JetBrains Mono` (URLs, byte counts, latencies).
- **Adaptive Layout**: Uses `NavigationBar` on compact phones and switches automatically to `NavigationRail` on expanded screens (tablets/foldables).
- **Accessibility**: Minimum `48.dp x 48.dp` touch targets, `contentDescription` on all controls, and `testTag` identifiers on primary interactive elements.

---

## Architecture & Module Map

```
app/src/main/java/com/example/
├── StudioLiteApplication.kt       # App-scoped DI container (Room, DataStore, OkHttp, Repository)
├── MainActivity.kt                # Edge-to-edge host, adaptive scaffold (NavigationBar/Rail)
├── data/
│   ├── local/
│   │   ├── TrafficLogEntity.kt    # Room entity for captured requests
│   │   ├── DomainRuleEntity.kt    # Room entity for custom allow/block rules
│   │   ├── StudioLiteDao.kt       # Reactive Flow DAO queries & aggregate stats
│   │   ├── StudioLiteDatabase.kt  # Room database definition
│   │   └── PreferencesStore.kt    # DataStore Preferences for mode, toggles, dark mode
│   ├── model/
│   │   └── Models.kt              # DataSaverMode, TrafficAction, TrafficSummary, AiShortcut, AppSettings
│   ├── network/
│   │   ├── FilterRules.kt         # Curated ad/tracker/heavy-media blocklist & domain matcher
│   │   └── TrafficProxyEngine.kt  # OkHttp caching/gzip proxy + byte accounting engine
│   └── repository/
│       └── StudioLiteRepository.kt# Unified data layer bridging Room, DataStore & Proxy
├── ui/
│   ├── theme/                     # Color.kt, Type.kt, Theme.kt
│   ├── components/
│   │   ├── Formatters.kt          # Byte, percentage, timestamp formatting helpers
│   │   ├── IosComponents.kt       # Reusable iOS grouped card, row, segmented control, badge
│   │   └── SavingsGauge.kt        # Animated Canvas ring gauge for data reduction
│   ├── browser/
│   │   ├── BrowserScreen.kt       # Full-bleed AI Studio WebView, top bar, shortcuts, error card
│   │   └── StudioWebViewHelper.kt # Safe WebView config, dark mode CSS & lazy-load injection
│   ├── traffic/
│   │   ├── TrafficScreen.kt       # Hero savings dashboard + searchable/filterable log list
│   │   └── LogDetailSheet.kt      # Bottom sheet inspecting a request + domain rule actions
│   ├── settings/
│   │   └── SettingsScreen.kt      # Mode selector, optimization toggles, rules, cache controls
│   └── StudioLiteViewModel.kt     # Reactive MVVM state holder using StateFlow
```
