## Layers: watchy-tv (two stacks)

Map of every file: `docs/app-map.md` → Android / Tizen. Read only the rows your work order touches. Every contract names its stack: `android-views` or `tizen-es5`.

### Stack `android-views` (Kotlin 2.0, AppCompat Views built in code, minSdk 23, no Compose)

| Role | Paths (`android/app/src/main/`) | Pattern | Check (from `android/`) |
| --- | --- | --- | --- |
| component | `java/me/watchy/tv/Ui.kt` helpers, `Wordmark.kt`, custom Views/ViewGroups (e.g. `TimeRow` in `GuideView.kt`), `res/drawable`, `res/color`, `res/values`, `res/font` | Kotlin functions or View subclasses built in code with the `Ui.kt` helpers (`dp`, `color`, `Context.text`, `lp`, `focusZoom`); no XML layouts | `./gradlew compileDebugKotlin` |
| logic | `Api.kt`, `Streams.kt`, `Models.kt`, `Assets.kt`, `Updater.kt` (non-UI parts), player retry/format state in `PlayerActivity.kt` when the contract says | Plain classes/objects and pure functions; coroutines on `lifecycleScope` / `Dispatchers.IO`; companion-object parsers | `./gradlew compileDebugKotlin` |
| wiring | Activities (`LaunchActivity`, `MainActivity`, `SetupActivity`, `SettingsActivity`, `PlayerActivity` intent/extras), `HomeView.kt`/`GuideView.kt` binding, `AndroidManifest.xml`, `app/build.gradle.kts`, `.github/workflows/tv.yml` android job | Activities create Views, bind data, route via Intents; no business logic in Views | `./gradlew compileDebugKotlin lintDebug` |

**Contract format:** Kotlin signatures.
```kotlin
fun Context.feedChip(feed: Channel, live: Boolean, onClick: () -> Unit): View
object Streams { fun urlFor(url: String, format: StreamFormat): String }
// PlayerActivity extras: urls: Array<String>, titles: Array<String>, index: Int
```
**Component rules (10-foot UI):** every interactive View is `isFocusable` with a visible focus state (state-list drawable and/or `focusZoom`); explicit `nextFocus*Id` where geometry is ambiguous; sizes in `dp` at 1920×1080 with ~5% overscan-safe margins; colours from `res/values/colors.xml`, fonts from `Fonts`; text readable at 3 m (body ≥ 18 sp equivalent at this density as existing screens use).
**Logic rules:** network and parsing off the main thread; cancel coroutines with the lifecycle; never log the secret (use `channelKey`); a stream 404 never signs out; prefs keys stay `watchy`/`streamFormat` compatible with existing installs.
**Wiring rules:** keep focus across data refreshes (follow `HomeView.bind`'s no-op on unchanged data); Back behaviour per screen as in `docs/app-map.md`; buildConfig fields only via Gradle properties; keep the `.apk` release asset name.
**Integration check (tester):** `cd android && ./gradlew compileDebugKotlin lintDebug testDebugUnitTest`.

### Stack `tizen-es5` (Tizen 2.4+ web app, no build step) → owned by `tizen-builder`

| Role | Paths (`tizen/`) | Pattern | Check |
| --- | --- | --- | --- |
| all | `js/app.js` (one IIFE), `js/boot.js`, `index.html`, `css/style.css`, `config.xml`, `package.sh`, `install.sh`, `.github/workflows/tv.yml` tizen job | Strict ES5 in the existing helper style (`$`, `el`, `addClass`, XHR `get`); render via `render()` signature diff; focusables carry class `f` + `data-key` | `node --check tizen/js/app.js && node --check tizen/js/boot.js && npx --yes acorn --ecma5 --silent tizen/js/app.js && bash -n tizen/package.sh` |

**Rules:** ES5 only (no let/const/arrows/template literals/classList/forEach/map/String.prototype.trim/Promise/fetch); fixed 1920×1080 px; OTA ships only `app.js` + CSS, so new DOM needs a fallback in app.js and new fonts must be woff; key codes from the KEY map; drop stale AVPlay callbacks with the `gen` counter; images resolved through `matchupImg`/`providerLogo` (jpg/png mode).

### QA: watchy-tv
- **Android levels and paths:** JVM unit tests `android/app/src/test/java/me/watchy/tv/<Name>Test.kt` (JUnit4, pure logic like `StreamsTest`); Paparazzi screenshots in `ScreensTest.kt` (1920×1080 XHIGH, `Theme.Watchy`) for design-critical screens only; fixtures from `File("../../tests/fixtures")` (run Gradle from `android/`).
- **Tizen levels and paths:** no tests yet. When a task asks: `tizen/test/<name>.test.mjs` with `node:test`, load `js/app.js` into `node:vm` with minimal stubs (window, document, localStorage, XMLHttpRequest) and call `window.WatchyTest.*`; fixtures from `../tests/fixtures/`.
- **Doubles:** fixtures in `tests/fixtures/` (secret `TESTSECRET`); no real network.
- **Commands:** Android narrow `cd android && ./gradlew testDebugUnitTest --tests 'me.watchy.tv.<Class>'` · full `./gradlew testDebugUnitTest` · screenshots `./gradlew recordPaparazziDebug` (record) / `verifyPaparazziDebug` (verify) · static `./gradlew compileDebugKotlin lintDebug` · Tizen `node --test tizen/test/` + the tizen-es5 check · per-test coverage: none.
- **Flakiness:** inject time (the guide fixture is time-shifted); no sleeps; Paparazzi snapshots are recorded only when the task changes the screen on purpose.
