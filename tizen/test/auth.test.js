"use strict";
// Sign-in / session logic of tizen/js/app.js, run in a vm with stubbed DOM, storage, XHR and timers.
var test = require("node:test");
var assert = require("node:assert");
var fs = require("fs");
var path = require("path");
var vm = require("vm");

var SRC = fs.readFileSync(path.join(__dirname, "..", "js", "app.js"), "utf8");
var ORIGIN = "https://watchy.zuxi.me";

function makeEl(reg) {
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

// Fresh app instance. routes: function(method, url, body, bearer) -> [status, jsonBody] | "timeout"
function boot(opts) {
  var ls = {}, timers = [], calls = [], reg = {}, built = false;
  for (var k in (opts.ls || {})) ls[k] = opts.ls[k];
  var routes = opts.routes || function () { return [404, null]; };
  function XHR() { this.readyState = 0; this.status = 0; this.responseText = ""; this.headers = {}; }
  XHR.prototype.open = function (m, u) { this.m = m; this.u = u; };
  XHR.prototype.setRequestHeader = function (k, v) { this.headers[k] = v; };
  XHR.prototype.send = function (body) {
    var self = this, b = body ? JSON.parse(body) : null, bearer = (this.headers.Authorization || "").replace("Bearer ", "");
    var url = this.u.replace(/[?&]t=\d+$/, "");
    calls.push({ method: this.m, url: url, body: b, bearer: bearer });
    var r = routes(this.m, url, b, bearer);
    setImmediate(function () {
      if (r === "timeout") { if (self.ontimeout) self.ontimeout(); return; }
      self.status = r[0]; self.responseText = r[1] == null ? "" : JSON.stringify(r[1]);
      self.readyState = 4;
      if (self.onreadystatechange) self.onreadystatechange();
    });
  };
  var document = {
    body: makeEl(reg), documentElement: makeEl(reg),
    getElementById: function (id) {
      if (!built && /^(ui|splash|av|app|setup|player)$/.test(id)) return null;
      return reg[id] || (reg[id] = makeEl(reg));
    },
    createElement: function () { return makeEl(reg); }, createTextNode: function (t) { return { nodeValue: t }; },
    querySelectorAll: function () { return []; }, addEventListener: function () {}, hidden: false
  };
  document.body.appendChild = function (c) { if (c && c.id === "player") built = true; return c; };
  var win = {
    WATCHY_CONFIG: { origin: ORIGIN, version: "1.0.0" }, addEventListener: function () {}, location: { reload: function () {} },
    innerWidth: 1920, innerHeight: 1080
  };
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
  win.window = win;
  vm.createContext(ctx);
  vm.runInContext(SRC, ctx, { filename: "app.js" });
  timers.length = 0;   // drop launch() timers; tests fire only the ones they create
  return { T: win.WatchyTest, ls: ls, calls: calls, timers: timers };
}

function settle() { return new Promise(function (r) { setTimeout(r, 15); }); }
function wait(app) { return settle().then(settle); }
function fire(app) {
  var all = app.timers.splice(0), run = [];
  all.forEach(function (x) { if (x.ms >= 1000 && !x.off) run.push(x); else if (!x.off) app.timers.push(x); });
  run.forEach(function (x) { x.f(); });
  return wait(app);
}

var SESSION = { token: "tok2", base: "https://b.example", secret: "/sec123/", username: "al",
  feeds: { playlist: "https://b.example/sec123/playlist.m3u", guide: "https://b.example/sec123/guide.xml" } };
var SAVED = { "watchy.token": "tok1", "watchy.base": "https://b.example/", "watchy.secret": "oldsec", "watchy.user": "al" };

function startPoll(routes) {
  var app = boot({ routes: function (m, u, b, br) {
    if (u === ORIGIN + "/api/device/start") return [200, { device_code: "dc", user_code: "WXYZ-2345", interval: 5, expires_in: 600,
      verification_uri: ORIGIN + "/link", verification_uri_complete: ORIGIN + "/link?c=WXYZ-2345" }];
    return routes(m, u, b, br);
  } });
  app.T.startCode();
  return wait(app).then(function () { return app; });
}
function pollOnce(app) {
  var before = app.calls.length;
  return fire(app).then(function () { return app.calls.slice(before).filter(function (c) { return /device\/poll/.test(c.url); }); });
}
function intervalOf(app) { var t = app.timers.filter(function (x) { return x.ms >= 1000 && !x.off; }); return t.length ? t[t.length - 1].ms : 0; }

test("device poll: 202 keeps polling at the same interval, 429 adds 5 s", function () {
  var seq = [[202, { status: "pending" }], [429, { error: "slow_down" }], [202, {}]];
  return startPoll(function (m, u) { return u.indexOf("device/poll") > 0 ? seq.shift() : [404, null]; }).then(function (app) {
    assert.strictEqual(intervalOf(app), 5000);
    return pollOnce(app).then(function (c) {
      assert.strictEqual(c.length, 1); assert.deepStrictEqual(c[0].body, { device_code: "dc" });
      assert.strictEqual(intervalOf(app), 5000);
      return pollOnce(app);
    }).then(function () { assert.strictEqual(intervalOf(app), 10000); return pollOnce(app); })
      .then(function () { assert.strictEqual(intervalOf(app), 10000); assert.strictEqual(app.ls["watchy.token"], undefined); });
  });
});

test("device poll: 410 expired and 410 denied stop polling without a session", function () {
  return Promise.all(["expired", "denied"].map(function (why) {
    return startPoll(function (m, u) { return u.indexOf("device/poll") > 0 ? [410, { error: why }] : [404, null]; }).then(function (app) {
      return pollOnce(app).then(function () {
        assert.strictEqual(intervalOf(app), 0, why + ": no further poll");
        assert.strictEqual(app.ls["watchy.token"], undefined);
        assert.strictEqual(app.T.signedIn(), false);
      });
    });
  }));
});

test("device poll: 200 saves token, base, secret and feeds, never a password", function () {
  return startPoll(function (m, u) { return u.indexOf("device/poll") > 0 ? [200, SESSION] : [404, null]; }).then(function (app) {
    return pollOnce(app).then(function () {
      assert.strictEqual(app.ls["watchy.token"], "tok2");
      assert.strictEqual(app.ls["watchy.base"], "https://b.example");
      assert.strictEqual(app.ls["watchy.secret"], "sec123");
      assert.strictEqual(app.ls["watchy.playlist"], SESSION.feeds.playlist);
      assert.strictEqual(app.ls["watchy.guide"], SESSION.feeds.guide);
      assert.strictEqual(app.ls["watchy.pass"], undefined);
      assert.ok(app.T.signedIn());
    });
  });
});

test("refresh: 401 is an auth error; the launch path clears the session", function () {
  var app = boot({ ls: SAVED, routes: function (m, u) { return u === ORIGIN + "/api/refresh" ? [401, { error: "bad" }] : [404, null]; } });
  return wait(app).then(function () { // launch() already ran the refresh and signed out
    assert.strictEqual(app.calls[0].bearer, "tok1");
    assert.strictEqual(app.calls[0].body.device.platform, "tizen");
    assert.strictEqual(app.T.signedIn(), false);
    assert.strictEqual(app.ls["watchy.token"], undefined);
    assert.strictEqual(app.ls["watchy.secret"], undefined);
    assert.strictEqual(app.ls["watchy.base"], undefined);
  });
});

test("refresh: network error or 500 keeps base and secret", function () {
  return Promise.all([[500, null], "timeout"].map(function (r) {
    var app = boot({ ls: SAVED, routes: function (m, u) { return u === ORIGIN + "/api/refresh" ? r : [404, null]; } });
    return wait(app).then(function () {
      assert.strictEqual(app.ls["watchy.token"], "tok1");
      assert.strictEqual(app.ls["watchy.secret"], "oldsec");
      assert.strictEqual(app.ls["watchy.base"], "https://b.example/");
      assert.ok(app.T.signedIn());
    });
  }));
});

test("v1 upgrade: saved password and no token -> /api/password stores token, deletes password", function () {
  var app = boot({ ls: { "watchy.pass": "pw", "watchy.user": "al", "watchy.base": "https://b.example", "watchy.secret": "old" },
    routes: function (m, u, b) { return u === ORIGIN + "/api/password" ? [200, SESSION] : [404, null]; } });
  return wait(app).then(function () {
    assert.strictEqual(app.calls[0].url, ORIGIN + "/api/password");
    assert.strictEqual(app.calls[0].body.password, "pw");
    assert.strictEqual(app.calls[0].body.device.kind, "tv");
    assert.strictEqual(app.ls["watchy.token"], "tok2");
    assert.strictEqual(app.ls["watchy.pass"], undefined);
    assert.strictEqual(app.ls["watchy.secret"], "sec123");
  });
});

test("v1 upgrade: /api/password 404 falls back to the v1 /auth/key call", function () {
  var app = boot({ ls: { "watchy.pass": "pw", "watchy.user": "al", "watchy.base": "https://b.example", "watchy.secret": "old" },
    routes: function (m, u) {
      if (u === ORIGIN + "/api/password") return [404, null];
      if (u === ORIGIN + "/auth/key") return [200, { base: "https://b.example", secret: "v1sec" }];
      return [404, null];
    } });
  return wait(app).then(function () {
    assert.deepStrictEqual(app.calls.map(function (c) { return c.url; }), [ORIGIN + "/api/password", ORIGIN + "/auth/key"]);
    assert.strictEqual(app.ls["watchy.secret"], "v1sec");
    assert.strictEqual(app.ls["watchy.token"], undefined);
    assert.strictEqual(app.ls["watchy.pass"], "pw");   // v1 path unchanged
    assert.ok(app.T.signedIn());
  });
});

test("sign out clears everything even if the server call fails", function () {
  var ls = { "watchy.token": "tok1", "watchy.base": "https://b.example", "watchy.secret": "s", "watchy.pass": "pw",
    "watchy.playlist": "p", "watchy.guide": "g" };
  var app = boot({ ls: ls, routes: function (m, u) { return u === ORIGIN + "/api/signout" ? "timeout" : [500, null]; } });
  return wait(app).then(function () {
    app.calls.length = 0;
    app.T.doSignOut();
    return wait(app);
  }).then(function () {
    var so = app.calls.filter(function (c) { return /signout/.test(c.url); });
    assert.strictEqual(so.length, 1); assert.strictEqual(so[0].bearer, "tok1");
    ["token", "base", "secret", "pass", "playlist", "guide"].forEach(function (k) { assert.strictEqual(app.ls["watchy." + k], undefined, k); });
    assert.strictEqual(app.T.signedIn(), false);
  });
});

test("a playlist/stream 404 never signs out", function () {
  var app = boot({ ls: SAVED, routes: function (m, u) {
    if (u === ORIGIN + "/api/refresh") return [200, { token: "tok1", base: "https://b.example", secret: "oldsec" }];
    return [404, null];
  } });
  return wait(app).then(function () {
    var res;
    app.T.get("playlist", function (err) { res = err; });
    return wait(app).then(function () {
      assert.ok(res, "error reported");
      assert.ok(!/^AUTH:/.test(res), "not an auth error: " + res);
      assert.strictEqual(app.ls["watchy.token"], "tok1");
      assert.strictEqual(app.ls["watchy.secret"], "oldsec");
      assert.ok(app.T.signedIn());
    });
  });
});
