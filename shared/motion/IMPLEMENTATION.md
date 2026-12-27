<p align="center">English | <a href="IMPLEMENTATION_ZH.md">简体中文</a></p>

# Native Motion, Navigation, and Appearance

This document records the upstream visual implementations, cross-platform photo-transition contracts, and verification boundaries shared by the Android and Apple clients.

## Upstream Implementations

| Feature | Implementation and source |
| --- | --- |
| Android departure dust | Photo replacement uses the original `thanos_vertex.glsl` and `thanos_fragment.glsl` from [Nagram](https://github.com/NextAlone/Nagram/tree/b8db62a65e1e4dee34d92bff412548ef628ddb06), hosted via a TextureView/EGL bridge ported from `ThanosEffect.java`. GPU transform feedback updates particle UV, position, velocity, and lifetime across two 28-byte buffers while keeping the original equations, density scaling, random lifetime, and photo-mode parameters. |
| Apple departure dust | Photo replacement and lens-row deletion use the original `DustEffectShaders.metal`, `loki.metal`, and `loki_header.metal` from [Nagram-iOS](https://github.com/NextAlone/Nagram-iOS/tree/5b72e0fb7dcbc762568f567c823485e42d32e4d7) inside a shared iOS/iPadOS/macOS `MTKView` host that replaces Telegram's MetalEngine bridge. Compute and instanced-quad shaders stay untouched, with exact thread dispatch to avoid out-of-bounds initialization. |
| Photo close reassembly | A separate Fuyao implementation scatters the visible photo and reassembles it into a live capture of the native import card (OpenGL ES 3 instanced quads on Android; separate Metal quad pipeline on Apple). These analytic shaders never replace or modify the pinned upstream dust shaders. |
| Android liquid tabs | FuyaoUI integrates Kyant Backdrop 1.0.6 and Shapes 1.2.0 with component ports from the official [AndroidLiquidGlass catalog](https://github.com/Kyant0/AndroidLiquidGlass/tree/1.0.6/catalog/src/main/java/com/kyant/backdrop/catalog) for lens refraction, blur, and combined backdrop rendering. |
| MD3 blur and themes | FuyaoUI manages themes, colors and dock materials. The Material 3 bar and liquid tabs share Backdrop, with an independent blur setting. |
| Android settings and back navigation | [FuyaoUI](https://github.com/skyrocketingHong/FuyaoUI) uses `FuyaoNavHost`, `fuyaoPage` and `SettingsPages` to put Photos categories and shared settings on the same stack. In supported themes the tapped label moves into the child toolbar. Switching categories in place in a two-pane layout adds no entry. The detail pane uses `UnlinkedTitle` to avoid duplicate anchors. |

Telegram Desktop's Qt particle renderer (`d8594c011756265de4385408540bd9f7c787a003`) remains a reference. Both Apple platforms share the dust renderer and the separate Fuyao close renderer; the earlier coarse Canvas particle approximation and guessed color-space matching have been removed.

## Android interaction motion

Photos supplies visible anchors for full-screen photos and lens names. FuyaoUI pairs them on entry and uses the selected back effect on return. Canceling a gesture preserves the current page, list position and draft. For unsaved lens edits, only a completed back gesture opens the discard prompt.

Secondary panels, expanding settings, row movement, lens removal, the export sheet and save progress use FuyaoUI. Departing controls stop accepting input. With motion disabled, save counts remain visible and replacing or closing a photo skips particle effects.

## Photo and State Boundaries

- **Session ownership and cleanup**: Cards, Metadata, and Colors each expose a close button and keep discard prompts for dirty sessions. Closing clears only the owning private editing session without touching original photos or exported files. Replacing a photo decodes a usable preview first, then commits the swap and triggers the old image's departure; cancellation or load failure leaves the existing session and metadata drafts intact.
- **Independent SDR snapshots**: Particle effects operate on separate SDR copies so native HDR display and export pipelines are never flattened. Zoom, pan, depth presentation, and the info-card overlay are preserved, the old frame stays visible until the GPU renders its first frame, and real data mutations never block on animation completion. Reduced motion, backgrounding, view disposal, and deadlines release GPU resources immediately. On Android, replacement events route to the live UI host after activity recreation, and late metadata saves cannot resurrect a discarded draft.
- **Apple event ownership**: Departure events carry an owner, a single-use ticket, and a monotonic deadline. Close passes its capture owner explicitly; replacement selects an eligible capture. Only the active, visible photo page registers captures or consumes events. Switching root tabs cancels pending visual events synchronously so returning to a tab cannot replay an old animation, and each copy can create at most one native renderer. Multi-window interaction remains a separate device check.
- **Backdrop sampling and insets**: Each safe backdrop layer registers its own priority and bounds, sampling only the SDR ambient background and ordinary controls/lists. Metadata and color lists scroll behind the bottom bar with bottom padding so final actions stay reachable, while fixed photos, pixel summaries, and pickers remain above the bar. Insets are consumed once.

## Close-to-Placeholder Reassembly

Closing a photo creates a visual request and proceeds immediately with session cleanup while holding the source snapshot visible until the destination card is captured. The target is always the native import card belonging to the page that triggered close (Cards, Metadata, or Colors), even when a shared session owns the underlying photo.

### Destination Capture

- **Android**: Records the normal `PhotoImportCard` draw pass into a `GraphicsLayer` and captures its measured root bounds once a ready frame finishes (`busy == false`, avoiding transient loading states). The card is recorded before final draw suppression rather than captured at zero alpha or disabled. Metadata registers its visible bitmap against the stable viewport and updates bounds from layout callbacks; hardware bitmaps are copied before software composition without altering the original.
- **Apple**: Renders the live `PhotoImportForm` inside a hidden native capture host. A shared appearance modifier copies public writable traits (color scheme, locale, Dynamic Type, display scale, and macOS control activity) without replacing the full SwiftUI environment; system contrast and reduced transparency are inherited and tracked for invalidation. Diffing against an empty native `Form` locates the real section surface (insets and corners included) using Accelerate batch pixel differences and 8-connected flood filling, then crops from the full-resolution capture—fast enough to meet deadlines even in unoptimized Debug builds. Results must match the active request, attempt, appearance, and live bounds; pending captures restart on appearance change within the original deadline, while already-prepared targets invalidate. Hidden buttons retain enabled styling while guards, shortcuts, focus, hit testing, and accessibility block accidental interaction.

### Analytic Timing and Shaders

Both platforms share the same deterministic contract:

- **Timings**: `880 ms` total transition, `650 ms` target-capture deadline, `2400 ms` maximum request lifetime.
- **Grid**: starts from 3 logical-unit cells, capped at `24,000` particles.
- **Curves**:
  - Scatter peaks over `t = 0...0.22` via `cubic-bezier(0.23, 1, 0.32, 1)`.
  - Travel moves over `t = 0.22...0.90` via `cubic-bezier(0.77, 0, 0.175, 1)`, while scatter retreats as `1 - travel`.
  - Premultiplied source and target textures blend over `t = 0.35...0.88` along the same travel curve.
  - Cell size interpolates between source and target geometry, scaled by `1 - 0.55 * scatter`.
- **Precision & settle**: CPU code solves Bezier time once per frame and passes weights to the shaders. At `t = 0` the source frame is exact; from `t = 0.90` onward the target position, texture, and cell size lock in place for the final `88 ms`. Endpoint vertices map UVs directly into their rectangles to avoid floating-point cancellation error.

### Handoff and Cancellation

- Destination input and accessibility stay hidden until handoff completes. On Android, `focusProperties` sits ahead of `focusGroup` so `onEnter` blocks entry at the group boundary.
- On Android, a single draw gate switches between the source copy, active GPU view, and fixed target bridge. Once `SurfaceTexture` reports the terminal EGL timestamp, the bridge draws before GPU teardown; the live native card then records a fresh layer and verifies matching request, owner, bounds, and appearance before replacing the bridge in the same draw pass—preventing double-blended translucent pixels.
- On Apple, the finished GPU view is removed and the native card revealed in one non-animated main-actor transaction. Neither platform adds a second cross-fade.
- Keyboard dismissal height changes update the viewport instead of aborting playback. Real target relayout, cancellation, a new import, backgrounding, reduced motion, capture/renderer failure, or expiry falls back directly to the native placeholder. Navigation and import entry points cancel synchronously, and stale generations cannot disturb a newer request.

## Shared Parameters, Testing, and Licenses

- `shared/motion/tokens.json` and `scripts/generate-motion-tokens.py` define snapshot limits, reassembly parameters and Apple control timings. Both build scripts verify generated Kotlin and Swift constants. FuyaoUI owns Android control and navigation timings.
- **Automated coverage**:
  - Source-hash tests verify the unmodified upstream dust shaders.
  - Reassembly tests check `reassembly-progress.json` reference samples plus dense assertions for monotonic travel, bounded scatter, acceleration, settle speed, stationary terminal phase, grid limits, stale requests, and deadlines.
  - Apple tests verify offscreen Metal initialization, bounds, lifetime, orientation, and alpha (explicitly skipping GPU tests when no Metal device is present).
  - Android device tests verify ES 3 endpoint readback (placement, texture orientation, premultiplied alpha) and hardware-bitmap snapshots; compiling them does not execute Android GPU rendering.
  - Existing source-pixel decoding and replacement-safety regressions stay active. Automatic color readouts preserve floating-point source components; explicit color spaces convert from the same sample, clipping only 8-bit RGB/HEX.
  - `apple/scripts/test-photo-departure-integration.sh` defaults to `-Onone` and mounts the real import page, overlay, and renderer in a hidden host with stubbed sessions and manual GPU driving—reaching a terminal frame there does not replace iPhone automatic frame-delivery or visual acceptance.
- **Notices**: Particle shader licenses live in `LICENSES/`. Android navigation versions, authors, adaptations, and licenses live in `third_party/AndroidNavigation/` and are bundled into the APK. Real-device visuals, Android GPU execution, gestures, accessibility, and frame pacing remain separate device acceptance checks.
