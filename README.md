<p align="center">
  <img src="docs/images/promo-hero.jpg" width="100%" alt="A phone lying on a yellow table, with the OpenGamepad controller on the screen. Your phone is already a controller.">
</p>

<h1 align="center">OpenGamepad</h1>

<p align="center">
  Your Android phone becomes a game controller for Windows, Linux, macOS, Android phones, tablets and TVs,
  Fire TV and Nintendo Switch. A Nintendo 3DS too, for the PC.<br>
  Bluetooth, Wi‑Fi or USB. Free, open source, no ads, no account.
</p>

<p align="center">
  <a href="https://github.com/Alexprox7/OpenGamepad/releases/latest/download/OpenGamepad.apk"><img src="docs/images/get-android.svg" height="54" alt="Download the Android app"></a>
  <a href="https://github.com/Alexprox7/OpenGamepad/releases/latest/download/OpenGamepadCompanion-windows.exe"><img src="docs/images/get-windows.svg" height="54" alt="Download the Windows companion"></a>
  <a href="https://github.com/Alexprox7/OpenGamepad/releases/latest/download/OpenGamepadCompanion-linux-x64.tar.gz"><img src="docs/images/get-linux.svg" height="54" alt="Download the Linux companion"></a>
</p>

<p align="center">
  <a href="https://alexprox7.github.io/opengamepad/test"><img src="docs/images/test-controller.svg" width="576" alt="Test your controller in the browser, with three small games"></a>
</p>

<p align="center">
  <a href="#download"><b>Download</b></a> ·
  <a href="#help-test-it-on-google-play"><b>Test it on Google Play</b></a> ·
  <a href="#support-the-project">Support</a> ·
  <a href="README.it.md">Italiano</a> ·
  <a href="docs/PROTOCOL.md">Protocol</a> ·
  <a href="CONTRIBUTING.md">Contributing</a>
</p>

<p align="center">
  <img src="docs/images/promo-where.jpg" width="32%" alt="Pick where you play, then press Play">
  <img src="docs/images/promo-layouts.jpg" width="32%" alt="The controller sideways and upright; move, resize or hide any button">
  <img src="docs/images/promo-knobs.jpg" width="32%" alt="The Pocket theme, with knobs, keys and a display">
</p>
<p align="center">
  <img src="docs/images/promo-wheel.jpg" width="32%" alt="Editor of a radial wheel with six slices">
  <img src="docs/images/promo-dark.jpg" width="32%" alt="A dark theme for playing at night">
  <img src="docs/images/promo-macros.jpg" width="32%" alt="List of macros and wheels">
</p>

## Help test it on Google Play

OpenGamepad is on its way to Google Play. Before it can be published, Google wants at least 12 people to keep
the test version for 14 days in a row. If you have an Android phone, you can be one of them:

1. Open the [testers group](https://groups.google.com/g/opengamepad-testers/about), sign in with the Google account you use in
   the Play Store on that phone and tap *Join group*. It only gives access to the test: members cannot see each other or write to
   each other, and only I can see your address.
2. Open the [test page](https://play.google.com/apps/testing/org.opengamepad) with the same account, tap *Become a tester* and
   install the app. If it says the app is not available, check that the page is open with the account that joined
   the group; if it is, Google needs a few hours: try again later.
3. Play with it, stay in the test for at least 14 days, and tell me what does not work: here in the
   [issues](https://github.com/Alexprox7/OpenGamepad/issues), or at
   [alex.dimauro.work@gmail.com](mailto:alex.dimauro.work@gmail.com?subject=OpenGamepad%20test).

Already using the version from GitHub? The two cannot be installed one over the other. Save your macros and
layouts first (*Options → Layouts and macros → Save to a file*), uninstall, install the Play version and open the file there.

## What works with what

| Device | Wi‑Fi / USB | Bluetooth (nothing to install on the other side) |
|---|---|---|
| Windows 10/11 | Companion → Xbox 360 controller (XInput), or PlayStation controller with gyroscope | Generic gamepad + keyboard; with the companion open, Xbox 360 controller (experimental) |
| Linux | Companion → Xbox 360 controller (uinput) | Generic gamepad + keyboard |
| macOS | – | Generic gamepad + keyboard (SDL/Steam games) |
| Android phone, tablet, Android TV, Google TV | – | Gamepad + keyboard, recognised natively |
| Fire TV / Fire TV Stick | Wi‑Fi through ADB debugging → virtual gamepad, nothing installed on the TV | Gamepad + keyboard |
| Nintendo Switch with Atmosphère (CFW) | Sysmodule → Pro Controller | – |

A [Nintendo 3DS](#nintendo-3ds-as-a-controller-for-the-pc) with homebrew can take the place of the phone, over Wi‑Fi, with the PC companions.

Bluetooth depends on the phone: a few makers turn this feature off.

## Features

**New in 1.11.0**

- **A Nintendo 3DS as a controller for the PC**: buttons, Circle Pad, C‑Stick, touch screen and gyroscope, with macros.
- **The touchpad of the PlayStation controller**, for now from a New 3DS. The [controller test](https://alexprox7.github.io/opengamepad/test) draws it.

**New in 1.10.0**

- **PlayStation controller on Windows**, with the phone's gyroscope for the games that read it.
- **Aim by moving the phone**, in any game: small movements move the right stick.
- **USB cable with nothing to install** on Windows: the companion has everything inside.

**New in 1.9.0**

- **Three more languages**: Spanish, Portuguese and French, in the app, in the companions and on the web pages.
- **The app tells you when there is a new version** and what it brings, with a short notice at most once a week. It asks the project's
  site once a day and sends nothing about you; *Options → Tell me about new versions* turns it off.
- **A connection can be stopped** while it is being made, Bluetooth included.

**New in 1.7.0**

- **Gradual triggers**, if you turn them on: LT and RT are full at the touch and ease as the finger slides down, with a
  short, medium or long travel and a light tap at both ends.

**New in 1.6.0**

- **A new radial wheel**, in full colour and in the style of the theme, with 106 drawn symbols in two styles, *Solid* and
  *Pixel*, both free.
- **A new companion for Windows**, in the *Poster* look: a QR code to frame, the phones that are playing, and nothing to install
  but the driver, which it helps you get.
- **The companion is easier to find**: the app shows its address when you connect to a PC, and sends it where you need it.
- **Nub plays a note at every step** of the first guide.

**New in 1.5.0**

- **A home that starts from where you play.** Pick PC, Switch, TV or another device, choose the connection and
  press *Play*. A three-step guide helps the first time.
- **Themes.** *Poster*, *Pocket* and *Made to measure* change the menus, the buttons and the app icon; *Forms* and
  *Living room ’85* are two more sets of buttons. *Classic* keeps the look of the earlier versions, OLED black
  included. The app and the controller can wear different themes, some come in more than one colour, and your favourites
  can take turns at every start.
- **Buttons where you want them.** Move, resize or hide every control, start from a ready layout (*Full*,
  *Fighting*, *Two buttons*) and save as many as you like, sideways and upright.
- **Macros, wheels and layouts in a file.** *Options → Layouts and macros* saves them all and opens them again
  on another phone, or after switching between the GitHub and the Google Play version. Opening a file adds to what
  you have and can be undone. A damaged file is refused.
- **PlayStation symbols** on the buttons, with every theme, if you prefer them to A B X Y.

**On the controller**

- **Macros and radial wheels**, with a visual editor. A combination such as **L3 + R3** runs a sequence of
  controller buttons, **PC keys** (Ctrl, Alt, Win, F1–F24…), stick moves and waits, with turbo if you need it,
  or opens a wheel with icons and coloured slices that you choose with the stick.
- **Floating sticks** that appear where your thumb lands, and A B X Y in one round button.
- **Tilt steering and motion sensors.**
- **A physical controller too**: plug one into the phone (e.g. GameSir G8 Galileo) and its input is merged with the
  touch controls.
- **Vibration and player number** passed on from the game.
- **A screen that can stay off while you play**: a black layer for OLED, or the panel really off, LCD too, through
  [Shizuku](https://shizuku.rikka.app/). Volume up brings it back; if the app stops responding, a watchdog does
  it within 2.5 s.
- **Finds PCs and consoles on the network by itself**; saved Fire TVs connect with one tap.
- **Eight languages**: English, Italian, Spanish, Portuguese, French, Chinese (simplified and traditional) and Japanese, in the app and in the companions.

## Download

> The app and the companions are available in English, Italian, Spanish, Portuguese, French, Chinese and Japanese. Corrections
> from native speakers and new languages are welcome – see [CONTRIBUTING.md](CONTRIBUTING.md).

These links always give the latest version. The companion also has a [page of its own](https://alexprox7.github.io/opengamepad/pc), easy to open on the PC;
older versions are in the [Releases](../../releases):

- [`OpenGamepad.apk`](https://github.com/Alexprox7/OpenGamepad/releases/latest/download/OpenGamepad.apk) – the Android app (Android 9 or later).
- [`OpenGamepadCompanion-windows.exe`](https://github.com/Alexprox7/OpenGamepad/releases/latest/download/OpenGamepadCompanion-windows.exe) – the Windows companion (Windows 10/11).
- [`OpenGamepadCompanion-linux-x64.tar.gz`](https://github.com/Alexprox7/OpenGamepad/releases/latest/download/OpenGamepadCompanion-linux-x64.tar.gz) / [`-linux-arm64.tar.gz`](https://github.com/Alexprox7/OpenGamepad/releases/latest/download/OpenGamepadCompanion-linux-arm64.tar.gz) – the Linux companion.
- [`OpenGamepad-Switch.zip`](https://github.com/Alexprox7/OpenGamepad/releases/latest/download/OpenGamepad-Switch.zip) – the sysmodule for a Switch running Atmosphère.
- [`OpenGamepad.cia`](https://github.com/Alexprox7/OpenGamepad/releases/latest/download/OpenGamepad.cia) / [`OpenGamepad.3dsx`](https://github.com/Alexprox7/OpenGamepad/releases/latest/download/OpenGamepad.3dsx) – the Nintendo 3DS app, for FBI or for the Homebrew Launcher.
- [`OpenGamepad.ipa`](https://github.com/Alexprox7/OpenGamepad/releases/latest/download/OpenGamepad.ipa) – unsigned iOS/iPadOS app (16+) to sideload with SideStore or AltStore:
  Wi‑Fi to companions and the Switch, touch controls and physical controllers ([ios/README.md](ios/README.md)).

## Getting started

### Windows (Wi‑Fi and USB)

1. Run `OpenGamepadCompanion-windows.exe`. It is not signed, so Windows may show a warning: *More info → Run anyway*.
   Allow it on private networks when Windows Firewall asks.
2. If the [ViGEmBus driver](https://github.com/nefarius/ViGEmBus/releases/latest) is missing, the companion takes you to its
   download and goes on by itself once it is installed. Nothing else is needed.
3. In the app choose *PC*.
   **Wi‑Fi:** tap *Play*, then *Search the network*, or *QR code* to frame the one shown by the companion
   (or type `IP:47800`).
   **USB:** enable USB debugging on the phone (the app shows how), plug it in and tap *Play*.
4. Games see an Xbox 360 controller. For the ones that read a gyroscope choose *PlayStation* where you connect, and
   *Controller → Motion → Sensor*. Older games may only see the Xbox one.

To aim in any game, whatever the controller, choose *Controller → Motion → Aim*: small movements of the phone move the right
stick, while LT is held or always.

### Linux (Wi‑Fi and USB)

1. Extract the archive for your CPU and let your user create virtual devices (once):
   ```sh
   sudo modprobe uinput
   sudo cp 70-opengamepad-uinput.rules /etc/udev/rules.d/
   sudo udevadm control --reload && sudo udevadm trigger
   sudo usermod -aG input $USER   # then log out and back in
   ```
2. Run `./opengamepad-companion`: it prints a QR code in the terminal. Connect as on Windows
   (QR code, *Search the network* or `IP:47800`; USB needs `adb` in `PATH`). Open TCP 47800 and UDP 47800–47801
   if a firewall is active.

Games see a wired Xbox 360 controller (same identity as the kernel `xpad` driver), with rumble.

### Nintendo 3DS, as a controller for the PC

<p align="center"><img src="docs/images/3ds.png" width="100%" alt="The app on the two screens of the console: connected as a PlayStation controller, the button test with Nub, a macro being recorded"></p>

It needs a console that runs homebrew. It was tried on a New 3DS XL; it is made for
the older models too, where the missing buttons are on the lower screen: if you have one, tell me how it goes in the
[issues](https://github.com/Alexprox7/OpenGamepad/issues).

<img src="docs/images/3ds-fbi.png" width="180" align="right" alt="QR code with the address of OpenGamepad.cia">

1. In FBI choose *Remote Install → Scan QR Code* and frame this code: it installs the latest version. Or copy
   [`OpenGamepad.cia`](https://github.com/Alexprox7/OpenGamepad/releases/latest/download/OpenGamepad.cia) to the SD card and install it from there;
   [`OpenGamepad.3dsx`](https://github.com/Alexprox7/OpenGamepad/releases/latest/download/OpenGamepad.3dsx) goes in `/3ds/OpenGamepad/`, for the Homebrew Launcher.
2. Open the companion on the PC, version 1.11.0 or later, on the same network. The console only sees 2.4 GHz Wi‑Fi.
3. Open the app and tap the PC, or *QR* to frame the code that the companion shows. From the second time it connects by itself.

Controls, macros and options are in [3ds/README.md](3ds/README.md).
<br clear="right">

### Nintendo Switch (Atmosphère)

1. Copy the `atmosphere` folder from `OpenGamepad-Switch.zip` to the root of the SD card,
   then start *OpenGamepad* from ovl-sysmodules in the Tesla menu (it does not start at boot until
   you enable that there).
2. Connect the Switch to the same Wi‑Fi as the phone. In the app choose *Switch* and *Wi‑Fi*,
   then *Search the network* (or type `<Switch IP>:47800`; the IP is in *System Settings → Internet*).
3. A black and blue Pro Controller appears; up to four phones can connect. The buttons follow the
   Nintendo layout, by position (the bottom button is B).

#### Motion

Open the menu at the top of the controller and tap *Sensor*: the virtual controller gets a motion sensor like a
Joy-Con, fed by the phone's accelerometer and gyroscope, so games read shakes and rotation natively. *Steering* is a
different thing: it turns tilting the phone into left-stick input, for games without motion controls; one works at a time. *Centre* sets the neutral position. *Controller → Motion* has the rest: sensitivity, dead zone
and the axis convention, *Kart* for tilt steering or *Throw*. *Vibration* turns the phone's vibration on or off
(companions and Bluetooth; the Switch does not report rumble for virtual controllers).

#### Amiibo

With [emuiibo](https://github.com/XorTroll/emuiibo) also installed on the Switch, the app can put an
amiibo on a virtual NFC reader: use the *Amiibo* function of the controller (or map its wheel to any combo
in the macro editor) and pick one.

- *Phone*: `.bin` dumps imported in the app's *Amiibo* section (single files, or a folder
  whose sub-folders become groups). The first time one is used, the sysmodule creates a virtual amiibo
  for it in `emuiibo/amiibo/OpenGamepad/` (only its id and UID are sent; saves stay on the console).
- *Switch*: the virtual amiibo already in `sdmc:/emuiibo/amiibo`, with their folders.
- *Remove* takes the amiibo off the reader.

The first time, emuiibo emulation is switched on for you; a game that was already open has to be
restarted once (the app says so), because emuiibo only intercepts games started with emulation on.

> **No amiibo files are included or distributed.** OpenGamepad only reads dumps you make yourself
> from figures you own (or virtual amiibo you already set up in emuiibo). Do not ask for, share or
> publish amiibo dumps in this project's issues or discussions.

See [switch-sysmodule/README.md](switch-sysmodule/README.md) for sleep handling, memory use and logs.
It only runs on consoles with custom firmware: on a stock Switch use the Bluetooth route below,
which needs a phone that can change its Bluetooth device class (most cannot without root).

### Fire TV / Fire TV Stick (Wi‑Fi, easy setup)

Fire OS may not list a phone among Bluetooth game controllers. Choosing *TV* and *Wi‑Fi* in
the app connects through ADB debugging instead: no root, no cable and nothing installed on the TV.

1. On the TV, once: *Settings → My Fire TV → About*, select the device name 7 times to show
   *Developer options*, then *Developer options → ADB debugging* on.
2. Read the TV's IP in *About → Network*, tap *Play* in the app, type it and tap *Connect*.
3. The first time the TV asks to allow USB debugging: choose *Always allow from this computer*.

The phone copies its own APK to the TV and starts a small receiver there through ADB, which creates a
virtual HID gamepad (the same descriptor as the Bluetooth mode) with Linux `/dev/uhid`. GeForce NOW,
Xbox Cloud Gaming and Android games see a normal controller. It works with any Android TV that has
network ADB debugging. After an update the first connection copies the APK (about 15 s); later
ones take a few seconds. The receiver stops when the phone disconnects or the TV restarts; tap *Connect*
again. Bluetooth pairing from *Settings → Controllers & Bluetooth Devices → Game Controllers* is worth a
try first.

*Remember this TV* keeps the address with a name (*Living room*, *Kitchen*…): tap it to connect. A Fire TV with a fixed IP is then one tap away.

### Bluetooth (no software on the host)

1. In the app choose the device and *Bluetooth*, tap *Play* and make the phone visible.
2. On the PC, Mac, phone or TV add a Bluetooth device and pick the phone.
3. Next time the phone reconnects by itself when the app starts.

Each system numbers the buttons in its own way: with a computer the app uses the order of Windows, macOS and browsers.
If the PC runs Linux turn on *The PC runs Linux* in the Bluetooth screen of the app. Over Bluetooth Windows sees a
generic gamepad, not an Xbox one, and many games are happy with it.

**A game does not recognise it? Bluetooth with the companion (experimental, Windows).** Keep the phone connected by Bluetooth
and open the [Windows companion](https://alexprox7.github.io/opengamepad/pc): games see an Xbox 360 controller, with gradual
triggers and vibration. It needs app and companion 1.8.0 or later; a phone paired before must be removed from the PC and paired
again. The Bluetooth controller stays in the lists of Windows, at rest: if a game asks, choose the Xbox one. The switch in the
companion turns this off. Steam Input is another way, with nothing to install besides Steam.

To see what the PC receives, open the [controller test](https://alexprox7.github.io/opengamepad/test) in a browser: it works with
any controller, and has three small games to try every button.

On Android and Google TV the gamepad and keyboard work out of the box. On macOS the gamepad is
seen by SDL and Steam games; Apple's GameController framework (App Store games) only accepts
Xbox, PlayStation and Switch controllers, and macOS has no virtual Xbox driver for a companion.

Keep OpenGamepad open on the phone while you play on the TV: the touch controls are the controller.
If you switch app on the phone, the Bluetooth link stays up (notification), but the controls are not on screen.

While Bluetooth mode is on the app shows a "Bluetooth gamepad on" notification: Android
drops Bluetooth gamepads of apps that go to the background. If the phone was paired before with
another gamepad app, remove it from the PC and pair again: hosts cache the HID descriptor at pairing.

### Panel off on LCD phones

Install and start [Shizuku](https://shizuku.rikka.app/) (wireless debugging or ADB), then tap
*Grant* in *Options → Screen saver*.

### Emergency: turning the screen back on

From the safest to the last resort:

1. **Press Volume Up.** With the panel off, the privileged service reads the key straight from the
   kernel input device, so it works even if the app is frozen or Android does not deliver the key.
2. **Hold Back + Start for 1.5 s** on the physical controller.
3. **Leave the app** (Home or Recents gesture), or press **Power** twice: standby and wake-up
   restore the screen normally.
4. If the app crashes or is killed, the watchdog turns the panel on within **2.5 s**.
5. From a PC with ADB: `adb shell input keyevent KEYCODE_VOLUME_UP`, or
   `adb shell am force-stop org.opengamepad` (the watchdog does the rest).
6. Holding Power for ~10 s restarts the phone, which always restores the display.

## Support the project

OpenGamepad is free and stays free here. If it is useful to you, you can leave a tip:

[![Ko-fi](https://img.shields.io/badge/Ko--fi-alexprox7-FF5E5B?logo=kofi&logoColor=white)](https://ko-fi.com/alexprox7)
[![Buy Me a Coffee](https://img.shields.io/badge/Buy%20Me%20a%20Coffee-alex__prox7-FFDD00?logo=buymeacoffee&logoColor=black)](https://buymeacoffee.com/alex_prox7)

It is a thank you: it unlocks nothing. Joining the [Google Play test](#help-test-it-on-google-play) helps just as much, and so does a
[bug report](../../issues).

## Building from source

| Part | Requirements | Command |
|---|---|---|
| Android app | JDK 17+, Android SDK (platform 36) | `cd android && ./gradlew assembleGithubRelease` |
| Unit tests | same | `cd android && ./gradlew testGithubDebugUnitTest` |
| Windows companion | .NET 8 SDK | `cd pc-companion/Windows && dotnet publish -c Release -r win-x64 --self-contained false -p:PublishSingleFile=true -o ../publish/win-x64` |
| Linux companion | .NET 8 SDK | `cd pc-companion/Linux && dotnet publish -c Release -r linux-x64 --self-contained -p:PublishSingleFile=true -o ../publish/linux-x64` |
| iOS app | macOS, Xcode 15+, XcodeGen | `cd ios && xcodegen generate` (see [ios/README.md](ios/README.md)) |
| Nintendo 3DS app | [devkitPro](https://devkitpro.org/wiki/Getting_Started) `3ds-dev` | `cd 3ds && make` (see [3ds/README.md](3ds/README.md)) |
| Switch sysmodule | [devkitPro](https://devkitpro.org/wiki/Getting_Started) `switch-dev` | `cd switch-sysmodule && make dist` |

Release APKs are signed with the key described in `android/keystore.properties`
(`storeFile`, `storePassword`, `keyAlias`, `keyPassword`); without it the debug key is used.
See [CONTRIBUTING.md](CONTRIBUTING.md) for details.

## Project layout

```
android/          Android app (Kotlin, Jetpack Compose)
pc-companion/     PC companion (C#, .NET 8)
  Core/           shared protocol, sessions, discovery, ADB
  Windows/        WinForms app, ViGEmBus pad, SendInput keyboard
  Linux/          console app, uinput pad and keyboard
switch-sysmodule/ Atmosphère sysmodule (C, libnx): virtual Pro Controller over Wi‑Fi
3ds/              Nintendo 3DS app (C, libctru), Wi‑Fi to the PC companions
ios/              iPhone/iPad app (SwiftUI), Wi‑Fi only
docs/             Protocol specification and images
tools/            Helper scripts
```

## Credits

- [ViGEmBus / ViGEm.Client](https://github.com/nefarius/ViGEmBus) (MIT/BSD‑3) – virtual Xbox and PlayStation controllers.
- [Android platform-tools](https://developer.android.com/tools/releases/platform-tools) (Apache‑2.0) – `adb` for the USB cable, inside
  the Windows companion with its notices.
- [Shizuku](https://github.com/RikkaApps/Shizuku-API) (Apache‑2.0) – panel off.
- The panel-off technique follows [scrcpy](https://github.com/Genymobile/scrcpy) (Apache‑2.0).
- [dadb](https://github.com/mobile-dev-inc/dadb) (Apache‑2.0) – ADB client for the Fire TV mode; the
  `/dev/uhid` virtual controller follows scrcpy.
- Fonts: Archivo, DSEG, M PLUS Rounded 1c, Roboto Flex and Saira Semi Condensed (SIL OFL), with their licenses in
  [android/licenses/fonts](android/licenses/fonts).
- Icons of the wheels: [Phosphor Icons](https://phosphoricons.com) and [Pixelarticons](https://pixelarticons.com) (MIT), with
  their licenses in [android/licenses/icons](android/licenses/icons); a few were drawn for OpenGamepad.
- [ZXing Android Embedded](https://github.com/journeyapps/zxing-android-embedded) (Apache‑2.0) – QR scanner.
- [QRCoder](https://github.com/codebude/QRCoder) (MIT) – QR code in the companion.
- [emuiibo](https://github.com/XorTroll/emuiibo) (used through its IPC service, not bundled) –
  amiibo emulation on the Switch.
- [libctru, citro3d and citro2d](https://github.com/devkitPro) (zlib), [quirc](https://github.com/dlbeer/quirc) (ISC) and
  [Noto Sans CJK](https://github.com/notofonts/noto-cjk) (SIL OFL) – Nintendo 3DS app.
- [libnx](https://github.com/switchbrew/libnx) (ISC) – Switch sysmodule; the HDLS virtual controller
  approach is the one used by [sys-botbase](https://github.com/olliz0r/sys-botbase) and
  [MissionControl](https://github.com/ndeadly/MissionControl).

OpenGamepad was developed by Alexprox7 with the help of AI tools, including Anthropic's Claude.

## License

[AGPL-3.0-or-later](LICENSE) for the code from version 1.3.0; versions up to 1.2.1 remain available
under the MIT license. The license does not cover the OpenGamepad name and logo.
Nintendo Switch, Nintendo 3DS, Joy-Con and amiibo are trademarks of Nintendo; Xbox is a trademark of Microsoft;
other names belong to their owners. OpenGamepad is not affiliated with or endorsed by them.
