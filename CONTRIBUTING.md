# Contributing

Thanks for helping! Issues and pull requests are welcome, in English or Italian.

## License of contributions

By opening a pull request, or by sending code, translations, graphics or other material for the project in any other
way, you agree to the following:

- You keep the copyright on your contribution.
- Your contribution is published under the license of this repository, [AGPL-3.0-or-later](LICENSE).
- You also grant Alexprox7, the author of OpenGamepad, a perpetual, worldwide, non-exclusive, royalty-free,
  irrevocable and transferable license, with the right to sublicense, to use, modify, distribute and relicense your
  contribution under any other terms, including commercial and closed-source ones, and to use any patents of yours
  that it needs. In practice, it can also become part of editions such as the Google Play one, which may offer paid
  features.
- The contribution is your own work, or you have the right to submit it under these terms. If it contains third-party
  material, say so in the pull request, with its source and license.

If you do not agree, please open an issue to describe your idea instead of sending the material.

## Development setup

### Android app (`android/`)

- JDK 17 or newer and the Android SDK with platform 36 (Android Studio works out of the box).
- `./gradlew testGithubDebugUnitTest` runs the unit tests (macro engine, configuration).
- `./gradlew installGithubDebug` installs a debug build on a connected phone.

Debug builds accept a few extras that make testing over ADB easier:

```bash
adb shell am start -n org.opengamepad/.MainActivity --es target 192.168.1.10:47800
adb shell am start -n org.opengamepad/.MainActivity --ez usb true
adb shell am start -n org.opengamepad/.MainActivity --es macrosFile /data/local/tmp/macros.json
```

`adb shell input gamepad keyevent KEYCODE_BUTTON_A` simulates a physical controller.

### Companion (`pc-companion/`)

- .NET 8 SDK. Shared code lives in `Core/`; each OS has its own project that compiles `Core/` in.
- Windows: ViGEmBus driver installed, `cd Windows && dotnet run`.
- Linux: `cd Linux && dotnet run` with access to `/dev/uinput`; `python3 smoke_test.py` checks it.

### Switch sysmodule (`switch-sysmodule/`)

- devkitPro `switch-dev`, `make dist` from a path without spaces.
- Test on a console with Atmosphère; logs are not written, so check with the app (*Cerca* and the
  controller list in *Controllers → Change grip/order*).

## Release signing

Create `android/keystore.properties` (it is ignored by git):

```properties
storeFile=release.jks
storePassword=...
keyAlias=opengamepad
keyPassword=...
```

A key can be generated with
`keytool -genkeypair -v -keystore android/release.jks -alias opengamepad -keyalg RSA -keysize 4096 -validity 10000`.

The release workflow reads the same values from the repository secrets `ANDROID_KEYSTORE_BASE64`
(the `.jks` file encoded in base64), `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS` and
`ANDROID_KEY_PASSWORD`, and refuses to run without them.

Every update must be signed with the same key as the previous releases, otherwise Android refuses
to install it over the existing app: keep a backup of the keystore and its password.

Publishing a release: *Actions → Release → Run workflow* with the new tag (e.g. `v1.1.0`); the
workflow builds the APK and the companion and attaches them to a draft release. Releases can also
be built locally (`./gradlew assembleGithubRelease` with `keystore.properties`) and uploaded by hand.

## Guidelines

- Take colours from the theme (`LocalPalette` in `ui/Theme.kt`), never hard-coded: every screen must
  work in both the dark and the OLED black theme.
- Anything that can turn the screen off must have a way back that does not depend on the app.
- Changes to the wire protocol go together with an update of [docs/PROTOCOL.md](docs/PROTOCOL.md) and
  must stay compatible with existing companions, or be negotiated through the extension version.
- Changing the Bluetooth HID descriptor forces users to pair again: avoid it unless necessary.
- Texts: the app reads them with `str(R.string.…)` from `res/values/strings.xml` (English, the fallback)
  and `values-it`, `values-es`, `values-pt`, `values-fr`, `values-b+zh+Hans`, `values-b+zh+Hant`, `values-ja`; add a key to every file. The
  companions use `L.T(italian, english, simplified Chinese, traditional Chinese, Japanese, Spanish, French,
  Portuguese)`. Only the Italian texts come from a native speaker so far: corrections are very welcome.
