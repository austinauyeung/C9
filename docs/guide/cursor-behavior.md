# Cursor Behavior

[User Guide](../../README.md#user-guide) · [Grid Cursor](./grid-cursor.md) · [Standard Cursor](./standard-cursor.md)

Open `C9 > Cursor Behavior`. Both cursors share one default and one list of app exceptions.

## Set a Default

Open `Default Behavior` to set the rule for apps without an exception. Choose `Manual` if you usually turn the cursor on yourself.

| Behavior | What happens when you enter the app |
| --- | --- |
| Manual | Resume your last manual choice, including having both cursors off. |
| Hide on entry | Hide either cursor. You can still turn one on while you're there. |
| Show Standard | Show the standard cursor once when you enter. |
| Show Grid | Show the grid cursor once when you enter. |

The `Suggested` label follows your activation keys. C9 suggests the only mapped cursor, `Show Standard` if both are mapped, or `Manual` if neither is mapped. Remapping a key doesn't change your rule.

If you auto-show a cursor without a key, assign its [activation shortcut](./README.md#activation-keys-and-shortcuts) so you can turn it off.

## App Exceptions

1. Open `C9 > Cursor Behavior > App Exceptions`.
2. Use `Search apps` to find an app by name or package. Choose your launcher to set a rule for the home screen.
3. Select the app and choose a behavior. Exceptions appear at the top.

Choose `Use default` to remove an exception. An explicit choice stays in effect when you change the default, even if it matches today's default.

If an app no longer appears in the app drawer, its saved exception may be listed under its package name.

### Example

Keep `Manual` as the default and set three exceptions.

| App | Behavior |
| --- | --- |
| Maps | Show Grid |
| Browser | Show Standard |
| Camera | Hide on entry |

With both cursors off in Notes, open Maps, then your browser, then Camera. You'll see the grid, then the pointer, then neither. Return to Notes and both stay off. If you started with the standard cursor on in Notes, it comes back instead.

**Auto-show runs once per visit.** Turn the cursor off or switch it manually and C9 leaves that choice alone. A grid with `Persistent Overlay` off stays dismissed after the tap until you activate it again or re-enter the app.

## Temporarily Hide

These switches apply to both cursors, including manually activated cursors.

| Setting | What it does |
| --- | --- |
| When the keyboard opens | Hide the cursor while the on-screen keyboard is visible. |
| On the lock screen | Hide the cursor while the device is locked. |

During either temporary hide, Android handles new key presses, including C9's activation keys. C9 ignores cursor shortcuts. This also applies if both cursors were already off.

If both switches are on and you unlock the phone with the keyboard still open, the cursor stays hidden until you close the keyboard.

If you switch apps in the meantime, C9 uses the destination app's rule. Closing the keyboard alone won't bring back a cursor you turned off during that visit.

When C9 temporarily hides the standard cursor, it remembers the pointer position. A restored grid starts at the full grid.

## Upgrading From v3.0.4

C9 converts `Auto-Hide Cursor Options` automatically. `Text Fields` becomes `When the keyboard opens` and `Lock Screen` becomes `On the lock screen`. Both switches keep their previous values.

| Previous list type | New default | Previously selected apps |
| --- | --- | --- |
| Allow | Hide on entry | Manual |
| Deny | Manual | Hide on entry |

The old list could restore a hidden cursor but couldn't turn on one you had left off. The upgrade preserves that behavior. Neither list enables auto-show.

With only `Manual` and `Hide on entry`, a cursor you turn on in a hidden app remains your manual choice. Once you add auto-show, overrides in apps with automatic rules last for that visit. Returning to a manual app restores your previous manual choice.

The separate [clickable location list](./standard-cursor.md#clickable-locations) still uses `Allow` and `Deny`.
