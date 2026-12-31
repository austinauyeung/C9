# Grid Cursor

[User Guide](../../README.md#user-guide) · [Standard Cursor](./standard-cursor.md) · [Scrolling and Zoom](./gestures.md)

Hold `#` to show the grid. Each number selects one ninth of the current grid. The last number taps the center of the selected cell.

## Try a Tap

With the default three levels, press `3`, then `7`, then `5`.

1. `3` selects the top-right ninth of the screen.
2. `7` selects the bottom-left ninth of that area.
3. `5` taps the center of the smaller grid.

To tap the center of any cell, select it and press `5` for each remaining level. For example, `9`, `5`, `5` taps the center of the bottom-right cell. See the [grid demo](../../README.md#grid-cursor).

## Controls

| Action | Buttons |
| --- | --- |
| Activate or deactivate | Hold `#`. |
| Select a cell | Press and release `1`–`9`. The final selection sends a tap. |
| Reset to the full grid | Press `#` briefly or use the `Reset Grid` shortcut. |
| Tap or double tap | Press D-pad center or Enter once or twice. |
| Long press | Hold D-pad center or Enter. |
| Scroll | Use a D-pad direction. [Scroll Button Behavior](./gestures.md#scroll-options) determines what holding the key does. |
| Zoom out or in | Press `*` to zoom out or `0` to zoom in. Hold to repeat. |

### Target a Cell Without Advancing

Hold a number to start a gesture at the center of that cell. Release the gesture key first, then the number. The grid stays at the same level without sending an extra tap.

For example, to scroll a list on the right, hold `6`, press and release D-pad down, then release `6`. With [Swipe on release](./gestures.md#swipe-on-release), you can hold the direction to adjust the distance.

Without a held number, D-pad and zoom gestures start at the **center of the screen**, even in a smaller grid.

## Grid Settings

Open `C9 > Grid Cursor`. For remapping and button mappers, see [Activation Keys and Shortcuts](./README.md#activation-keys-and-shortcuts).

| Setting | Description |
| --- | --- |
| Grid Levels | Two presses give 81 possible tap points, three give 729, and four give 6,561. Use fewer levels for larger targets. |
| Persistent Overlay | On by default. After a successful final tap, C9 returns to the full grid. Turn it off to dismiss the grid instead. |

## Show Cursor Instead of Numbers

Enable `C9 > Grid Cursor > Show Cursor Instead of Numbers` to replace the cell numbers with a single pointer. The number keys work the same way.

- The pointer slides to the center of each new grid.
- Press the final number to see the exact tap point. The pointer snaps there immediately, even mid-slide. Release to tap. A quick press still shows the location briefly.
- The pointer uses the standard cursor's size, appearance, and [custom icon](./standard-cursor.md#custom-cursor-icons).

Turning this off restores your previous `Hide Numbers` choice. To hide both numbers and the pointer, leave this off and enable `Hide Numbers`.

## Appearance

| Setting | Description |
| --- | --- |
| Background Color | Tint the screen behind the grid. |
| Keep Current Grid Transparent | Leave the selected area clear and tint only the area outside it. |
| Lines Color and Line Width | Adjust the border and the lines between cells. |
| Grid Lines | `Show` draws the internal lines at every level. `Final` draws them only at the last level. `Hide` leaves just the border. |
| Numbers Color and Numbers Font Size | Adjust the labels when numbers are visible. |

Grid colors use `AARRGGBB`. The first two digits set opacity, from `00` (transparent) to `FF` (opaque). For example, `80FFFFFF` is translucent white.
