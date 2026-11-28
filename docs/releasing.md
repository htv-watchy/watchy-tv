# Releasing the TV apps

Android TV ships **only** as a sideloaded APK from GitHub releases (with the in-app self-updater). It is not on Google Play. Samsung TVs get the .wgt and OTA updates.

Run it by hand: Actions > **TV apps** (`.github/workflows/tv.yml`) > Run workflow (version). Nothing releases on merge.

| Builds | Goes to |
|---|---|
| signed `Watchy-<v>-androidtv.apk` (`me.watchy.tv`, minSdk 23), signed `Watchy-<v>-samsung-tizen.wgt`, `watchy-tizen-ota.json` | release `v<v>`, marked latest. Installed apps update themselves from it. |

The release asset names are a contract with the self-updaters (`Updater.kt` takes the first `.apk` in releases/latest; Tizen `boot.js` reads `watchy-tizen-ota.json`). Never rename them. versionCode is `X*10000 + Y*100 + Z`, and Android won't install a lower code over a higher one, so every release must be newer than any build already installed. The release job enforces this: the version must be above the latest release here and above **2.0.5** (code 20005), the last release of the retired `mfan88/watchy` repo, which some TVs still have.

Install by hand: `adb connect <tv-ip>` then `adb install -r Watchy-<v>-androidtv.apk`. `INSTALL_FAILED_VERSION_DOWNGRADE` means the TV has a newer build; `INSTALL_FAILED_UPDATE_INCOMPATIBLE` means it was signed with another key. Either way `adb uninstall me.watchy.tv` removes it (and its sign-in) so the APK installs clean.

## Secrets
Settings > Secrets and variables > Actions. The four `ANDROID_*` signing secrets are **htv-watchy organization secrets** shared with watchy-app and watchy-tv, so both apps sign with one keystore; the workflows read them as `secrets.ANDROID_*` either way. A repository secret with the same name overrides the organization one, so don't also set them on the repo. PR builds work without them; a release run fails early with a message naming the missing or wrong secret.

| Secret | Used by | Value |
|---|---|---|
| `ANDROID_KEYSTORE_BASE64` | tv.yml | `base64 -i release.jks \| pbcopy` |
| `ANDROID_KEYSTORE_PASSWORD` | tv.yml | store password |
| `ANDROID_KEY_ALIAS` | tv.yml | key alias (default `watchy` if unset) |
| `ANDROID_KEY_PASSWORD` | tv.yml | key password (defaults to the store password if unset) |
| `TIZEN_AUTHOR_P12_BASE64`, `TIZEN_AUTHOR_PASSWORD`, `TIZEN_DISTRIBUTOR_P12_BASE64`, `TIZEN_DISTRIBUTOR_PASSWORD` | tv.yml | Samsung certificates |

## Signing key
Use one keystore for every release. Every GitHub APK must be signed with it, or installed apps can't update. The release job checks the keystore, password and alias with keytool first and prints the certificate SHA-256.
