# Quick Home

Quick Home 2.0 is a native Android launcher with a forest-green accent and the Devil’s Avocado icon. It is based on [Victoria Launcher v0.99.9](https://github.com/adelmonte/victoria-launcher/tree/v0.99.9) by adelmonte and contributors. It requires Android 8.0 or later.

## Install or update

Install the signed Quick Home APK over version 1.5 to keep access to its existing data. Both versions must use the same development certificate. The application ID is `dev.quickhome`. Choose **Settings → Apps → Default apps → Home app → Quick Home** if Android asks which launcher to use.

On first launch, Quick Home imports the active 1.5 profile’s favorites in order and its accent color. It also imports saved widget IDs that Android still assigns to Quick Home. Other 1.5 profiles and layout snapshots stay in the old preference store. The new launcher uses Victoria’s native settings and layout system.

On Home, **All apps** opens the alphabetical list, **Quick actions** opens system shortcuts, and **Search** takes you directly to app search. Change the forest accent under **Settings → Appearance → Quick Home accent**.

## Getting started

The home screen starts almost empty on purpose — everything on it is put there by
you.

- **Long-press the wallpaper** for the menu: favorites, widgets, edit layout,
  settings.
- **Swipe in from either edge** for the A-Z list, then slide along the letters to
  jump to one. Tap the edge and let go to just open it.
- **Long-press any app**, on either screen, to rename it, change its icon, hide
  it, or file it in a folder.
- **Edit layout** gives you drag handles for the order and steppers for every
  gap, height and margin.

Everything else lives in Settings, which has a search box over the whole of it.

Two things are worth knowing before you go looking. Double-tapping the A-Z strip
to lock the screen needs an accessibility service, and if that toggle is greyed
out you have to allow restricted settings from App info first — Android blocks it
for anything installed outside a store. And **Export settings** is how you keep
your setup: Android's own backup deliberately skips this app, because the file
names every app you have arranged and a backup that runs without the app cannot
leave a private space out of it.

Work profiles are picked up automatically. A private space needs Android 15 or
later and Quick Home set as your default home app.

## Build

You need JDK 17 and an Android SDK with platform 35.

```sh
./gradlew testDebugUnitTest assembleRelease
```

Without a local signing configuration this build produces an unsigned release APK. The original Quick Home identity is needed to issue an in-place update.

See [CONTRIBUTING.md](docs/CONTRIBUTING.md) for the full build and contribution
notes, and [ARCHITECTURE.md](docs/ARCHITECTURE.md) for how the code fits together.

## License

[GPL-3.0-or-later](LICENSE)
