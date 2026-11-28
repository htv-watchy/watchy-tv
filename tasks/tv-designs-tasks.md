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

## B3 · Tizen: close the remaining gaps to the Figma screens (Linear POO-52)
Status: review   Depends: B1   Session: cloud-2
Accept: every Watchy TV Figma frame audited against tizen/ in a browser render; broadcast picker (game subtitle, outlined Recommended tag, row and panel borders), Guide (CHANNEL header, spacing, "Home · Provider" channel line, detail line, Now cells accent-dim with "Live · start – end", Left/Right stay in the row), Settings (PLAYBACK overline, "Stream format" title, pill options with the selected bar under the label, device · Tizen · Watchy line), OSD line "Home · Provider", password panel wordmark, dialog border; ES5 and tizen tests green.
| ID | Agent | Files | Status |
| B3.1 | tizen-builder | tizen/js/app.js, tizen/css/style.css | done |
