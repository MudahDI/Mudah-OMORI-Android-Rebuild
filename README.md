# OMORI Android

An unofficial Android rebuild of **OMORI**, based on Android WebView and [NWCompat](https://github.com/fifomori/nwcompat), with support for [OneLoader](https://mods.one/mod/oneloader).

This project adapts the Android runtime and does not include the original game files. You must provide your own legally obtained copy of OMORI.

## Requirements

- A legally obtained copy of [OMORI](https://store.steampowered.com/app/1150690/OMORI/).
- Android device running Android 8.0 (API 26) or newer.

## Installation

1. Download and install the APK from the project's GitHub Actions artifact.
2. Copy the `www` folder from your OMORI installation to your Android device.
3. Open **OMORI Android**, select the game directory, and enter your own game key when prompted.
4. Launch the game.

## OneLoader

1. Install [OneLoader](https://mods.one/mod/oneloader) into your OMORI game directory.
2. Enable OneLoader in the app settings.
3. Restart the game.

For compatibility notes, see [Chromori's OneLoader documentation](https://github.com/fifomori/chromori#oneloader-).

## Build

The Android application and NWCompat bundle are built using the GitHub Actions workflow in this repository.

## Credits and upstream projects

- Original Android port: [fifomori/android](https://github.com/fifomori/android)
- Runtime compatibility layer: [fifomori/nwcompat](https://github.com/fifomori/nwcompat)
- Mod loader: [OneLoader](https://mods.one/mod/oneloader)
- Game: [OMORI by OMOCAT](https://store.steampowered.com/app/1150690/OMORI/)

This is an unofficial, community-made project and is not affiliated with or endorsed by OMOCAT.
