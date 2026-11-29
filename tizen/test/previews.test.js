"use strict";
// Game previews (GET /api/previews) helpers of tizen/js/app.js: parse, match, lines.
var test = require("node:test");
var assert = require("node:assert");
var fs = require("fs");
var path = require("path");

var SRC = fs.readFileSync(path.join(__dirname, "..", "js", "app.js"), "utf8");
function grab(name) {
  var i = SRC.indexOf("  function " + name + "("), d = 0;
  assert.ok(i >= 0, name);
  for (var k = SRC.indexOf("{", i); ; k++) {
    if (SRC[k] === "{") d++;
    else if (SRC[k] === "}" && --d === 0) return SRC.slice(i, k + 1);
  }
}
var names = ["pad", "fmtTime", "parseIso", "pvStr", "parsePreviews", "matchPreview", "previewLine1", "previewBody"];
var P = new Function("trim", "SEP", "me", names.map(grab).join("\n") + "; return { parsePreviews: parsePreviews, matchPreview: matchPreview, previewLine1: previewLine1, previewBody: previewBody };")(
  function (s) { return String(s).replace(/^\s+|\s+$/g, ""); }, " · ", { prefs: { time_format: "12h" } });

var BODY = { previews: [
  { game_id: 1, away: "EDM", home: "SEA", start: "2026-11-29T03:00:00.000Z", matchup: "Edmonton Oilers at Seattle Kraken · Climate Pledge Arena, Seattle",
    team_streaks: "The Oilers are winless in their last 5 games.", player_notes: "Connor McDavid is 2 points from 1300 for his career." },
  { game_id: 2, away: "EDM", home: "SEA", start: "2026-11-27T03:00:00Z", matchup: "old", team_streaks: null, player_notes: " " },
  { game_id: 3, away: "BOS" }
] };

test("parsePreviews keeps valid entries and treats null/blank lines as missing", function () {
  var l = P.parsePreviews(BODY);
  assert.strictEqual(l.length, 2);
  assert.strictEqual(l[0].start, Date.UTC(2026, 10, 29, 3, 0, 0));
  assert.strictEqual(l[1].streaks, null); assert.strictEqual(l[1].notes, null);
  assert.deepStrictEqual(P.parsePreviews(null), []);
  assert.deepStrictEqual(P.parsePreviews({ previews: "x" }), []);
});

test("matchPreview: same codes, closest start, now when the game has no start", function () {
  var l = P.parsePreviews(BODY), now = Date.UTC(2026, 10, 27, 4);
  assert.strictEqual(P.matchPreview(l, { away: "EDM", home: "SEA", start: Date.UTC(2026, 10, 29, 3, 5) }).matchup.indexOf("Edmonton"), 0);
  assert.strictEqual(P.matchPreview(l, { away: "edm", home: "sea", start: null }, now).matchup, "old");
  assert.strictEqual(P.matchPreview(l, { away: "SEA", home: "EDM", start: now }), null);
  assert.strictEqual(P.matchPreview(l, { away: null, home: "SEA" }), null);
});

test("previewLine1 adds the local start time; previewBody joins streaks and notes", function () {
  var l = P.parsePreviews(BODY);
  assert.ok(/ · \d{1,2}:\d{2} (AM|PM)$/.test(P.previewLine1(l[0])));
  assert.strictEqual(P.previewBody(l[0]), "The Oilers are winless in their last 5 games. Connor McDavid is 2 points from 1300 for his career.");
  assert.strictEqual(P.previewBody(l[1]), "");
});
