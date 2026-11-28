APPROVE

# Ice TV: design review (A5.2, rewritten A7.5, re-reviewed A7.5b)

Scope: the streaming-style TV Home and its navigation, as built in A7.1 to A7.6: components in section `Streaming` 30:137 and the rebuilt screens `Home/hero` 39:1121, `Home/hero-broadcasts` 41:1530, `Home/row` 40:1205, `Home/row-scrolled` 49:1800, `Home/row-team` 40:1386, `Home/rail` 41:1770, `Home/broadcasts` 41:1647, `Home/sign-out-confirm` 49:2012, plus `Guide` 11:103, `Settings` 11:104, `Update` 11:106, `Player` 11:105, and a consistency pass over the Sign-in frames (17:428, 17:451, 17:480, 25:434, 11:99, 11:100) and Splash (26:434, 26:442, 26:450). Compared read-only with the Watchy App mobile Home (file `cKEbDDUneo5Bfn8WY3g7x2`: `Phone / Home / Dark` 29:1290, `Phone / Game sheet / Dark` 30:1304). The TV focus (6 px ring, 6 px gap, 1.04 zoom), Ice colors, Watchy branding, the single featured game and the sign-out confirm are decided and not reopened. Another app's conventions are used as conventions only: no frame copies a third-party name, asset or copy (row titles "Live now", "Up next", team name; button "Broadcasts"). Type is a later phase (LOW only). Accessibility is skipped except focus visibility: `a11y.md` is being closed out; its H1 to H7 are resolved in the frames (single featured game, flat scrims, row scroll, opener focus, sign-out confirm, picker scrim over the rail, Back model).

Project docs found: `AGENTS.md`, `docs/design/ice-tv/{tokens,flow,a11y}.md`, `../watchy/tokens`, `../watchy/brand/README.md`.

## Verdict

No HIGH and no escalation trigger. Re-review A7.5b of the changes in A7.7: the rail is out of the overscan band (14 closed), the hero ends in a `bg` fade (15 closed), `Home/rail-signout` is the return target of the sign-out confirm (18 closed), the picker title reads "Choose a broadcast", the hero description is updated (20 partly), Splash/start runs after 1 ms (21 closed), and `Home/no-live`, `Home/empty` and `Home/offline` exist with one focus each, clean bindings and the right states (16 reduced to LOW). The build may start. Four MEDIUM stay open and need a decision or a note, not a design change: the build note (13), the art contract (17), the failed code request frame (1) and the QR source (2).

Counts (open): HIGH 0, MEDIUM 4, LOW 8 (12 findings). Numbers are kept from the earlier reviews so the Figma notes stay valid; closed numbers are not reused. New this round: 22.

## What was verified (scripted and visual)

| Check | Result | Evidence |
| --- | --- | --- |
| One focused element per frame | Pass | Instances in a Focused state, counted by script: 39:1121 Watch (I39:1146;32:282), 41:1530 Broadcasts (I41:1555;32:312), 40:1205 card 2 (40:1270), 49:1800 card 4 (49:1809), 40:1386 Oilers card 1 (40:1476), 41:1770 rail Home Selected+Focused (I41:1771;31:221), 41:1647 picker TSN (I41:1741;34:302), 49:2012 Cancel (49:2122), 11:103 cell row 2 (11:426), 11:104 fMP4 (11:479), 11:106 Update (11:375). Zero on Player 11:105 by design. Sign-in: 17:451, 25:434 "Get a new code", 11:99 Username, 11:100 Password; 17:428 holds the focus on the code panel ring (overlay, not an instance). No stray focus behind the Update, picker, sign-out and rail overlays. |
| Right state per control | Pass | Watch Focused = `accent` fill with `on-accent` label and icon; Broadcasts Focused likewise; cards use the pre-scaled Focused variant (457x267 at 580,355 in Home/row: ring 12 px clear of card 1 (568) and 11 px of card 3 (1048), 29 px below the "Live now" header). Home/row-team card 1 ring starts at x=132, 36 px right of the rail edge. Home/row-scrolled card 4 spans 1028 to 1485, inside 1824. Picker: Sportsnet Selected (`surface-hi` + bar), TSN Focused (`accent`), RDS Rest. Rail item Selected+Focused shows the `on-accent` bar. |
| Bindings: no raw hex, no Primitives | Pass | Script over every node of the 12 frames above (outside note groups) and the 9 Sign-in and Splash frames: 0 solid paints without a variable, 0 gradient stops with alpha above 0 without a variable, 0 image paints, 0 effects (no shadow, blur or blend). Only unbound paints are the transparent end stops of the `Scrim` gradients (tokens.md §6). |
| Scrims over art | Pass | `Scrim left` in TV/Hero stops [0: 0.60, 0.384 (x=700): 0.60, 0.75: 0, 1: 0]; card `Scrim` 33:255 is flat 0.60 from y=140 to the bottom. Overlay scrims are `scrim` at 0.60 (41:1740 full frame 1920x1080, rail included; 49:2117 and 11:370 likewise). |
| Hero content model vs mobile Home | Pass with notes | Both: one featured game, title "X at Y" (TV "Flames at Oilers", mobile "Oilers at Canucks"), status line "2nd period ..." with broadcast count, rows "Live now", "Up next", then a team row. Differences: finding 19. |
| Rail across screens | Pass | The same collapsed rail (96x1080, icons at x=20, 56x56 items, Brand at y=40, Home y=144, Guide 216, Settings 288, Sign out 976) on Home x6, Guide, Settings and Update; the Selected item follows `Current`. Expanded: 320 panel over a 1600 `scrim`, content unchanged under it (card x positions equal in 39:1121 and 41:1770), items 288x56. Overscan: finding 14. |
| Prototype links (reactions read by script) | Pass with notes | Hero Right to 41:1530, Down to 40:1205, Left to 41:1770, Enter to 11:105; 41:1530 Left to 39:1121, Enter to 41:1647, Down to 40:1205; 41:1647 Esc/Backspace to 41:1530 (H4 fixed); 40:1205 Down 40:1386, Up 39:1121, Left 41:1770, Right 49:1800; 49:1800 Back/Up to 39:1121, Left 40:1205; 41:1770 Right/Back/Enter to 39:1121 and click Sign out to 49:2012; 49:2012 Back/Enter to 41:1770, Sign out click to 17:428; Guide, Settings, Player Back to 39:1121; Update Enter/Back to 39:1121; Sign-in/approved timer to 39:1121, key F to 25:434; Splash 26:434 to 26:442 to 17:428. All match the interaction table in flow.md; the archived 11:101 and 11:102 link only to each other. Notes: findings 18 and 21. |
| Mobile vs TV naming | Partial | Row names match; see finding 19. |
| Sign-in and Splash pass | Pass | 0 raw paints, 0 effects, one focus per frame as in the earlier review; positions unchanged. |
| QR decodes; on-device Tizen 2.4 and Android rendering | Not verified | No decoder or device here. |

## Re-review A7.5b (changed nodes and new frames)

| Check | Result | Evidence |
| --- | --- | --- |
| 14 rail out of overscan | Closed | TV/Nav rail 31:305 collapsed variants: `Top` at 20,56 (Brand y=56) and `Sign out` at 20,968 56x56 (bottom 1024, inside 1026). Expanded instance 55:1897 Sign out at 16,968. |
| 15 hero edge | Closed | TV/Hero Rest 32:242 has `Bottom fade (bg)` 55:1189 at y=460, 1824x160: stops [0: alpha 0, 0.85: `bg`, 1: `bg`], so the hero is opaque `bg` by y=596. Screenshot of 39:1121 shows no band. Both opaque stops are bound. |
| 18 rail return target | Closed | `Home/rail-signout` 55:1890: expanded rail instance with Sign out `Selected+Focused` (I55:1897;31:237), the only focus in the frame. Enter to 49:2012; Up to 41:1770; Back, Backspace and Right to 39:1121. 49:2012 Cancel (49:2122), Back and Enter return to 55:1890. |
| 19 picker title | Partly closed | I41:1741;34:290 reads "Choose a broadcast". Hero line and team-row rule are still undecided. |
| 20 hero description | Partly closed | 32:320 description now says no dots and a 160 px `bg` fade. The a11y pill in 41:1647 still says "extend the scrim over the rail (H6)". |
| 21 Splash timer | Closed | 26:434 `AFTER_TIMEOUT` 0.001 s, Smart animate 300 ms to 26:442. 1 ms is accepted as 0. |
| 16 Home/no-live 55:2013 | Pass | Hero `Broadcasts focused` is the one focus (I55:2014;32:312); eyebrow "SOON" and "STARTING SOON", "Starts at 7:00 PM", no Watch button, row "Up next" with 4 SOON cards. Enter to the picker, Left to the rail. 0 raw paints, 0 effects. |
| 16 Home/empty 55:2155, Home/offline 55:2275 | Pass | One focus each: Primary "Open Guide" (55:2272, to Guide) and "Try again" (55:2392, to Home). Rail collapsed with Home selected. Texts bound: 40 Medium title, 30 Regular message, 34 Medium button. 0 raw paints, 0 effects. Copy and retry rule are PM defaults pending the product owner. |
| Every frame still has one focus | Pass | Instances in a Focused state counted by script in 55:1890, 55:2013, 55:2155, 55:2275 and 49:2012 (Cancel). |

## Earlier findings (A5.2 numbering)

| # | Was | Status now |
| --- | --- | --- |
| 1 | MEDIUM no failure states in the code flow | Partly closed: `Sign-in/failed` 25:434 covers a failure after approval. Open: a failed code request and an offline TV have no frame. Still MEDIUM. |
| 2 | MEDIUM QR source undecided | Open (PRODUCT DECISION, POO-19). |
| 3 | MEDIUM focus ring construction | Closed: descriptions on TV/Game tile, TV/Art card 33:271, Sign-in field and the Focused variants say "scale the Rest values, ring is an overlay"; tokens.md §8 has the build note. |
| 4 | MEDIUM tokens.md field focus | Closed: §5 and §7 now define the ring; §6 pairs not re-measured here. |
| 5 | LOW wordmark placement | Closed per flow.md (y=48); not re-measured. The wordmark now lives in the rail on every Home screen. |
| 6 | LOW Back hint reads like a control | Open (unchanged text on 11:99, 11:100). |
| 7 | LOW Error component copy | Closed per flow.md. |
| 8 | LOW QR size | Closed per flow.md (440). |
| 9 | LOW title styles | Open (type phase). |
| 10 | LOW Plex Bold badge label | Open (type phase); the same label is on every card and the hero (7:22). |
| 11 | LOW banner wordmark | Open (PRODUCT DECISION). |
| 12 | LOW Tizen layout constraints | Merged into 13. |

## Findings

| # | Severity | Domain | Node | Finding | Evidence | Fix | Owner |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 16 | LOW | Layout (states) | 55:2013, 55:2155, 55:2275 | Home states are drawn (no live game, no games, offline). Still open: no loading (first load, refresh) state, and the copy and retry rule are PM defaults ("No games today", "Can't reach Watchy ... We'll keep trying", "Try again"). The offline message promises an automatic retry that the product owner has not confirmed. | 55:2275 Message text; no first-load frame in flow.md. | Product owner confirms copy and the auto-retry promise; flow.md says the first load shows the last known Home or Splash. | PRODUCT DECISION, canvas-designer |
| 13 | MEDIUM | Build risk | 40:1205, 49:1800, 31:305 (Expanded), 40:1206 (Hero backdrop), 41:1740 | The layout leans on constructs that are costly in both stacks, and none is written down. (a) Horizontal rows with a ring that leaves the card by 12 px and a zoom of 8 px: Tizen 2.4 needs `overflow: hidden` viewports with 24 px padding above and below and a `-webkit-transform: translateX` scroll (no flex `gap`, no grid, no `scroll-snap`); Android Views need parents with `clipChildren=false` and `clipToPadding=false` and the focused card drawn last (`getChildDrawingOrder` or `translationZ`), or the ring is cut. (b) The Hero backdrop (420 px crop of the hero at y=-190) changes with every focus move: both stacks need the image preloaded, a fixed layer behind a scrolling page, and no fade over 200 ms. (c) The expanded rail is a 1920x1080 component with its own 1600 px scrim, while the picker, confirm and Update dialogs use separate full-frame `scrim` rectangles: build one overlay container that holds a scrim and a panel. (d) The Focused card variants are pre-scaled (456.6x267.4). | `get_metadata` of 40:1205: card 2 at 580,355 457x267 (Rest 416x234 at 600,372); `Hero backdrop` 40:1206 96,0 1824x420 clip; rail instance 41:1771 1920x1080 with `Rail panel` 320 and `Scrim (rest of screen)` 320,0 1600x1080; tokens.md §8 covers the ring only. | Add one bridge note for the Home: row viewport and clipping per stack, z-order of the focused card, backdrop as a fixed layer, one overlay container for rail, picker, confirm and dialogs, scale Rest values by 1.04. No design change. Merges the old finding 12. | app-bridge (note); tizen-builder and android builders read it |
| 17 | MEDIUM | Build risk (content) | 32:320, 33:271, 40:1206 | No art contract. The hero and every card show a placeholder ("CGY vs EDM", `text-faint`); no frame defines where real art comes from, its ratio (16:9 assumed), size, or what a game without art looks like. tokens.md §6 only says the art must stay at or below grey 220 under the text, which the flat scrims now make unnecessary but nothing says. The picture upload was refused by the egress proxy (flow.md "Not built as specified"), so nothing was checked on real art. | Placeholder text in every `Art placeholder` (32:320 `Team pair` 44 px `text-faint`); flow.md H2 says builders draw scrims over real images. | Decide the art source (feed field, generated team-vs-team, or none) and the fallback (the placeholder card as drawn is acceptable); then one line in flow.md. | PRODUCT DECISION, then canvas-designer |
| 1 | MEDIUM | Layout (states) | 17:451, 17:480, 25:434 | Still open: a failed code request and an offline TV have no frame (see Earlier findings). | flow.md: "A failed code request and an offline TV still have no frame." | Add `Sign-in/code-error` (`error` icon, message, Primary "Try again" Focused, Secondary "Use username and password"). Copy needs the product owner. | canvas-designer, PRODUCT DECISION |
| 2 | MEDIUM | Build risk | 17:432 | Still open: QR source (server image or one encoder per stack; no QR library on either stack). | flow.md: encoded URL is a placeholder pending POO-19. | Decide before the Sign-in build. | PRODUCT DECISION |
| 19 | LOW | Writing (consistency) | 32:320, 40:1205 | Picker title now matches mobile ("Choose a broadcast"). Still open: mobile hero line lists providers ("3 broadcasts: Sportsnet, TSN, ESPN+"), TV does not and adds the score; mobile has one team row, TV two, and no rule says which teams get a row. | Mobile texts of 29:1290 vs TV 39:1121 (text scan). | State the team-row rule in flow.md and decide whether the hero lists providers. | PRODUCT DECISION, canvas-designer |
| 20 | LOW | Docs | 41:1647 | Hero description is fixed. The a11y pill (47:872 group) still says "extend the scrim over the rail (H6)", though the scrim 41:1740 already covers the rail. | Pill text in 41:1647. | a11y-designer updates its pill. | a11y-designer |
| 6 | LOW | Layout (remote UI) | 11:99, 11:100 | Still open: the "‹ Back   Use a code instead" hint reads like a control. | Text node, no focus variant. | "Press Back to use a code" or a Secondary button. | canvas-designer, PRODUCT DECISION |
| 9 | LOW | Typography | 17:431, 11:107 | Still open (type phase): sign-in titles SemiBold 56 and 36 vs Medium elsewhere. Home adds DM Sans Bold 64 for the hero title and 34 Medium for hero buttons; sizes down to 22 (card time, badge, tag) are the smallest at 3 m (a11y H8). | Font scan of 39:1121: IBM Plex 44, 22 Bold, 26 Medium, 30; DM Sans 64 Bold, 34 Medium. | Phase C: one title style and a floor for small text. | type-designer |
| 10 | LOW | Typography (build) | 7:22 | Still open: badge label IBM Plex Sans Bold, which neither stack ships. It is now on the hero and every card. | Font scan, 39:1121 "LIVE" IBM Plex Sans Bold 22. | Phase C: SemiBold or ship Bold. | type-designer |
| 11 | LOW | Brand | 6:25 | Still open: banner wordmark 35 px, below the 40 px TV minimum; inherited from the source. | 6:25 117.8x35.2. | Accept or ask the Watchy brand file. | PRODUCT DECISION |
| 22 | LOW | Prototype | 55:2013, 55:2155, 55:2275 | The new frames have gaps in the remote model: no-live has no Down link from Broadcasts to the "Up next" row (41:1530 has one); empty and offline have no Left link to the rail and no Back rule, so Settings is not reachable in the prototype though it is on the rail. | Reactions by script: 55:2013 has Enter and Left only; 55:2155 Enter only; 55:2275 Enter only. | Add Down on 55:2013, Left to 41:1770 on the other two, and say in flow.md what Back does. | canvas-designer |

## Routed requests

- REQUEST canvas-designer: 55:2013 Down link to the row; 55:2155 and 55:2275 Left link to 41:1770; Back rule in flow.md (22). Loading frame or flow.md line after the copy is decided (16). `Sign-in/code-error` after the copy is decided (1).
- REQUEST app-bridge: one Home bridge note (13).
- REQUEST a11y-designer: pill on 41:1647 (20).
- PRODUCT DECISION: art source and fallback (17); empty, offline and loading copy and the auto-retry promise (16, 1); QR source (2); hero provider list and team-row rule (19); Back hint (6); banner wordmark (11).

## Figma changes (design-reviewer)

Locked groups `ice-tv/notes/review`: removed 54:2067 (21), 54:2053 (14) and 54:2061 (18) with their closed findings; in 54:2050 removed the pills 54:2042 (14) and 54:2046 (15) and reworded 54:2045 (16, now LOW) and 54:2049 (17); in 54:2058 removed pill 54:2056 (20, fixed); reworded 54:2063 in 54:2064 (19, 20). All three remaining edited groups are locked again. No pill was added on the new frames (55:1890, 55:2013, 55:2155, 55:2275): finding 22 is in this file and the routed requests. The a11y-designer groups were not touched; the Sign-in pills (23:438, 23:441, 23:446, 23:453, 23:458) and 23:464 are unchanged.

## Coverage

Domains reviewed: accessibility (focus visibility only, as ordered), layout (states, overscan, rail across screens, rows), writing (consistency with the mobile Home), typography (LOW only), colors (bindings, scrims), UI polish (hero edge, overlays, effects, prototype links), plus Tizen 2.4 and Android Views build risk. Not reviewed: motion (rail expand, backdrop swap, row scroll timings are not in the prototype beyond DISSOLVE links), the rest of accessibility (a11y.md owns it). Not verified: QR decodability, on-device rendering, real art under the scrims.
Frames checked in the re-review: 5 changed or new frames (55:1890, 55:2013, 55:2155, 55:2275, 49:2012), the picker 41:1647, Splash 26:434 and the components 31:305 and 32:320, by property reads and screenshots. Earlier pass: 12 of 12 listed Home, Guide, Settings, Update and Player frames, 6 Sign-in frames, 3 Splash frames, 2 mobile reference frames (read only); component sets of `Streaming` by property reads (TV/Hero, TV/Art card, TV/Nav rail) rather than a full 30:137 scan.
