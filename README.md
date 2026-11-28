# watchy-tv

The Watchy TV apps. Part of [Watchy](https://github.com/htv-watchy/watchy).

- [android/](android/README.md): Android TV / Google TV (Kotlin, AppCompat Views built in code)
- [tizen/](tizen/README.md): Samsung smart TVs (Tizen web app)

Releases: Actions tab, then **TV apps**, then Run workflow (`.github/workflows/tv.yml`). Google Play: **Google Play (Android TV)** (`play.yml`). Setup and secrets: [docs/releasing.md](docs/releasing.md).
Installed apps update themselves from this repo's latest release.

`public/` is the shared team, provider and matchup art (also in watchy-web and watchy-app).
Both apps package it at build time. `public/matchups-missing.json` lists the matchups without
art; regenerate it in watchy-web (`npm run prebuild`) and copy it here. `tests/fixtures/`
holds the sample playlist and guide used by the Android screenshot tests.

## Design
- Figma: [Watchy TV](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV)
- Shared palette and tokens: [Watchy](https://www.figma.com/design/p5OUFkxEnG3T8aSXC7Gpf9/Watchy)
