# OpenGamepad for Nintendo 3DS

The console as a controller for the PC: Circle Pad, buttons, C‑Stick, touch screen and gyroscope, over Wi‑Fi, with the
same [companion](../pc-companion) as the phone. It needs a console that runs homebrew.

- `OpenGamepad.3dsx`: copy it to `/3ds/OpenGamepad/` on the SD card and open it from the Homebrew Launcher.
- `OpenGamepad.cia`: install it with FBI; it stays in the HOME Menu. *Remote Install → Scan QR Code* also takes it from the
  latest release, with [this code](../docs/images/3ds-fbi.png).

Open the companion on the PC, on the same network (the console only sees 2.4 GHz Wi‑Fi), then the app: the PC appears on
the lower screen. If the network hides it, *QR* reads the code that the companion shows, with the outer camera, or type the
address. From the second time it connects by itself.

| | New 3DS, New 2DS | 3DS, 2DS |
|---|---|---|
| Right stick | C‑Stick, or a finger on the lower screen | a finger on the lower screen |
| L2, R2 | ZL, ZR | lower screen, or L and R (*Options → L and R*) |
| L3, R3, Guide | lower screen | lower screen |
| PlayStation touchpad | lower screen; a tap presses it | – |

The lower screen feels one finger at a time. *Options* also has the PlayStation controller, aiming by turning the console while
L2 is held, the gyroscope for games that read it, and the screens, which can be off while you play. *Button test* shows that every
button works, with a sound for each; the volume slider turns the sounds off.

START + SELECT, while playing, turns the screens off and on; the game does not get either button. A touch turns them on too.

*Options → Macros* records up to three, from the buttons, the Circle Pad and, on the lower screen, the buttons the console does not
have. They appear as M1, M2 and M3 on the lower screen: a tap plays one once, a finger that stays repeats it. The other controls go on
working in the meantime. They are saved in `/3ds/OpenGamepad/macros.txt`.

The touchpad needs a companion with message 24 of the [protocol](../docs/PROTOCOL.md).

The language is the one of the console. To choose another, add a line such as `language ja` to
`/3ds/OpenGamepad/settings.txt` (`en`, `it`, `es`, `pt`, `fr`, `zh-Hans`, `zh-Hant`, `ja`).

## Build

[devkitPro](https://devkitpro.org/wiki/Getting_Started) with `3ds-dev`, Python 3 with `fonttools`, and Noto Sans CJK
(`fonts-noto-cjk`). `make` writes the `.3dsx`; `make cia` also needs
[makerom](https://github.com/3DSGuy/Project_CTR) and [bannertool](https://github.com/carstene1ns/3ds-bannertool).
With any C compiler, `make test` checks the logic and `make preview` draws every screen in every language in `preview.html`.
`tests/client.c` is the app's network code on a PC, to try against a companion.

- `core.c` messages, buttons, touch, motion; `net.c` search and connection; `ui.c` the screens. None of them needs the console.
- `main.c`, `camera.c`, `sound.c` and `gfx_3ds.c` are the console's part.

Uses [libctru, citro3d and citro2d](https://github.com/devkitPro) (zlib), [Archivo](https://github.com/Omnibus-Type/Archivo),
[quirc](https://github.com/dlbeer/quirc) by Daniel Beer (ISC, in `quirc/`)
and [Noto Sans CJK](https://github.com/notofonts/noto-cjk) (OFL).
