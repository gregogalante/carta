# Carta

Your Android screen, as calm as a printed page.

Carta makes a phone look and feel closer to an e-ink reader. You pick the effects you want once; the big card in the app (or the home screen widget) turns them all on and off together, and puts your phone back exactly as it was.

## Effects

This is the store version: no computer, no adb. Android 15 or newer.

| Effect | What it does | Needs |
|---|---|---|
| Grayscale | Removes color from the whole screen. | Screen modes |
| Dark theme | Dark theme while Carta is on (off by default). Apps cannot force the light one. | Screen modes |
| Dimmed wallpaper | Fades the wallpaper into the background, without replacing it. | Screen modes |
| Paper texture | A paper grain over apps and slightly softened blacks, automatic or adjustable. | Display over apps |
| Warm light | A warm tint, gradual through the evening or always on. | Display over apps |
| Extra dim | A soft shade that lowers the whites. | Display over apps |

A home screen widget, resizable from 1×1 to wide, turns everything on and off.

**Screen modes** is Android's *Do Not Disturb access*: Carta registers a mode that carries screen effects only and lets every notification through. **Display over apps** draws a layer above other apps, below the status and navigation bars; a foreground service keeps it there. Both are granted from the app's Setup section.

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

## Credits

Typeset in [Literata](https://github.com/googlefonts/literata), licensed under the SIL Open Font License 1.1 (see [`licenses/Literata-OFL.txt`](licenses/Literata-OFL.txt)).
