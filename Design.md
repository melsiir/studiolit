# StudioLite — Design & Architecture Documentation

StudioLite is a lightweight, data-saving Android browser crafted specifically for **Google AI Studio** on mobile connections. Its visual system follows **Apple iOS latest Human Interface Guidelines**: grouped inset cards, crisp hairline dividers, SF-style `Inter` typography paired with `JetBrains Mono` for byte metrics, vibrant system blue/emerald accents, pill controls, and a soft charcoal dark mode.

---

## Core Features

### 1. Dedicated Google AI Studio Browser (`Browse` view)
- Full-bleed edge-to-edge hardware-accelerated Android `WebView` defaulting to `https://aistudio.google.com/` (~90%+ viewport height).
- **Docked Safari Bottom Capsule** (`SafariBottomBar`): replaces separate top and bottom chrome on phones with one fixed-height rounded capsule docked cleanly below the WebView above the system gesture bar (so it never overlaps AI Studio's bottom toolbar). Includes Back, Privacy Shield button (opens **Traffic & Savings**), host pill (opens the **Page Menu** sheet), animated green `↓saved` badge, and Reload/Stop.
- **Scroll-to-Collapse & Instant IME Auto-Hide**: scrolling down smoothly scales the capsule on the GPU without resizing the WebView mid-scroll; tapping it restores the full bar. Root `imePadding()` resizes the WebView smoothly with the keyboard while hiding the capsule immediately with zero fighting height animations.
- Subtle `2.dp` animated loading progress hairline directly under the status bar.
- **Safari-Style Page Menu Sheet**: tapping the host pill opens a scrollable bottom sheet with 4 quick tiles (Back, Forward, Dark/Light Mode, Reload), Data Saver segmented selector (`Off` / `Balanced` / `Ultra`), Privacy & Traffic Report row, Disable App Preview toggle, Optimization Settings row, AI Studio Shortcuts, Clear WebView Cache & Reload, Open in System Browser, and selectable/copyable **Page Diagnostics** (`Chrome` version, rendered text length, document height, iframe count, and console errors).
- OAuth-safe passthrough: Google Sign-In (`accounts.google.com`), OAuth endpoints, POST requests, and live Gemini streaming RPCs bypass custom proxy interception so authentication and generation always work reliably.
- Resilient offline/error overlay displaying a custom shield illustration and one-tap retry, `onPause`/`onResume` surface repaint recovery when returning from other apps, and `onRenderProcessGone` crash recovery.
- Zero-permission **File Upload Support** via Android's Storage Access Framework (`OpenDocument` / `OpenMultipleDocuments`), supporting single and multi-file reference uploads (PDFs, images, code, text, audio, video) with MIME filtering and safe callback cancellation.
- **Microphone Permission Support** (`RECORD_AUDIO`, optional hardware feature): handles runtime permission prompts when Google AI Studio (`https://*.google.com`) requests audio capture, granting only `RESOURCE_AUDIO_CAPTURE` and denying untrusted origins.
- Theme-aware WebView surface backing with `FORCE_DARK_ON` support and DOM optimization scripts injected only when active data-saver toggles require them.

### 2. Real-Time Traffic Compression & Optimization Engine
Implemented via `WebViewClient.shouldInterceptRequest` backed by a tuned `OkHttpClient` (`maxRequests = 96`, `maxRequestsPerHost = 24`, `ConnectionPool(16, 5m)`, **50 MB disk HTTP cache**) and explicit gzip header inspection:
- **Native Chromium Script Passthrough**: JavaScript (`.js`, `.mjs`, `/_/js/`, `Sec-Fetch-Dest: script`), Web Workers, and WASM bypass OkHttp (after ad/tracker/App Preview blocking still runs) so Chromium uses native **Brotli (`br`)**, **HTTP/3 (QUIC)**, and persistent **V8 compiled bytecode caching**.
- **Gzip Wire Compression**: Requests cacheable static assets (`.css`, `.svg`, `.woff2`, fonts, images) via OkHttp, comparing true compressed wire bytes (`rawEncodedBytes`) against uncompressed payload bytes (`deliveredBytes`).
- **Disk Cache Acceleration**: Caches immutable static assets locally. Repeat loads consume **0 bytes** of mobile data and appear as `CACHED` hits.
- **Ad, Analytics & Tracker Blocker**: Blocks known ad networks, telemetry beacons, Google Tag Manager, analytics scripts, YouTube embeds, and heavy trackers using an instant empty response. Blocked entries record category (`Ad`, `Tracker`, `Heavy Media`) and an estimated avoided payload size clearly marked as `est.`.
- **Ultra Saver Mode**: Additionally blocks heavy video payloads (`.mp4`, `.webm`, `.m3u8`), non-essential third-party webfonts, disables video autoplay, and enables native `loading="lazy"` while keeping webpage CSS transitions intact.
- **Custom Domain Rules**: Users can whitelist (`ALLOW`) or block (`BLOCK`) specific hosts, persisted in Room.

### 3. Real-Time Data Savings Counter & Traffic Log (`Traffic` overlay)
- Presented as a full-height iOS overlay sheet on phones with a sticky translucent header (`Settings` icon, `Clear Log`, and **Done** pill button) without reloading the underlying AI Studio WebView.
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

### 4. Optimization & Preferences (`Settings` overlay)
- Presented as a full-height iOS overlay sheet on phones with a sticky header and **Done** pill button, reachable from the Page Menu sheet or the Traffic screen header.
- **Data Saver Preset** iOS-style segmented control (`Off`, `Balanced`, `Ultra`).
- Grouped toggles:
  - Ad & Tracker Blocker
  - Gzip Compression & Disk Cache
  - Block Heavy Videos & Autoplay
  - Block Non-Essential Web Fonts
  - Disable App Preview (skips live Build preview `*.run.app` / `*.usercontent.goog` iframes & reloads, replacing iframes with a lightweight paused card; also accessible from the address bar Quick Bar sheet and enabled in `Ultra` mode)
  - Dark Mode (Low-Light UI + Web Dimming)
  - Show Saved Data in URL Bar (toggle to hide/show the live `↓saved` badge and collapsed indicator dot in the Safari bottom capsule)
- **Storage & Counters** grouped actions showing live HTTP disk cache usage (`MB`) with **Clear HTTP Cache** and **Reset Savings Statistics**.
- **Custom Domain Rules** editor to add/remove custom `BLOCK` or `ALLOW` rules.
- **AI Studio Quick Links** card for instant navigation inside the browser.

---

## Visual System

| Token | Light Mode | Dark Mode (Charcoal) | Usage |
| :--- | :--- | :--- | :--- |
| Background | `#F2F2F7` | `#1C1D20` | Grouped page canvas |
| Surface | `#FFFFFF` | `#26272B` | Inset rounded cards & bars |
| Elevated Surface | `#FFFFFF` | `#32343A` | Sheets, pills, active segments |
| Primary Accent | `#007AFF` | `#0A84FF` | Links, progress, active tab |
| Savings Accent | `#059669` | `#34D399` | Data saved badges & gauge |
| Cache Accent | `#0284C7` | `#38BDF8` | Disk cache hit badges |
| Blocked Accent | `#DC2626` | `#FF453A` | Blocked tracker/ad indicators |
| Hairline Border | `#D1D1D6` | `#43454C` | `0.5.dp` grouped separators |

- **Typography**: `Inter` (UI chrome & headings) + `JetBrains Mono` (URLs, byte counts, latencies).
- **Adaptive Layout**: Full-bleed edge-to-edge browser with a single floating `SafariBottomBar` and overlay `Done` headers on compact phones (`< 600.dp`); switches automatically to a side `NavigationRail` on expanded screens (tablets/foldables).
- **Accessibility**: Minimum `48.dp x 48.dp` touch targets, `contentDescription` on all controls, and `testTag` identifiers on primary interactive elements.

---

## Architecture & Module Map

```
app/src/main/java/com/example/
├── StudioLiteApplication.kt       # App-scoped DI container (Room, DataStore, OkHttp, Repository)
├── MainActivity.kt                # Edge-to-edge host, phone overlays / tablet NavigationRail
├── data/
│   ├── local/
│   │   ├── TrafficLogEntity.kt    # Room entity for captured requests
│   │   ├── DomainRuleEntity.kt    # Room entity for custom allow/block rules
│   │   ├── StudioLiteDao.kt       # Reactive Flow DAO queries & aggregate stats
│   │   ├── StudioLiteDatabase.kt  # Room database definition (v3, timestamp index + batched inserts)
│   │   └── PreferencesStore.kt    # DataStore Preferences for mode, toggles, dark mode
│   ├── model/
│   │   └── Models.kt              # DataSaverMode, TrafficAction, TrafficSummary, AiShortcut, AppSettings
│   ├── network/
│   │   ├── FilterRules.kt         # Curated ad/tracker/heavy-media/app-preview blocklist & matcher
│   │   ├── TrafficClassifier.kt   # URL section classifier & TrafficStats UID reader
│   │   └── TrafficProxyEngine.kt  # OkHttp caching/gzip proxy + redirect-safe CookieJar & byte accounting
│   └── repository/
│       └── StudioLiteRepository.kt# Unified data layer bridging Room, DataStore & Proxy
├── ui/
│   ├── theme/                     # Color.kt, Type.kt, Theme.kt
│   ├── components/
│   │   ├── Formatters.kt          # Byte, percentage, timestamp formatting helpers
│   │   ├── IosComponents.kt       # Reusable iOS overlay header, grouped card, row, segmented control, badge
│   │   └── SavingsGauge.kt        # Animated Canvas ring gauge for data reduction
│   ├── browser/
│   │   ├── BrowserScreen.kt       # Full-bleed AI Studio WebView, IME padding, Page Menu, diagnostics & error card
│   │   ├── SafariBottomBar.kt     # Docked fixed-height Safari capsule with GPU scroll-collapse
│   │   └── StudioWebViewHelper.kt # Safe WebView config, route-scoped preview observer & health diagnostics
│   ├── traffic/
│   │   ├── TrafficScreen.kt       # Hero savings dashboard + searchable/filterable log list
│   │   ├── TopConsumersCard.kt    # 4-way Section/Type/Host/Assets data consumer breakdown
│   │   ├── TrafficBreakdownCalculator.kt # Aggregator for consumer rankings
│   │   └── LogDetailSheet.kt      # Bottom sheet inspecting a request + domain rule actions
│   ├── settings/
│   │   └── SettingsScreen.kt      # Mode selector, optimization toggles, rules, cache controls
│   └── StudioLiteViewModel.kt     # Reactive MVVM state holder using StateFlow
```
