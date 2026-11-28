# Releasing the TV apps

There are two release paths. Both are run by hand from the Actions tab; nothing releases on merge.

| Path | Workflow | Builds | Goes to |
|---|---|---|---|
| GitHub release | **TV apps** (`.github/workflows/tv.yml`) | signed `Watchy-<v>-androidtv.apk`, signed `Watchy-<v>-samsung-tizen.wgt`, `watchy-tizen-ota.json` | release `v<v>`, marked latest. Installed apps update themselves from it. |
| Google Play | **Google Play (Android TV)** (`.github/workflows/play.yml`) | signed `Watchy-<v>-androidtv-play.aab` (Gradle build type `play`) | a `tech.fenna.watchy` Android TV track (default `tv:internal`), plus the `play-bundle` run artifact |

The release asset names are a contract with the self-updaters (`Updater.kt` takes the first `.apk` in releases/latest; Tizen `boot.js` reads `watchy-tizen-ota.json`). Never rename them.

## The Play build
`./gradlew bundlePlay -PappVersion=X.Y.Z` is the release build with three differences, because Play doesn't allow apps to update themselves from outside Play:
- `UPDATE_REPO` is empty, so `Updater` never checks GitHub;
- `src/play/AndroidManifest.xml` removes `REQUEST_INSTALL_PACKAGES`;
- minSdk is 24 (Play automatic protection needs it); the GitHub APK stays at 23 for older TVs;
- the package is **`tech.fenna.watchy`**, the same Play listing as the phone app, which has Android TV under Form factors and its own TV track (`tv:internal`, `tv:production`, …). The GitHub APK stays `me.watchy.tv`, so sideloaded TVs keep updating without a reinstall. A Play install and a sideloaded APK are therefore two separate apps on the TV;
- versionCode is `1,000,000,000 + X*10000 + Y*100 + Z` (2.0.1 → 1000020001). One package shares one versionCode space, so the TV codes stay in their own range above the phone app's. Never ship a phone build with a code at or above 1,000,000,000;
- `android.software.leanback` is `required="true"`, so Play offers it only to TVs. The banner (`drawable-xhdpi/banner.png`) and `LEANBACK_LAUNCHER` come from the main manifest.

PR CI builds `bundlePlay` and fails if the bundle still asks for `REQUEST_INSTALL_PACKAGES`.
Play needs each upload to be higher than the last, so bump the version for every Play upload. The GitHub APK uses plain `X*10000 + Y*100 + Z`.
Target SDK 35 is above Play's Android TV minimum (API 34 from Aug 31, 2026). The app has no native code, so the 64-bit rule for TV doesn't apply.

## Secrets
Settings > Secrets and variables > Actions. The four `ANDROID_*` signing secrets are **htv-watchy organization secrets** shared with watchy-app and watchy-tv, so both apps sign with one keystore; the workflows read them as `secrets.ANDROID_*` either way. A repository secret with the same name overrides the organization one, so don't also set them on the repo. PR builds work without them; release and Play runs fail early with a message naming the missing secret.

| Secret | Used by | Value |
|---|---|---|
| `ANDROID_KEYSTORE_BASE64` | tv.yml, play.yml | `base64 -i release.jks \| pbcopy` |
| `ANDROID_KEYSTORE_PASSWORD` | tv.yml, play.yml | store password |
| `ANDROID_KEY_ALIAS` | tv.yml, play.yml | key alias (default `watchy` if unset) |
| `ANDROID_KEY_PASSWORD` | tv.yml, play.yml | key password (defaults to the store password if unset) |
| `PLAY_SERVICE_ACCOUNT_JSON` | play.yml | the service account's JSON key file, pasted raw (not base64) |
| `TIZEN_AUTHOR_P12_BASE64`, `TIZEN_AUTHOR_PASSWORD`, `TIZEN_DISTRIBUTOR_P12_BASE64`, `TIZEN_DISTRIBUTOR_PASSWORD` | tv.yml | Samsung certificates |

## Signing key and Play App Signing
Use one keystore for everything. Every GitHub APK must be signed with it, or installed apps can't update. The same keystore can be shared with other apps (for example the phone app).

The Play build goes into the existing `tech.fenna.watchy` listing, which already has Play App Signing set up by the phone app. Play accepts an upload only if it is signed with that listing's **upload key**, so this keystore must be the phone app's upload key. The four `ANDROID_*` org secrets are shared with watchy-app for that reason. Play then re-signs with the listing's app signing key, so the Play TV build and the sideloaded `me.watchy.tv` APK are separate apps with separate signatures.
play.yml prints the signing certificate's SHA-256. Compare it with Play Console > tech.fenna.watchy > Test and release > App integrity > Upload key certificate.

## Google Play service account
1. In Google Cloud Console (console.cloud.google.com), pick or create a project, open APIs & Services > Library, and enable the **Google Play Android Developer API**.
2. Go to IAM & Admin > Service accounts > Create service account (for example `watchy-ci`). It needs no Cloud roles. Open it, then Keys > Add key > Create new key > JSON. Store the downloaded file as `PLAY_SERVICE_ACCOUNT_JSON` and then delete it locally.
3. In Play Console, go to Users and permissions > Invite new users. Enter the service account's email. Under App permissions, add the `tech.fenna.watchy` app and grant **Release apps to testing tracks** and **View app information and download bulk reports** (add **Release to production** only if you want play.yml to publish there). Send the invite; a service account doesn't need to accept it.

## Uploading
Run **Google Play (Android TV)** with *upload* on. It lists the listing's tracks (and fails naming them if the chosen track doesn't exist), then uploads to the chosen one, `tv:internal` by default. With *upload* off it only builds the `play-bundle` artifact, for a manual upload in Play Console.

## Installing an internal test on Google TV
The TV Play Store has no menu for test tracks, and internal-test apps don't appear in TV search.
1. Make sure the TV's Google account is in the internal testers list. Open the opt-in link (Testing > Internal testing > Testers > Copy link) on a phone or computer signed in to that account, and accept.
2. Then either press Install on the app's play.google.com page and pick the TV, or open Play Store > profile > Manage apps & games on the TV. The first rollout can take up to about an hour to appear.
For a quick one-off build, Internal app sharing works the same way: open its link on a phone signed in to the same account and choose the TV.
