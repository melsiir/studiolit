# AGENTS.md — StudioLite Workspace Instructions

This file defines the engineering, UI/UX, accessibility, security, and verification standards for **StudioLite** (`app/src/main/java/com/example`). Any AI Studio session or contributor editing this codebase should follow these rules.

---

## 1. Before You Edit

1. **Read only what you need first:** Use the cheat sheet in Section 2 instead of re-reading full theme/component files on every turn. Open only the specific file you are modifying or checking. Open `metadata.json` only when changing app identity.
2. **Avoid concurrent sessions:** Do not edit this project simultaneously across multiple AI Studio tabs/sessions; wait for a full turn and clean save before starting another session.
3. **Preserve existing identity & configs:**
   - Keep `applicationId` (`com.aistudio.studiolite.kvnqwr`), `namespace` (`com.example`), `debug.keystore*`, and signing configs in `app/build.gradle.kts` untouched.
   - Keep `app_name` (`res/values/strings.xml`) synced with `name` in `metadata.json` (`StudioLite`).
   - Do not remove `MAJOR_CAPABILITY_SERVER_SIDE_GEMINI_API` from `metadata.json`.

---

## 2. Visual Design System (Apple iOS Consistency)

All screens and components must maintain a clean, consistent **Apple iOS-inspired** visual language across both Light (`#F2F2F7` canvas) and OLED Dark (`#000000` canvas) themes:

1. **Use theme tokens — never hardcode hex values in Composables:**
   - Colors: `MaterialTheme.colorScheme` and `LocalStudioColors.current` (`Color.kt` / `Theme.kt`).
   - Typography: `StudioLiteTypography` (`InterFontFamily` for UI chrome/headings, `JetBrainsMonoFamily` for URLs, byte counts, and latencies).
   - Maintain WCAG contrast in both Light and OLED Dark modes.
   - `StudioLiteTheme` automatically syncs status bar and navigation bar icon appearance to `!darkTheme`; do not override system bar icons per screen in conflicting ways.
2. **Quick Token Cheat Sheet (`LocalStudioColors.current`):**
   - Semantics: `savingsAccent`/`savingsContainer`, `cacheAccent`/`cacheContainer`, `warningAccent`/`warningContainer`, `blockedAccent`/`blockedContainer`.
   - Chrome/text: `hairline`, `textTertiary`, `isDark`.
3. **Reuse shared components (`ui/components/`):**
   - `IosComponents.kt`: `IosSectionHeader`, `IosGroupedCard`, `IosInsetDivider`, `IosIconBadge`, `IosToggleRow`, `IosActionRow`, `IosSegmentedControl`, `StatusPill`, `MetricTile`.
   - `SavingsGauge.kt`: `SavingsGauge`.
   - `Formatters.kt`: `Formatters` (`formatBytes`, `formatCompactBytes`, `formatPercent`, `formatTime`, `displayHost`).
4. **Motion & RTL consistency:**
   - Prefer crisp, damped non-bouncy springs (`Spring.DampingRatioNoBouncy`) on controls, switches, and segmented selectors.
   - Use logical `start`/`end` padding and `Icons.AutoMirrored` icons so layouts mirror cleanly in RTL.

---

## 3. Code Structure, Modularity, & Style

1. **Architecture:** Follow MVVM (`StudioLiteViewModel` + `StateFlow` collected with `collectAsStateWithLifecycle`), keeping layers separated:
   - `data/model/`: `Models.kt` (`AppTab`, `DataSaverMode`, `TrafficAction`, `TrafficFilter`, `ConsumerTab`, `ConsumerStat`, `AppTrafficSnapshot`, `AppSettings`, `TrafficSummary`, `AiStudioShortcuts`).
   - `data/local/`: `TrafficLogEntity`, `DomainRuleEntity`, `StudioLiteDao`, `StudioLiteDatabase` (Room v2), `PreferencesStore` (DataStore).
   - `data/network/`: `FilterRules`, `TrafficProxyEngine`, `TrafficClassifier`.
   - `data/repository/`: `StudioLiteRepository`.
   - `ui/browser/`: `BrowserScreen`, `StudioWebViewHelper`.
   - `ui/traffic/`: `TrafficScreen`, `TopConsumersCard`, `TrafficBreakdownCalculator`, `LogDetailSheet`.
   - `ui/settings/`: `SettingsScreen`.
2. **Minimal, DRY, modular files:**
   - Extract reusable UI blocks into `ui/components/` and keep source files focused (ideally under ~500 lines; split new features into dedicated files).
   - Start every new or substantially refactored file with a concise top comment explaining what the file or feature does.
3. **Strings & documentation:**
   - Place user-facing copy in `app/src/main/res/values/strings.xml` using descriptive `snake_case` IDs.
   - Update root `Design.md` once per **completed feature or major UX flow** (skip it for small bug fixes, refactors, or copy tweaks).

---

## 4. Accessibility, Navigation, & Security

1. **Accessibility:**
   - Enforce a minimum **`48.dp × 48.dp` touch target** on all interactive controls (keep visual sizing inside the touch wrapper or apply `Modifier.minimumInteractiveComponentSize()` before sizing/clicking).
   - Provide meaningful `contentDescription` values for functional icons and images (`null` only when purely decorative).
   - Add `Modifier.testTag("snake_case_name")` to primary actions, inputs, and interactive cards.
   - Prefer unified row semantics on toggle/switch rows (`Modifier.toggleable(..., role = Role.Switch)`) so TalkBack reads a single control node.
2. **Navigation & adaptive layout:**
   - Wire `BackHandler` on secondary tabs/overlays so back navigates cleanly to `Browse` or pops WebView history without losing session state.
   - Keep `BrowserScreen` mounted across tab switches so viewing `Traffic` or `Settings` never reloads Google AI Studio.
   - Support adaptive layouts (`NavigationBar` on compact widths, `NavigationRail` at `>= 600.dp`) without hardcoded screen-pixel assumptions.
3. **Security & Data Hygiene (StudioLite-specific):**
   - Never hardcode API keys, credentials, or secrets.
   - Keep `android:usesCleartextTraffic="false"`, `MIXED_CONTENT_NEVER_ALLOW`, `allowFileAccess = false`, and no `addJavascriptInterface`.
   - Keep `android:allowBackup="false"` and exclude `studiolite.db` and preferences in `backup_rules.xml` and `data_extraction_rules.xml`.
   - **Cookie & redirect safety:** Use OkHttp's redirect-safe `CookieJar` (never manually attach raw `Cookie` headers on redirected requests) and skip cookies on public static CDNs.
   - **URL privacy:** Redact sensitive query parameters (`key`, `token`, `auth`, `sig`, `secret`, `session`, etc.) before persisting URLs to `traffic_logs`.
   - **Zero-permission file uploads:** Use Storage Access Framework (`OpenDocument` / `OpenMultipleDocuments`) for `WebChromeClient.onShowFileChooser` with proper callback cancellation; never add broad storage permissions (`READ_EXTERNAL_STORAGE`, `READ_MEDIA_IMAGES`, `READ_MEDIA_VIDEO`). `allowContentAccess = true` is kept strictly for reading user-picked `content://` URIs.
   - **OAuth & streaming safety:** Keep Google Sign-In/OAuth and Gemini streaming API endpoints bypassed from custom OkHttp interception.
   - **Honest telemetry:** Never mock traffic or savings counters. Clearly distinguish measured gzip/disk-cache bytes from estimated blocked payloads (`isEstimated = true` / `*`) and unproxied UID `TrafficStats` deltas.

---

## 5. Testing & Verification Workflow

- Run `compile_applet` to verify compilation after code changes.
- Run `./gradlew :app:testDebugUnitTest` after changes affecting behavior, data, security, filtering, breakdown math, or UI logic.
- Run Android Lint (`./gradlew lintDebug` / `lintRelease`) when modifying manifests, permissions, resources, or SDK usage.
- Add targeted unit/Robolectric tests for new filter rules, URL redaction, section classification, breakdown calculations, and regression fixes (no emulator or `adb` instrumented tests).
- Never claim a fix works, is secure, or is fully optimized solely because compilation passes. Report exact verified build/test/lint results and explicitly note what requires real-device verification (such as Google Sign-In, file picker flows, and real cellular savings).
