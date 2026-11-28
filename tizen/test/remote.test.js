"use strict";
// Remote-control receiver of tizen/js/app.js (rc*), run in a vm with stubbed DOM, storage, XHR,
// timers, a fake WebSocket and an optional fake tizen.tvaudiocontrol.
var test = require("node:test");
var assert = require("node:assert");
var fs = require("fs");
var path = require("path");
var vm = require("vm");

var SRC = fs.readFileSync(path.join(__dirname, "..", "js", "app.js"), "utf8");
var ORIGIN = "https://key.zuxi.me";
var RELAY = "wss://key.zuxi.me/api/remote/ws";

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

// Fresh app instance. opts.ls: localStorage, opts.audio: fake tvaudiocontrol (or none).
function boot(opts) {
  var ls = {}, timers = [], reg = {}, built = false, sockets = [];
  for (var k in (opts.ls || {})) ls[k] = opts.ls[k];
  function XHR() { this.readyState = 0; this.status = 0; this.responseText = ""; this.headers = {}; }
  XHR.prototype.open = function (m, u) { this.m = m; this.u = u; };
  XHR.prototype.setRequestHeader = function (k, v) { this.headers[k] = v; };
  XHR.prototype.send = function () {};   // HTTP stays pending: these tests only drive the relay socket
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
  var ctx = {
    window: win, document: document, navigator: { userAgent: "Tizen 5.0" },
    localStorage: {
      getItem: function (k) { return ls.hasOwnProperty(k) ? ls[k] : null; },
      setItem: function (k, v) { ls[k] = String(v); }, removeItem: function (k) { delete ls[k]; }
    },
    XMLHttpRequest: XHR, console: { log: function () {} },
    setTimeout: function (f, ms) { timers.push({ f: f, ms: ms }); return timers.length; },
    clearTimeout: function (id) { if (timers[id - 1]) timers[id - 1].off = true; }, setInterval: function () { return 0; }, clearInterval: function () {},
    Date: Date, JSON: JSON, Math: Math, parseFloat: parseFloat, isNaN: isNaN
  };
  if (opts.audio) ctx.tizen = win.tizen;
  win.window = win;
  vm.createContext(ctx);
  vm.runInContext(SRC, ctx, { filename: "app.js" });
  // The splash holds launch(); fire its timers once (the 3 s go(true) enters the app), then drop them.
  timers.splice(0).forEach(function (x) { if (!x.off) x.f(); });
  timers.length = 0;
  return { T: win.WatchyTest, ls: ls, timers: timers, sockets: sockets, reg: reg };
}

var SAVED = { "watchy.token": "tok1", "watchy.base": "https://b.example/", "watchy.secret": "oldsec", "watchy.user": "al" };

// Booted in app mode with an open, joined (ready) socket; frames before the command are cleared.
function ready(opts) {
  var app = boot({ ls: SAVED, audio: opts && opts.audio });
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
