# Phase A: game previews on TV
Goal: show the key backend's game description (GET /api/previews, spec watchy/docs/game-previews.md) in the Home hero on Android TV and Tizen.   Status: active

## A1 · Game descriptions in the hero (POO-79)
Status: in-progress   Depends: —   Session: cloud-1
Accept: previews fetched with the device token on every feed load; 401 signs out, any other failure shows no description; each game matched by away+home, closest start; hero shows line 1 (matchup · local start) and team_streaks / player_notes when non-null, 3 lines max with an ellipsis; no change without a preview; Tizen stays ES5.
| ID | Agent | Files | Status |
| A1.1 | feature-builder | android: Previews.kt (new), Api.kt, Models.kt, MainActivity.kt, HomeView.kt, test/PreviewsTest.kt | todo |
| A1.2 | tizen-builder | tizen/js/app.js, tizen/css/style.css | todo |
