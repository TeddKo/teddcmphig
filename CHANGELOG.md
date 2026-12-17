# Changelog

## 0.3.0

### Features

- `HigGlassTint` sets how dense Liquid Glass looks, following the iOS 27 "tint strength" slider (0 clear ... 1 tinted, default 0.5). `HigGlassTint.Amount(value)` takes 0..1 and snaps to 0.05 steps; `HigGlassTint.Clear`, `Default` and `Tinted` are the 0, 0.5 and 1 presets. `Default` renders pixel-identical to 0.2.4.
- `HigTheme` defaults `glassTint` to `rememberSystemGlassTint()`: on iOS it reads the Settings slider from the same store UIKit reads (`UIViewGlassTintAmount` in the `com.apple.UIKit` domain, no public API exists) and reads it again when the app returns to the foreground (a change made while the app stays in the foreground applies on the next return); other platforms use `Default`. On iOS the default look therefore matches 0.2.4 only while the system slider is at the middle. The key is undocumented and may change in a later iOS release; reading it was checked on the iOS 27.2 simulator, not yet on a device.
- `HigTheme(glassTint = ...)` and `LocalHigGlassTint` set the strength for a whole tree; `HigTheme.glassTint` reads it.
- A `glassTint` parameter (defaults to `HigTheme.glassTint`; every component below except `Modifier.higGlass` also provides it to its subtree, buttons, `HigPullDownButton` and `HigSearchField` included, while `Modifier.higGlass` applies it to its own surface only) was added to `HigButton` (both overloads), `HigIconButton`, `HigFloatingButton`, `HigBackButton`, `HigPullDownButton`, `HigGlassContainer`, `HigScaffold`, `HigSearchField`, `HigNavigationBar`, `HigNavBarGroup`, `HigSplitView`, `HigTabBar`, `HigToolbar`, `HigAlert`, `HigConfirmationDialog`, `HigPopover`, `HigSheet` and `Modifier.higGlass`. `HigMenu` reads the strength from the surrounding tree.
- With Reduce Transparency on, glass falls back to an opaque surface that ignores the strength (known difference: iOS 27.2 still lightens the frosted glass with the slider, light 217 to 242, but the slider switches Reduce Transparency off, so the combination is short lived there).
- Overlay content (`HigOverlay`) inherits the caller's strength, so alerts, sheets and menus shown through the overlay host use the strength in effect where the overlay is declared (a menu declared inside `HigPullDownButton` follows that button).
- Strength changes the blur, tint opacity and brightness of the glass (plus the clear glass blur sigma), as an approximation of measurements on iOS 27.2: clear glass blur, per-preset brightness relative to the default, tinted glass opacity and the selected tab chip. Some elements still differ visibly from iOS. For example, the back button of a collapsed navigation bar at strength 1 is lighter and the tab bar platter base opacity differs; details are in `goldens/ios-native/glass_tint_272.md`. The brightness change keeps a white background in light mode and a black background in dark mode unchanged, so glass without a tint color over that background looks the same at every strength, as on iOS. Tinted glass (`tint` set) is the known difference: its tint opacity follows the strength, so it also changes over white, while iOS keeps it fixed. Rim, shadow and lens refraction do not change. Toggle, slider, segmented control, stepper and the scroll edge effect ignore it.

### Fixes

- Android API 23 to 32 (GL renderer): glass that was off screen when it first drew and then moved in together with its backdrop, such as a page sliding in from the side or a prefetched page pushed after a long press, now renders. Before, it stayed as the raw background with only rim and shadow, so the glass strength had no effect. The off-screen glass is rechecked only when the window draws, so an idle page with glass below the fold renders no extra frames. Glass that moved in while a page transition held rendering now renders once the hold ends; before, it stayed blank until something else redrew the window.

### Source compatibility

- `glassTint` sits in front of the trailing lambda of these functions, so a call that passed that lambda (or a later argument) as a positional argument no longer compiles. Pass it as a trailing lambda or by name: `HigButton` (content overload, `content`), `HigPullDownButton` (`menu`), `HigGlassContainer` (`content`), `HigTheme` (`content`), `HigScaffold` (`content`), `HigNavBarGroup` (`content`), `HigSplitView` (`sidebar`, `content`, `detail`), `HigTabBar` (`items`), `HigToolbar` (`content`), `HigAlert` and `HigConfirmationDialog` (`actions`), `HigPopover` (`content`) and `HigSheet` (`header`, `content`). Calls with a trailing lambda are unaffected.

### Binary compatibility

- The new `glassTint` parameter changes the JVM signature of the functions below. The previous signatures stay as `@Deprecated(level = DeprecationLevel.HIDDEN)` overloads, so 0.2.x binaries keep linking: `HigTheme`, `HigButton` (content and text overloads), `HigIconButton`, `HigFloatingButton`, `HigBackButton`, `HigPullDownButton`, `Modifier.higGlass`, `HigGlassContainer`, `HigScaffold`, `HigSearchField`, `HigNavigationBar`, `HigNavBarGroup`, `HigSplitView`, `HigTabBar`, `HigToolbar`, `HigAlert`, `HigConfirmationDialog`, `HigPopover` and `HigSheet`.
- The hidden 0.2.x `HigTheme` overload also defaults to `rememberSystemGlassTint()`, so on iOS an app built against 0.2.x follows the system slider once it runs with 0.3.0.

## 0.2.4

### Fixes

- iPhone Duo vertical bar: buttons in the vertical strip respond on the first tap right after a screen appears. Root-layer content now re-renders whenever its bar recomposes, so state such as an anchored menu's `expanded` is never stale.
- iPhone Duo outer display (folded): the first button of the vertical bar sits below the status indicator block, 174dp from the window top as measured on the Settings back button, instead of 124dp. A window whose short side is under 600dp counts as the outer display.
- `HigMenu` opened from a vertical-bar button hangs from the trigger: it aligns to the trigger's top and trailing edge, may overlap the horizontal safe-area strip that holds the trigger, and a menu taller than the room below scrolls instead of pinning to the top of the screen.

## 0.2.3

### Features

- `HigNavigationBar` adopts the iPhone Duo vertical bar. When exactly one horizontal safe-area inset is 80pt or wider (outer display, inner display in landscape), the leading back button and trailing groups stack in that edge strip below the status indicators, `HigNavBarGroup` becomes a vertical glass capsule, and the inline title aligns to the leading edge. The buttons live in a non-modal root layer so they receive touches outside the app's padded content.

## 0.2.2

### Fixes

- `HigPopover`, `HigAlert` and `HigConfirmationDialog` opened from inside a subcomposition (a `LazyColumn`/`LazyRow` item, `Scaffold`, `SubcomposeLayout`) no longer stay invisible. The open/close progress is now read inside the overlay content instead of being captured at call-site composition, so the fade and scale advance even though the scrim already blocks taps.

## 0.2.1

### Fixes

- `HigNavigationStack`: a back input during a pop animation no longer discards the earlier pop. Pressing back twice right after navigating now pops once per press instead of rewinding and leaving the page on the stack. While a pop back to the root is settling, the next back goes to the system.
- Navigation transitions now really use the baked glass layer on API 33+ (AGSL path). Lens-heavy pages (buttons, toggle, slider) no longer re-run lens shaders on every frame of the slide.
- Glass search field (`HigSearchField`) no longer leaves the placeholder and cursor visible behind typed text.

### Sample

- Settings appearance uses a System | Light | Dark segmented control. System follows the device theme; an in-app choice stays fixed.

## 0.2.0

### Highlights

- Slider, toggle and segmented control lenses were tuned against iOS 26.5 measurements (dispersion curve field, rim colors, dark theme pressed lens, shadows).
- `HigNavigationStack` can prefetch the next page off screen (`HigNavigationState.prefetch`, `Modifier.higPrefetchOnPress`), removing the first-frame cost after a tap. Prefetched pages never take focus or IME, and `LocalHigPrefetching` tells page content that it is still prefetched.
- Navigation transitions bake glass effects into an offscreen layer, and press animation state is created lazily to cut first composition cost.
- The pressed lens no longer shows an outdated source copy on API 23-32 (snapshot path), and it appears even when the source keeps changing during the hold (slider drag, fling).
- Fixed a RenderNode recursion crash on theme change and the alpha fade clipping outer shadows.

### Binary compatibility

- `GlassPresets.sliderThumb(pi)` keeps its 0.1.0 signature and a `sliderThumb(pi, dark)` overload was added.
- Default look values of the slider and toggle thumbs in `GlassPresets` changed (lens depth/amount, rim, shadow). Code that relied on the 0.1.0 numbers renders differently.
- `@ExperimentalGlassApi` signatures changed and need source updates: `Lens` (new `field`, `fieldGain`, `dispersionGain`, `edgeClamp`), `Rim` and `RimKey` (new color fields), `SpecKey`, `Modifier.glass` (new parameters) and `Modifier.glassSnapshotExcluded(except)`.
- `rememberGlassSource(base)` keeps the same signature; the source instance now survives `base` changes.
