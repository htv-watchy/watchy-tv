# Releasing the TV apps

There are two release paths. Both are run by hand from the Actions tab; nothing releases on merge.

| Path | Workflow | Builds | Goes to |
|---|---|---|---|
| GitHub release | **TV apps** (`.github/workflows/tv.yml`) | signed `Watchy-<v>-androidtv.apk`, signed `Watchy-<v>-samsung-tizen.wgt`, `watchy-tizen-ota.json` | release `v<v>`, marked latest. Installed apps update themselves from it. |
| Google Play | **Google Play (Android TV)** (`.github/workflows/play.yml`) | signed `Watchy-<v>-androidtv-play.aab` (Gradle build type `play`) | a Play track (default `internal`), plus the `play-bundle` run artifact |

The release asset names are a contract with the self-updaters (`Updater.kt` takes the first `.apk` in releases/latest; Tizen `boot.js` reads `watchy-tizen-ota.json`). Never rename them.

## The Play build
`./gradlew bundlePlay -PappVersion=X.Y.Z` is the release build with three differences, because Play doesn't allow apps to update themselves from outside Play:
- `UPDATE_REPO` is empty, so `Updater` never checks GitHub;
- `src/play/AndroidManifest.xml` removes `REQUEST_INSTALL_PACKAGES`;
- minSdk is 24 (Play automatic protection needs it); the GitHub APK stays at 23 for older TVs;
- `android.software.leanback` is `required="true"`, so Play offers it only to TVs. The banner (`drawable-xhdpi/banner.png`) and `LEANBACK_LAUNCHER` come from the main manifest.

PR CI builds `bundlePlay` and fails if the bundle still asks for `REQUEST_INSTALL_PACKAGES`.
versionCode is `X*10000 + Y*100 + Z`, and Play needs each upload to be higher than the last, so bump the version for every Play upload.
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

Play App Signing is mandatory for new Play apps. When the first release is created in Play Console, choose **Use a different key > Export and upload a key from Java keystore** and follow the PEPK steps with this keystore. Play then signs with the same key as the GitHub APK, so a Play install and a sideloaded APK can update over each other. The same keystore also serves as the upload key.
If Google generates the app signing key instead, this keystore becomes only the upload key. Play builds then carry a different signature from GitHub APKs, and anyone switching between the two has to uninstall first.
play.yml prints the signing certificate's SHA-256 so it can be compared with Play Console > Test and release > App integrity.

## Google Play service account
1. In Google Cloud Console (console.cloud.google.com), pick or create a project, open APIs & Services > Library, and enable the **Google Play Android Developer API**.
2. Go to IAM & Admin > Service accounts > Create service account (for example `watchy-ci`). It needs no Cloud roles. Open it, then Keys > Add key > Create new key > JSON. Store the downloaded file as `PLAY_SERVICE_ACCOUNT_JSON` and then delete it locally.
3. In Play Console, go to Users and permissions > Invite new users. Enter the service account's email. Under App permissions, add Watchy TV and grant **Release apps to testing tracks** and **View app information and download bulk reports** (add **Release to production** only if you want play.yml to publish there). Send the invite; a service account doesn't need to accept it.

## First Play release (once, by hand)
The Play API can't create an app or its first release.
1. In Play Console, create the app with package `me.watchy.tv`. Under Test and release > Advanced settings > Form factors, add **Android TV**.
2. Run **Google Play (Android TV)** with *upload* off. Download `Watchy-<v>-androidtv-play.aab` from the run's `play-bundle` artifact.
3. Go to Testing > Internal testing > Create new release, choose the signing key (see above), and upload the .aab. Add a tester email list and roll it out.
4. From then on, run the workflow with *upload* on and track `internal`. While the app has never been published, Play may accept only `status: draft`; if the upload says so, re-run with draft.

## Installing an internal test on Google TV
The TV Play Store has no menu for test tracks, and internal-test apps don't appear in TV search.
1. Make sure the TV's Google account is in the internal testers list. Open the opt-in link (Testing > Internal testing > Testers > Copy link) on a phone or computer signed in to that account, and accept.
2. Then either press Install on the app's play.google.com page and pick the TV, or open Play Store > profile > Manage apps & games on the TV. The first rollout can take up to about an hour to appear.
For a quick one-off build, Internal app sharing works the same way: open its link on a phone signed in to the same account and choose the TV.
