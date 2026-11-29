"use strict";
// Synced account profile + prefs (GET /api/me/profile, /api/me/prefs) in tizen/js/app.js.
var test = require("node:test");
var assert = require("node:assert");
var H = require("./harness.js");
var ORIGIN = H.ORIGIN;

function settle() { return new Promise(function (r) { setTimeout(r, 15); }); }
var SAVED = { "watchy.token": "tok1", "watchy.base": "https://b.example", "watchy.secret": "sec", "watchy.user": "marcus" };
function withLs(extra) { var o = {}, k; for (k in SAVED) o[k] = SAVED[k]; for (k in extra || {}) o[k] = extra[k]; return o; }

test("avatar tone and letter match watchy-web", function () {
  var T = H.boot({}).T;
  // Expected values from watchy-web avatarTone (Math.imul(h, 31) + code >>> 0, % 6).
  assert.strictEqual(T.avatarToneIdx("marcus"), 3);
  assert.strictEqual(T.avatarToneIdx("alice"), 0);
  assert.strictEqual(T.avatarToneIdx("bob"), 1);
  assert.strictEqual(T.avatarToneIdx("a-very-long-username-that-overflows"), 0);
  assert.strictEqual(T.avatarToneIdx("é"), 5);
  assert.strictEqual(T.avatarLetter("zoë"), "Z");
  assert.strictEqual(T.avatarLetter("  "), "?");
  assert.strictEqual(T.avatarLetter("🏒 puck"), "🏒");
});

test("normPrefs fills defaults and drops bad values; normProfile keeps only known avatars", function () {
  var T = H.boot({}).T;
  assert.deepStrictEqual(JSON.parse(JSON.stringify(T.normPrefs(null))),
    { autoplay: true, start_muted: false, auto_switch: true, preferred_feed: "any", time_format: "12h", start_view: "home", favourite_teams: [] });
  var p = T.normPrefs({ autoplay: "no", preferred_feed: "away", time_format: "25h", start_view: "guide", favourite_teams: ["tor", "MTL", "TOR", 3] });
  assert.strictEqual(p.autoplay, true); assert.strictEqual(p.preferred_feed, "away");
  assert.strictEqual(p.time_format, "12h"); assert.strictEqual(p.start_view, "guide");
  assert.deepStrictEqual(JSON.parse(JSON.stringify(p.favourite_teams)), ["TOR", "MTL"]);
  assert.strictEqual(T.normProfile({ display_name: "  Marcus ", avatar: { kind: "icon", icon: "hockey" } }).avatar.icon, "hockey");
  assert.strictEqual(T.normProfile({ display_name: "", avatar: { kind: "icon", icon: "skull" } }).avatar.kind, "letter");
  assert.strictEqual(T.normProfile({ avatar: { kind: "image", url: "https://evil.example/a.png" } }).avatar.kind, "letter");
  assert.strictEqual(T.normProfile({ avatar: { kind: "image", url: "/api/me/avatar?v=0123456789abcdef" } }).avatar.kind, "image");
  assert.strictEqual(T.normProfile({ display_name: " " }).display_name, null);
});

test("syncMe: Bearer GETs, caches both answers, 24h applies to fmtTime", function () {
  var app = H.boot({ ls: withLs(), routes: function (m, u) {
    if (u === ORIGIN + "/api/me/profile") return [200, { display_name: "Marcus F", avatar: { kind: "letter" } }];
    if (u === ORIGIN + "/api/me/prefs") return [200, { time_format: "24h", favourite_teams: ["TOR"] }];
    return [404, null];
  } });
  var before = app.calls.length;
  app.T.syncMe();
  return settle().then(function () {
    var c = app.calls.slice(before);
    assert.deepStrictEqual(c.map(function (x) { return x.method + " " + x.url.replace(ORIGIN, ""); }), ["GET /api/me/profile", "GET /api/me/prefs"]);
    c.forEach(function (x) { assert.strictEqual(x.bearer, "tok1"); });
    assert.strictEqual(JSON.parse(app.ls["watchy.me.profile"]).display_name, "Marcus F");
    assert.strictEqual(JSON.parse(app.ls["watchy.me.prefs"]).time_format, "24h");
    assert.strictEqual(app.T.fmtTime(new Date(2026, 10, 29, 19, 5).getTime()), "19:05");
  });
});

test("cached answers paint first; errors keep them; 401 signs out and clears them", function () {
  var cached = { "watchy.me.profile": JSON.stringify({ display_name: "Cached", avatar: { kind: "letter" } }),
    "watchy.me.prefs": JSON.stringify({ time_format: "24h" }) };
  var status = 500;
  var app = H.boot({ ls: withLs(cached), routes: function (m, u) { return u.indexOf("/api/me/") > 0 ? [status, { error: "x" }] : [404, null]; } });
  assert.strictEqual(app.T.me.profile.display_name, "Cached");
  assert.strictEqual(app.T.fmtTime(new Date(2026, 10, 29, 7, 5).getTime()), "07:05");
  app.T.syncMe();
  return settle().then(function () {
    assert.strictEqual(app.T.me.profile.display_name, "Cached");
    assert.ok(app.ls["watchy.me.prefs"]);
    status = 0;   // offline
    app.T.syncMe();
    return settle();
  }).then(function () {
    assert.strictEqual(app.T.me.prefs.time_format, "24h");
    status = 401;
    app.T.syncMe();
    return settle();
  }).then(function () {
    assert.strictEqual(app.ls["watchy.token"], undefined);
    assert.strictEqual(app.ls["watchy.me.profile"], undefined);
    assert.strictEqual(app.ls["watchy.me.prefs"], undefined);
    assert.strictEqual(app.T.me.profile.display_name, null);
    assert.strictEqual(app.T.fmtTime(new Date(2026, 10, 29, 19, 5).getTime()), "7:05 PM");
  });
});

test("favouriteFirst keeps order; pickFeed follows preferred_feed", function () {
  var T = H.boot({}).T;
  var g = function (a, h) { return { away: a, home: h }; };
  var list = [g("BOS", "NYR"), g("TOR", "MTL"), g("EDM", "TOR"), g("CGY", "VAN")];
  var teams = function (x) { return [x.away, x.home]; };
  assert.strictEqual(T.favouriteFirst(list, teams, ["TOR"]).map(function (x) { return x.away; }).join(), "TOR,EDM,BOS,CGY");
  assert.strictEqual(T.favouriteFirst(list, teams, []), list);
  var feeds = [{ provider: "MTL Home", away: "TOR", home: "MTL" }, { provider: "TOR Away", away: "TOR", home: "MTL" }, { provider: "National", away: "TOR", home: "MTL" }];
  var game = { feeds: feeds };
  assert.strictEqual(T.pickFeed(game, "any").provider, "MTL Home");
  assert.strictEqual(T.pickFeed(game, "away").provider, "TOR Away");
  assert.strictEqual(T.pickFeed({ feeds: [feeds[2]] }, "home").provider, "National");
});
