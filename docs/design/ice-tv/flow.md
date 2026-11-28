# Ice TV: design flow

Figma file: Watchy TV `g74EMUh3kNgtF0ZIgDID7J`, page `Components`.

## Components

Section `Components` ([https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=7-2](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=7-2)) holds the component sets (frame `Component sets (source)`, [https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=7-3](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=7-3)) and a labelled state showcase on a `bg` backdrop ([https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=8-140](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=8-140)). Layout, size and type are today's (`tizen/css/style.css`); only color, focus and brand change. All fills and strokes are bound to `Color` roles; focus ring width and gap are bound to `Focus` variables.

- [TV/Game tile](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=7-25): Rest, Focused. Home tile 704×396; focus = 6 px `focus` ring, 6 px gap, 1.04 zoom. The component description says the Focused variant is pre-scaled and the ring is an overlay, not a border (also on TV/Sign-in field and the Focused variants 7:17, 8:97, 8:103).
- [TV/Top tab](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=8-14): Rest, Selected, Focused, Selected+Focused. Top bar navigation pill.
- [TV/Feed chip](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=8-41): Rest, Selected, Focused, Selected+Focused. Home feed/commentary picker (no zoom). Avatar is a true 72×72 circle in every variant; the chip hugs its content (about 32 px wider than before).
- [TV/Guide cell](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=8-51): Rest, Now, Focused. Programme cell in the EPG.
- [TV/Settings option](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=8-62): Rest, Selected, Focused, Selected+Focused. Settings choice pill.
- [TV/Primary button](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=8-67): Rest, Focused. Sign-in and dialog action, 640×100.
- [TV/Sign-in field](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=8-104): Rest, Focused, Error, Error+Focused. Username/key input, 640×96.
- [TV/Error message](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=8-105): single component. Sign-in error line with icon; default text "Wrong username or password".
- [TV/Badge](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=7-8): Live, Soon. Status badge on tiles and OSD.
- [TV/OSD panel](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=8-111): single component. Player info panel on `scrim`.
- [TV/Guide now-line](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=8-110): single component. 3 px current-time line.
- [TV/Icon button](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=8-139): Settings/Sign out × Rest, Focused, Selected, Selected+Focused. Top bar icon buttons; Selected = `surface-hi` + `text` + 4×24 `accent` bar, Selected+Focused = `accent` + `on-accent` + `on-accent` bar (same rule as TV/Top tab).
- [TV/Secondary button](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=15-345): Rest, Focused. 640×100 like the primary; Rest = `surface-hi` fill + `text` label, Focused = `accent` + `on-accent`. Used for "Later".
- [TV/Top bar](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=15-415): property `Current` = Home, Guide, Settings (variants [15:377](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=15-377), [15:388](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=15-388), [15:399](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=15-399)). Wordmark, tabs (current one Selected), clock, Settings and Sign out buttons (Settings is Selected on the Settings variant). Instanced at 96,44 on Home (both frames), Guide, Settings and the Update background; tab and button clicks are wired on the instances.
- [TV/Guide label](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=15-604): single component, 560×86. Avatar (72×72 circle, initials centred), game title, programme line; override the three texts. Instanced once per Guide row at x=96.

## Streaming components

Section `Streaming` ([30:137](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=30-137)) on page `Components`, built in A7.1 and fixed in A7.2. Sources in frame `Streaming sets (source)` (30:138); labelled states in 30:139. All paints bind to `Color` roles. Older sets (TV/Badge, TV/Primary button, TV/Secondary button, TV/Guide label) stay in 7:3.

- [TV/Nav rail](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=31-305): `Expanded` (false, true) x `Current` (Home, Guide, Settings). Collapsed 96x1080 on `surface` ([Home](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=31-137), [Guide](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=31-161), [Settings](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=31-185)); expanded variants are 1920 wide including the `scrim` over the rest of the screen ([Home](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=31-209), [Guide](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=31-241), [Settings](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=31-273)).
- Overscan (review #14, A7.7): the rail's vertical padding is 56, so the Brand sits at y=56 and the Sign out item at y=968 (bottom 1024), inside the 54 px safe band, in all six variants; x=20 stays edge-anchored chrome.
- [TV/Nav item](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=30-292): `Kind` (Home, Guide, Settings, Sign out) x `State` (Rest, Selected, Focused, Selected+Focused) x `Expanded`. Inside the rail; swap a nested item to Selected+Focused to show rail focus.
- [TV/Hero](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=32-320): 1824x620, `State` = Rest, Watch focused, Broadcasts focused. A7.2 fixes: eyebrow default is "NHL · FEATURED" (the LIVE badge carries live or soon); the Watch button is a TV/Primary button instance with `Show icon` on (the old play-icon overlay is gone); Content moved to x=56 (text at x=152 on screen). A7.6: the page dots are hidden in all three variants (32:262, 32:288, 32:314) and so in every instance; the left scrim is flat `scrim` (alpha 0.60) from x=0 to x=700, then fades to 0 by x=1368 (the bottom scrim is unchanged); A7.7 (review #15, #20): a 160 px `Bottom fade (bg)` rectangle (y=460 to 620, stops transparent to `bg`, same construction as `Backdrop fade` 40:1232) sits above the scrims and below Content, so the hero ends in `bg`, not a hard edge; the description now says one featured game (first live game, else the next game), no auto-advance; the `Team pair` placeholder reads "CGY   vs   EDM" (still `text-faint`, art stand-in).
- [TV/Primary button](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=8-67): new boolean `Show icon` (default off): 32 px play icon before the label, `text` at Rest and `on-accent` when Focused, 12 px gap, group centred. Used by the hero Watch button (280x100).
- [TV/Art card](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=33-271): Rest 416x234 and Focused 456.6x267.4 (pre-scaled 1.04 with the 6 px ring and 6 px gap, as TV/Game tile). Texts `Matchup text` and `Time`, `Badge slot` (swap to TV/Badge Soon). A7.6: the bottom `Scrim` (33:255 Rest, 33:265 Focused) is flat `scrim` (0.60) from y=140 (y=145.6 Focused) to the bottom and fades only above that; the `Team pair` placeholder in every instance carries the card's own teams ("CGY   vs   EDM", "BOS   vs   TOR", ...).
- [TV/Row header](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=33-272): properties `Title`, `Count`, `Show count`.
- [TV/Broadcast row](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=34-287): Rest, Selected, Focused, Selected+Focused; `Show tag`.
- [TV/Broadcast picker](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=34-288): A7.7 (review #19, matches the mobile app): title "Choose a broadcast". 720x564 panel with three TV/Broadcast row instances (names, initials and roles are overrides).

## Home behaviour rules (A7.6, from the a11y audit H1 to H7)

- **Featured game (H1):** the hero shows one featured game: the first live game, else the next game. No carousel, no page dots, no auto-advance. The dots are hidden in TV/Hero.
- **Scrims over art (H2):** left hero scrim and card bottom scrim are flat `scrim` (0.60) under the text and fade only beyond it (hero: flat to x=700, gone by x=1368; card: flat from y=140 to the bottom). Builders draw them over every real image and never rely on dark art.
- **Row viewport (H3):** a row viewport starts at x=96 with 56 px start padding, and has 24 px padding above and below. When focus moves to a card whose right edge would pass x=1800, the row scrolls one pitch (448 px) to the left so the focus ring (outer edge at most x=1824) is never clipped; the first card may be partly off to the left behind the rail edge. Rows may bleed off the right edge only at rest (unfocused neighbors and a row with no focus). The focused card draws above its neighbors. Frame: Home/row-scrolled.
- **Focus returns to the opener (H4):** focus returns to the control that opened an overlay or screen (card, Watch, Broadcasts), with the row scroll position kept. The prototype shows this for the picker (Home/broadcasts Back goes to Home/hero-broadcasts). Other prototype links (Home/rail, Player/osd to Home/hero) are shortcuts.
- **Sign out confirms (H5):** OK on the rail's Sign out item opens Home/sign-out-confirm with Cancel focused. Cancel and Back return to the rail (focus on the Sign out item; the prototype lands on Home/rail-signout, A7.7). Sign out goes to Sign-in/code. The rest of the screen is inert under `scrim`.
- **Picker scrim (H6):** the scrim covers the rail too; rail and hero are inert while the picker is open.
- **No game live (A7.7, PM default, pending Marcus):** the hero shows the next game (SOON badge, "STARTING SOON", "Starts at <time>"), Watch is hidden and Broadcasts takes the initial focus. The "Live now" row is not rendered; empty rows are never rendered. Frame: Home/no-live.
- **No games today (A7.7, PM default, pending Marcus):** Home shows the message "No games today" and a Focused "Open Guide" button (goes to Guide). No hero or rows. Frame: Home/empty.
- **Offline (A7.7, PM default, pending Marcus):** Home shows "Can't reach Watchy" with a Focused "Try again" button; the app retries by itself and Try again retries at once. Frame: Home/offline. Loading is not designed (no spinner decided).
- **Back (H7):** Back from a row scrolls the page to the top and focuses Watch; Back on Home/hero exits the app (system). With the rail or the picker open, Back closes them first.

## Brand

Section `Brand` ([6:2](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=6-2)) on page `Components`. Anxler outlines, no font dependency.

- [Brand/Wordmark](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=6-6): "watchy" wordmark outlines, 347×104. Instanced on every TV screen (60 px high in the top bar, 80 px high on Setup).
- [Brand/App icon](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=6-11): app icon, 256×256.
- [Brand/App icon/Adaptive foreground](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=6-14): Android adaptive icon foreground layer, 108×108.
- [Brand/App icon/Adaptive background](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=6-17): Android adaptive icon background layer, 108×108.
- [Brand/TV banner](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=6-18): Android TV launcher banner, 320×180.

## Screens

Section `ice-tv` on page `Screens` ([11:98](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=11-98)), 1920×1080 frames left to right in this order (the three new Sign-in frames first, then the two password frames, then the rest). Layout, type and positions are today's (`tizen/css/style.css`); only color, focus and brand changed. Each frame has exactly one focused element.

- [ice-tv/Sign-in/code](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=17-428): default sign-in screen. QR tile (440, `text` light tile, `bg` modules, 4-module quiet zone, radius 12; encodes `https://watchy.zuxi.me/link?code=K7Q4MX`) and the short code side by side on one `surface` panel (1728x600). Left: "Scan with your phone's camera" + "Opens the Watchy app or watchy.zuxi.me". Right: "Or go to" + `watchy.zuxi.me/link` (DM Sans 40, `accent`), "and enter this code", code `K7Q-4MX` (DM Sans SemiBold 112, `text`, in a `surface-hi` box), "Waiting for approval…" with a progress dot, "Code expires in 9:41" (`text-faint`). Focus (a11y R3): the code panel is the initial focus and carries the TV ring (overlay layer `Focus ring (code panel)` on the frame, node 25:433: 6 px `focus` stroke bound to `focus-ring-width`, 6 px gap, 12 px outside the panel, no zoom). Both buttons are TV/Secondary button at Rest, y=868: "Get a new code" (x=96) and "Use username and password" (x=768), the same x positions as on code-expired and failed so focus does not jump. Focus order: code panel, Get a new code, Use username and password. The ring's outer edge reaches x=84 and x=1836, 12 px inside the 96 px margin on each side (same accepted case as the Home tile ring, a11y N3).
- [ice-tv/Sign-in/code-expired](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=17-451): same layout, QR at 25% opacity, captions and code `text-faint`, "This code has expired" (`text`) + "Get a new code to keep signing in." (`text-dim`); expiry is not an error, so no `error` color. TV/Primary button "Get a new code" Focused (x=96, y=868); TV/Secondary button "Use username and password" at Rest (x=768, y=868), same positions as on Sign-in/code. QR tile 440, panel 600 high, wordmark at y=48.
- [ice-tv/Sign-in/failed](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=25-434): new (review #1), placed under Sign-in/approved. Same layout as code-expired: QR at 25% opacity, captions and code `text-faint`, message "Couldn't sign in" (`text`) + "Something went wrong after approval. Try again with a new code." (`text-dim`). TV/Primary button "Get a new code" Focused, TV/Secondary button "Use username and password" at Rest. Not for a failed code request or offline TV (still open, see Requests).
- [ice-tv/Sign-in/approved](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=17-480): QR and code replaced by a large check icon (`accent`), "Approved on your phone", "Signing in…" (`text-dim`). No focusable element: the TV signs in by itself and the remote has nothing to do here.
- [ice-tv/Sign-in/password](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=11-99): former `ice-tv/Setup/rest`, now the smaller fallback. Title "Sign in with password", Back hint "‹ Back   Use a code instead" (`text-dim`, top left), Username field Focused, Sign in at rest. Second field is labelled "Password" (as in today's apps).
- [ice-tv/Sign-in/password-error](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=11-100): former `ice-tv/Setup/error`. Password field in Error, "Wrong username or password", Password field Error+Focused (focus follows the failed field; Sign in at rest). Same title and Back hint.

Placeholders: the code `K7Q-4MX`, its format and the 9:41 expiry are placeholders pending the shared sign-in spec (Linear POO-19). The QR content (`...?code=K7Q4MX`) is a placeholder for the same reason.

- [ice-tv/Home/hero](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=39-1121): new. Collapsed rail (Current=Home) at x=0; TV/Hero (Watch focused, "Flames at Oilers", 3 broadcasts) at x=96 y=0, full-bleed to the right edge; "Live now" row header at (152, 762) and four TV/Art cards at Rest (y=850, 448 px pitch, x=152 to 1912), cut by the bottom edge. Focus: Watch. Rows bleed to the screen edge on the right by design (a scroller), all other content keeps the 96 px margin.
- [ice-tv/Home/hero-broadcasts](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=41-1530): same as Home/hero with the hero in Broadcasts focused (focus on Broadcasts). Extra frame, so the prototype can move Right inside the hero.
- [ice-tv/Home/row](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=40-1205): focus moved Down into "Live now". The page is scrolled up: the hero is a 420 px backdrop (`Hero backdrop`, TV/Hero Rest at y=-190 with Actions and page dots hidden, plus a `bg` fade) showing the focused game: LIVE badge, "Bruins at Maple Leafs", "3rd period · 1–1 · 3 broadcasts". "Live now" header y=284, cards y=372 with card 2 (BOS @ TOR) Focused (pre-scaled, ring not clipped), "Up next" header y=676 with SOON cards (y=764), "Oilers" header y=1034 (start of the by-team row).
- [ice-tv/Home/row-team](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=40-1386): focus in the "Oilers" row (card 1 CGY @ EDM Focused), scrolled further: tail of "Live now" cut at the top, "Up next" header y=120, "Oilers" header y=512, "Maple Leafs" header y=880 with cards peeking at the bottom.
- [ice-tv/Home/rail](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=41-1770): focus moved Left into the rail. TV/Nav rail Expanded=true, Current=Home, the Home item swapped to Selected+Focused (30:221); the rest of the screen is dimmed by the rail's `scrim`. Underneath: Home/hero content with the hero at Rest, so the only focus is the rail item.
- [ice-tv/Home/broadcasts](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=41-1647): Home/hero content (hero Rest) under a `scrim` rectangle over the whole frame, TV/Broadcast picker at (1104, 64) so its right edge is at 1824. Rows: Sportsnet (Home · English, Selected, "Recommended"), TSN (Away · English, Focused), RDS (Home · French, Rest). Hint "Back to close" in `text-dim` under the picker, right aligned. A7.6 (H6): the `scrim` rectangle now covers the whole frame including the rail (x=0 to 1920), and the picker sits at (1104, 64), so its top is inside the 54 px vertical overscan; the hint moved down with it (y=652).

- [ice-tv/Home/row-scrolled](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=49-1800): A7.6 (H3). "Live now" (5 games here, so there is something to scroll) after the row scrolled one card pitch (448 px) to the left: card 1 at x=-296 shows only a sliver behind the rail edge (the rail is above the cards in z-order), cards 2 and 3 at Rest (x=152, 600), card 4 (NYR @ NJD) Focused at x=1028 to 1485 with its ring fully inside x<=1824, card 5 at x=1496 bleeds off the right edge as an unfocused neighbor. The hero backdrop shows the focused game (Rangers at Devils). Rows below stay at rest. Built from Home/row.
- [ice-tv/Home/sign-out-confirm](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=49-2012): A7.6 (H5). Home/hero (hero Rest) dimmed by a full-frame `scrim`, centred `surface` dialog (800 wide, r40, like Update/dialog 11:106): title "Sign out of Watchy?", body `text-dim` "You'll need to sign in again with a code or your password.", TV/Secondary button "Cancel" Focused (default, top) and TV/Primary button "Sign out" Rest (below).
- [ice-tv/Home/rail-signout](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=55-1890): A7.7 (review #18). Home/rail with the Sign out item Selected+Focused (the Home item Selected). It is the opener frame for the sign-out confirm and the return target of its Cancel and Back, so focus returns to the Sign out item (H5). Enter goes to Home/sign-out-confirm, Up to Home/rail (focus on Home), Right and Back to Home/hero.
- [ice-tv/Home/no-live](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=55-2013): A7.7 (review #16). PM default, pending Marcus. No game is live: the hero features the next game with a SOON badge, eyebrow "STARTING SOON", line "Starts at 7:00 PM", Watch hidden, Broadcasts kept and Focused. Rows: "Up next" (SOON cards, shown) and a by-team row (below the fold); no "Live now" row.
- [ice-tv/Home/empty](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=55-2155): A7.7 (review #16). PM default, pending Marcus. No games scheduled today: collapsed rail plus a centred message on `bg`: "No games today" (IBM Plex Sans Medium 40, `text`), "Check the Guide for upcoming games." (30, `text-dim`) and TV/Primary button "Open Guide" Focused. No hero, no rows. Settings stays reachable by the rail.
- [ice-tv/Home/offline](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=55-2275): A7.7 (review #16). PM default, pending Marcus. The feed cannot be reached: same layout as empty, no `error` color: "Can't reach Watchy" (`text`), "Check your internet connection. We'll keep trying." (`text-dim`), TV/Primary button "Try again" Focused. The app keeps retrying in the background; Try again retries at once and returns to Home/hero.

- [ice-tv/Guide/cell-focused](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=11-103): changed in A7.2: TV/Top bar removed, collapsed rail (Current=Guide, 41:1875) instead, clock "7:42 PM" top right (`text-dim`, ends at x=1824). Content now starts at x=152; the grid (cells, time labels, now-line) is scaled 0.95 horizontally to keep the 96 px right margin. Detail header, 3 h axis in 30 min slots, five feed rows (TV/Guide label), Now cells, one cell Focused, now-line. The now-line sits behind the cells, so it shows only in the header and the row gaps, never across cell text.
- [ice-tv/Settings/option-focused](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=11-104): Stream format options: Auto Selected, fMP4 Focused, MPEG-TS at rest, hint and device line. A7.2: TV/Top bar removed, collapsed rail (Current=Settings, 41:1923), clock top right (`text-dim`), content shifted +56 to x=152.
- [ice-tv/Player/osd](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=11-105): Full-bleed video placeholder with the OSD panel (LIVE, title, feed) on `scrim`.
- [ice-tv/Update/dialog](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=11-106): A7.2: background swapped to the Home/hero composition (collapsed rail, hero at Rest, Live now row), behind a `scrim` overlay, centred `surface` dialog, Update Focused, Later at rest (TV/Secondary button).


## Archive

Row `archive` at the bottom of section `ice-tv` (y=4240; label `archive` at y=4140). Kept, not deleted; the old Top bar frames are no longer reachable from the flow.

- [ice-tv/Home/hero/previous](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=11-101): the former Home with the hero tile focused.
- [ice-tv/Home/feed-focused/previous](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=11-102): the former Home with the Home feed chip focused.

## Splash

Row of three 1920×1080 `bg` frames below the Sign-in/failed row in section `ice-tv` (y=2660), plus a timing spec card. Brand/App icon instance 224 px and Brand/Wordmark instance 72 px tall (above the 48 px and 40 px TV minimums), 40 px apart, centred as one `Splash group`. No spinner: the hold is short.

- [ice-tv/Splash/start](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=26-434): the Splash group at opacity 0 (dashed note below the frame says so).
- [ice-tv/Splash/shown](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=26-442): group at 100%, nothing else.
- [ice-tv/Splash/handoff](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=26-450): crossfade midpoint, Splash group at 50% over Sign-in/code at 50% (a copy of 17:428 without notes). The signed-in path crosses into Home/hero ([39:1121](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=39-1121)) the same way; only the Sign-in/code path is wired in the prototype.
- [Splash timing spec card](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=26-514): the table below, bound to `surface`, `text`, `text-dim`.

Timing (identical on Android TV and Tizen, Dark only, shared with the desktop and mobile app):

| Phase | Value |
| --- | --- |
| Fade in | opacity 0 to 1, 300 ms, ease-out cubic-bezier(0.2, 0, 0, 1) |
| Hold | until the session check finishes; at least 500 ms after the fade-in ends, at most 3 s (then go on anyway: Sign-in/code if signed out, Home if signed in) |
| Fade out | opacity 1 to 0, 250 ms, ease-in cubic-bezier(0.4, 0, 1, 1), crossfading into Sign-in/code (signed out) or Home (signed in), which fades in over the same 250 ms |
| Reduced motion | both fades 150 ms, linear. Android: animator duration scale 0 / remove animations. Tizen 2.4 has no system flag, so always the default unless a future setting |

Build notes: on Android the splash replaces the launcher window background, then LaunchActivity. On Tizen it is static DOM in `index.html` (OTA cannot add DOM), so it must exist before the first OTA. No focusable element; Back is ignored during the splash.

Prototype: start (after 0 ms, Smart animate, 300 ms, custom bezier 0.2,0,0,1) to shown; shown (after 500 ms, dissolve, 250 ms, custom bezier 0.4,0,1,1) to Sign-in/code. Home is a note only (one timer per frame). Figma rejects a timeout of exactly 0, so the timer is set to 1 ms (A7.7, review #21).

Flow start "TV launch" (Splash/start): https://www.figma.com/proto/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=26-434&starting-point-node-id=26-434. The sign-in flow `ice-tv: Sign in to Home` stays as the second flow.

Hero click targets: Watch to Player/osd, Broadcasts to Home/broadcasts. The old top-bar tab and button links are gone with TV/Top bar; the archived frames keep their old links.

Prototype start (Sign-in/code, flow `ice-tv: Sign in to Home`): https://www.figma.com/proto/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=17-428&starting-point-node-id=17-428

Interactions (keyboard in the prototype player, plus click where noted):

| From | Input | To |
| --- | --- | --- |
| Sign-in/code | click "Use username and password" (Enter while it is focused; the code panel is focused first) | Sign-in/password |
| Sign-in/code | after 6 s (stands in for approval on the phone) | Sign-in/approved |
| Sign-in/code-expired | Enter (on "Get a new code") | Sign-in/code |
| Sign-in/code-expired | click "Use username and password" | Sign-in/password |
| Sign-in/approved | after 2 s | Home/hero |
| Sign-in/approved | key F (alternative path: sign-in fails after approval) | Sign-in/failed |
| Sign-in/failed | Enter (on "Get a new code") | Sign-in/code |
| Sign-in/failed | click "Use username and password" | Sign-in/password |
| Sign-in/password | Esc or Backspace (Back) | Sign-in/code |
| Sign-in/password | Enter, or click Sign in | Home/hero |
| Sign-in/password-error | Esc or Backspace (Back) | Sign-in/code |
| Sign-in/password-error | Enter | Home/hero |
| Home/hero | Right | Home/hero-broadcasts (Broadcasts focused) |
| Home/hero | Down | Home/row |
| Home/hero | Left | Home/rail |
| Home/hero | Enter on Watch, or click Watch | Player/osd |
| Home/hero-broadcasts | Enter on Broadcasts, or click Broadcasts | Home/broadcasts |
| Home/hero-broadcasts | Left | Home/hero |
| Home/hero-broadcasts | Down | Home/row |
| Home/broadcasts | Esc or Backspace (Back) | Home/hero-broadcasts (focus returns to Broadcasts) |
| Home/broadcasts | Enter on the focused broadcast | Player/osd |
| Home/row | Down | Home/row-team |
| Home/row | Right (stands in for Right twice: card 4) | Home/row-scrolled |
| Home/row-scrolled | Esc or Backspace (Back), Up | Home/hero (Back scrolls to the top, Watch focused) |
| Home/row-scrolled | Enter | Player/osd |
| Home/row-scrolled | Left | Home/row |
| Home/row | Up | Home/hero |
| Home/row | Left | Home/rail |
| Home/row, Home/row-team | Enter, or click the focused card | Player/osd |
| Home/row-team | Up | Home/row |
| Home/row-team | Left | Home/rail |
| Home/rail | Right, Esc or Backspace (Back), Enter on Home | Home/hero |
| Home/rail | click Sign out item (stands in for Down x3, OK) | Home/sign-out-confirm |
| Home/rail-signout | Enter | Home/sign-out-confirm |
| Home/rail-signout | Up | Home/rail |
| Home/rail-signout | Right, Esc or Backspace (Back) | Home/hero |
| Home/no-live | Enter on Broadcasts, Left | Home/broadcasts, Home/rail |
| Home/empty | Enter, or click Open Guide | Guide/cell-focused |
| Home/offline | Enter, or click Try again | Home/hero |
| Home/sign-out-confirm | Esc or Backspace (Back), Enter (Cancel is focused), click Cancel | Home/rail-signout |
| Home/sign-out-confirm | click Sign out | Sign-in/code |
| Home/rail | click Guide item / Settings item (stands in for Down then OK) | Guide/cell-focused / Settings/option-focused |
| Home (all, collapsed rail), Guide, Settings | click rail item Guide / Settings / Home | Guide/cell-focused / Settings/option-focused / Home/hero |
| Guide, Settings | Esc or Backspace (Back) | Home/hero |
| Player/osd | Esc or Backspace (Back) | Home/hero |
| Update/dialog | Enter, Back, click Later | Home/hero |

Home/rail has no Down move: the prototype stands in with a click on the rail items. Home/no-live, Home/empty and Home/offline have no inbound link: the app shows them from the feed state. Update/dialog has no inbound link: it is a system dialog shown over Home on start. Sign-in/code-expired has no inbound link: the app shows it when the code timer ends (no timer in the prototype). Sign-in/approved has no focused element by design. Sign-in/failed has no timer inbound link: the app shows it when sign-in fails after approval (reachable in the prototype with key F on Sign-in/approved).

## Not built as specified

- Matchup art is not in the frames: the Figma upload endpoint was refused by the egress proxy (HTTP 403). Tiles keep the component's art placeholder and team-pair text; Player/osd uses a `surface` placeholder.
- Player/osd: the OSD sub line keeps the component's binding (`text-dim`-like), not `text`.

## Requests

Sign-in redesign (A4.2):
- REQUEST a11y-designer: new frames 17:428, 17:451, 17:480 need notes (a11y run updates the locked groups after this pass); announce "Waiting for approval" and the expired and approved states as live regions, and read the code character by character ("K, 7, Q, dash, 4, M, X"). 11:99 and 11:100 keep their locked notes, which still use the old frame names.
- REQUEST ui-layout-engineer: the password panel (11:107, 11:119) ends at y=993, 9 px past the 96 px bottom margin (existing, not changed here).

Closed in A5.3:
- R1 (Guide now-line over cell text): closed. Line moved behind the cells (z-order), still `accent` 3 px.
- R2 (Home row headings): closed. Eyebrows "LIVE NOW" and "STARTING SOON" restored on 11:101, 11:102 and the Home background of 11:106. The tiles did not move.
- N1 (oval feed avatars): closed. 72×72 circle in every TV/Feed chip variant; chips grow and still fit in the row (Home chip row ends at x=1712).
- N2 (focus after failed sign-in): closed. Setup/error shows the Password field Error+Focused, Sign in at rest.
- N5 and the secondary button request: closed. TV/Secondary button, used for Later.
- Icon button Selected request: closed. Selected and Selected+Focused added; Settings uses Selected on the Settings screen.
- Promote to component: closed for Top bar (TV/Top bar) and Guide feed label (TV/Guide label).
- Copy: the second field reads "Password" and the error "Wrong username or password" (today's apps).

Closed in A5.4:
- a11y R3: closed. Sign-in/code: the code panel is the initial focus with the TV ring (6 px `focus`, 6 px gap, no zoom); "Use username and password" is at Rest. Focus order on Sign-in/code: code panel, Get a new code, Use username and password (OK on the panel re-reads the code).
- a11y S4: closed. "Get a new code" (Secondary, Rest) on Sign-in/code at x=96, "Use username and password" at x=768; same x on code-expired and failed, so focus does not jump. "Get a new code" stays Focused on code-expired and failed.
- Review #1: closed for sign-in failing after approval (Sign-in/failed, approved leads to failed as an alternative path, failed leads to code on OK). A failed code request and an offline TV still have no frame.
- Review #3: closed. Component descriptions on TV/Game tile, TV/Sign-in field and the Focused variants.
- Review #5: closed. Wordmark at y=48 on code, code-expired, approved and failed.
- Review #7: closed. TV/Error message default "Wrong username or password".
- Review #8: closed. QR tile 440 (modules scaled, quiet zone unchanged); the panel grew from 568 to 600 and the buttons moved from y=840 to y=868.

Open:
- REQUEST a11y-designer: the locked notes on Sign-in/code (pill "1 Use username and password, button, initial focus", focus order), code-expired (pill positions), and a new notes group for Sign-in/failed (alert "Couldn't sign in", focus on Get a new code). Pills were only moved clear of the controls here: 20:446, 20:448, 20:452 (code), 20:457, 20:459, 20:461, 20:465 (code-expired).
- REQUEST a11y-designer: the locked notes in 11:99 and 11:100 and `a11y.md` still say "Access key" (name, error text, "Access key field, invalid" pill); rename to "Password" and update the Setup error announcement. Also the Setup/error focus order now starts at Password after a failed sign-in, and the pills on 11:101/11:102 do not cover the new eyebrows (headings, level 2).
- REQUEST canvas-designer (later): promote Feed avatar and Update dialog panel to components (not part of A5.3).
- REQUEST ui-layout-engineer: Feed chips are 32 px wider; the Home feed row (Feed chips frames 11:178, 11:201) fits at 1920 px but builders should check the longest feed names.
