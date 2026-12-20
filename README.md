# Virtual Gamepad

A small, dependency-free on-screen gamepad for Android game ports —
D-pad + A/B/X/Y diamond + show/hide eye toggle, sized from the screen
height so it stays balanced on any landscape phone.

- **One Java file, no assets.** All artwork is drawn in code
  (circles, cross D-pad, labels). No PNGs, no third-party code.
- **Real key events.** Touches dispatch Android `KeyEvent`s to your
  Activity, so the game only needs normal keyboard handling.
- **Hold-to-repeat** for A and the D-pad (400 ms delay, 100 ms
  interval) for dialogue fast-advance and menu scrolling.
- **Slide-to-change** D-pad direction without lifting your finger,
  multi-touch (hold a direction and press A at the same time),
  press dimming on buttons, accent highlight on the pressed D-pad arm.

## Layout math

Everything is sized from screen height `H`, so proportions survive
different resolutions and aspect ratios:

| Element | Size |
|---|---|
| Nominal button | `0.18 * H * scale` |
| D-pad | `0.36 * H * scale` (exactly 2× nominal) |
| Visible button | `0.8 * nominal` |
| Diamond offset | `0.6 * nominal` |
| Eye toggle | `0.06 * H * scale` |

The visible-button/offset pair makes the A/B/X/Y diamond extent
exactly `2 * nominal` — the same as the D-pad — so the left and
right sides line up top and bottom instead of one side looking
bigger. Default `scale = 1.2` (120%), `opacity = 0.8` (80%).

## How to use

1. Copy `src/com/galat143/virtualgamepad/VirtualGamepad.java` into
   your project (keep the package name or change it to yours).
2. Attach it after your game view exists — for example at the end of
   `onCreate`, or delayed until after boot logos:

```java
import com.galat143.virtualgamepad.VirtualGamepad;

// defaults: A=Z, B=X, X=Shift, Y=C, scale 120%, opacity 80%
VirtualGamepad pad = VirtualGamepad.attach(this);
```

3. Customize if needed:

```java
VirtualGamepad.Config config = new VirtualGamepad.Config();
config.scale = 1.0f;                 // smaller pad
config.opacity = 0.65f;              // more transparent
config.color = 0xFF7C4DFF;           // accent color (ARGB)
config.keyA = KeyEvent.KEYCODE_ENTER;
config.repeatEnabled = false;        // no hold-to-repeat
VirtualGamepad pad = VirtualGamepad.attach(this, config);
```

4. Control it from your code:

```java
pad.hide();     // e.g. during cutscenes / videos
pad.show();
pad.detach();   // remove completely, releases held keys
```

The eye button in the bottom-right corner lets the player
show/hide the pad themselves.

## Default key mapping

| Button | Key | Typical use |
|---|---|---|
| D-pad | Arrow keys | Move / menu cursor |
| A | `Z` | Confirm / interact |
| B | `X` | Cancel / menu |
| X | `Shift` | Run |
| Y | `C` | Special action |

Match these to your game's own keyboard profile — if the game
expects different keys, change `keyA/keyB/keyX/keyY` in the config
instead of remapping inside the game.

## Notes from real ports

- Attach the pad **after** boot logos, or hide it until the title
  screen — a pad floating over logos looks broken. A simple delayed
  `attach()` (or `hide()` → `show()`) is enough.
- Only ship buttons the game actually needs. Extra buttons block
  dialogue and menus.
- The white dot in screen recordings is Android's system
  "Show taps" developer option, drawn by the OS above every app.
  No app can remove it; turn it off in Developer options.
- Test on a real phone and compare left/right extents with a
  screenshot before calling the layout balanced.

## License

See `LICENSE` in this repository.

Original code by GALAT143. This repository contains no third-party
code or artwork.
