# Phase B: build the approved TV designs
Goal: both TV apps match the approved Watchy TV Figma file (streaming Home, nav rail, broadcast picker, QR sign-in), with Barlow Condensed + PT Sans and Phosphor Bold icons.   Status: active

Scope: android/ and tizen/. No installs on Marcus's TVs. Designs approved as-is (Marcus, 2026-11-28); fonts and icons follow `../watchy/docs/design/foundations/fonts-and-icons.md`.

## B1 · Build the TV designs and sign-in v2 (Linear POO-38, POO-21, POO-22)
Status: review   Depends: —   Session: cloud-1
Accept: splash; QR + short code sign-in on key.zuxi.me with expired/failed/approved/password states; token sessions with refresh, sign out and the v1 upgrade path; nav rail + sign-out confirm; Home hero, rows, row scroll and backdrop, broadcast picker, empty/offline states; Guide, Settings, OSD and update dialog restyled; Tizen OTA-safe; Tizen signed in CI from repo secrets; checks green.
| ID | Agent | Files | Status |
| B1.1 | feature-builder (Android) | android/ | done |
| B1.2 | tizen-builder | tizen/ | done |
| B1.3 | PM | .github/workflows/tv.yml, docs/app-map.md | done |
