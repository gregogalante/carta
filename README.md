# Carta

Your Android screen, as calm as a printed page.

**[carta.gregoriogalante.com](https://carta.gregoriogalante.com/)**

Carta makes a phone look and feel closer to an e-ink reader. You pick the effects you want once; the big card in the app (or the home screen widget) turns them all on and off together, and puts your phone back exactly as it was.

## Effects

No computer, no adb. Android 15 or newer.

| Effect | What it does | Needs |
|---|---|---|
| Grayscale | Removes color from the whole screen. | Screen modes |
| Dimmed wallpaper | Fades the wallpaper into the background, without replacing it. | Screen modes |
| Paper texture | A paper grain over apps and slightly softened blacks, automatic or adjustable. | Display over apps |
| Warm light | A warm tint, gradual through the evening or always on. | Display over apps |
| Extra dim | A soft shade that lowers the whites. | Display over apps |

Carta follows the phone’s light or dark theme and never changes it.

A home screen widget, resizable from 1×1 to wide, turns everything on and off.

**Screen modes** is Android's *Do Not Disturb access*: Carta registers a mode that carries screen effects only and lets every notification through. **Display over apps** draws a layer above other apps, below the status and navigation bars; a foreground service keeps it there. Both are granted from the app's Setup section.

## Install

Download `carta-<version>.apk` from [Releases](https://github.com/gregogalante/carta/releases), install it and follow the **Setup** section in the app.

Updating from 1.x: turn Carta off first, or the settings it changed stay as they are.

The app is in English, Italian, Spanish, French, German and Portuguese, following the device language (English otherwise).

## Privacy

Carta has no internet permission and collects nothing. It does not read screen content.

## Build

JDK 17 and the Android SDK (API 36) are required.

```bash
./gradlew assembleDebug
```

Release builds are signed when `signing/keystore.properties` exists (the folder is gitignored):

```properties
storeFile=/absolute/path/to/carta-release.jks
storePassword=...
keyAlias=carta
keyPassword=...
```

```bash
./gradlew assembleRelease
```

## License

The code is released under the [MIT License](LICENSE).

## Credits

Typeset in [Literata](https://github.com/googlefonts/literata), licensed under the SIL Open Font License 1.1 (see [`licenses/Literata-OFL.txt`](licenses/Literata-OFL.txt)).
