# Watchy for TVs

Watch live NHL games on Android TV, Google TV and Samsung smart TVs, with nothing but the remote.
Pick a game, choose a broadcast, or browse what's on in a TV-style guide. Part of
[Watchy](https://github.com/htv-watchy) · Docs: **[htv.zuxi.me](https://htv.zuxi.me)**

<p align="center">
  <img src="android/app/src/test/snapshots/images/me.watchy.tv_ScreensTest_guide.png" alt="Watchy on Android TV: the guide" width="640">
</p>

## Install

The TV apps aren't in any app store: you install them once from a computer (sideloading), and
after that they update themselves. Get the file from the
**[latest release](https://github.com/htv-watchy/watchy-tv/releases/latest)**:

| TV | File |
|---|---|
| Android TV, Google TV, Chromecast with Google TV, Nvidia Shield, Fire TV | `Watchy-<version>-androidtv.apk` |
| Samsung smart TV (2016 or newer, Tizen) | `Watchy-<version>-samsung-tizen.wgt` |

Step-by-step guides (adb, the Downloader app, Samsung developer mode) are on
[TVs](https://htv.zuxi.me/downloads/tv/) in the docs. You sign in with a Watchy account (the TV
shows a QR code to scan with your phone); ask the person who gave you Watchy for one.

## How this repo is laid out

- [android/](android/README.md): Android TV / Google TV (Kotlin, AppCompat Views built in code)
- [tizen/](tizen/README.md): Samsung smart TVs (Tizen web app)

Releases: Actions tab, then **TV apps**, then Run workflow (`.github/workflows/tv.yml`). Android TV is sideload-only (not on Google Play). Setup and secrets: [docs/releasing.md](docs/releasing.md).
Installed apps update themselves from this repo's latest release.

`public/` is the shared team, provider and matchup art (also in watchy-web and watchy `core/assets/public`).
Both apps package it at build time. `public/matchups-missing.json` lists the matchups without
art; regenerate it in watchy-web (`npm run prebuild`) and copy it here. `tests/fixtures/`
holds the sample playlist and guide used by the Android screenshot tests.

## Design
- Figma: [Watchy TV](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV)
- Shared palette and tokens: [Watchy](https://www.figma.com/design/p5OUFkxEnG3T8aSXC7Gpf9/Watchy)
