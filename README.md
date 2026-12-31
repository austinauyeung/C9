<div align="center">
<img src='./app/src/main/ic_launcher-playstore.png' alt='C9' width=100>
</div>

---

# C9: Click on 9 keys
![GitHub release (latest by date)](https://img.shields.io/github/v/release/austinauyeung/C9) ![Android Version](https://img.shields.io/badge/Android-7.0%2B-brightgreen) ![GitHub all releases](https://img.shields.io/github/downloads/austinauyeung/C9/total) ![License](https://img.shields.io/github/license/austinauyeung/C9)

<div align="center">
<img src='./docs/imgs/Screenshot_20250319_213956.png' alt='Grid cursor with nine numbered cells over the home screen' width=200>
<img src='./docs/imgs/Screenshot_20250319_214019.png' alt='Standard cursor at the center of the home screen' width=200>
</div>

C9 takes inspiration from T9 to bring touchscreen gestures to Android feature phones and Android TV devices. Use the number keys to select a point on a grid or move a pointer with the D-pad.

- 🌎 Android 7.0+ support with Shizuku where needed
- ⚡ Grid cursor with numbered cells or a pointer that shows where you'll tap
- 🖱️ Standard cursor with five control schemes and custom icons
- ⚙️ Remappable cursor activation keys and integration with button mappers
- 🔀 Taps, double taps, long presses, dragging, continuous scrolling, swipe on release, and zoom
- ✨ Per-app cursor behavior, temporary hiding while typing, clickable detection, and landscape orientation support

## Table of Contents
- [Installation](#installation)
- [User Guide](#user-guide)
- [Acknowledgments](#acknowledgments)
- [Overview](#overview)
  - [Grid Cursor](#grid-cursor)
  - [Standard Cursor](#standard-cursor)
- [Troubleshooting](#troubleshooting)
- [FAQs](#faqs)
- [License](#license)

## Installation
Download the APK from [Releases](https://github.com/austinauyeung/C9/releases).

### Option 1
Install the APK with Android's package installer. Open C9, select the `Accessibility Service` banner, and enable C9.

### Option 2
To install with ADB, replace `path/to/C9.apk` with the path to the downloaded APK.

```sh
adb install path/to/C9.apk
adb shell am start -a android.settings.ACCESSIBILITY_SETTINGS
```

Enable C9 in the accessibility settings that open. Its package name is `com.austinauyeung.nyuma.c9`.

### Additional installation for certain Android versions

| Android | When to use Shizuku |
| --- | --- |
| 7 | Use Shizuku for scrolling, zooming, long presses, and dragging. For clicks only, enable `Android 7 Override`. |
| 8–10 | If scrolling or zooming looks choppy, first try `Improve Non-Shizuku Gestures`. Try Shizuku if that doesn't help. |
| 11–12 | Try Shizuku if gestures fail, particularly on Android 11 phones or Android 12 TV devices. |
| 13+ | Normally unnecessary. |

If needed, [install and start Shizuku](https://shizuku.rikka.app/guide/setup/). Enable `C9 > Developer Options > Enable Shizuku Integration` and check the [Shizuku banner](#verifying-shizuku-authorization). On Android 7, integration is already enabled unless you selected `Android 7 Override`.

On unrooted devices, you may need to restart Shizuku after rebooting. The [thedjchi/Shizuku](https://github.com/thedjchi/Shizuku) and [thejaustin/ShizukuPlus](https://github.com/thejaustin/ShizukuPlus) forks offer automatic startup.

## User Guide

By default, hold `#` for the grid cursor or `*` for the standard cursor. Hold the same key again to turn it off. You can map both cursors, but only one can be active at a time.

| Guide | What you can do |
| --- | --- |
| [Grid Cursor](./docs/guide/grid-cursor.md) | Tap with the number keys, target a cell for a gesture, or [show a pointer instead of numbers](./docs/guide/grid-cursor.md#show-cursor-instead-of-numbers). |
| [Standard Cursor](./docs/guide/standard-cursor.md) | Choose a control scheme, drag with the D-pad, assign TV remote buttons, or [use a custom icon](./docs/guide/standard-cursor.md#custom-cursor-icons). |
| [Cursor Behavior](./docs/guide/cursor-behavior.md) | Pick a default, show a different cursor in specific apps, or hide either cursor while typing. |
| [Scrolling and Zoom](./docs/guide/gestures.md) | Adjust continuous scrolling, try [Swipe on release](./docs/guide/gestures.md#swipe-on-release), or change zoom distance. |
| [Settings and Shortcuts](./docs/guide/README.md) | Remap activation keys, use a button mapper, or find Developer Options. |

Upgrading from v3.0.4? See [what happens to your settings](./docs/guide/README.md#upgrading-from-v304).

## Acknowledgments
As the [package name](#option-2) would suggest, this application is dedicated to my late cat, [Nyuma](./docs/imgs/IMG_3226.jpg).

- Allegra and [Arlie](./docs/imgs/IMG_5199.jpg) for their support
- Everyone on the [releases](https://github.com/austinauyeung/C9/releases) page for their feature suggestions and bug reports
- `sam-club` for extensive testing
- `Dev-in-the-BM` for testing and the Shizuku suggestion
- `anonymousfliphones` for testing

## Overview
C9 normally intercepts the buttons it uses while a cursor is active. The [control scheme](./docs/guide/standard-cursor.md#control-schemes) determines which buttons move, scroll, and tap. You can also [keep the number keys available for typing](./docs/guide/README.md#typing-with-the-cursor-visible).

### Grid Cursor
<br />

<div align="center">
<img src='./docs/gifs/Screen_recording_20251023_000250.gif' alt='Selecting a target with the grid cursor' width=200>
</div>

<br />

Each press selects one of nine cells. With `n` grid levels, you can reach `9^n` tap points in `n` presses. The red dots below show the difference between two, three, and four levels. [Try a three-key tap](./docs/guide/grid-cursor.md#try-a-tap).

<br />

<div align="center">
<img src='./docs/imgs/Screenshot_20250319_003605.png' alt='Two grid levels give 81 tap points on a map' width=200>
<img src='./docs/imgs/Screenshot_20250319_003623.png' alt='Three grid levels give 729 tap points' width=200>
<img src='./docs/imgs/Screenshot_20250319_003643.png' alt='Four grid levels give 6,561 tap points' width=200>
</div>

<br />

### Standard Cursor
<br />

<div align="center">
<img src='./docs/gifs/Screen_recording_20250405_185611.gif' alt='Standard cursor hiding while typing and performing a long press and drag' width=300>
</div>

<br />

Use the standard cursor for precise movement and dragging. The demo shows [hiding the cursor while typing](./docs/guide/cursor-behavior.md#temporarily-hide) and [dragging with the keypad](./docs/guide/standard-cursor.md#gestures).

## Troubleshooting
### Verifying Shizuku authorization
Look for `Permission Granted` under **Shizuku Service** on C9's main screen. Only the third example shows both services ready.
<div align="center">
<img src='./docs/imgs/Screenshot_20250328_194724.png' alt='Only the Accessibility Service banner is visible' width=200>
<img src='./docs/imgs/Screenshot_20250328_194745.png' alt='Shizuku Service shows Permission Required' width=200>
<img src='./docs/imgs/Screenshot_20250328_194815.png' alt='Accessibility Service and Shizuku Service both show Permission Granted' width=200>
</div>

### Cursor does not deactivate
Open `Grid Cursor` or `Standard Cursor` in C9 and select `Clear Activation Key`. This removes the mapping and hides any active cursor, even one activated with a button mapper. If a cursor comes back when you reopen an app, check its [app exception](./docs/guide/cursor-behavior.md#app-exceptions) and the default behavior.

## FAQs
### Where can I make feature suggestions or report bugs?
You can use the [issues](https://github.com/austinauyeung/C9/issues) tab for both.

### What is Shizuku?
Shizuku lets C9 send gestures through Android's [InputManager](https://developer.android.com/reference/android/hardware/input/InputManager). C9 normally uses [AccessibilityService](https://developer.android.com/reference/android/accessibilityservice/AccessibilityService). See [which devices may need Shizuku](#additional-installation-for-certain-android-versions).

## License
[Apache License Version 2.0](./LICENSE)
