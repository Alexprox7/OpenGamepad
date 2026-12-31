# Changelog

## 1.11.0 – 2026-12-31

The Android and iOS apps are the ones of the previous releases: only the companion and the Nintendo 3DS app are new.

### Nintendo 3DS app (new)
- **A Nintendo 3DS as a controller for the PC**, over Wi‑Fi, on consoles that run homebrew (tried on a New 3DS XL): Circle Pad, C‑Stick, buttons,
  touch screen and gyroscope, as an Xbox 360 or a PlayStation controller. `OpenGamepad.cia` for FBI, `OpenGamepad.3dsx` for the
  Homebrew Launcher.
- It finds the PC by itself, or reads the companion's QR code with the camera, and connects again after the console was closed.
- Up to three macros, also with the buttons the console does not have.
- Aiming by turning the console, screens that can stay off while playing, a button test with sounds. Eight languages.

### Windows and Linux companions
- **The touchpad of the PlayStation controller** (Windows), from a New 3DS.
- A device that connects again takes its own place back, instead of appearing as one more player.

### Website
- The [controller test](https://alexprox7.github.io/opengamepad/test) draws the touchpad of a PlayStation controller, in Chrome and Edge.

## 1.10.0 – 2026-12-30

### PC
- **PlayStation controller on Windows**: games can see a DualShock 4 instead of an Xbox 360 controller, with the phone's
  gyroscope and accelerometer for the games and emulators that read them. Choose it where you connect to the PC, over Wi‑Fi
  or USB, and set *Controller → Motion* to *Sensor*. Bluetooth, Linux and iOS stay as they were.
- **USB with nothing to install**: the Windows companion brings its own `adb`, and the app shows how to turn on USB debugging.
- The first line about Wi‑Fi in the companion's window is no longer cut.

### Android app
- **Aim by moving the phone**: small movements move the right stick, in any game and with any connection. It works while LT is
  held, or always; sensitivity and dead zone are in *Controller → Motion*.
- *Controller → Motion* is one choice, off, steering, aim or sensor, with only the settings that matter for it.
- After an update the app says once what is new.
- In the menu of the controller no word is broken in two.

## 1.9.0 – 2026-12-28

### Android app
- **Spanish, Portuguese and French**, for eight languages in all. Corrections from native speakers are welcome.
- **New versions**: the app says when there is one and what it brings, with a short notice at most once a week and a line at the top
  of *Options*. It reads a small file on the project's site once a day and sends nothing about you or the phone. The switch is in
  *Options → Tell me about new versions*.
- **A connection can be stopped**: while it connects the big button says *Stop*, and choosing another device or another way stops it too.
- **Two copies of the app on one phone** no longer block each other. Android lets one app at a time be a Bluetooth controller: the second
  one used to wait for ever, and now says what to do.
- **Choosing a Bluetooth device** no longer calls the previous one at the same time, which could leave the PC refusing the phone.

### Windows and Linux companions
- **Spanish, Portuguese and French.**
- The Windows window is wider: with a scaled screen some texts were cut.
- A button opens the [controller test](https://alexprox7.github.io/opengamepad/test); on Linux the address is in the terminal.

### iOS app
- **Spanish, Portuguese and French.**

### Website
- The controller test, the companion page and the privacy policy are in the same eight languages.

## 1.8.0 – 2026-12-27

If the phone is already paired with a Windows PC or a Mac, **remove it there and pair it again**: computers remember the old
controller. Everything else keeps working without it.

### Bluetooth and Windows companion
- **Bluetooth with the companion (experimental).** If a game does not recognise the phone over Bluetooth, keep it connected
  and open the Windows companion: the game sees an Xbox 360 controller, with gradual triggers and vibration. Bluetooth on its
  own is still a good choice and needs nothing on the PC. It needs app and companion 1.8.0 and the ViGEmBus driver.
- A switch in the companion turns it off. Close the companion, and the phone is a plain Bluetooth controller again.
- The Bluetooth controller stays in the lists of Windows, at rest: if a program asks which one to use, choose the Xbox one.

### Android app
- **Triggers over Bluetooth on Windows and Mac**: RT no longer moves the right stick on sites and in programs that read
  controllers in the usual order, and games that use DirectInput see LT and RT ease in and out.
- **Very short taps** on a button that is also part of a macro are no longer lost.
- **The example macro *Turbo A* is now Back + A**, no longer LB + A: it took LB away from games that ask for the two together.
  If you have already changed your macros yours stay as they are: change or delete *Turbo A* yourself.

### Website
- **[Controller test](https://alexprox7.github.io/opengamepad/test)** for any controller: buttons, sticks, triggers, the timing
  of every press, and three small games that use every control.

## 1.7.0 – 2026-12-26

### Android app
- **Gradual triggers**, an option in *Controller → Controls*, off at first. LT and RT are still full the moment you touch
  them, so shooting does not change; slide the finger down to ease them and up to give more, for throttle and brake in
  driving games. The button fills up, and a bar above it shows how far it is pressed.
- **Finger travel**: *Short*, *Medium* or *Long*, shown once gradual triggers are on.
- **Tap at the ends**: a light vibration when a trigger reaches 0 or 100, never while the game vibrates. It starts on only
  if the phone's own touch vibration is on.
- They work over USB, Wi‑Fi and Bluetooth. Over Bluetooth, Windows games that read controllers through DirectInput see LT
  and RT only as buttons, pressed above half: for those use the companion. On a Switch ZL and ZR have no travel, so
  they too are pressed above half.

The companions, the Switch module and the iOS app are the same as in 1.6.0.

## 1.6.0 – 2026-12-25

### Companions
- **Windows: new window and icon**, in the *Poster* look, with the QR code, the phones that are playing and the technical
  log behind a button.
- **Windows: .NET is included**, so there is no runtime to install. The file grows from 0.7 to 72 MB.
- **Windows: when the ViGEmBus driver is missing** a button opens its official download, and the companion starts by
  itself once it is installed. Before, it showed an address that could not be clicked, and closed.
- Windows and Linux: texts name the buttons the app has today, and the version shown is the real one.

### Android app
- **New radial wheel**: every slice in full colour, with the corners, edges and shadow of the theme, and drawn icons
  instead of emoji. The chosen slice swaps its colours and moves out; above eight slices the names are in the centre.
- **106 symbols instead of 48**, in six groups, with all the digits from 0 to 9. They come in two free styles, *Solid* and
  *Pixel*, to choose in *Macros and wheels*; macro buttons and the amiibo wheel use them too.
- Wheels made before keep their icons, and their dark colours become the matching bright ones. The file does not change.
- **Bluetooth on Windows and Mac: the buttons now have the right numbers** (#6). They were sent in the Android order,
  so a PC read X as another button, Y as LB, LB as LT and so on; the d-pad now counts as buttons too. No need to pair
  again, except for the Guide button. With a Linux PC turn on *The PC runs Linux* in the Bluetooth screen.
- **Where to get the companion**: its address, *Send the link* and *Open here* in the guide and in the PC connection
  screens, first of all when the network search finds nothing.
- **Notes in the first guide**: each step plays a higher one, and the last resolves when the phone is connected.
  Silent mode is respected.

### Downloads
- [A page for the companion](https://alexprox7.github.io/opengamepad/pc) that puts your system first, and buttons
  at the top of the README. File names no longer carry the version, so these links always give the latest one.

## 1.5.0 – 2026-12-25

### Android app
- **New home**: it starts from what you want to play on (PC, Switch, TV or another device), with a short guide for
  the first time.
- **Themes**: *Poster*, *Pocket* and *Made to measure* for menus, buttons and app icon, *Forms* and *Living room ’85*
  for the buttons, with a choice of colours and favourites that can change at every start. The classic look, OLED
  black included, stays in *Options*.
- **Layouts**: controls can be resized as well as moved and hidden, and there are ready layouts to start from.
  PlayStation symbols are available with every theme.
- **Save and open macros, wheels and layouts** (*Options → Layouts and macros*): one file to move them to another
  phone, or between the GitHub and the Google Play edition. Opening adds to yours, with undo; a file that is
  damaged or not from OpenGamepad is refused whole, and nothing but macros, wheels and layouts is ever read.
- Fixed: a turbo macro with a 0 ms wait froze the app; a JSON with a missing field closed it.
- Bluetooth screen: a phone paired before with another keyboard or gamepad app must be paired again, or its
  buttons type letters on the PC.
- Removed the HiddenApiBypass library: turning the panel off through Shizuku works without it.

## 1.4.0 – 2026-12-18

### Android app
- **Fire TV**: the last TV address stays in the field; *Remember* saves TVs in a list where each can get a
  name (*Living room*, *Kitchen*) and connects with one tap. README: Fire TV has its own section.
- **Controller on screen** (*Settings*): *A B X Y in one round button* (four slices of a circle) and a
  *floating left stick* and *floating right stick*, centred where the thumb lands. All off by default.
- **Customize controller**: named layouts for landscape and for the Game Boy layout. Drag controls, hide
  them, or add round macro buttons that run a macro or a wheel slice and show its icon and colour. The
  default layouts stay as they are.

## 1.3.0 – 2026-12-15

### Android app
- **Fire TV (ADB)**: for TVs that do not list the phone over Bluetooth (Fire OS, #3). The phone connects
  to the TV's ADB debugging over the network and creates a virtual HID gamepad there; no root and no app
  on the TV.

### License
- From this version OpenGamepad is licensed under **AGPL-3.0-or-later**; 1.2.1 and earlier stay MIT.

## 1.2.1 – 2026-12-15

### Android app
- Fixed a crash when opening *Motion* or turning on tilt steering on some phones (#2).
- README: Fire TV / Fire TV Stick pairing through Bluetooth gamepad mode (#3).

## 1.2.0 – 2026-11-14

### Android app
- **New look**: dark anthracite theme by default and an *OLED black* theme in *Settings → Appearance*;
  every screen, dialog and control follows the chosen theme.
- **Navigation**: side rail (bottom bar in portrait) with Connect, Motion, Amiibo and Settings; macros and
  the controller open from there. Safe areas around camera cut-outs are respected.
- **Radial wheel** redrawn: ring slices with even gaps, the selected slice lit in its colour with a short
  grow animation, a pointer on the hub and the selected name in the centre. Selection logic, slice order
  and inputs are unchanged.
- Macro list with combinations shown as key caps; the macro and wheel editors are grouped in cards and
  work in portrait too.
- Function buttons on the controller never overlap the shoulder buttons; they wrap on narrow screens.
- **Languages**: English, Italian, Chinese (simplified and traditional) and Japanese, following the system
  language (English otherwise); a picker in *Settings → Language* overrides it.
- Connection screen: Wi‑Fi, USB and Bluetooth side by side on wide screens, so Bluetooth is always in sight.

### Fixes
- Turning on the DSU server crashed the app, and it kept crashing at every launch while the option stayed on
  (it bound to port -1). Present since 1.1.0.

### iOS app
- Same dark and OLED black themes as the Android app, and the same five languages.

### Companion
- Windows window restyled with the app's palette and a dark title bar; colours in the Linux terminal.
- Messages in the same five languages.

## 1.1.0 – 2026-11-14

### New hosts
- **Linux companion**: virtual Xbox 360 controller (uinput, same identity as `xpad`) with rumble,
  macro keyboard, QR code in the terminal, USB through `adb reverse`; x64 and arm64 builds.
- **Nintendo Switch with Atmosphère**: sysmodule that turns each phone into a Pro Controller over Wi‑Fi
  (up to four).
- **Android phones, tablets, Android TV and Google TV** over Bluetooth: buttons now use the
  generic-gamepad slots Android expects, so A/B/X/Y and shoulders map correctly.
- macOS over Bluetooth is documented (SDL/Steam games).
- **iPhone and iPad** (iOS 16+): new SwiftUI app, unsigned IPA for SideStore/AltStore. Wi‑Fi to
  companions and the Switch, LAN search, QR through the Camera app, physical controllers, haptics.

### Android app
- *Cerca* (search) finds companions and Switch consoles on the local network.
- Nintendo button labels when connected to a Switch.
- Experimental Bluetooth Pro Controller profile for stock Switch consoles, with automatic pairing
  confirmation through Shizuku. It needs a phone that can change its Bluetooth device class; Android 16
  removed that API, so on most phones the Switch drops the connection.
- **Motion** (all off by default, *Movimento* card): tilt steering on the left stick (max angle, dead
  zone, curve, re-centre, optional Y from leaning) for every host, a shake gesture that presses a chosen
  button, and a DSU (cemuhook) server on UDP 26760 for Cemu, Ryujinx, Dolphin, Citra and other emulators.
  ⎈ on the controller screen toggles steering, ⟲ the motion sensor.
- **Joy-Con-style motion on the Switch** over Wi‑Fi: the virtual Pro Controller has a real motion sensor
  fed by the phone's accelerometer and gyroscope at 200 Hz, read natively by games (Mario Kart 8 Deluxe
  tilt steering, Super Mario Odyssey cap throws). Also in the Bluetooth Pro Controller reports.
- **Radial menus**: each wheel opens either while the combo is held or stays open until a pick
  (A, a tap or the combo again confirms, B goes back); slices can be folders with sub-wheels, like reWASD.
- **Amiibo for the Switch** (needs emuiibo): an NFC button and a mappable *⚡ amiibo* wheel list the dumps
  imported in the app and the virtual amiibo on the console; the pick goes on emuiibo's virtual reader.
  No amiibo files are included.
- On the Switch, 🏎 and 🎩 pick the motion axes per game (Mario Kart 8 Deluxe / Super Mario Odyssey), with a
  steering sensitivity slider; ◎ re-centres the motion sensor; 📳 turns rumble on the phone on or off.
- **Orientation** setting: fixed landscape, reversed, follow Android's auto-rotate, or a **vertical
  Game Boy-style layout**. The screen sleeps normally outside the controller screen.

### Companion
- Code split into a shared core and per-OS backends (`pc-companion/Core`, `Windows`, `Linux`).
- Answers LAN discovery on UDP 47801.

## 1.0.0 – 2026-10-23

First public release.

### Android app
- Xbox-style touch controller with a pitch-black theme.
- Wi‑Fi (QR code or `IP:port`), USB (through the companion) and Bluetooth HID (no PC software).
- Physical controller passthrough, merged with the touch controls.
- Rumble and player index from the PC.
- Screen saver: OLED black mode and panel off through Shizuku, with watchdog and several ways back;
  the hardware Volume Up key is read at kernel level, so it always turns the panel back on.
- Macros and radial menus with a visual editor, combo recording, PC keys, turbo and combo window.

### Windows companion
- Virtual Xbox 360 controller per phone through ViGEmBus, with rumble and player LED.
- Wi‑Fi with QR code, USB with automatic `adb reverse`.
- PC keys from macros via `SendInput` scan codes.
