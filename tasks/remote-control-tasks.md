# Phase C: control the TV from the phone (remote-control receiver)
Goal: the TV apps act as receivers for `../watchy/docs/remote-control.md` v1, so the phone app can open, play, pause, stop and set the volume on a TV.   Status: active

Scope: android/ (C1) and tizen/ (C2). The relay and `/api/remote/key` are built in the watchy repo; the controller in watchy-app. No release of watchy-tv until the relay is deployed on key.zuxi.me.

## C1 · Android TV receiver: Wi-Fi + relay (Linear POO-61)
Status: review   Depends: —   Session: cloud-1
Accept: while the app is open and signed in it advertises `_watchy._tcp` over NSD with TXT v, id, acct, kind and serves `ws://…:47800/remote` with the HMAC handshake and signed, seq-checked frames (4 controllers, 5 failed handshakes a minute per address, 5 s handshake, 20 s ping / 45 s timeout); joins the relay as a receiver with its LAN address, sends `update` on address changes and reconnects with backoff; `open`, `play`, `pause`, `stop`, `volume`, `volume_step`, `mute`, `get_state` work from Home, Guide and the player with one `ack` each and `unsupported` for unknown types; `state` after every change, each `get_state` and every 15 s while playing; volume through AudioManager with `can_volume` false on fixed-volume devices; a toast the first time each controller connects in a session; no new dependency; unit tests for the handshake, framing, WebSocket codec, command parsing and the server with a scripted controller; `./gradlew compileDebugKotlin lintDebug testDebugUnitTest` green in CI.
Contract: `docs/remote-receiver.md`
| ID | Agent | Files | Status |
| C1.1 | logic-builder | android/…/RemoteProtocol.kt, RemoteServer.kt, RemoteRelay.kt, Auth.kt | done |
| C1.2 | wiring-builder | android/…/Remote.kt, WatchyApp.kt, MainActivity.kt, PlayerActivity.kt, AndroidManifest.xml | done |
| C1.3 | test-writer | android/app/src/test/…/RemoteProtocolTest.kt, RemoteServerTest.kt, AuthTest.kt | done |
| C1.4 | PM | docs/app-map.md, docs/remote-receiver.md | done |
| C1.5 | PM (review fixes) | RemoteServer.kt, RemoteProtocol.kt, Remote.kt | done |
| C1.3b | test-writer | RemoteProtocolTest.kt, RemoteServerTest.kt | done |

Deferred (code review LOW): socket writes have no timeout and every direct and relay send shares the hub's one network thread, so a stalled LAN controller with a full TCP buffer could delay relay sends. Follow-up: a per-peer writer or a write timeout that drops the peer.

## C2 · Tizen receiver over the relay
Status: done (shipped in #12 from another thread)   Depends: —   Session: —
Accept: joins the relay as a receiver (no LAN server, no mDNS), handles the same commands with acks, `state` by `publish`, volume through `tizen.tvaudiocontrol` (privilege `tv.audio`), the connect toast; ES5 and OTA-safe.
| ID | Agent | Files | Status |
| C2.1 | tizen-builder | tizen/js/app.js, tizen/config.xml | backlog |
