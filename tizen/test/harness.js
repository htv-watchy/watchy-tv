"use strict";
// Test harness: a fresh tizen/js/app.js in a vm with stubbed DOM, storage, XHR and timers (copied from auth.test.js).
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

module.exports = { boot: boot, ORIGIN: ORIGIN };
