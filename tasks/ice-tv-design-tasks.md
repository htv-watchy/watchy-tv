# Phase A: Ice foundations in the Watchy TV Figma file
Goal: the Watchy TV Figma file shows the TV apps in the shared Ice palette, TV focus treatment and new brand marks, ready for Marcus to approve before any code changes.   Status: active

Scope: Figma and design docs only. No change to `android/` or `tizen/` in this phase (Marcus, 2026-11-28). Colors, focus and branding only; typography stays as the apps have it today (DM Sans titles, IBM Plex Sans body, Anxler wordmark) and is a later phase. TV is Dark only.
Sources: `../watchy/tokens/watchy.tokens.json`, `../watchy/tokens/README.md`, `../watchy/docs/design/foundations/tokens.md` (§5 States, Decisions), `../watchy/brand/`. Watchy Figma file `p5OUFkxEnG3T8aSXC7Gpf9` (Foundations page). The Watchy file is not published as a library, so the TV file mirrors its variables locally under the same names.
Design docs: `docs/design/ice-tv/` (tokens.md, flow.md, a11y.md, review.md).

## A1 · Ice variables in the TV file (Linear POO-5)
Status: review   Depends: —   Session: cloud-1
Accept: local `Color` collection with the 18 Ice roles (mode Dark, values equal to `color.dark.*`) and hidden `Primitives`; local `Focus` collection (mode TV: ring 6, gap 6, scale 1.04); names identical to the Watchy file; tokens.md with roles, values, measured contrast and Figma ↔ code mapping for TV.
| ID | Agent | Files | Status |
| A1.1 | color-designer | Figma variables; docs/design/ice-tv/tokens.md | done |

## A2 · Brand marks (Linear POO-7)
Status: review   Depends: A1   Session: cloud-1
Accept: Components page has Brand/Wordmark, Brand/App icon, Brand/App icon/Adaptive foreground + background, Brand/TV banner (320×180) from `../watchy/brand/*.svg`, fills bound to `bg`, `accent`, `text`.
| ID | Agent | Files | Status |
| A2.1 | canvas-designer | Figma Components page, Brand section; docs/design/ice-tv/flow.md | done |

## A3 · TV components with Ice states (Linear POO-8)
Status: review   Depends: A1   Session: cloud-1
Accept: components with variants rest / focused / selected / selected+focused (where they apply): Game tile (6 px `focus` ring, 6 px gap, 1.04 zoom), Top tab, Feed chip, Guide cell (incl. now), Settings option, Primary button (rest `accent-dim` + `text`, focused `accent` + `on-accent`), Sign-in field (rest `stroke-strong` 2 px border on `bg`; focused = 6 px `focus` ring outside with 6 px gap, no zoom, border stays `stroke-strong` (PM default, the foundations leave TV input focus open); error = `error` border + `error` message), error message, Live/Soon badges, OSD panel on `scrim`, guide now-line. Selected = `surface-hi` + 4×24 px `accent` bar under the label. Every fill and stroke bound to a variable; no raw hex.
| ID | Agent | Files | Status |
| A3.1 | canvas-designer | Figma Components page; flow.md | done |
| A3.2 | color-designer | bindings on A3.1 components; tokens.md §3/§5 | done |

## A4 · TV screens in Ice (Linear POO-9)
Status: review   Depends: A2, A3   Session: cloud-1
Accept: 1920×1080 frames of Sign-in (code, code-expired, approved, failed, password, password-error; QR + short code per Marcus 2026-11-28), Home, Guide, Settings, Player OSD and the update dialog, laid out as the apps are today (Paparazzi snapshots, `tizen/css/style.css`), built from A3 components, focused element marked in every frame. Marcus chose components and screens (2026-11-28).
| ID | Agent | Files | Status |
| A4.1 | canvas-designer | Figma Screens page; flow.md | done |

## A5 · Accessibility and design review (Linear POO-10)
Status: review   Depends: A3, A4   Session: cloud-1
Accept: a11y.md verdict PASS or PASS WITH REQUIRED CHANGES done; review.md `APPROVE`; findings routed and fixed.
| ID | Agent | Files | Status |
| A5.1 | a11y-designer | Figma focus annotations; docs/design/ice-tv/a11y.md | done |
| A5.2 | design-reviewer | review notes; docs/design/ice-tv/review.md | done |

## A6 · TV splash screen (Linear POO-26)
Status: review   Depends: A2   Session: cloud-1
Accept: 1920×1080 Dark splash frames (start, shown, handoff) with Brand/App icon centred and Brand/Wordmark under it on `bg`; timing on the frame and in flow.md, identical for Android TV and Tizen and matched with watchy-app: fade in 300 ms cubic-bezier(0.2, 0, 0, 1); hold ≥ 500 ms after fade-in, ≤ 3 s, until the session check ends; fade out 250 ms cubic-bezier(0.4, 0, 1, 1) crossfading into Sign-in/code or Home over the same 250 ms; reduced motion 150 ms linear.
| ID | Agent | Files | Status |
| A6.1 | canvas-designer | Figma Screens page; flow.md | done |

Phase status: all tasks in review, waiting on Marcus's approval of the Figma designs. Linear issues stay In Review until then.
