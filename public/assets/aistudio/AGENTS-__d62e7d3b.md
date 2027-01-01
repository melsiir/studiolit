# AGENTS.md — Folio Workspace Instructions

This file defines the engineering, UI/UX, security, and verification standards for **Folio** (`app/src/main/java/com/example`). Any AI Studio session or contributor editing this codebase must follow these rules.

---

## 1. Before You Edit

1. **Read only what you need first:** Use the cheat sheet in Section 2 instead of re-reading full theme/component files (`Color.kt`, `Theme.kt`, `FolioDesignComponents.kt`, `FolioNavigationChrome.kt`, `FolioInputs.kt`, `FolioControls.kt`, `FolioDialogAndSheetChrome.kt`) on every turn. Only open the specific file you're modifying or when checking an exact parameter signature you don't have in context. Open `metadata.json` only when changing app name/identity.
2. **Never run concurrent sessions:** Do not edit this project simultaneously across multiple AI Studio tabs/sessions; wait for a full turn and clean save/commit before starting another session.
3. **Preserve existing identity & configs:**
   - Keep `applicationId`, `namespace`, `debug.keystore*`, and signing configs untouched.
   - Keep `app_name` (`res/values/strings.xml`) synced with `name` in `metadata.json` (`Folio`).

---

## 2. Visual Design System (iOS 27 Consistency)

All screens and components must maintain a consistent, native **iOS 27-inspired** visual language across both Light and Dark themes:

1. **Use theme tokens — never hardcode hex values or raw spacing in screens:**
   - Read colors from `FolioTheme.colors` (`Color.kt` / `Theme.kt`), typography from `FolioTypography` (`Type.kt`), and spacing/radii/motion from `FolioSpacing`, `FolioRadii`, and `FolioMotion`.
   - Maintain WCAG contrast in both Light and Dark modes (use `colors.accentFill` / `colors.onAccentFill` for solid buttons, `colors.onCategory` on saturated category squares, and `colors.isDark`-aware category accents).
   - `FolioAppTheme` automatically syncs status bar and navigation bar icon appearance to `!darkTheme`. Do not override system bar icons per screen in conflicting ways.
2. **Reuse shared components (`ui/components/`):**
   - **Surfaces & Chrome:** `FolioGlassSurface`, `FolioLargeHeader`, `FolioTopBar`, `FolioFloatingTabBar`, `FolioSheetGrabber`, `FolioDialogContainer`, `GroupedCard`, `GroupedSectionHeader`, `GroupedMenuRow`, `HairlineDivider`.
   - **Inputs & Controls:** `FolioSearchField`, `FolioTextField`, `FolioSegmentedControl`, `FolioSwitch` (iOS 27 elongated pill switch), `FolioChipPill`, `FolioPillButton`, `FolioCircleIconButton`, `FolioCheckIndicator`, `Modifier.folioPressScale`.
   - **Loading & Refresh:** `FolioLoadingPill` (12-spoke `FolioActivityIndicator`) and `FolioPullToRefreshBox`.
   - **File, Selection & Crypto:** `FileListRow`, `CategoryIconSquare`, `FileVisualBadge`, `FolioFolderGlyph`, `SelectionHeaderBar`, `SelectionBulkActionDock`, `SelectionOptionsMenuButton`, `SelectionDimmedLockBox`, `StableHeightHeaderSlot`, `CloudBulkDeleteConfirmDialog`, `Modifier.twoFingerListSelect`, `Modifier.twoFingerGridSelect`, `FileCryptoDialog`.
   - **Quick Token Cheat Sheet (`FolioTheme.colors`):**
     - Surfaces/text: `canvas`, `card`, `elevatedCard`, `secondaryFill`, `tertiaryFill`, `hairline`, `cardBorder`, `textPrimary`, `textSecondary`, `textTertiary`, `frostedBar`, `glassSurface`, `glassRim`, `floatingShadow`, `selectionTint`, `systemGray`, `isDark`.
     - Accents/semantics: `accentBlue`, `accentFill`/`onAccentFill`, `onAccent`, `destructive`, `destructiveFill`/`onDestructiveFill`/`onDestructive`, `success`/`onSuccess`, `warning`/`onWarning`, `onCategory`.
     - Categories: `catImages`, `catVideos`, `catAudio`, `catDocs`, `catDownloads`, `catArchives`, `catApks`, `catVault`, `catFolder`, `catFolderBack`, `catDestructive`.
     - SVG backdrops: `svgLightBackdrop`, `svgDarkBackdrop`, `svgCheckerLight` (check `Color.kt` for any newer tokens).
3. **Avoid Material-style visual drift:**
   - Do not add Material ripple effects (`ripple`) or glossy vertical white gradient overlays onto `FolioGlassSurface`, `FolioFloatingTabBar`, or `FolioSegmentedControl`.
   - Do not use bouncy springs on segmented controls, switches, or tab indicators—use crisp, damped non-bouncy springs (`Spring.DampingRatioNoBouncy`).
   - All sliding indicators (`FolioSegmentedControl`, `FolioSwitch`, `FolioFloatingTabBar`, tab transitions) must mirror cleanly in **RTL** layouts (`LayoutDirection.Rtl`).

---

## 3. Code Structure, Modularity, & Style

1. **Architecture:** Follow MVVM (`FolioViewModel` + `StateFlow` collected with `collectAsStateWithLifecycle`), keeping domain/data/system logic separated under `core/`, `data/`, `domain/`, `system/`, and `ui/`.
2. **Minimal, DRY, Modular files:**
   - Extract reusable UI blocks into `ui/components/` and keep individual source files small and focused (under ~500 lines when practical; split new features into dedicated files).
   - Begin every new or substantially refactored file with a concise top comment explaining what the file or feature does.
3. **Strings & Resources:**
   - Place all user-facing strings in `app/src/main/res/values/strings.xml` using descriptive `snake_case` resource names rather than hardcoding copy in Composables.
   - Update root `Design.md` once per **completed feature or major UX flow** (skip updating it for small bug fixes, refactors, or copy tweaks).

---

## 4. Accessibility, Navigation, & Security

1. **Accessibility:**
   - Enforce a minimum **`48.dp` × `48.dp` touch target** on every interactive element (use `Modifier.minimumInteractiveComponentSize()` or keep visual sizing inside a `48.dp` wrapper).
   - Provide meaningful `contentDescription` values for all functional icons/images (`null` only when purely decorative).
   - Add `Modifier.testTag("snake_case_name")` to primary actions, inputs, and interactive cards.
   - For switch rows (such as Settings toggles), put `Modifier.toggleable(..., role = Role.Switch)` on the full row and pass `interactive = false` to `FolioSwitch` so TalkBack exposes a single unified switch node.
2. **Navigation & Unsaved State:**
   - Wire `BackHandler` on secondary overlays/sub-screens/dialogs and guard editors against accidental back-dismissal when unsaved changes exist.
   - Support adaptive layouts (`Compact`, `Medium`, `Expanded`) without fixed pixel screen assumptions.
3. **Security & Data Hygiene:**
   - Never hardcode API keys, credentials, or secrets in code.
   - Strictly validate and canonicalize all file paths, URIs, archive entries (Zip-Slip protection), and Wi-Fi transfer/HTTP inputs.
   - Never substitute mock/fake data for real device storage, vault encryption, or file operations.

---

## 5. Testing & Verification Workflow

## Testing & Verification
- Run `./gradlew :app:testDebugUnitTest` after code changes that affect behavior, data, security, or UI logic.
- Run `compile_applet` (or Gradle debug assembly) to verify compilation. Run Android Lint (`./gradlew lintDebug` / `lintRelease`) when changing manifests, permissions, resources, or SDK usage.
- Add targeted unit/Robolectric tests for new security checks, parsing/validation rules, and regression fixes (without requiring an emulator or `adb`).
- Never claim a fix works, is secure, or is fully optimized solely because compilation passes. Explicitly state what was tested, what was skipped, and what requires physical-device verification.
- Report exact verified test/lint/compile results and explicitly note when physical-device testing was not performed.
