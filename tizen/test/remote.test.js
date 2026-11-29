"use strict";
// Remote-control receiver of tizen/js/app.js (rc*), run in a vm with stubbed DOM, storage, XHR,
// timers, a fake WebSocket and an optional fake tizen.tvaudiocontrol.
var test = require("node:test");
var assert = require("node:assert");
var fs = require("fs");
var path = require("path");
var vm = require("vm");

var SRC = fs.readFileSync(path.join(__dirname, "..", "js", "app.js"), "utf8");
var ORIGIN = "https://watchy.zuxi.me";
var RELAY = "wss://watchy.zuxi.me/api/remote/ws";

function makeEl() {
  var e = {
    className: "", style: {}, children: [], innerHTML: "", parentNode: null, id: "", dataset: {}, attrs: {},
    appendChild: function (c) { return c; }, removeChild: function (c) { return c; },
    insertBefore: function (c) { return c; }, replaceChild: function (c) { return c; },
    setAttribute: function (k, v) { this.attrs[k] = v; }, getAttribute: function (k) { return this.attrs[k] || null; },
    querySelectorAll: function () { return []; }, querySelector: function () { return null; },
    addEventListener: function () {}, removeEventListener: function () {}, focus: function () {}, blur: function () {},
    getBoundingClientRect: function () { return { left: 0, top: 0, right: 0, bottom: 0, width: 0, height: 0 }; },
    getContext: function () { return null; }, contains: function () { return false; }
  };
  e.parentNode = { removeChild: function () {}, replaceChild: function () {}, insertBefore: function () {}, appendChild: function () {} };
  e.firstChild = null;
  return e;
}

// Fake audio control: records setVolume / setMute calls.
function makeAudio(vol) {
  var a = { vol: vol, muted: false, setVolumeCalls: [], setMuteCalls: [], listener: null };
  a.getVolume = function () { return a.vol; };
  a.setVolume = function (v) { a.setVolumeCalls.push(v); a.vol = v; };
  a.isMute = function () { return a.muted; };
  a.setMute = function (on) { a.setMuteCalls.push(on); a.muted = on; };
  a.setVolumeChangeListener = function (f) { a.listener = f; };
  return a;
}

// Fake webapis.avplay: records calls; prepareAsync succeeds at once.
function makeAvplay() {
  var p = { calls: [], state: "NONE" };
  function rec(name, f) { p[name] = function () { p.calls.push(name); if (f) return f.apply(null, arguments); }; }
  rec("open", function () { p.state = "IDLE"; }); rec("setDisplayRect"); rec("setListener");
  rec("prepareAsync", function (ok) { p.state = "READY"; ok(); });
  rec("play", function () { p.state = "PLAYING"; }); rec("pause", function () { p.state = "PAUSED"; });
  rec("stop", function () { p.state = "IDLE"; }); rec("close", function () { p.state = "NONE"; });
  p.getState = function () { return p.state; };
  return p;
}

// Fresh app instance. opts.ls: localStorage, opts.audio: fake tvaudiocontrol (or none),
// opts.playlist: answer the playlist XHR with this text (the guide stays pending), opts.avplay.
function boot(opts) {
  var ls = {}, timers = [], reg = {}, built = false, sockets = [], intervals = [];
  for (var k in (opts.ls || {})) ls[k] = opts.ls[k];
  function XHR() { this.readyState = 0; this.status = 0; this.responseText = ""; this.headers = {}; }
  XHR.prototype.open = function (m, u) { this.m = m; this.u = u; };
  XHR.prototype.setRequestHeader = function (k, v) { this.headers[k] = v; };
  // HTTP stays pending, except the playlist when opts.playlist is set (answered at once).
  XHR.prototype.send = function () {
    if (opts.playlist != null && /\/playlist\.m3u(\?|$)/.test(this.u)) {
      this.readyState = 4; this.status = 200; this.responseText = opts.playlist;
      if (this.onreadystatechange) this.onreadystatechange();
    }
  };
  function WS(url) { this.url = url; this.readyState = 0; this.sent = []; this.closed = false; sockets.push(this); }
  WS.prototype.send = function (s) { this.sent.push(JSON.parse(s)); };
  WS.prototype.close = function () { this.closed = true; this.readyState = 3; };
  WS.prototype.open = function () { this.readyState = 1; if (this.onopen) this.onopen({}); };
  WS.prototype.recv = function (o) { if (this.onmessage) this.onmessage({ data: JSON.stringify(o) }); };
  WS.prototype.drop = function (code) { this.readyState = 3; if (this.onclose) this.onclose({ code: code }); };
  var document = {
    body: makeEl(), documentElement: makeEl(),
    getElementById: function (id) {
      if (!built && /^(ui|splash|av|app|setup|player)$/.test(id)) return null;
      return reg[id] || (reg[id] = makeEl());
    },
    createElement: function () { return makeEl(); }, createTextNode: function (t) { return { nodeValue: t }; },
    querySelectorAll: function () { return []; }, addEventListener: function () {}, hidden: false
  };
  document.body.appendChild = function (c) { if (c && c.id === "player") built = true; return c; };
  var win = {
    WATCHY_CONFIG: { origin: ORIGIN, version: "1.0.0" }, addEventListener: function () {}, location: { reload: function () {} },
    innerWidth: 1920, innerHeight: 1080, WebSocket: WS
  };
  if (opts.audio) win.tizen = { tvaudiocontrol: opts.audio };
  if (opts.avplay) win.webapis = { avplay: opts.avplay };
  var ctx = {
    window: win, document: document, navigator: { userAgent: "Tizen 5.0" },
    localStorage: {
      getItem: function (k) { return ls.hasOwnProperty(k) ? ls[k] : null; },
      setItem: function (k, v) { ls[k] = String(v); }, removeItem: function (k) { delete ls[k]; }
    },
    XMLHttpRequest: XHR, console: { log: function () {} },
    setTimeout: function (f, ms) { timers.push({ f: f, ms: ms }); return timers.length; },
    clearTimeout: function (id) { if (timers[id - 1]) timers[id - 1].off = true; }, setInterval: function (f, ms) { intervals.push({ f: f, ms: ms }); return intervals.length; },
    clearInterval: function (id) { if (intervals[id - 1]) intervals[id - 1].off = true; },
    Date: Date, JSON: JSON, Math: Math, parseFloat: parseFloat, isNaN: isNaN
  };
  if (opts.audio) ctx.tizen = win.tizen;
  if (opts.avplay) ctx.webapis = win.webapis;
  win.window = win;
  vm.createContext(ctx);
  vm.runInContext(SRC, ctx, { filename: "app.js" });
  // The splash holds launch(); fire its timers once (the 3 s go(true) enters the app), then drop them.
  timers.splice(0).forEach(function (x) { if (!x.off) x.f(); });
  timers.length = 0;
  return { T: win.WatchyTest, ls: ls, timers: timers, intervals: intervals, sockets: sockets, reg: reg };
}

var SAVED = { "watchy.token": "tok1", "watchy.base": "https://b.example/", "watchy.secret": "oldsec", "watchy.user": "al" };

// Booted in app mode with an open, joined (ready) socket; frames before the command are cleared.
function ready(opts) {
  opts = opts || {};
  var app = boot({ ls: opts.ls || SAVED, audio: opts.audio, playlist: opts.playlist, avplay: opts.avplay });
  var ws = app.sockets[0];
  ws.open();
  ws.recv({ type: "ready", device_id: "tv1" });
  ws.sent.length = 0;
  app.ws = ws;
  return app;
}
function cmd(app, msg) {
  app.ws.recv({ type: "msg", from: "ph1", msg: msg });
  return app.ws.sent.filter(function (f) { return f.type === "send"; });
}
function ack(app, msg) {
  var s = cmd(app, msg);
  assert.strictEqual(s.length, 1, "one ack");
  assert.strictEqual(s[0].to, "ph1");
  assert.strictEqual(s[0].msg.type, "ack");
  assert.strictEqual(s[0].msg.id, msg.id);
  return s[0].msg;
}
function publishes(app) {
  return app.ws.sent.filter(function (f) { return f.type === "publish"; }).map(function (f) { return f.msg; });
}
// Fires the pending coalesce timers (<= 250 ms) once.
function fire250(app) {
  app.timers.filter(function (x) { return !x.off && x.ms > 0 && x.ms <= 250; }).forEach(function (x) { x.off = true; x.f(); });
}
function beat(app) {
  var b = app.intervals.filter(function (x) { return !x.off && x.ms === 15000; });
  assert.strictEqual(b.length, 1, "one 15 s heartbeat");
  b[0].f();
}
var PLAYLIST = fs.readFileSync(path.join(__dirname, "..", "..", "tests", "fixtures", "playlist.m3u"), "utf8");
var CH = "htv-8f10348a47", CH2 = "htv-39b7291724";
var PLAY_LS = { "watchy.token": "tok1", "watchy.base": "https://tv.zuxi.me", "watchy.secret": "TESTSECRET", "watchy.user": "al" };
// Ready, with the fixture playlist loaded and a fake avplay; optionally already playing CH.
function playing(open) {
  var av = makeAvplay(), app = ready({ ls: PLAY_LS, playlist: PLAYLIST, avplay: av });
  app.av = av;
  if (open) { ack(app, { type: "open", id: "o0", channel: CH }); fire250(app); app.ws.sent.length = 0; av.calls.length = 0; }
  return app;
}

function retryMs(app) {
  var t = app.timers.filter(function (x) { return !x.off && x.ms >= 500; });
  return t.length ? t[t.length - 1].ms : 0;
}

test("join: signed in, app mode connects to the relay and sends join as receiver first", function () {
  var app = boot({ ls: SAVED });
  assert.strictEqual(app.sockets.length, 1);
  assert.strictEqual(app.sockets[0].url, RELAY);
  app.sockets[0].open();
  var f = app.sockets[0].sent[0];
  assert.strictEqual(f.type, "join");
  assert.strictEqual(f.token, "tok1");
  assert.strictEqual(f.role, "receiver");
  assert.ok(typeof f.name === "string" && f.name.length > 0, "has a name");
});

test("join: no token opens no socket", function () {
  var app = boot({ ls: {} });
  app.T.remote.start();
  assert.strictEqual(app.sockets.length, 0);
});

test("ready: publishes a state with the spec fields", function () {
  var app = boot({ ls: SAVED, audio: makeAudio(40) });
  var ws = app.sockets[0];
  ws.open(); ws.sent.length = 0;
  ws.recv({ type: "ready", device_id: "tv1" });
  var p = ws.sent.filter(function (f) { return f.type === "publish"; });
  assert.strictEqual(p.length, 1);
  var s = p[0].msg;
  assert.strictEqual(s.type, "state");
  ["screen", "playing", "buffering", "channel", "title", "feed", "volume", "muted", "can_volume", "at"].forEach(function (k) {
    assert.ok(Object.prototype.hasOwnProperty.call(s, k), "field " + k);
  });
  assert.strictEqual(s.screen, "home");
  assert.strictEqual(s.playing, false);
  assert.strictEqual(s.channel, null);
  assert.strictEqual(s.volume, 40);
  assert.strictEqual(s.muted, false);
  assert.strictEqual(s.can_volume, true);
  assert.strictEqual(typeof s.at, "number");
});

test("ack: get_state is ok and followed by a state publish", function () {
  var app = ready();
  var a = ack(app, { type: "get_state", id: "g1" });
  assert.deepStrictEqual(a, { type: "ack", id: "g1", ok: true });
  var p = app.ws.sent.filter(function (f) { return f.type === "publish"; });
  assert.strictEqual(p.length, 1);
  assert.strictEqual(p[0].msg.type, "state");
});

test("ack: error codes for play/pause idle, unknown channel, unknown type, bad level", function () {
  var app = ready({ audio: makeAudio(40) });
  [[{ type: "play", id: "a" }, "not_playing"], [{ type: "pause", id: "b" }, "not_playing"],
   [{ type: "open", id: "c", channel: "htv-nope" }, "unknown_channel"], [{ type: "rewind", id: "d" }, "unsupported"],
   [{ type: "volume", id: "e", level: "50" }, "failed"]].forEach(function (row) {
    app.ws.sent.length = 0;
    assert.deepStrictEqual(ack(app, row[0]), { type: "ack", id: row[0].id, ok: false, error: row[1] }, row[0].type);
  });
});

test("ack: volume without tvaudiocontrol is unsupported", function () {
  var app = ready();
  assert.deepStrictEqual(ack(app, { type: "volume", id: "v", level: 30 }), { type: "ack", id: "v", ok: false, error: "unsupported" });
});

test("volume: setVolume gets the clamped level and the ack is ok", function () {
  var audio = makeAudio(40), app = ready({ audio: audio });
  assert.deepStrictEqual(ack(app, { type: "volume", id: "v1", level: 150 }), { type: "ack", id: "v1", ok: true });
  app.ws.sent.length = 0;
  ack(app, { type: "volume", id: "v2", level: -5 });
  app.ws.sent.length = 0;
  ack(app, { type: "volume", id: "v3", level: 33.6 });
  assert.deepStrictEqual(audio.setVolumeCalls, [100, 0, 34]);
});

test("volume_step: getVolume() + delta, clamped to 0..100", function () {
  var audio = makeAudio(95), app = ready({ audio: audio });
  assert.strictEqual(ack(app, { type: "volume_step", id: "s1", delta: 10 }).ok, true);
  app.ws.sent.length = 0;
  audio.vol = 40;
  ack(app, { type: "volume_step", id: "s2", delta: -5 });
  app.ws.sent.length = 0;
  audio.vol = 3;
  ack(app, { type: "volume_step", id: "s3", delta: -10 });
  assert.deepStrictEqual(audio.setVolumeCalls, [100, 35, 0]);
});

test("mute: setMute gets the flag and the ack is ok", function () {
  var audio = makeAudio(40), app = ready({ audio: audio });
  assert.deepStrictEqual(ack(app, { type: "mute", id: "m1", on: true }), { type: "ack", id: "m1", ok: true });
  app.ws.sent.length = 0;
  ack(app, { type: "mute", id: "m2", on: false });
  assert.deepStrictEqual(audio.setMuteCalls, [true, false]);
});

test("close 1006: reconnect scheduled after ~1 s, then a new socket", function () {
  var app = ready();
  app.timers.length = 0;
  app.ws.drop(1006);
  var ms = retryMs(app);
  assert.ok(ms >= 800 && ms <= 1200, "retry in " + ms);
  app.timers.filter(function (x) { return x.ms === ms && !x.off; })[0].f();
  assert.strictEqual(app.sockets.length, 2);
  assert.strictEqual(app.sockets[1].url, RELAY);
});

test("close 4409: no reconnect; close 4429: reconnect after 60 s", function () {
  var a = ready();
  a.timers.length = 0;
  a.ws.drop(4409);
  assert.strictEqual(retryMs(a), 0);
  var b = ready();
  b.timers.length = 0;
  b.ws.drop(4429);
  assert.strictEqual(retryMs(b), 60000);
});

test("close 4401: signs out (token removed)", function () {
  var app = ready();
  app.ws.drop(4401);
  assert.strictEqual(app.ls["watchy.token"], undefined);
  assert.strictEqual(app.T.signedIn(), false);
});

test("toast: #toast gets class on after the first controller message", function () {
  var app = ready();
  var before = app.reg.toast;
  assert.ok(!before || !/\bon\b/.test(before.className), "not shown before");
  cmd(app, { type: "get_state", id: "g1" });
  assert.ok(app.reg.toast, "toast element exists");
  assert.ok(/(^| )on( |$)/.test(app.reg.toast.className), "class on: " + app.reg.toast.className);
});

test("open: known channel acks ok, starts the player, next state is the player on that channel", function () {
  var app = playing(false);
  assert.deepStrictEqual(ack(app, { type: "open", id: "o1", channel: CH }), { type: "ack", id: "o1", ok: true });
  assert.ok(app.av.calls.indexOf("open") >= 0, "avplay.open called");
  assert.ok(app.av.calls.indexOf("play") >= 0, "avplay.play called");
  fire250(app);
  var p = publishes(app);
  assert.strictEqual(p.length, 1);
  var s = p[0];
  assert.strictEqual(s.screen, "player");
  assert.strictEqual(s.channel, CH);
  assert.strictEqual(s.title, "CAR @ EDM");
  assert.ok(typeof s.feed === "string" && s.feed.length > 0, "feed: " + s.feed);
  assert.strictEqual(s.playing, true);
});

test("pause/play: avplay pause then play, acks ok, state playing false then true", function () {
  var app = playing(true);
  assert.deepStrictEqual(ack(app, { type: "pause", id: "p1" }), { type: "ack", id: "p1", ok: true });
  assert.deepStrictEqual(app.av.calls, ["pause"]);
  fire250(app);
  var p = publishes(app);
  assert.strictEqual(p.length, 1);
  assert.strictEqual(p[0].playing, false);
  assert.strictEqual(p[0].screen, "player");
  app.ws.sent.length = 0; app.av.calls.length = 0;
  assert.deepStrictEqual(ack(app, { type: "play", id: "p2" }), { type: "ack", id: "p2", ok: true });
  assert.deepStrictEqual(app.av.calls, ["play"]);
  fire250(app);
  assert.strictEqual(publishes(app)[0].playing, true);
});

test("stop: while playing acks ok and the next state is home", function () {
  var app = playing(true);
  assert.deepStrictEqual(ack(app, { type: "stop", id: "s1" }), { type: "ack", id: "s1", ok: true });
  fire250(app);
  var p = publishes(app);
  assert.strictEqual(p.length, 1);
  assert.strictEqual(p[0].screen, "home");
  assert.strictEqual(p[0].playing, false);
  assert.strictEqual(p[0].channel, null);
});

test("coalesce: two quick changes after ready publish one state when the 250 ms timer fires", function () {
  var app = playing(false);
  ack(app, { type: "open", id: "c1", channel: CH });
  app.ws.sent.length = 0;
  ack(app, { type: "open", id: "c2", channel: CH2 });
  assert.strictEqual(publishes(app).length, 0, "nothing before the timer");
  fire250(app);
  var p = publishes(app);
  assert.strictEqual(p.length, 1, "one publish");
  assert.strictEqual(p[0].channel, CH2);
});

test("heartbeat: the 15 s interval publishes while playing and nothing when idle", function () {
  var idle = playing(false);
  beat(idle);
  fire250(idle);
  assert.strictEqual(publishes(idle).length, 0, "idle: no publish");
  var app = playing(true);
  beat(app);
  var p = publishes(app);
  assert.strictEqual(p.length, 1, "playing: one forced publish");
  assert.strictEqual(p[0].screen, "player");
  assert.strictEqual(p[0].channel, CH);
});
