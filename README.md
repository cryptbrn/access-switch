# Accessibility Switcher

One switch that turns your Android accessibility settings on and off, and puts them back exactly the way you had them.

Under the app icon and on the Quick Settings tile it is called **Access Switch**, which is short enough to
fit at large text sizes.

Android keeps every accessibility setting in a protected system area, so a normal app cannot touch it.
This app needs a one-time permission, granted from a computer. After that it works on its own.

## How it works

- **Switch off:** the app remembers exactly which accessibility settings are on right now, then turns them all off.
- **Switch on:** it writes those remembered values back. Switching on never turns anything off.
- If nothing is on when you switch off, the remembered set is kept as it was, so it is never lost by accident.

Typical use: turn on what you need once (TalkBack, magnification, large text, ...), switch the master
off, and from then on the master switch flips between "all of that" and "none of that".

The same switch exists in two places: the app, and a Quick Settings tile (add "Access Switch" once from
the edit screen of Quick Settings). The app also lists each setting with its own switch, so the set can
be chosen there instead of in the system settings.

## What the switch controls

You choose, by tapping names in the list:

- **Settings** such as bold text, magnification or captions are controlled by default; tap the name to leave one out.
- **Installed apps** that use accessibility (TalkBack, gesture apps, launchers) are never touched until
  you pick them one by one with "Choose apps". Picked apps are switched on and off with the master switch,
  and only the picked ones.

Tapping a name includes or leaves out. The switch on the right of a row changes that setting right away.
The screen keeps up with the Quick Settings tile and with the system settings on its own.

## One-time setup

1. On the phone, open **Settings > About phone** and tap **Build number** seven times.
2. Open **Developer options** and turn on **USB debugging**.
3. Connect the phone to the computer and install the app:

   ```bash
   adb install app/build/outputs/apk/debug/app-debug.apk
   ```

4. Grant the permission once:

   ```bash
   adb shell pm grant com.cryptbrn.accessswitch android.permission.WRITE_SECURE_SETTINGS
   ```

The app shows this command with a copy button until the permission is granted.

## Build

```bash
./gradlew assembleDebug
```

Requires JDK 17 and an Android SDK; `local.properties` points at the SDK.

## Settings it controls

Screen reader and other accessibility services (TalkBack, Sound Amplifier, Switch Access, Select to Speak),
accessibility shortcut, magnification, bold text, high contrast text, color inversion, color correction,
captions, autoclick, time to take action, mono audio, audio balance, remove animations, font size, display size.

The colors follow the wallpaper on Android 12 and up (Material You).

Most of these are system keys that are not part of the public Android API. They are listed in
`app/src/main/java/com/cryptbrn/accessswitch/A11ySettings.kt`, and each write is attempted on its own:
a phone without a key, or one that refuses a change, is reported in a message after the switch instead
of breaking the others.

## Project layout

| Path | Purpose |
| --- | --- |
| `app/src/main/java/com/cryptbrn/accessswitch/A11ySettings.kt` | The list of features and the system keys behind them |
| `.../A11yController.kt` | Reading, writing and remembering the settings |
| `.../MainActivity.kt` | The screen: master switch, setup card, individual switches |
| `.../MasterTileService.kt` | Quick Settings tile |
| `app/src/main/AndroidManifest.xml` | Permission, activity and tile |
