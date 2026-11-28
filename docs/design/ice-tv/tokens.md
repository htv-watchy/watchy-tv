# Ice TV: color tokens

Status: A1.1 done (Figma variables created, spec only; no change to `android/` or `tizen/`) · Figma file: Watchy TV `g74EMUh3kNgtF0ZIgDID7J`

The TV file mirrors the Watchy file (`p5OUFkxEnG3T8aSXC7Gpf9`, not published as a library) under the same names, descriptions, scopes and code syntax. A token change starts in the Watchy file and its `../watchy/tokens/watchy.tokens.json`, then is copied here. TV is Dark only, so `Color` has one mode, `Dark`.

Measured by script (WCAG 2.x relative luminance, two decimals). Figma values read back and compared with `color.dark.*` and `focus.tv.*` in `watchy.tokens.json`: 18 roles and 3 focus values, 0 mismatches.

## Figma structure

| Collection | ID | Mode | Variables | Notes |
| --- | --- | --- | --- | --- |
| `Primitives` | `VariableCollectionId:3:2` | `Value` | 25 (gray, ice, red, amber, `gray/950-a60`) | hidden from publishing, no scopes, never bound to layers |
| `Color` | `VariableCollectionId:3:28` | `Dark` | 18 roles, each an alias to a primitive | bind layers to these only |
| `Focus` | `VariableCollectionId:3:47` | `TV` | 3 FLOAT | ring 6, gap 6, scale 1.04 |

## 1 Roles used

All 18 roles exist in the file. Role to primitive and TV use:

| Role | Primitive | TV use |
| --- | --- | --- |
| `bg` | gray/950 | screen background, sign-in field fill |
| `surface` | gray/900 | game tiles, settings options at rest, guide cells at rest, setup panel |
| `surface-hi` | gray/850 | selected tab, option, chip, current-time cell |
| `stroke` | gray/800 | tile, panel and field borders at rest (decorative), guide header line |
| `stroke-strong` | gray/500 | sign-in field border at rest (NEW) |
| `text` | gray/50 | primary text |
| `text-dim` | gray/300 | meta, period, clock, tab at rest |
| `text-faint` | gray/400 | counts, section labels |
| `accent` | ice/400 | focus fill of text controls and primary button, selected bar, now-line |
| `accent-dim` | ice/900 | primary button at rest, current-time guide cell edge |
| `on-accent` | ice/975 | content on an accent fill (NEW) |
| `live` | red/400 | LIVE badge fill (badge and dot only) |
| `on-live` | gray/950 | LIVE badge text (NEW) |
| `soon` | amber/400 | SOON badge fill |
| `on-soon` | gray/950 | SOON badge text (NEW) |
| `focus` | gray/50 | game tile focus ring (NEW) |
| `error` | red/400 | sign-in error text and field border (NEW) |
| `scrim` | gray/950 at 60% | OSD panel and overlays on video (NEW) |

## 2 Values (Dark)

| Role | Hex | Figma code syntax (WEB / ANDROID) |
| --- | --- | --- |
| bg | #0A0F16 | `var(--bg)` / `@color/bg` |
| surface | #121A24 | `var(--surface)` / `@color/surface` |
| surface-hi | #1B2533 | `var(--surface-hi)` / `@color/surface_hi` |
| stroke | #2B3748 | `var(--stroke)` / `@color/stroke` |
| stroke-strong | #6B7A8E | `var(--stroke-strong)` / `@color/stroke_strong` |
| text | #EEF4FA | `var(--text)` / `@color/text` |
| text-dim | #A3B1C2 | `var(--text-dim)` / `@color/text_dim` |
| text-faint | #8391A3 | `var(--text-faint)` / `@color/text_faint` |
| accent | #5AB4FF | `var(--accent)` / `@color/accent` |
| accent-dim | #173A5E | `var(--accent-dim)` / `@color/accent_dim` |
| on-accent | #04111F | `var(--on-accent)` / `@color/on_accent` |
| live | #FF4D5E | `var(--live)` / `@color/live` |
| on-live | #0A0F16 | `var(--on-live)` / `@color/on_live` |
| soon | #FFB547 | `var(--soon)` / `@color/soon` |
| on-soon | #0A0F16 | `var(--on-soon)` / `@color/on_soon` |
| focus | #EEF4FA | `var(--focus)` / `@color/focus` |
| error | #FF4D5E | `var(--error)` / `@color/error` |
| scrim | #0A0F1699 (gray/950 at 60%; Android ARGB `#990A0F16`) | `var(--scrim)` / `@color/scrim` |

Focus: `focus-ring-width` 6 (`@dimen/focus_ring_width`), `focus-gap` 6 (`@dimen/focus_gap`), `focus-scale` 1.04 (`@dimen/focus_scale`).

## 3 Contrast (pairs TV uses, Dark)

These match `foundations/tokens.md` §3 Dark. Thresholds: 4.5 text, 3.0 large text, icons, borders, focus rings.

| Foreground on background | Ratio | Need | Result | TV use |
| --- | --- | --- | --- | --- |
| text on bg | 17.35 | 4.5 | pass | body text |
| text on surface | 15.81 | 4.5 | pass | tile, option, guide cell text |
| text on surface-hi | 13.95 | 4.5 | pass | selected tab, option, chip |
| text-dim on bg | 8.81 | 4.5 | pass | meta, clock, tab at rest |
| text-dim on surface | 8.03 | 4.5 | pass | option at rest, guide meta |
| text-dim on surface-hi | 7.08 | 4.5 | pass | meta on selected or current cell |
| text-faint on bg | 5.99 | 4.5 | pass | counts, section labels |
| text-faint on surface | 5.46 | 4.5 | pass | tile placeholder, labels |
| text-faint on surface-hi | 4.82 | 4.5 | pass | labels on raised |
| error on bg | 5.93 | 4.5 | pass | error text |
| error on surface | 5.40 | 4.5 | pass | error text and field border on the setup panel |
| error on surface-hi | 4.76 | 4.5 | pass | error on raised |
| on-accent on accent | 8.51 | 4.5 | pass | focused tab, option, chip, guide cell, button |
| text on accent-dim | 10.51 | 4.5 | pass | primary button at rest |
| accent vs accent-dim | 5.22 | 3.0 | pass | rest to focus change on the primary button |
| on-live on live | 5.93 | 4.5 | pass | LIVE badge |
| on-soon on soon | 10.94 | 4.5 | pass | SOON badge |
| live on bg | 5.93 | 3.0 | pass | live dot |
| focus on bg | 17.35 | 3.0 | pass | tile ring |
| focus on surface | 15.81 | 3.0 | pass | tile ring over a card |
| focus on surface-hi | 13.95 | 3.0 | pass | ring on raised |
| stroke-strong on bg | 4.39 | 3.0 | pass | field border |
| stroke-strong on surface | 4.00 | 3.0 | pass | field border on the setup panel |
| accent on bg | 8.61 | 4.5 | pass | now-line, selected bar |
| accent on surface | 7.85 | 4.5 | pass | selected bar on a card |
| text on scrim over white | 4.56 | 4.5 | pass | OSD over the brightest video pixel |
| text on scrim over black | 18.01 | 4.5 | pass | OSD over a dark pixel |

Known edge fails, accepted in foundations (§3 Decisions): `accent-dim` vs `bg` 1.65 and vs `surface` 1.50. The resting primary button fill edge is below 3.0; its label carries the name (text on accent-dim 10.51), so WCAG 1.4.11 does not require the edge.

Avoid (measured): `focus` ring on an `accent` fill 2.02; `text-faint` on `accent-dim` 3.63; `text` on `live` 2.93; `text` on `soon` 1.59; `accent` bar on an `accent` fill 1.00; `text-dim` or `text-faint` on `accent` 1.02 and 1.44.

## 4 Figma ↔ code mapping (TV)

Tizen 2.4 has no CSS custom properties: the Tizen column is the literal hex to use. Android names go in `res/values/colors.xml`. Today's values come from `android/app/src/main/res/values/colors.xml` and `tizen/css/style.css`.

| Figma | Android name | Android today → new | Tizen today → new (literal) |
| --- | --- | --- | --- |
| bg | `bg` | #0B0E13 → #0A0F16 | #0B0E13 → #0A0F16 (body, `#setup`, `#user`, `#key`) |
| surface | `surface` | #151A22 → #121A24 | #151A22 → #121A24 (`.tile`, `.opt`, `.prog`, `#setup .panel`) |
| surface-hi | `surface_hi` | #1E2530 → #1B2533 | #1E2530 → #1B2533 (`.tab.sel`, `.opt.sel`, `.feed`, `.prog.now`) |
| stroke | `stroke` | #2A3240 → #2B3748 | #2A3240 → #2B3748 (`.tile`, `#g-head`, `#setup .panel`, `.av`) |
| stroke-strong | `stroke_strong` (NEW) | — → #6B7A8E | #2A3240 → #6B7A8E (`#user`, `#key` border at rest) |
| text | `text` | #F2F4F8 → #EEF4FA | #F2F4F8 → #EEF4FA |
| text-dim | `text_dim` | #9AA4B2 → #A3B1C2 | #9AA4B2 → #A3B1C2 (`.dim`, `.tab`, `.opt`, `#clock`, `.sub`) |
| text-faint | `text_faint` | #5F6978 → #8391A3 | #5F6978 → #8391A3 (`.count`, `.s-sec`, `#s-device`, `.tile .pair`) |
| accent | `accent` | #4C8DFF → #5AB4FF | #4C8DFF → #5AB4FF (`.nowline`, `.prog.focus`, `.btn.focus`, `.feed.focus`) |
| accent-dim | `accent_dim` | #1F3A66 → #173A5E | #1F3A66 → #173A5E (`.btn`, `.prog.now` border) |
| on-accent | `on_accent` (NEW) | — → #04111F | — → #04111F (text on every focused fill) |
| live | `live` | #E5484D → #FF4D5E | #E5484D → #FF4D5E (`.badge.live`) |
| on-live | `on_live` (NEW) | — → #0A0F16 | #F2F4F8 → #0A0F16 (`.badge.live` text) |
| soon | `soon` | #F0A93B → #FFB547 | #F0A93B → #FFB547 (`.badge.soon`) |
| on-soon | `on_soon` (NEW) | — → #0A0F16 | #0B0E13 → #0A0F16 (`.badge.soon` text) |
| focus | `focus` (NEW) | — → #EEF4FA | #F2F4F8 → #EEF4FA (`.tile.focus` ring) |
| error | `error` (NEW) | — → #FF4D5E | #E5484D → #FF4D5E (`#setup-err`; live red today) |
| scrim | `scrim` (NEW) | — → #990A0F16 (ARGB) | `rgba(11,14,19,.85)` → `rgba(10,15,22,.6)` (`#osd`) |

Android state lists: `res/color/pill_text.xml` and `glass_text.xml` use `@color/bg` when focused. Under the new focus fill (accent) they become `@color/on_accent`; `glass_sub.xml` focused literal `#4A5260` has no Ice role and needs an app follow-up. Focus size values: `@dimen/focus_ring_width` 6dp-equivalent on the 1920×1080 canvas, gap 6, scale 1.04; Tizen: `.tile.focus` border 6px, `scale(1.04)`. `.feed.focus` scale(1.06) is drift against 1.04.

## 5 States (TV only, Dark)

| Element | Rest | Focused | Selected | Selected + focused |
| --- | --- | --- | --- | --- |
| Game tile | `surface` fill, `stroke` border | `focus` ring 6 px (`focus-ring-width`) outside the tile with a 6 px gap (`focus-gap`), zoom 1.04 (`focus-scale`) | n/a | n/a |
| Text control (top tab, feed chip, settings option, guide cell) | text `text-dim`, fill `surface` (tab: none) | `accent` fill, `on-accent` content (8.51); no ring on an accent fill | `surface-hi` fill, `text`, plus a 4×24 px `accent` bar under the label | `accent` fill, `on-accent` label, and the bar becomes `on-accent` (an accent bar on an accent fill is 1.00) |
| Primary button | `accent-dim` fill, `text` label (10.51) | `accent` fill, `on-accent` label (8.51) | n/a | n/a |
| Sign-in field | `bg` fill, `stroke-strong` 2 px border (4.39 on bg) | `focus` ring 6 px (`focus-ring-width`) outside the field with a 6 px gap (`focus-gap`), no zoom; the border stays `stroke-strong` (2 px). The 4 px accent border Tizen has today is replaced | n/a | n/a |
| Sign-in field, error | `error` 2 px border and `error` message text | same ring as focused; border stays `error` | n/a | n/a |
| Secondary button (TV/Secondary button) | `surface-hi` fill, `text` label (13.95) | `accent` fill, `on-accent` label (8.51) | n/a | n/a |
| Icon button (TV/Icon button) | `surface` fill, `text-dim` icon and label | `accent` fill, `on-accent` content | `surface-hi` fill, `text`, 4×24 px `accent` bar | `accent` fill, `on-accent` content and bar (same rule as Top tab) |
| Sign-in code panel (17:432, a11y R3) | `surface` panel, no ring | focusable stop: `focus` ring 6 px + 6 px gap outside the panel, no zoom | n/a | n/a |
| QR tile, expired | `text` tile, `bg` modules | n/a (not a stop) | n/a | n/a; whole tile at 25% opacity (inactive, deliberately low contrast: modules to tile 2.21, tile to panel 2.15, exempt as inactive; the text states the expiry) |
| LIVE / SOON badge | `live` fill, `on-live` text / `soon` fill, `on-soon` text | no focus | n/a | n/a |
| OSD panel | `scrim` fill, `text` content; over video, Dark only | n/a | n/a | n/a |
| Guide now-line | `accent` 3 px line | n/a | n/a | n/a |
| Nav item (TV/Nav item 30:292) | icon and label `text-dim` on the rail `surface`, no fill | `accent` fill, `on-accent` icon and label | `surface-hi` fill, `text` icon and label, 4×24 px `accent` bar | `accent` fill, `on-accent` icon, label and bar (an accent bar on an accent fill is 1.00) |
| Nav rail, collapsed (TV/Nav rail 31:305) | `surface` panel, `stroke` right edge; app icon `accent` outline on `surface` | n/a (focus lives on the nav items) | per Nav item | per Nav item |
| Nav rail, expanded | `surface` panel + `stroke` border over a full-screen `scrim` (60%) that dims the rest of the screen; labels `text-dim` / `text` | per Nav item | per Nav item | per Nav item |
| Hero (TV/Hero 32:320) | `Art placeholder` gradient `surface` to `surface-hi`, then `Scrim left` and `Scrim bottom` (`scrim` fading to alpha 0). Eyebrow, title, meta `text` only; LIVE badge `live` + `on-live`; page dots `stroke-strong`, current dot `accent` | buttons follow Primary / Secondary button (`accent` fill, `on-accent`) | n/a | n/a |
| Art card (TV/Art card 33:271) | `surface` tile + `stroke` border, art, bottom `Scrim` (`scrim` fading to alpha 0); matchup and time `text` only; LIVE badge `live` + `on-live` | `focus` ring 6 px + 6 px gap, zoom 1.04 (same as Game tile) | n/a | n/a |
| Art / hero placeholder label ("Team A vs Team B") | `text-faint` on the placeholder art. Stand-in for artwork only; it disappears with real art, so it is exempt from the "`text` only over art" rule | n/a | n/a | n/a |
| Row header (TV/Row header 33:272) | title `text`, count `text-faint`, both on `bg` | n/a (not a stop) | n/a | n/a |
| Broadcast row (TV/Broadcast row 34:287) | `surface` fill + `stroke` border; avatar `stroke` disc with `stroke-strong` ring and `text` initials; name `text`, role `text-dim`; "Recommended" tag: `stroke-strong` border, `text-dim` label, no fill | `accent` fill; name, role, tag border and label, avatar ring `on-accent`; avatar disc stays `stroke` with `text` initials (the on-accent ring closes the disc) | `surface-hi` fill, same content colors as rest, 4×24 px `accent` bar | `accent` fill, content and bar `on-accent` |
| Broadcast picker (TV/Broadcast picker 34:288) | `surface` panel + `stroke` border over a full-screen `scrim`; title `text`, subtitle `text-dim`; rows follow Broadcast row. Hint ("Back to close") sits on the scrim and is `text` | row focus per Broadcast row | the current broadcast is `surface-hi` + `accent` bar | `accent` fill, `on-accent` content and bar |

TV decision (PM default, passed by a11y): the input focus is the same ring and gap as the game tile, without the zoom. FOLLOW-UP watchy: record the TV input focus rule (ring + gap, no zoom) in docs/design/foundations/tokens.md §5

Disabled is not used on TV. Pressed is not used (remote only, no pointer).

## 6 Component pairs

Foreground/background pairs actually bound in the components (Figma sections `Components` 7:2 and `Brand` 6:2), measured by script (WCAG 2.x, two decimals). Need: 4.5 text, 3.0 icons, bars, borders and focus rings. Scrim pairs composite `scrim` (gray/950 at 60%) over the stated backdrop.

| Node | Pair | Ratio | Need | Result |
| --- | --- | --- | --- | --- |
| TV/Badge Live | on-live on live | 5.93 | 4.5 | pass |
| TV/Badge Soon | on-soon on soon | 10.94 | 4.5 | pass |
| TV/Game tile Rest+Focused | text-faint (team pair) on surface-hi | 4.82 | 4.5 | pass |
| TV/Game tile | stroke on surface (decorative border) | 1.45 | n/a | n/a (decorative) |
| TV/Game tile Focused | focus ring on bg | 17.35 | 3 | pass |
| TV/Game tile Focused | focus ring on surface | 15.81 | 3 | pass |
| TV/Top tab Rest | text-dim on bg | 8.81 | 4.5 | pass |
| TV/Top tab Selected | text on surface-hi | 13.95 | 4.5 | pass |
| TV/Top tab, Settings option, Feed chip Selected | accent bar on surface-hi | 6.92 | 3 | pass |
| TV/Top tab, Settings option, Feed chip, Guide cell, Icon button Focused | on-accent on accent | 8.51 | 4.5 | pass |
| TV/Top tab, Settings option, Feed chip Selected+Focused | on-accent bar on accent | 8.51 | 3 | pass |
| TV/Feed chip Rest, Selected | text on surface-hi | 13.95 | 4.5 | pass |
| TV/Feed chip Rest, Selected | text-dim (role) on surface-hi | 7.08 | 4.5 | pass |
| TV/Feed chip Rest, Selected avatar | text (initials) on stroke | 10.88 | 4.5 | pass |
| TV/Feed chip Rest, Selected avatar | stroke-strong ring on surface-hi | 3.53 | 3 | pass |
| TV/Feed chip Focused avatar | on-accent ring on accent | 8.51 | 3 | pass |
| TV/Guide cell Rest | text on surface | 15.81 | 4.5 | pass |
| TV/Guide cell Rest | text-dim (meta) on surface | 8.03 | 4.5 | pass |
| TV/Guide cell Now | text on accent-dim | 10.51 | 4.5 | pass |
| TV/Settings option Rest | text-dim on surface | 8.03 | 4.5 | pass |
| TV/Settings option Selected | text on surface-hi | 13.95 | 4.5 | pass |
| TV/Primary button Rest | text on accent-dim | 10.51 | 4.5 | pass |
| TV/Primary button Rest | accent-dim fill vs bg (edge, label carries name) | 1.65 | 3 | fail, accepted (see note) |
| TV/Sign-in field | text-faint (placeholder) on bg | 5.99 | 4.5 | pass |
| TV/Sign-in field | stroke-strong border on bg | 4.39 | 3 | pass |
| TV/Sign-in field Error | error border on bg | 5.93 | 3 | pass |
| TV/Sign-in field Focused | focus ring on bg (ring outside, 6 px + 6 px gap) | 17.35 | 3 | pass |
| TV/Sign-in field Focused | focus ring on `surface` (password panel) | 15.81 | 3 | pass |
| TV/Error message | error text on bg | 5.93 | 4.5 | pass |
| TV/Error message | error icon on bg | 5.93 | 3 | pass |
| TV/Guide now-line | accent on bg | 8.61 | 3 | pass |
| TV/Icon button Rest | text-dim (icon, label) on surface | 8.03 | 4.5 | pass |
| TV/Sign-in/code 17:428 | QR modules `bg` on `text` tile (TV is Dark only, so the tile is light on purpose) | 17.35 | 3 | pass |
| TV/Sign-in/code | link `accent` on `surface` | 7.85 | 4.5 | pass |
| TV/Sign-in/code | code `text` on `surface-hi` box | 13.95 | 4.5 | pass |
| TV/Sign-in/code | status "Waiting for approval…" `text-dim` on `surface` | 8.03 | 4.5 | pass |
| TV/Sign-in/code | expiry `text-faint` on `surface` | 5.46 | 4.5 | pass |
| TV/Sign-in/code-expired 17:451 | expired code `text-faint` on `surface-hi` | 4.82 | 4.5 | pass |
| TV/Sign-in/code-expired | "This code has expired" `text` on `surface`; hint `text-dim` on `surface` | 15.81 / 8.03 | 4.5 | pass |
| TV/Sign-in/code-expired | QR at 25% opacity, modules vs tile / tile vs panel | 2.21 / 2.15 | n/a | n/a (inactive, deliberate; state carried by text) |
| TV/Sign-in/approved 17:480 | check icon `accent` on `surface` | 7.85 | 3 | pass |
| TV/Sign-in/approved | check icon `accent` on `bg` (panel edge) | 8.61 | 3 | pass |
| TV/Sign-in/approved | "Approved on your phone" `text` on `surface`; "Signing in…" `text-dim` on `surface` | 15.81 / 8.03 | 4.5 | pass |
| Sign-in frames | eyebrow / `text-faint` on `bg` | 5.99 | 4.5 | pass |
| TV/Secondary button Rest | `text` on `surface-hi` | 13.95 | 4.5 | pass |
| TV/Secondary button Rest | `surface-hi` fill vs `bg` (edge, label carries name) | 1.24 | 3 | fail, accepted (see note) |
| TV/Secondary button Rest | `surface-hi` fill vs `surface` (edge, on the Update dialog) | 1.13 | 3 | fail, accepted (see note) |
| TV/Secondary button Focused | `on-accent` on `accent` | 8.51 | 4.5 | pass |
| TV/Icon button Selected | `text` on `surface-hi`; `accent` bar on `surface-hi` | 13.95 / 6.92 | 4.5 / 3 | pass |
| TV/Icon button Selected+Focused | `on-accent` content and bar on `accent` | 8.51 | 4.5 / 3 | pass |
| Sign-in code panel Focused | `focus` ring on `bg` / on `surface` | 17.35 / 15.81 | 3 | pass |
| Brand/Wordmark, TV banner | text on bg | 17.35 | 3 | pass |
| Brand/App icon | accent on bg | 8.61 | 3 | pass |
| Brand section labels | text-dim on surface | 8.03 | 4.5 | pass |
| TV/Game tile Watch label | text on scrim over surface-hi art (tile) | 16.13 | 4.5 | pass |
| TV/OSD panel | text on scrim over white video | 4.56 | 4.5 | pass |
| TV/OSD panel | text on scrim over black video | 18.01 | 4.5 | pass |
| TV/OSD panel | live badge fill on scrim over black | 6.15 | 3 | pass |
| TV/Nav item Rest, Nav rail | text-dim (icon, label) on surface | 8.03 | 3 / 4.5 | pass |
| TV/Nav item Selected | text (icon, label) on surface-hi | 13.95 | 3 / 4.5 | pass |
| TV/Nav item, Nav rail Selected | accent bar on surface-hi | 6.92 | 3 | pass |
| TV/Nav item Focused | on-accent (icon, label) on accent | 8.51 | 3 / 4.5 | pass |
| TV/Nav item Selected+Focused | on-accent bar on accent | 8.51 | 3 | pass |
| TV/Nav rail | app icon accent outline on surface | 7.85 | 3 | pass |
| TV/Nav rail expanded | text on scrim over white / over black / over bg | 4.56 / 18.01 / 17.35 | 4.5 | pass |
| TV/Nav rail expanded | panel surface vs scrim over bg / over white (edge) | 1.10 / 3.47 | n/a | n/a (decorative container; labels and nav items carry the name) |
| TV/Nav rail expanded | panel stroke vs scrim over bg / over white | 1.59 / 2.39 | n/a | n/a (decorative) |
| Content dimmed under the rail or picker scrim | text-dim / text-faint on scrim over white (not used: dimmed content is not interactive) | 2.31 / 1.57 | n/a | n/a (dimmed, inactive; over bg they are 8.81 / 5.99) |
| TV/Hero | text on `Scrim left` + `Scrim bottom` over the placeholder (surface-hi, lightest point): eyebrow / title / meta | 15.56 / 15.51 / 15.89 | 3 (26, 64 and 30 px are large) | pass |
| TV/Hero | text on both scrims over white art (worst case, at the right end and top of each text box): eyebrow / title / meta | 2.66 / 2.54 / 3.59 | 3 | FAIL for eyebrow and title; meta passes 3 and fails 4.5 |
| TV/Hero | art luminance that still passes (uniform grey, 0 to 255): eyebrow 3 / title 3 / meta 3 / meta 4.5 | up to 238 / 232 / 255 / 220 | n/a | art contract: keep hero art at or below grey 220 under the text |
| TV/Hero | on-live on live (badge) | 5.93 | 4.5 | pass |
| TV/Hero | live badge fill vs scrimmed placeholder / vs scrimmed white | 5.43 / 1.23 | 3 | pass over placeholder; FAIL over white (the label carries the name) |
| TV/Hero | page dot `accent` (current) on bottom scrim over placeholder / over white | 7.82 / 1.58 | 3 | pass / FAIL over white |
| TV/Hero | page dot `stroke-strong` (other pages) on bottom scrim over placeholder / over white | 3.99 / 1.24 | 3 | pass / FAIL over white (passes up to art grey 81; position is also carried by the wide current dot) |
| TV/Hero | current dot `accent` vs other dots `stroke-strong` | 1.96 | n/a | n/a (width 36 vs 12 px also marks the current page) |
| TV/Hero, TV/Art card | placeholder label `text-faint` on surface / surface-hi (exempt, placeholder only) | 5.46 / 4.82 | 4.5 | pass |
| TV/Art card | matchup (30 px bold) on bottom scrim over placeholder / over white, at the top of the text box | 14.67 / 1.37 | 3 | pass / FAIL over white (passes up to art grey 170) |
| TV/Art card | time (22 px) on bottom scrim over placeholder / over white, at the top of the text box | 15.38 / 2.29 | 4.5 | pass / FAIL over white (passes up to art grey 172) |
| TV/Art card | on-live on live (badge) | 5.93 | 4.5 | pass |
| TV/Art card | stroke on bg (tile edge, decorative) | 1.59 | n/a | n/a (decorative) |
| TV/Art card Focused | focus ring on bg | 17.35 | 3 | pass |
| TV/Row header | title text on bg | 17.35 | 4.5 | pass |
| TV/Row header | count text-faint on bg | 5.99 | 4.5 | pass |
| TV/Broadcast row Rest | name text / role text-dim on surface | 15.81 / 8.03 | 4.5 | pass |
| TV/Broadcast row Selected | name text / role text-dim on surface-hi | 13.95 / 7.08 | 4.5 | pass |
| TV/Broadcast row Selected | accent bar on surface-hi | 6.92 | 3 | pass |
| TV/Broadcast row Selected+Focused | on-accent bar on accent | 8.51 | 3 | pass |
| TV/Broadcast row Focused | name, role, tag border and label (on-accent) on accent | 8.51 | 4.5 / 3 | pass |
| TV/Broadcast row avatar | initials text on stroke | 10.88 | 4.5 | pass |
| TV/Broadcast row avatar | stroke-strong ring on surface / on surface-hi | 4.00 / 3.53 | 3 | pass |
| TV/Broadcast row Focused avatar | on-accent ring on accent; stroke disc vs accent | 8.51 / 5.40 | 3 | pass |
| TV/Broadcast row "Recommended" tag | text-dim label on surface / on surface-hi | 8.03 / 7.08 | 4.5 | pass |
| TV/Broadcast row "Recommended" tag | stroke-strong border on surface / on surface-hi | 4.00 / 3.53 | 3 | pass |
| TV/Broadcast row Focused tag | on-accent border and label on accent | 8.51 | 3 / 4.5 | pass |
| TV/Broadcast row | fill edge: surface vs bg, surface-hi vs surface (Selected on the picker panel) | 1.10 / 1.13 | n/a | n/a (the accent bar and text carry the state; decorative edge) |
| TV/Broadcast picker | title text / subtitle text-dim on surface | 15.81 / 8.03 | 4.5 | pass |
| TV/Broadcast picker | panel surface vs scrim over bg / over white (edge) | 1.10 / 3.47 | n/a | n/a (container, not a control; rows carry the state) |
| TV/Broadcast picker | panel stroke vs scrim over bg | 1.59 | n/a | n/a (decorative) |
| ice-tv/Home/broadcasts | hint "Back to close" text on scrim over bg (rebound from text-dim to text) | 17.35 | 4.5 | pass |

Note: the fails are the resting button fill edges (primary `accent-dim` vs `bg` 1.65; secondary `surface-hi` vs `bg` 1.24 and vs `surface` 1.13), accepted as in §3: the label (`text` on the fill, 10.51 and 13.95) carries the name, so WCAG 1.4.11 does not require the edge. No other pair fails. The failed-sign-in frame (review #1) does not exist yet; its pairs are not measured (expected `error` icon and text on `surface` 5.40, Primary Focused 8.51). The only unbound paint is the transparent stop (alpha 0) of the `Scrim` gradient on TV/Game tile (7:13, 7:21), an allowed exception; its opaque stop is bound to `scrim`.

Streaming Home audit (A7.3): every `SOLID` paint, gradient stop and effect color in Components `Streaming` 30:137, TV/Primary button 8:67 and the nine Home, Guide, Settings and Update frames is bound to a `Color` variable (886 + 936 paints checked), none to `Primitives`. One rebind: `Hint` 41:1769 on Home/broadcasts, `text-dim` to `text` (it sits above the picker scrim). Allowed unbound paints, all transparent (alpha 0): the fade-out stop of every `Scrim`, `Scrim left` (stops 1 and 2) and `Scrim bottom` gradient in TV/Hero, TV/Art card and their instances, and stop 0 of `Backdrop fade` 40:1232 on Home/row (its opaque stops are bound to `bg`). Other unbound paints are not color-designer's: the locked `a11y` note layers (`#b0005e`, white) on Guide, Settings and Update, and the white 10% outline of the `Streaming` section frame (canvas chrome). A `scrim`-bound solid paint reads back as paint opacity 0.6 (the variable alpha), not 0.6 twice.

The only fails are over white art, which is the theoretical worst case with no art contract yet: hero eyebrow and title (2.66, 2.54), hero live badge edge and page dots, art card matchup and time. Over the placeholder every pair passes. FOLLOW-UP for the build: art served to the hero must stay at or below grey 220 under the text and art cards at or below grey 170 under matchup and time, or the left scrim must hold `scrim` at 60% across the text column.

Binding rules checked (R1): every text, icon, avatar ring and bar on an `accent` fill is `on-accent`; Guide cell Now is `accent-dim` + `text`; selected bar `accent`, `on-accent` when focused; field Error border `error`; badges `on-live`/`on-soon`; OSD text `text` on `scrim` only. No `Primitives` variable is bound to any layer.

## 7 Findings

- CONFLICT: none. Figma values equal `watchy.tokens.json` for every role and focus value.
- DECIDED (review #4): the sign-in field focus is a 6 px `focus` ring outside with a 6 px gap, no zoom; border stays `stroke-strong` (`error` in Error). FOLLOW-UP watchy: record the TV input focus rule (ring + gap, no zoom) in docs/design/foundations/tokens.md §5
- PRODUCT DECISION (inherited): `glass_sub.xml`'s focused `#4A5260` has no Ice role; it stays as today until the app follow-up.
- Variable `description` on `gray/950-a60` is set to "gray/950 at alpha 0.60"; other primitives have an empty description, as in the Watchy file.

## 8 Build notes (for the code phase; no code now)

- Tizen 2.4 has no CSS custom properties: write the §4 literal hex values (`rgba(10,15,22,.6)` for `scrim`), never `var(--x)`.
- The focus ring is an overlay with a transparent gap, not `outline` (square on Tizen 2.4, ignores `border-radius`) and not a border (it would move layout and fill the gap). Tizen: absolutely positioned `::after` at -12 px (6 gap + 6 ring), 6 px border, radius of the element + 12. Android: foreground drawable or sibling view, parents `clipChildren=false`. Keep 12 px free around every ring; the field and code panel ring has no zoom, the tile adds 1.04.
- Scale the Rest values by 1.04 for the tile zoom; do not copy the pre-scaled Focused numbers from Figma.
- The tile `Scrim` gradient has one transparent stop: write it as `rgba(10,15,22,0)`, not `transparent` (WebKit fades through grey), with `-webkit-linear-gradient`.
- Expired QR is plain `opacity: .25` on the tile (no filter).
