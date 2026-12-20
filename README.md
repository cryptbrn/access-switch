# Accessibility Switcher

One switch that turns the accessibility of your chosen apps on and off together.

Some apps refuse to open while accessibility services are running. Several banking apps in Indonesia ask
you to switch accessibility off first, and the setting for that is buried several screens deep in the
phone. With this app it is one tap in the Quick Settings panel: switch off, open the banking app, then
switch back on when you are done.

Under the app icon and on the Quick Settings tile it is called **Access Switch**, which is short enough to
fit at large text sizes.

## How it works

- The app lists every installed app that has an accessibility feature (Bitwarden, Fluid Navigation
  Gestures, KDE Connect, Kvaesitso, TalkBack, ...).
- Tick the ones you want the master switch to control.
- **Switch off** turns the accessibility of the ticked apps off. **Switch on** turns it back on.
- Apps you did not tick are never changed.

The same switch exists in two places: the app, and a Quick Settings tile (add "Access Switch" once from
the edit screen of Quick Settings).

## Screenshots

| The app | The tile in Quick Settings | About |
| --- | --- | --- |
| <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/1.png" alt="The main screen: the master switch is on and three apps are ticked" width="250"> | <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/2.png" alt="The Access Switch tile at the top left of the Quick Settings panel" width="250"> | <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/3.png" alt="The About page" width="250"> |

## Install

Download the APK from the **Releases** page of the repository and install it on the phone, either by
opening the file on the phone or from a computer:

```bash
adb install app-release.apk
```

## One-time setup

Android only lets an app change another app's accessibility with a special permission, and it has no popup
for it. It is granted once from a computer:

1. On the phone, open **Settings > About phone** and tap **Build number** seven times.
2. Open **Developer options** and turn on **USB debugging**.
3. Connect the phone to the computer and run:

   ```bash
   adb shell pm grant id.my.cryptbrn.accessswitch android.permission.WRITE_SECURE_SETTINGS
   ```

The app shows this command with a copy button until the permission is granted. Uninstalling the app
removes the permission and the ticked apps, so both have to be done again afterwards.

## Build

Requires JDK 17 and an Android SDK; `local.properties` points at the SDK.

```bash
./gradlew assembleDebug
```

The debug build lands in `app/build/outputs/apk/debug/`. It is signed with the debug key and is fine for
your own phone.

### Build a release

Release builds are signed with your own key, so keep that key: an update of the app has to be signed with
the same one.

1. Create a key (once):

   ```bash
   keytool -genkey -v -keystore release.jks -alias accessswitch -keyalg RSA -keysize 2048 -validity 10000
   ```

2. Create `keystore.properties` next to `gradle.properties`:

   ```properties
   storeFile=release.jks
   storePassword=the store password
   keyAlias=accessswitch
   keyPassword=the key password
   ```

3. Build:

   ```bash
   ./gradlew assembleRelease
   ```

The signed APK lands in `app/build/outputs/apk/release/app-release.apk`. Without `keystore.properties`
the build still works but leaves the APK unsigned. The key and the properties file are ignored by git.

## Tests

```bash
./gradlew testDebugUnitTest
```

Five tests pin down the one rule that matters: picked apps are the only ones ever turned on or off.

## License

GNU General Public License v3.0 or later. The full text is in [LICENSE](LICENSE).

This program is free software: you can redistribute it and/or modify it under the terms of the
GNU General Public License as published by the Free Software Foundation, either version 3 of the
License, or (at your option) any later version.

This program is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY; without
even the implied warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
GNU General Public License for more details.

## Project layout

| Path | Purpose |
| --- | --- |
| `app/src/main/java/id/my/cryptbrn/accessswitch/core/A11yController.kt` | The rule (top of the file), listing the apps, remembering the ticked ones, switching |
| `.../core/AccessApp.kt` | One app with an accessibility service |
| `.../core/MasterTileService.kt` | Quick Settings tile |
| `.../ui/A11yState.kt` | What the screen shows, kept current while the screen is open |
| `.../ui/MainActivity.kt`, `A11yApp.kt`, `AboutScreen.kt`, `Theme.kt` | The screens and the colors |
| `app/src/test/.../core/ServicesTest.kt` | Tests for the rule |
| `app/src/main/AndroidManifest.xml` | Permission, tile, and the declaration that lets the app see other apps' accessibility features |

The package is `id.my.cryptbrn`, the reverse of cryptbrn.my.id, with `accessswitch` for this app.
Inside it, `core` holds everything that works without a screen and `ui` holds the screens; `core` never
depends on `ui`.
