# watchy-tv app map

The one map of this codebase. Agents read the section their work order names instead of exploring. app-bridge keeps it current; anyone who adds a file, key or rule adds one line here.

Two apps, two stacks: **android/** (Kotlin, classic Android Views built in code) and **tizen/** (Samsung Tizen 2.4+ web app, strict ES5, no build step). Shared: `public/` art (teams/*.svg, providers/*.webp + watchy.svg, matchups/AWAY_vs_HOME.webp ×992, `matchups-missing.json`), `tests/fixtures/{playlist.m3u,guide.xml}` (secret `TESTSECRET`).

## Android (android/, package `me.watchy.tv`)
- Gradle 8.14.3 wrapper, AGP 8.7.3, Kotlin 2.0.21, JVM 17, compileSdk/targetSdk 35, **minSdk 23** (Mi Box 3).
- **No Compose, no ViewModel, Hilt, Navigation or Leanback.** UI is AppCompat Views built in code (no XML layouts). State is plain fields in Activities/Views plus `lifecycleScope` coroutines. Navigation is Activities + Intents. D-pad focus is native View focus (`isFocusable`, state-list drawables, `focusZoom`).
- Deps: core-ktx 1.13.1, appcompat 1.7.0, recyclerview 1.3.2, lifecycle-runtime-ktx 2.8.7, coroutines 1.9.0, OkHttp 4.12.0, Coil 2.7.0 + coil-svg, Media3 1.4.1 (exoplayer, exoplayer-hls, datasource-okhttp, ui), Paparazzi 1.3.5.
- buildConfig: `AUTH_URL` (`-PauthUrl`, default https://tv.zuxi.me/auth/key), `UPDATE_REPO` (`-PupdateRepo`, default htv-watchy/watchy-tv). `-PappVersion=X.Y.Z` → versionCode X*10000+Y*100+Z (none → 0.0.0).
- Assets: `assets.srcDir("../public")`, loaded as `file:///android_asset/teams/...`. Release: minify off, `lint { checkReleaseBuilds = false }`.
- Signing env: ANDROID_KEYSTORE_FILE / _PASSWORD / ANDROID_KEY_ALIAS (default `watchy`) / ANDROID_KEY_PASSWORD; missing → debug key. Every release must use the same keystore or updates won't install.
- Manifest: INTERNET, REQUEST_INSTALL_PACKAGES; leanback and touchscreen not required; FileProvider `${applicationId}.updates` → cache/updates/ (`res/xml/update_paths.xml`).
- Theme: `Theme.Watchy` (AppCompat.NoActionBar) in `res/values/styles.xml`. Palette `res/values/colors.xml`: bg #0B0E13, surface #151A22, surface_hi #1E2530, stroke #2A3240, text #F2F4F8, text_dim #9AA4B2, text_faint #5F6978, accent #4C8DFF, live #E5484D, soon #F0A93B. Drawables `res/drawable/*.xml`; state colors `res/color/{pill_text,glass_text,glass_sub}.xml`; fonts `res/font` (dmsans_*, ibmplexsans_*, anxler).

| File (`app/src/main/java/me/watchy/tv/`) | Owns |
| --- | --- |
| `WatchyApp.kt` | Application: singleton `Api` (`Context.api`), Coil ImageLoaderFactory (SvgDecoder, crossfade) |
| `LaunchActivity.kt` | Launcher: MainActivity if `api.signedIn`, else SetupActivity |
| `SetupActivity.kt` | Username/password form, `api.login`, shows the `error` extra |
| `MainActivity.kt` | Top bar (wordmark, Home/Guide pills, clock, Settings, Sign out) over a FrameLayout. Tabs switch on focus. Reload 120 s, clock 1 s (onStart loop), `api.refresh()` on create, `Updater.check` on start. Back → tab bar. `play()` → PlayerActivity (extras urls/titles/index) |
| `HomeView.kt` | Hero (matchup backdrop, team-colour glow, Watch button, feed chips) + "Live now"/"Starting soon" card rows. Keeps focus across refreshes (`cardIds`, `bind` no-ops when unchanged); `nextFocusDownId`; Up from row 1 → `focusHero()`; `TOP_BAR` |
| `GuideView.kt` | RecyclerView EPG, one row per feed on a 3 h axis (SLOT 30 min × 6), custom `TimeRow` ViewGroup with now-line, `dedupe()` drops overlapping "(starting soon)" placeholders, detail header |
| `PlayerActivity.kt` | ExoPlayer (HlsMediaSource + OkHttpDataSource on `api.http`) in PlayerView, live offset 12 s. Retry backoff [0,1,2,4,5] s in a 60 s window, 10 s stable reset. StartPolicy fails fast on .m3u8 404. Format fallback once per tune. 401/403 → one reauth rewriting `/old/`→`/new/`; 404 never signs out. Keys: DPAD/CH up/down change stream, OK controls/retry, MEDIA_AUDIO_TRACK cycles audio, Back hides controls |
| `Streams.kt` | `StreamFormat {AUTO, FMP4, TS}`, pref `streamFormat`, `preferredFormat()`=FMP4, session map `working`, `choose`, `remember`, `channelKey`, `urlFor` |
| `Api.kt` | OkHttp; SharedPreferences `watchy` (base, secret, username, password, plaintext). `login`, `refresh`, `signedIn`, `signOut`, `fetch`, `channels()` (one retry after re-login on "Access key…"), `guide()`. Companion: `parseM3U`, `parseTime`, `parseXmltv` (XmlPullParser) |
| `Models.kt` | Channel, Programme(c,s,e,t,d,soon), Guide, Game; `Games.build` (group by game, current/next non-placeholder programme, live first then start); `feedRole` HOME, AWAY, OTHER |
| `Assets.kt` | TEAMS (32), team COLORS, `teamLogo`, `matchup(away,home)`, provider RULES, `providerLogo`. Does **not** read matchups-missing.json (falls back to logo pair on Coil error) |
| `Ui.kt` | View helpers: `dp`, `color`, `Fonts` (title DM Sans SemiBold, label Plex SemiBold, body Plex Regular), `Context.text(...)`, `lp`, MATCH/WRAP, `badge(live)`, `View.focusZoom`, `ImageView.loadPath`, `initials`, `fmtTime` |
| `Wordmark.kt` | "watchy" TextView in Anxler |
| `SettingsActivity.kt` | Stream format pills (Auto/fMP4/MPEG-TS) + hint |
| `Updater.kt` | GitHub releases/latest → first `.apk` → AlertDialog; at most every 15 min, 6 h snooze; `newer()`; downloads to cache/updates/watchy.apk, installs via FileProvider; asks for unknown-sources on API 26+ |

Tests (`app/src/test/java/me/watchy/tv/`): `StreamsTest.kt` (pure JVM: `urlFor`, `channelKey`, `preferredFormat`); `ScreensTest.kt` (Paparazzi 1920×1080 XHIGH landscape, `Theme.Watchy`: `home()`, `guide()`, `parsesFixtures()` reads `File("../../tests/fixtures")` so run Gradle from `android/`). Snapshots committed at `app/src/test/snapshots/images/me.watchy.tv_ScreensTest_{home,guide}.png`.

## Tizen (tizen/)
- **Strict ES5**: no let/const/arrows/template literals/classList/forEach/map/String.trim/Promise/fetch. Use `var`, XHR, `getBoundingClientRect`, `querySelectorAll`, JSON, localStorage. Fixed 1920×1080 px layout.
- **OTA ships only `app.js` and the CSS.** Images, fonts, index.html, boot.js and config.xml need a reinstall. So new CSS fonts must be woff (package.sh inlines them) and app.js must not depend on new index.html DOM without a fallback.

| File | Owns |
| --- | --- |
| `index.html` | Static DOM: `<object id="av" type="application/avplayer">`, `$WEBAPIS/webapis/webapis.js`; #bar/#tabs, #home, #guide, #settings, #setup, #player/#osd/#spinner; focusables have class `f` + `data-key`. Loads config.js, missing.js, boot.js |
| `js/config.js` | Dev placeholder `WATCHY_CONFIG {auth, version, repo, img}`; overwritten by package.sh. `js/missing.js` is generated only |
| `js/boot.js` | OTA loader: localStorage `watchy.ota` `{version, js, css}`; newer than CFG.version → inject CSS + `(0,eval)(js)`, else load app.js; error → clear and reload. Checks releases/latest for `watchy-tizen-ota.json` 8 s after start, on visibilitychange (15 min throttle), every 6 h; applies next launch. Exposes `WatchyNewer`, `WATCHY_RUNNING`, calls `window.WatchyUpdated` if defined |
| `js/app.js` (823 lines, one IIFE, "use strict") | Helpers `$`, `el`, hasClass/addClass/rmClass, `trim`, `store`/`load` (watchy.user/.pass/.secret/.base/.format/.debug). Network `login`/`relogin` (XHR), `get(path)` (re-login once on 401/403/404, "AUTH:" prefix). Format `preferredFormat(ver)` (≥4 → fmp4 else ts), `chooseFormat`, `streamUrl`, `channelKey`. Parse `parseM3U`, `parseTime`, `parseXmltv` (regex). Assets `matchupImg` (honours WATCHY_MISSING, `.jpg` when CFG.img==="jpg"), RULES/`providerLogo` (`.png` in jpg mode), `avatar`/`initials`, `role`, `buildGames`. Focus: custom spatial nav `focusables()`, `setFocus`, `move(dir)` (geometric scoring), `.onenter`. Render: `refresh` (120 s), `render` (JSON signature diff, keeps focus by data-key), renderHome/homeRow/feedChip, renderGuide/guideRow/dedupe/detail, renderSettings, showSetup. Player `webapis.avplay` (open, setDisplayRect 1920×1080, setListener, prepareAsync); `<video>` fallback only for desktop Safari preview; `failed()` probes the manifest by XHR then `decide()` → reauth, format fallback or `retryLater`; same backoff as Android; `gen` counter drops stale callbacks. Keys: BACK 10009, CH_UP 427, CH_DOWN 428, PLAYPAUSE 10252, PLAY 415, PAUSE 19, STOP 413, IME_DONE 65376, IME_CANCEL 65385; `tizen.tvinputdevice.registerKey`. Hidden → stop playback. `window.WatchyTest` {parseM3U, parseXmltv, buildGames, streamUrl, channelKey, preferredFormat} |
| `css/style.css` | 1920×1080 layout, @font-face Anxler ttf + DM Sans/Plex woff, `.focus`, `.sel`, `.hidden` |
| `config.xml` | id WatchyTV01.Watchy, required_version 2.4, privileges internet, tv.inputdevice, avplay; profile tv-samsung; `access origin="*"` |
| `package.sh [profile]` | env VERSION, AUTH_URL, UPDATE_REPO. Copies to build/ (+ ../public teams/providers/matchups); with Pillow: matchups webp→jpg q85, providers webp→png, IMG_EXT=jpg; writes config.js + missing.js (from `../public/matchups-missing.json`); stamps version into config.xml; inlines woff as base64 (anxler.ttf stays a file); writes `watchy-tizen-ota.json`; `tizen package -t wgt [-s profile]` → Watchy.wgt (unsigned zip without the CLI) |
| `install.sh <tv-ip> <profile>` | package.sh, `sdb connect`, `tizen install`, `tizen run` |

## Release contract (CI `.github/workflows/tv.yml`)
PRs build at 0.0.0 (+ `recordPaparazziDebug` screenshots artifact). Dispatch(version) → `gh release create v$V dist/*`. Installed apps update from releases/latest, so the asset names **`.apk`** and **`watchy-tizen-ota.json`** are a contract. Tizen signing uses the `watchy` security profile driven by `expect`.

## Auth contract (watchy repo `docs/pi-auth-service.md`)
`POST {AUTH_URL}` JSON `{"username","password"}` → 200 `{"base","secret"}`; 401 `{"error"}` signs out; 429/400 `{"error"}`. Re-auth on every launch and on 401/403 (playlist fetch also on 404). Unreachable → keep the old key. No `base` → AUTH_URL minus `/auth/...`.

## Parity twins (shared logic; see parity-checker)
| Logic | Android | Tizen | watchy-web | watchy-app |
| --- | --- | --- | --- | --- |
| M3U parse | `Api.parseM3U` | `parseM3U` | `src/lib/m3u.ts` | `mac/lib/api.dart` parseM3U |
| XMLTV parse | `Api.parseXmltv`, `parseTime` | `parseXmltv`, `parseTime` | `src/lib/xmltv.ts` | `api.dart` parseXmltv, parseXmltvTime |
| Games / feed order | `Games.build`, `feedRole` | `buildGames`, `role` | `src/lib/games.ts` | `mac/lib/models.dart` |
| Matchup art | `Assets.matchup` | `matchupImg` | `src/lib/matchup.ts` | `mac/lib/assets.dart` |
| Provider logos | `Assets.RULES` | `RULES` | `src/lib/providers.ts` | `assets.dart` providerLogo |
| Stream formats | `Streams.kt` | `preferredFormat`/`chooseFormat`/`streamUrl` | — (native vs hls.js) | `mac/lib/streams.dart` |
Rules: tvg-name splits on " · " into game and provider (default "Main feed"); teams from `^(\S+)\s+@\s+(\S+)$`; skip entries without url or tvg-id. XMLTV time "YYYYMMDDhhmm[ss] ±hhmm"; "(starting soon)" suffix sets `soon` and is stripped. Matchup `AWAY_vs_HOME` only when both teams are in the 32 and differ. Feed order home, away, other (`\bhome\b` or the home code in the provider). TS `{base}/{secret}/ch_xxx/index.m3u8`, fMP4 `{base}/{secret}/fmp4/ch_xxx/index.m3u8`; Auto falls back once per tune and remembers per slug for the session. Provider logos: the 17-rule table in the same order, plus `main feed` → watchy.svg.
Sibling checkouts live at `../watchy-web` and `../watchy-app` (`~/Developer/htv-org/`).

## Hard rules
- Never build a stream key into an app. Never log the secret: use `channelKey`. A 404 on a stream never signs the user out.
- Tizen stays ES5 with no build step; OTA limits above.
- Keep release asset names and the Android keystore stable.

## Known issues
- `tizen/js/app.js` declares `var started` twice (player flag ~L600, `start()` guard ~L800): both are one variable, so a second `start()` after re-sign-in can re-add or skip the intervals.
- Android ignores `matchups-missing.json` (relies on load error); Tizen relies on `WATCHY_MISSING` and on Pillow for jpg/png.
