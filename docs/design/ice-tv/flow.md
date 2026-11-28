# Ice TV: design flow

Figma file: Watchy TV `g74EMUh3kNgtF0ZIgDID7J`, page `Components`.

## Components

Section `Components` ([https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=7-2](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=7-2)) holds the component sets (frame `Component sets (source)`, [https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=7-3](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=7-3)) and a labelled state showcase on a `bg` backdrop ([https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=8-140](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=8-140)). Layout, size and type are today's (`tizen/css/style.css`); only color, focus and brand change. All fills and strokes are bound to `Color` roles; focus ring width and gap are bound to `Focus` variables.

- [TV/Game tile](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=7-25): Rest, Focused. Home tile 704×396; focus = 6 px `focus` ring, 6 px gap, 1.04 zoom.
- [TV/Top tab](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=8-14): Rest, Selected, Focused, Selected+Focused. Top bar navigation pill.
- [TV/Feed chip](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=8-41): Rest, Selected, Focused, Selected+Focused. Home feed/commentary picker (no zoom).
- [TV/Guide cell](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=8-51): Rest, Now, Focused. Programme cell in the EPG.
- [TV/Settings option](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=8-62): Rest, Selected, Focused, Selected+Focused. Settings choice pill.
- [TV/Primary button](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=8-67): Rest, Focused. Sign-in and dialog action, 640×100.
- [TV/Sign-in field](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=8-104): Rest, Focused, Error, Error+Focused. Username/key input, 640×96.
- [TV/Error message](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=8-105): single component. Sign-in error line with icon.
- [TV/Badge](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=7-8): Live, Soon. Status badge on tiles and OSD.
- [TV/OSD panel](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=8-111): single component. Player info panel on `scrim`.
- [TV/Guide now-line](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=8-110): single component. 3 px current-time line.
- [TV/Icon button](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=8-139): Settings/Sign out × Rest, Focused. Top bar icon buttons.

## Brand

Section `Brand` ([6:2](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=6-2)) on page `Components`. Anxler outlines, no font dependency.

- [Brand/Wordmark](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=6-6): "watchy" wordmark outlines, 347×104. Instanced on every TV screen (60 px high in the top bar, 80 px high on Setup).
- [Brand/App icon](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=6-11): app icon, 256×256.
- [Brand/App icon/Adaptive foreground](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=6-14): Android adaptive icon foreground layer, 108×108.
- [Brand/App icon/Adaptive background](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=6-17): Android adaptive icon background layer, 108×108.
- [Brand/TV banner](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=6-18): Android TV launcher banner, 320×180.

## Screens

Section `ice-tv` on page `Screens` ([11:98](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=11-98)), 1920×1080 frames left to right in this order. Layout, type and positions are today's (`tizen/css/style.css`); only color, focus and brand changed. Each frame has exactly one focused element.

- [ice-tv/Setup/rest](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=11-99): Sign-in panel, Username field Focused, Sign in at rest.
- [ice-tv/Setup/error](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=11-100): Access key field in Error, "Wrong username or access key", Sign in Focused.
- [ice-tv/Home/tile-focused](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=11-101): Top bar, hero tile Focused with LIVE, info column and feed chips (Home chip Selected), "Starting soon" row with SOON.
- [ice-tv/Home/feed-focused](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=11-102): Same as above with the Home feed chip Selected+Focused and the tile at rest.
- [ice-tv/Guide/cell-focused](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=11-103): Guide tab Selected, detail header, 3 h axis in 30 min slots, five feed rows, Now cells, one cell Focused, now-line.
- [ice-tv/Settings/option-focused](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=11-104): Stream format options: Auto Selected, fMP4 Focused, MPEG-TS at rest, hint and device line.
- [ice-tv/Player/osd](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=11-105): Full-bleed video placeholder with the OSD panel (LIVE, title, feed) on `scrim`.
- [ice-tv/Update/dialog](https://www.figma.com/design/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=11-106): Home behind a `scrim` overlay, centred `surface` dialog, Update Focused, Later at rest.

Prototype start (Setup/rest, flow `ice-tv: Sign in to Home`): https://www.figma.com/proto/g74EMUh3kNgtF0ZIgDID7J/Watchy-TV?node-id=11-99&starting-point-node-id=11-99

Interactions (keyboard in the prototype player, plus click where noted):

| From | Input | To |
| --- | --- | --- |
| Setup/rest | Enter, or click Sign in | Home/tile-focused |
| Setup/error | Enter | Home/tile-focused |
| Home/tile-focused | Right | Home/feed-focused |
| Home/tile-focused | Enter, or click tile | Player/osd |
| Home/feed-focused | Left | Home/tile-focused |
| Home/feed-focused | Enter | Player/osd |
| Home (both) | click Guide tab | Guide/cell-focused |
| Home (both), Guide | click Settings button | Settings/option-focused |
| Guide, Settings | click Home tab; Esc or Backspace (Back) | Home/tile-focused |
| Settings | click Guide tab | Guide/cell-focused |
| Player/osd | Esc or Backspace (Back) | Home/tile-focused |
| Update/dialog | Enter, Back, click Later | Home/tile-focused |

Update/dialog has no inbound link: it is a system dialog shown over Home on start.

## Not built as specified

- Matchup art is not in the frames: the Figma upload endpoint was refused by the egress proxy (HTTP 403). Tiles keep the component's art placeholder and team-pair text; Player/osd uses a `surface` placeholder.
- Player/osd: the OSD sub line keeps the component's binding (`text-dim`-like), not `text`.

## Requests

- REQUEST canvas-designer: promote to component: Top bar (wordmark, tabs, clock, icon buttons; repeated in Home, Guide, Settings), Guide feed label (avatar + game + programme), Feed avatar, Update dialog panel.
- REQUEST canvas-designer: a secondary (outline or `surface-hi`) button variant for "Later"; today it is TV/Primary button at rest.
- REQUEST canvas-designer: a Selected state for TV/Icon button, so the Settings screen can mark its entry point.
