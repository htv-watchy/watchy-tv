# Phase A: synced account profile and preferences on TV
Goal: both TVs show the account's display name and avatar and use its synced prefs (watchy#15, Linear POO-85).   Status: active

## A1 · Read-only profile + prefs on Android TV and Tizen
Status: review   Depends: —   Session: cloud-1
Accept: GET /api/me/profile and /api/me/prefs with Bearer on launch, sign-in and foreground; cached for first paint and offline; 401 signs out, other errors keep the cache; display name + avatar (letter on the web tone, Phosphor Bold icon, or the Bearer image cached by v) in the rail and Settings → Account; favourite_teams first on Home, time_format on shown times, preferred_feed on Watch, start_view guide at launch; read-only hint to change them on the phone or at watchy.zuxi.me/settings.
| ID | Agent | Files | Status |
| A1.1 | logic-builder | android `Account.kt`, `Api.kt`, `Auth.kt`, `Ui.kt` (fmtTime) | done |
| A1.2 | component-builder | android `AccountViews.kt`, `res/drawable/ic_ph_av_*.xml` | done |
| A1.3 | wiring-builder | android `MainActivity.kt`, `Rail.kt`, `SettingsView.kt`, `HomeView.kt`, `GuideView.kt` | done |
| A1.4 | tizen-builder | `tizen/js/app.js`, `tizen/css/style.css`, `tizen/test/account.test.js` | done |
| A1.5 | test-writer | android `AccountTest.kt` | done |

Not applied on TV (no match in the TV player yet): autoplay (Watch is itself the play action), start_muted (TVs use the set's own volume and mute), auto_switch (no stream failover on TV yet; the failover work should read `Account.prefs.autoSwitch` / `me.prefs.auto_switch`). start_view `schedule` opens Home (no Schedule page on TV).
