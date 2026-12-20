# Accessibility Switcher

One switch that turns the accessibility of your chosen apps on and off together.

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

## One-time setup

Android only lets an app change another app's accessibility with a special permission, and it has no popup
for it. It is granted once from a computer:

1. On the phone, open **Settings > About phone** and tap **Build number** seven times.
2. Open **Developer options** and turn on **USB debugging**.
3. Connect the phone to the computer and install the app:

   ```bash
   adb install app/build/outputs/apk/debug/app-debug.apk
   ```

4. Grant the permission once:

   ```bash
   adb shell pm grant id.my.cryptbrn.accessswitch android.permission.WRITE_SECURE_SETTINGS
   ```

The app shows this command with a copy button until the permission is granted.

## Build

```bash
./gradlew assembleDebug
```

Requires JDK 17 and an Android SDK; `local.properties` points at the SDK.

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
