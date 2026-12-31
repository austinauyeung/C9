# Standard Cursor

[User Guide](../../README.md#user-guide) · [Grid Cursor](./grid-cursor.md) · [Scrolling and Zoom](./gestures.md)

Hold `*` to show the pointer. By default, the D-pad moves it, the center button taps, and `2`, `4`, `6`, and `8` scroll. Hold `*` again to turn it off.

## Control Schemes

Open `C9 > Standard Cursor > Control Scheme`. In the table, **numpad** means `2` up, `4` left, `6` right, and `8` down. **Center** also accepts Enter.

| Scheme | Move and scroll | Tap |
| --- | --- | --- |
| Standard | D-pad moves, numpad scrolls | Center or `5` |
| Swapped | Numpad moves, D-pad scrolls | Center or `5` |
| D-pad | D-pad switches between moving and scrolling | Center |
| Numpad | Numpad switches between moving and scrolling | `5` |
| TV | D-pad moves, assigned buttons scroll | Center |

**D-pad and Numpad** start in move mode. Briefly press the activation key or use `Toggle Cursor Scroll` to switch modes. The short press requires `Activation Duration` above `0 ms`. A border or [Scroll Toggle Icon](#custom-cursor-icons) indicates scroll mode.

**TV** lets you scroll with a remote that has no number keys. Under `Assign Scroll Buttons`, choose four distinct buttons. Avoid movement, activation, and tap buttons. `Reset Scroll Buttons` restores `2`, `4`, `6`, and `8`.

## Gestures

Gestures start at the tip of the arrow or the point set by `Icon Alignment`.

| Action | Buttons |
| --- | --- |
| Tap or double tap | Press the tap button for your scheme once or twice. |
| Long press and drag | Hold the tap button, move the cursor, then release the tap button to drop. |
| Scroll | Use your scheme's scroll buttons. Choose [Continuous or Swipe on release](./gestures.md#scroll-options) for held buttons. |
| Zoom out or in | Press `1` to zoom out or `3` to zoom in. Hold to repeat. |
| One-finger zoom | In apps that support it, double tap, hold the second tap, and move the cursor up or down. |

For easier dragging, use both pads. With `Standard`, hold `5` and move with the D-pad. With `Swapped`, hold D-pad center and move with the numpad. See the [drag demo](../../README.md#standard-cursor).

## Movement

For fine adjustments and quick trips across the screen, try a low `Cursor Speed` and higher `Cursor Acceleration`.

| Setting | Description |
| --- | --- |
| Cursor Speed | Sets the starting speed. |
| Cursor Acceleration | Increases speed while a direction is held. Set to `0` for a constant speed. |
| Cursor Acceleration Start | How long to hold a direction before speeding up. |
| Cursor Acceleration Duration | How long the increase takes once it starts. |
| Screen Edge Behavior | `None` stops at the edge. `Wrap` moves to the opposite side. `Scroll` starts [edge scrolling](./gestures.md#edge-scrolling) while you keep moving toward the edge. |

## Clickable Locations

Enable `Show Location Clickable` to check for clickable items when the pointer stops. Some apps don't identify all their buttons, so you can still try tapping without an indicator.

Under `Application List Type`, `Allow` checks only apps in `Select Applications`. `Deny` checks all others. To show or hide a cursor by app, use [Cursor Behavior](./cursor-behavior.md).

## Appearance

`Cursor Size` applies to the arrow and custom icons. For the arrow, `Smooth Cursor Corners` rounds the corners. Set `Cursor Color` with an RGB value such as `FFFFFF` for white. `Match Border to Body` replaces the black outline with the body color.

## Custom Cursor Icons

1. Enable `C9 > Standard Cursor > Custom Cursor Icons`.
2. Open `Cursor Icon > Set Icon` and choose a PNG, GIF, JPG/JPEG, BMP, or WebP file. C9 saves a copy inside the app.
3. Set `Icon Alignment` to `Top left` for an arrow with its tip in that corner, or `Center` for a crosshair.

| Icon | When it appears |
| --- | --- |
| Cursor Icon | The base image for the standard cursor and the [grid pointer](./grid-cursor.md#show-cursor-instead-of-numbers). |
| Location Clickable Icon | Over a detected clickable item when `Show Location Clickable` is on. |
| Scroll Toggle Icon | In scroll mode with the `D-pad` or `Numpad` scheme. Takes priority over the clickable icon. |

`Change Icon` replaces an image. `Clear Icon` removes C9's copy. Without a base icon, C9 uses the standard arrow. Without a scroll icon, it shows the screen border.

**Icon missing?** Check that you set `Cursor Icon`. The other two icons appear only in the situations above. Try a small square PNG with transparent margins cropped out. C9 accepts readable images up to 16 MiB and 16 megapixels.
