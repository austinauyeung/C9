# Scrolling and Zoom

[User Guide](../../README.md#user-guide) · [Grid Cursor](./grid-cursor.md#controls) · [Standard Cursor](./standard-cursor.md#control-schemes)

Both cursors share these settings. Swipes and zooms start at the pointer or, in grid mode, at the screen center. [Hold a number](./grid-cursor.md#target-a-cell-without-advancing) to target a grid cell.

## Scroll Options

Open `C9 > Scroll Options > Scroll Button Behavior`. Try holding D-pad down in the grid or `8` with the standard cursor's default controls.

| Behavior | What the scroll button does |
| --- | --- |
| [Continuous](#continuous) | Swipe immediately and repeat while held. |
| [Swipe on release](#swipe-on-release) | Hold to choose the distance. Release for one swipe. |

**Where you swipe matters.** Aim at the area you want to scroll and swipe in a direction it supports. If the swipe stays inside a button or goes sideways across a clickable row in a vertical list, the app may treat it as a tap or long press.

**Natural Scrolling** reverses the swipe. By default, pressing down swipes upward to move down a page. Turn it on to swipe downward instead.

**Scroll Duration** sets the length of the gesture in milliseconds. Each mode saves its own duration. A shorter duration means a faster swipe over the same distance. C9 may speed up a very short swipe to keep it from registering as a long press. The endpoint stays the same.

## Continuous

A press uses `Scroll Duration` and `Scroll Distance`. For example, `30%` swipes up to 30% of the screen height or width. Swipes stop at the edge.

Under `Continuous Scrolling`, you can make repeated swipes faster or longer.

| Setting | Description |
| --- | --- |
| Continuous Scroll Duration | Duration at full speed. At most the initial `Scroll Duration`. |
| Continuous Scroll Distance | Distance at full speed. At least the initial `Scroll Distance`. |
| Acceleration Start | Delay before speeding up, measured from the **first repeat**. |
| Acceleration Duration | Time to reach the continuous values once acceleration starts. |

For a steady scroll, match both continuous values to the initial values. For faster repeats, try `300 ms` and `30%` initially, then `200 ms` and `50%`.

## Swipe on Release

Hold a scroll button to choose the endpoint. With [Gesture Visualization](#common-gesture-options) on, an arrow follows the endpoint and fills in at the edge. Release to send one swipe.

| Setting | Default | Description |
| --- | --- | --- |
| Minimum Swipe Distance | 3% | The distance for a quick press, measured against screen width or height. |
| Quick Press Window | 150 ms | Release within this window for the minimum distance. Hold longer to go farther. |
| Time to Screen Edge | 800 ms | Total hold time to reach the edge, including the quick press window. The maximum is 1,000 ms. |

With the defaults, a **100 ms** press gives you the short swipe. At **500 ms** the arrow is partway to the edge. At **800 ms** it reaches the edge from any starting point with enough room. Holding longer keeps it there. The same `Scroll Duration` setting applies to quick presses and full holds.

Under `Quick Press`, set the window to `0 ms` to start adjusting distance immediately. The window can't exceed `Time to Screen Edge` under `Full Hold`. Shorten the window first if you need a shorter total time.

**No arrow or swipe?** Check `Gesture Visualization` and try starting nearer the center. C9 shortens quick swipes near an edge and shows the device's minimum in pixels. If there's too little room, it skips the swipe to avoid an accidental tap.

## Edge Scrolling

Set `C9 > Standard Cursor > Screen Edge Behavior` to `Scroll`. Hold a **movement** button toward an edge to scroll. Release to stop. This works with both scroll button modes and ignores `Natural Scrolling`.

Under `C9 > Scroll Options > Edge Scrolling (Decelerated)`, increase `Edge Scroll Duration` or decrease `Edge Scroll Distance` for slower scrolling. The sliders are disabled when edge scrolling is off or `Android 7 Override` is on.

## Common Gesture Options

Open `C9 > Common Gesture Options`.

- **Gesture Style** controls how swipes and pinches end. Both fixed styles use the same pause for pinch zoom.
  - `Fixed 1` pauses at the endpoint before lifting.
  - `Fixed 2` pauses just before the endpoint, then moves the last pixel and lifts. Try it if a page keeps scrolling with `Fixed 1`. It's available when Shizuku integration is off.
  - `Inertia` lifts immediately for a flick that lets the app keep scrolling.
- **Gesture Visualization** shows taps, swipes, and zooms, including the arrow while you hold a swipe. Use `Gesture Visualization Size` to resize the markers.

## Zoom Options

| Cursor | Zoom out | Zoom in |
| --- | --- | --- |
| Grid | `*` | `0` |
| Standard | `1` | `3` |

Hold either button to repeat. Under `C9 > Zoom Options`, `Zoom Duration` controls how long each pinch takes. `Zoom Distance` controls the separation of the touch points. Try a smaller distance for finer adjustments.

If an app ignores pinch gestures, try [one-finger zoom](./standard-cursor.md#gestures) with the standard cursor.
