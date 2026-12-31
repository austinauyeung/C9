# Settings and Shortcuts

[User Guide](../../README.md#user-guide) · [Installation](../../README.md#installation) · [Troubleshooting](../../README.md#troubleshooting)

This guide covers C9 v3.1.0. After enabling C9's accessibility service, open the app you want to control.

## Activation Keys and Shortcuts

Hold an activation key for 200 ms by default. Once a cursor is active, a short press has a second function.

| Action | Default key | Button mapper shortcut |
| --- | --- | --- |
| Turn the grid cursor on or off | Hold `#` | `Activate Grid Cursor` |
| Return to the full grid | Press `#` briefly | `Reset Grid` |
| Turn the standard cursor on or off | Hold `*` | `Activate Standard Cursor` |
| Switch between moving and scrolling | Press `*` briefly in the `D-pad` or `Numpad` scheme | `Toggle Cursor Scroll` |

Turn off the active cursor before switching manually. In grid mode, `*` zooms out.

- **Set Activation Key** under [Grid Cursor](./grid-cursor.md) or [Standard Cursor](./standard-cursor.md) lets you pick a different button. Use distinct keys. Overriding a reserved key disables its usual action in that mode.
- **Clear Activation Key** removes the mapping and hides the active cursor. Shortcuts and [per-app rules](./cursor-behavior.md) still work. If you use a button mapper, assign the matching activation shortcut so you can turn the cursor off.
- **Activation Duration** changes the hold time for both keys. At `0 ms`, activation is immediate. Use the shortcuts for reset and scroll toggle since a short press can no longer trigger them.

## General Settings

| Setting | Description |
| --- | --- |
| Cursor Behavior | Choose [when to show, hide, or restore a cursor](./cursor-behavior.md). |
| Rotate Buttons With Orientation | Rotate grid selections and directional controls with the screen. The switch is unavailable with the standard cursor's `TV` scheme. |
| Show Notification Icon | Indicate the active or temporarily hidden cursor. Tap the notification to open C9. |
| Common Gesture Options | Choose [gesture style and visualization](./gestures.md#common-gesture-options). |
| Scroll Options | Choose [Continuous](./gestures.md#continuous) or [Swipe on release](./gestures.md#swipe-on-release) and adjust [edge scrolling](./gestures.md#edge-scrolling). |
| Zoom Options | Change [zoom distance and duration](./gestures.md#zoom-options). |

If Android blocks notifications, select `Open notification settings`. Check that C9 and its `Active Cursor` channel are allowed.

## Developer Options

Open `C9 > Developer Options` to adjust gesture support, display size, and key handling.

| Setting | Description |
| --- | --- |
| Enable Shizuku Integration | Use Shizuku for gestures when available. See the [installation table](../../README.md#additional-installation-for-certain-android-versions). |
| Android 7 Override | Use C9 without Shizuku on Android 7 for clicks only. |
| Overlapping Gestures | Allow manual scrolls and zooms to start before the previous gesture finishes. Leave off if gestures interrupt each other. |
| Improve Non-Shizuku Gestures | Try smoother scrolling and zooming on Android 8–10. Turn off if gestures stutter. |
| Use Physical Size | Include the area occupied by navigation bars. Turn off to exclude it. |
| Disable Touchscreen | Block touch input while a cursor is active except during button presses. This can add input lag. |
| Ignore Numpad | Pass number keys, `*`, and `#` to the app, except for activation. This disables grid cell selection. |
| Allow Passthrough | Let both C9 and the app receive button presses. This may help keypad backlighting but can trigger two actions. |

## Typing With the Cursor Visible

1. Set `C9 > Standard Cursor > Control Scheme` to `D-pad`.
2. Enable `C9 > Developer Options > Ignore Numpad`.
3. Turn off `C9 > Cursor Behavior > When the keyboard opens`.

Use the D-pad to move and tap, and briefly press the activation key to switch to scrolling. Remap the activation key if you also need to type that character.

## Upgrading From v3.0.4

- **Auto-Hide Cursor Options** is now **Cursor Behavior**. C9 converts your [Allow or Deny list](./cursor-behavior.md#upgrading-from-v304) automatically. Auto-show is opt-in.
- **Continuous** remains the default. The old **Advanced Scrolling** switch is gone. Your repeat and edge settings carry over, and you can adjust them independently. Saved values between slider steps remain available.
- **Show Cursor Instead of Numbers** is off by default. Enabling it preserves your previous `Hide Numbers` choice.
- If both cursors had the same activation key, the grid keeps it. Set a different key under `C9 > Standard Cursor > Set Activation Key`.
