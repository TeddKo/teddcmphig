# Changelog

## 0.2.4

### Fixes

- iPhone Duo vertical bar: buttons in the vertical strip respond on the first tap right after a screen appears. Root-layer content now re-renders whenever its bar recomposes, so state such as an anchored menu's `expanded` is never stale.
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
