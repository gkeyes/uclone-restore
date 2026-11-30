# UClone Restore · Toolbox-inspired UI, 0.4.1

The main App remains native Compose/Material 3. The Launcher module keeps its own v2 Android Views theme. This refresh is based on `0.4` (`f0fdb4bb7696cd867f0f75b6d6ea2892a0e1d0cd`). It does not change the Root scripts, restore plans, desktop request protocol, or workspace formats.

## 1. Main App tokens

| Role | Light | Dark |
|---|---|---|
| Page | `#F2F2F7` | `#000000` |
| Grouped card | `#FFFFFF` | `#1C1C1E` |
| Raised sheet | `#FCFCFF` | `#242428` |
| Primary action | `#0064D2` with white label | `#0A84FF` with dark label |
| Secondary label | `#606069` | `#B0B0BA` |
| Sheet scrim | 19% black | 42% black |

A 4dp spacing grid: 4/8/12/16/24/32dp, 16dp page gutter, at least 48dp touch targets. Grouped cards use 26dp corners, controls 12dp and buttons a capsule. Use 34sp bold for the expanded title, 17sp semi-bold for the collapsed title, 22sp for a detail title, 17sp for body, and 15sp for secondary description. Numeric text uses tabular figures. Semantic colors accompany text, not replace it.

Appearance choices (system/light/dark and reduce transparency) are saved independently of task settings. They never refresh or modify the workspace, and apply without pressing the save button for operation settings.

## 2. Floating controls and materials

- **Content and chrome:** Body, lists and history use solid grouped surfaces. The compact navigation records the scrolling content as a separate layer and draws chrome above it. Apply vibrancy, light blur, edge refraction and rim highlights only to floating chrome. A stable reading layer behind the navigation content keeps icons and text readable over moving labels. The selected 56dp lens can be tapped or dragged between five tabs inside the 64dp capsule.
- **Compatibility:** Build with JDK 21, Gradle 9.9.2, AGP 9.5.2 built-in Kotlin, Kotlin Compose/Parcelize compiler plugins 2.4.21, Compose BOM 2026.11.01 and compile SDK 37.1. Use Toolbox's Backdrop 2.0.1 and Shapes 1.2.1 without importing its entire `core-ui`. Keep min SDK 29, target SDK 36, and Java 17 bytecode. On API 29–32, without GPU support, or with reduce transparency enabled, display the same navigation geometry with a solid surface. Keep the 600 / 840 dp boundaries for side navigation.
- **Confirmation:** The native sheet is inset 12dp with 34dp corners. It keeps an opaque reading surface and never captures another window for decoration. Safe-area and keyboard insets apply outside the sheet surface; long bodies scroll without hijacking the header drag. Scrim/back/dismiss behavior and destructive text semantics stay intact. Font scale determines whether pairs of actions stack. UI animations never block task submission or completion.

References: [ToolBox theme](https://github.com/gkeyes/ToolBox-Android/blob/91a1c72ef3a3b2b50992f6fcd017a17b9a95c64b/core-ui/src/main/java/io/toolbox/core/ui/theme/ToolBoxTheme.kt), [optical roles](https://github.com/gkeyes/ToolBox-Android/blob/91a1c72ef3a3b2b50992f6fcd017a17b9a95c64b/core-ui/src/main/java/io/toolbox/core/ui/component/ToolBoxGlass.kt), [drag lens](https://github.com/gkeyes/ToolBox-Android/blob/91a1c72ef3a3b2b50992f6fcd017a17b9a95c64b/core-ui/src/main/java/io/toolbox/core/ui/liquid/LiquidBottomTabs.kt), and [Backdrop (Apache-2.0)](https://github.com/Kyant0/AndroidLiquidGlass).

## 3. Operation language

- Keep Root, availability of App data, and installed-user state separate. Diagnostics is an explicit entry and not a hidden tap on a decorative user diagram. The available shortcut depends on the authoritative `MAIN` / `CLONE` / `UNKNOWN` result, never an optimistic read of the page.
- Before writing App data, state the source, actual target, task checkpoint, and failure boundary. In a sync return, first show the clone-side write, then the fixed MAIN restore. No-sync plans do not write the clone App data; the UI makes no new promises about process control in the old 0.4 runtime.
- Do not equate “rolled back” with “all sides reverted”. A recorded clone-side sync can survive a successful main-side rollback. Old records without evidence of the clone outcome ask the user to inspect the run; the current preference is not evidence of a past plan. Progress and final messages use the original task/reporting channel; file completion and permission warnings remain distinct.

## 4. Acceptance boundary

The fixed-signed CI run validates build, lint, unit tests and minified Compose contracts. Real HyperOS glass, frame time, system gesture navigation, large fonts, TalkBack, and Root behavior are not accepted solely from Chromium, emulator, or static code. Until tested on the exact artifact, the preview remains `CODE_READY_DEVICE_UNVERIFIED`.
