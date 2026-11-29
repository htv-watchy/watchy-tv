/* Watchy for Samsung Tizen TV (2.4+). Plain ES5: no build step, no modern APIs. */
(function () {
  "use strict";

  var SEP = " · ";
  var SLOT = 30 * 60000, SPAN = 6 * SLOT;
  var TEAMS = "ANA BOS BUF CAR CBJ CGY CHI COL DAL DET EDM FLA LAK MIN MTL NJD NSH NYI NYR OTT PHI PIT SEA SJS STL TBL TOR UTA VAN VGK WPG WSH".split(" ");
  // Nicknames for by-team rows ("Oilers"). Same table on Android.
  var TEAM_NAMES = {
    ANA: "Ducks", BOS: "Bruins", BUF: "Sabres", CAR: "Hurricanes", CBJ: "Blue Jackets", CGY: "Flames", CHI: "Blackhawks",
    COL: "Avalanche", DAL: "Stars", DET: "Red Wings", EDM: "Oilers", FLA: "Panthers", LAK: "Kings", MIN: "Wild",
    MTL: "Canadiens", NJD: "Devils", NSH: "Predators", NYI: "Islanders", NYR: "Rangers", OTT: "Senators", PHI: "Flyers",
    PIT: "Penguins", SEA: "Kraken", SJS: "Sharks", STL: "Blues", TBL: "Lightning", TOR: "Maple Leafs", UTA: "Mammoth",
    VAN: "Canucks", VGK: "Golden Knights", WPG: "Jets", WSH: "Capitals"
  };
  var MISSING = window.WATCHY_MISSING || [];
  var CFG = window.WATCHY_CONFIG || {};
  var AUTH_URL = CFG.auth || "https://watchy.zuxi.me/auth/key";        // v1 call (legacy installs, v2 not deployed)
  var ORIGIN = (CFG.origin || "https://watchy.zuxi.me").replace(/\/+$/, ""); // v2 routes: ORIGIN + /api/...
  var KEY = { LEFT: 37, UP: 38, RIGHT: 39, DOWN: 40, ENTER: 13, BACK: 10009, ESC: 27, BKSP: 8, CH_UP: 427, CH_DOWN: 428, PLAYPAUSE: 10252, PLAY: 415, PAUSE: 19, STOP: 413, IME_DONE: 65376, IME_CANCEL: 65385 };
  var T0 = Date.now();

  // ---------- helpers ----------
  function $(id) { return document.getElementById(id); }
  function el(tag, cls, text) {
    var e = document.createElement(tag);
    if (cls) e.className = cls;
    if (text != null) e.appendChild(document.createTextNode(text));
    return e;
  }
  function hasClass(e, c) { return (" " + e.className + " ").indexOf(" " + c + " ") >= 0; }
  function addClass(e, c) { if (!hasClass(e, c)) e.className = (e.className ? e.className + " " : "") + c; }
  function rmClass(e, c) { e.className = (" " + e.className + " ").replace(" " + c + " ", " ").replace(/^\s+|\s+$/g, ""); }
  function setText(e, s) { e.innerHTML = ""; e.appendChild(document.createTextNode(s == null ? "" : s)); }
  function show(e, on) { if (on) rmClass(e, "hidden"); else addClass(e, "hidden"); }
  function tx(e, v) { e.style.webkitTransform = e.style.transform = v; }
  function pad(n) { return n < 10 ? "0" + n : "" + n; }
  // Clock time in the account's synced time_format: "7:05 PM" or "19:05".
  function fmtTime(ms) {
    var d = new Date(ms), h = d.getHours(), m = d.getMinutes();
    if (me.prefs.time_format === "24h") return pad(h) + ":" + pad(m);
    return ((h % 12) || 12) + ":" + pad(m) + (h < 12 ? " AM" : " PM");
  }
  function trim(s) { return (s || "").replace(/^\s+|\s+$/g, ""); }
  function store(k, v) { try { if (v == null) localStorage.removeItem(k); else localStorage.setItem(k, v); } catch (e) {} }
  function load(k) { try { return localStorage.getItem(k); } catch (e) { return null; } }

  // ---------- account: synced profile + prefs (watchy docs/pi-auth-service.md -> Profile, avatar and preferences) ----------
  // Read-only on TV. GET /api/me/profile and /api/me/prefs with the token on launch/sign-in and when
  // the app comes back; the last answers are cached (watchy.me.profile, .prefs, .avatar = image data URL)
  // for first paint and offline. 401 signs out; anything else keeps the cache. Twin of watchy-web
  // src/lib/profile.ts + prefs.ts and Android Account.kt.
  var AV_TONES = ["#0B6BC4", "#7A3FC2", "#B3261E", "#0A7A5A", "#A34A00", "#3D5A80"];
  var AV_ICONS = {
    "hockey": "M224,148H132.75L41.14,40.23A12,12,0,0,0,22.86,55.77l95.16,112,.06.07L156.46,213A20,20,0,0,0,171.7,220H224a20,20,0,0,0,20-20V168A20,20,0,0,0,224,148Zm-70.85,24H180v24h-6.45ZM220,196H204V172h16Zm-66.34-83.77,61.2-72a12,12,0,0,1,18.28,15.54l-61.2,72a12,12,0,1,1-18.28-15.54Zm-44.14,70.45a12,12,0,0,0-16.91,1.37L82.45,196H76V171.93A12,12,0,0,0,74.7,148H32a20,20,0,0,0-20,20v32a20,20,0,0,0,20,20H84.3A20,20,0,0,0,99.54,213l11.35-13.36A12,12,0,0,0,109.52,182.68ZM36,172H52v24H36Z",
    "trophy": "M232,60H212V48a12,12,0,0,0-12-12H56A12,12,0,0,0,44,48V60H24A20,20,0,0,0,4,80V96a44.05,44.05,0,0,0,44,44h.77A84.18,84.18,0,0,0,116,195.15V212H96a12,12,0,0,0,0,24h64a12,12,0,0,0,0-24H140V195.11c30.94-4.51,56.53-26.2,67-55.11h1a44.05,44.05,0,0,0,44-44V80A20,20,0,0,0,232,60ZM28,96V84H44v28c0,1.21,0,2.41.09,3.61A20,20,0,0,1,28,96Zm160,15.1c0,33.33-26.71,60.65-59.54,60.9A60,60,0,0,1,68,112V60H188ZM228,96a20,20,0,0,1-16.12,19.62c.08-1.5.12-3,.12-4.52V84h16Z",
    "star": "M243,96a20.33,20.33,0,0,0-17.74-14l-56.59-4.57L146.83,24.62a20.36,20.36,0,0,0-37.66,0L87.35,77.44,30.76,82A20.45,20.45,0,0,0,19.1,117.88l43.18,37.24-13.2,55.7A20.37,20.37,0,0,0,79.57,233L128,203.19,176.43,233a20.39,20.39,0,0,0,30.49-22.15l-13.2-55.7,43.18-37.24A20.43,20.43,0,0,0,243,96ZM172.53,141.7a12,12,0,0,0-3.84,11.86L181.58,208l-47.29-29.08a12,12,0,0,0-12.58,0L74.42,208l12.89-54.4a12,12,0,0,0-3.84-11.86L41.2,105.24l55.4-4.47a12,12,0,0,0,10.13-7.38L128,41.89l21.27,51.5a12,12,0,0,0,10.13,7.38l55.4,4.47Z",
    "lightning": "M219.71,117.38a12,12,0,0,0-7.25-8.52L161.28,88.39l10.59-70.61a12,12,0,0,0-20.64-10l-112,120a12,12,0,0,0,4.31,19.33l51.18,20.47L84.13,238.22a12,12,0,0,0,20.64,10l112-120A12,12,0,0,0,219.71,117.38ZM113.6,203.55l6.27-41.77a12,12,0,0,0-7.41-12.92L68.74,131.37,142.4,52.45l-6.27,41.77a12,12,0,0,0,7.41,12.92l43.72,17.49Z",
    "fire": "M177.62,159.6a52,52,0,0,1-34,34,12.2,12.2,0,0,1-3.6.55,12,12,0,0,1-3.6-23.45,28,28,0,0,0,18.32-18.32,12,12,0,0,1,22.9,7.2ZM220,144a92,92,0,0,1-184,0c0-28.81,11.27-58.18,33.48-87.28a12,12,0,0,1,17.9-1.33L107.07,74.5,127,19.89a12,12,0,0,1,18.94-5.12C168.2,33.25,220,82.85,220,144Zm-24,0c0-41.71-30.61-78.39-52.52-99.29l-20.21,55.4a12,12,0,0,1-19.63,4.5L80.71,82.36C67,103.38,60,124.06,60,144a68,68,0,0,0,136,0Z",
    "snowflake": "M227.65,149.14a12,12,0,0,1-8.79,14.51l-20.67,5.08,5.4,20.16a12,12,0,0,1-23.18,6.22l-7.29-27.2L140,148.78V187l20.48,20.48a12,12,0,0,1-17,17L128,209l-15.51,15.52a12,12,0,0,1-17-17L116,187V148.78L82.88,167.91l-7.29,27.2a12,12,0,0,1-23.18-6.22l5.4-20.16-20.67-5.08a12,12,0,1,1,5.72-23.3l27.89,6.85L104,128,70.75,108.8l-27.89,6.85A11.8,11.8,0,0,1,40,116a12,12,0,0,1-2.85-23.65l20.67-5.08-5.4-20.16a12,12,0,0,1,23.18-6.22l7.29,27.2L116,107.21V69L95.52,48.48a12,12,0,0,1,17-17L128,47l15.51-15.52a12,12,0,1,1,17,17L140,69v38.24l33.12-19.12,7.29-27.2a12,12,0,0,1,23.18,6.22l-5.4,20.16,20.67,5.08A12,12,0,0,1,216,116a11.8,11.8,0,0,1-2.87-.35l-27.89-6.85L152,128l33.25,19.2,27.89-6.85A12,12,0,0,1,227.65,149.14Z",
    "rocket": "M156,228a12,12,0,0,1-12,12H112a12,12,0,0,1,0-24h32A12,12,0,0,1,156,228ZM128,116a16,16,0,1,0-16-16A16,16,0,0,0,128,116Zm99.53,40.7-12.36,55.63a19.9,19.9,0,0,1-12.88,14.53A20.16,20.16,0,0,1,195.6,228a19.87,19.87,0,0,1-12.29-4.27L157.17,204H98.83L72.69,223.74A19.87,19.87,0,0,1,60.4,228a20.16,20.16,0,0,1-6.69-1.15,19.9,19.9,0,0,1-12.88-14.53L28.47,156.7a20.1,20.1,0,0,1,4.16-17.14l27.83-33.4A127,127,0,0,1,69.11,69.7c13.27-33.25,37-54.1,46.64-61.52a20,20,0,0,1,24.5,0c9.6,7.42,33.37,28.27,46.64,61.52a127,127,0,0,1,8.65,36.46l27.83,33.4A20.1,20.1,0,0,1,227.53,156.7ZM101.79,180h52.42c19.51-35.7,23-69.78,10.39-101.4C154.4,53,136.2,35.9,128,29.12,119.8,35.9,101.6,53,91.4,78.6,78.78,110.22,82.28,144.3,101.79,180Zm-22.55,8.72a168,168,0,0,1-16.92-47.3l-10,12,10.58,47.64Zm124.43-35.31-10-12a168,168,0,0,1-16.92,47.3l16.33,12.33Z",
    "crown": "M252,80a32,32,0,1,0-60,15.45l-20.86,25.66L150.82,74.4a32,32,0,1,0-45.64,0L84.87,121.11,64,95.45a32,32,0,1,0-35,15.78l14,84.06A19.94,19.94,0,0,0,62.78,212H193.22A19.94,19.94,0,0,0,213,195.29l14-84.06A32.05,32.05,0,0,0,252,80Zm-32-8a8,8,0,1,1-8,8A8,8,0,0,1,220,72ZM128,44a8,8,0,1,1-8,8A8,8,0,0,1,128,44ZM36,72a8,8,0,1,1-8,8A8,8,0,0,1,36,72ZM189.83,188H66.17L55.29,122.78l23.4,28.79A12,12,0,0,0,88,156a12.87,12.87,0,0,0,1.63-.11,12,12,0,0,0,9.37-7.1L127.18,84l.82,0,.82,0L157,148.79a12,12,0,0,0,9.37,7.1A12.87,12.87,0,0,0,168,156a12,12,0,0,0,9.31-4.43l23.4-28.79Z",
    "ghost": "M116,116a16,16,0,1,1-16-16A16,16,0,0,1,116,116Zm40-16a16,16,0,1,0,16,16A16,16,0,0,0,156,100Zm72,20v96a12,12,0,0,1-19.6,9.29L186.67,207.5l-21.74,17.79a12,12,0,0,1-15.2,0L128,207.5l-21.73,17.79a12,12,0,0,1-15.2,0L69.33,207.5,47.6,225.29A12,12,0,0,1,28,216V120a100,100,0,0,1,200,0Zm-24,0a76,76,0,0,0-152,0v70.68l9.73-8a12,12,0,0,1,15.2,0L98.67,200.5l21.73-17.79a12,12,0,0,1,15.2,0l21.73,17.79,21.74-17.79a12,12,0,0,1,15.2,0l9.73,8Z",
    "cat": "M223.65,29.53a20,20,0,0,0-21.79,4.34c-.2.2-.39.4-.57.61l-15,17.3a115.34,115.34,0,0,0-116.5,0l-15-17.3c-.18-.21-.37-.41-.57-.61A20,20,0,0,0,20,48v88c0,55.14,48.45,100,108,100s108-44.86,108-100V48A20,20,0,0,0,223.65,29.53ZM212,136c0,38.22-31.35,69.93-72,75.21V197l12.49-12.49a12,12,0,0,0-17-17L128,175l-7.51-7.52a12,12,0,0,0-17,17L116,197v14.24c-40.65-5.28-72-37-72-75.21V58.74L58.54,75.47a12,12,0,0,0,16.21,1.76A86,86,0,0,1,96,65.74V88a12,12,0,0,0,24,0V60.35q4-.35,8-.35t8,.35V88a12,12,0,0,0,24,0V65.74a86.2,86.2,0,0,1,21.25,11.49,12,12,0,0,0,16.21-1.76L212,58.74Zm-112,4a16,16,0,1,1-16-16A16,16,0,0,1,100,140Zm88,0a16,16,0,1,1-16-16A16,16,0,0,1,188,140Z",
    "dog": "M108,136a16,16,0,1,1-16-16A16,16,0,0,1,108,136Zm56-16a16,16,0,1,0,16,16A16,16,0,0,0,164,120Zm68.24,26.18a20.42,20.42,0,0,1-8.41,1.85,19.59,19.59,0,0,1-3.83-.39V184a44.05,44.05,0,0,1-44,44H80a44.05,44.05,0,0,1-44-44V147.63a19,19,0,0,1-3.85.39,20.31,20.31,0,0,1-8.39-1.84,19.71,19.71,0,0,1-11.4-21.9l16.42-88A20,20,0,0,1,53.29,20.59l.47.13,52,15.27h44.54l52-15.27.47-.13a20,20,0,0,1,24.51,15.72l16.42,88A19.71,19.71,0,0,1,232.24,146.18Zm-60-91.63L217,112.42,204.44,45.09ZM39,112.42,83.76,54.55l-32.2-9.46ZM196,184V124.48L146.11,60H109.89L60,124.48V184a20,20,0,0,0,20,20h36v-7l-12.48-12.49a12,12,0,0,1,17-17L128,175l7.51-7.52a12,12,0,0,1,17,17L140,197v7h36A20,20,0,0,0,196,184Z",
    "bird": "M176,72a16,16,0,1,1-16-16A16,16,0,0,1,176,72Zm68,8a12,12,0,0,1-5.34,10L220,102.42V120A108.12,108.12,0,0,1,112,228H24A20,20,0,0,1,8.41,195.5l.15-.18L92,95.18V76.89C92,41.28,120.57,12.17,155.69,12H156a63.94,63.94,0,0,1,60.58,43.29L238.66,70A12,12,0,0,1,244,80Zm-33.63,0-10.69-7.13a12,12,0,0,1-5-7A40,40,0,0,0,156,36h-.19c-21.95.11-39.8,18.45-39.8,40.89V99.52a12,12,0,0,1-2.79,7.69L32.57,204H53.05l69.74-83.68a12,12,0,1,1,18.43,15.36L84.29,204H112a84.09,84.09,0,0,0,84-84V96a12,12,0,0,1,5.35-10Z",
    "smiley": "M178.39,158c-11,19.06-29.39,30-50.39,30s-39.36-10.93-50.39-30a12,12,0,0,1,20.78-12c3.89,6.73,12.91,18,29.61,18s25.72-11.28,29.61-18a12,12,0,1,1,20.78,12ZM236,128A108,108,0,1,1,128,20,108.12,108.12,0,0,1,236,128Zm-24,0a84,84,0,1,0-84,84A84.09,84.09,0,0,0,212,128ZM92,124a16,16,0,1,0-16-16A16,16,0,0,0,92,124Zm72-32a16,16,0,1,0,16,16A16,16,0,0,0,164,92Z",
    "popcorn": "M232.28,71.32a12,12,0,0,0-7-3.25,48,48,0,0,0-55.19-31,48,48,0,0,0-84.24,0,48,48,0,0,0-55.19,31A12,12,0,0,0,20.32,82.75L50.87,212.58A19.92,19.92,0,0,0,70.34,228H185.66a19.92,19.92,0,0,0,19.47-15.42L235.68,82.75A12,12,0,0,0,232.28,71.32ZM76,60a23.68,23.68,0,0,1,11.23,2.79,12,12,0,0,0,17.35-8,24,24,0,0,1,46.84,0,12,12,0,0,0,17.35,8A23.68,23.68,0,0,1,180,60a24,24,0,0,1,21.78,13.87l-33.13,9.46L135.43,70.05a19.89,19.89,0,0,0-14.86,0L87.35,83.33,54.22,73.87A24,24,0,0,1,76,60Zm25.13,43.67L128,92.92l26.87,10.75L141.49,204h-27ZM48.36,97.16l28.78,8.22L90.29,204H73.5ZM182.5,204H165.71l13.15-98.62,28.78-8.22Z",
    "game-controller": "M176,116H152a12,12,0,0,1,0-24h24a12,12,0,0,1,0,24ZM104,92h-4V88a12,12,0,0,0-24,0v4H72a12,12,0,0,0,0,24h4v4a12,12,0,0,0,24,0v-4h4a12,12,0,0,0,0-24ZM244.76,202.94a40,40,0,0,1-61,5.35,7,7,0,0,1-.53-.56L144.67,164H111.33L72.81,207.73c-.17.19-.35.38-.53.56A40,40,0,0,1,4.62,173.05a1.18,1.18,0,0,1,0-.2L21,88.79A63.88,63.88,0,0,1,83.88,36H172a64.08,64.08,0,0,1,62.93,52.48,1.8,1.8,0,0,1,0,.19l16.36,84.17a1.77,1.77,0,0,1,0,.2A39.74,39.74,0,0,1,244.76,202.94ZM172,140a40,40,0,0,0,0-80H83.89A39.9,39.9,0,0,0,44.62,93.06a1.55,1.55,0,0,0,0,.21l-16.34,84a16,16,0,0,0,13,18.44,16.07,16.07,0,0,0,13.86-4.21L96.9,144.07a12,12,0,0,1,9-4.07Zm55.76,37.31-7-35.95a63.84,63.84,0,0,1-44.27,22.46l24.41,27.72a16,16,0,0,0,26.85-14.23Z",
    "heart": "M178,36c-20.09,0-37.92,7.93-50,21.56C115.92,43.93,98.09,36,78,36a66.08,66.08,0,0,0-66,66c0,72.34,105.81,130.14,110.31,132.57a12,12,0,0,0,11.38,0C138.19,232.14,244,174.34,244,102A66.08,66.08,0,0,0,178,36Zm-5.49,142.36A328.69,328.69,0,0,1,128,210.16a328.69,328.69,0,0,1-44.51-31.8C61.82,159.77,36,131.42,36,102A42,42,0,0,1,78,60c17.8,0,32.7,9.4,38.89,24.54a12,12,0,0,0,22.22,0C145.3,69.4,160.2,60,178,60a42,42,0,0,1,42,42C220,131.42,194.18,159.77,172.51,178.36Z"
  };
  var PREF_DEFAULTS = { autoplay: true, start_muted: false, auto_switch: true, preferred_feed: "any", time_format: "12h", start_view: "home", favourite_teams: [] };
  var PREF_ENUMS = { preferred_feed: ["any", "home", "away"], time_format: ["12h", "24h"], start_view: ["home", "schedule", "guide"] };
  function readJSON(k) { var v = load(k); if (!v) return null; try { return JSON.parse(v); } catch (e) { return null; } }
  function normPrefs(o) {
    var out = {}, k, i;
    o = o && typeof o === "object" ? o : {};
    for (k in PREF_DEFAULTS) if (PREF_DEFAULTS.hasOwnProperty(k)) out[k] = PREF_DEFAULTS[k];
    out.favourite_teams = [];
    var b = ["autoplay", "start_muted", "auto_switch"];
    for (i = 0; i < b.length; i++) if (typeof o[b[i]] === "boolean") out[b[i]] = o[b[i]];
    for (k in PREF_ENUMS) if (PREF_ENUMS.hasOwnProperty(k) && PREF_ENUMS[k].indexOf(o[k]) >= 0) out[k] = o[k];
    var t = o.favourite_teams;
    if (t && typeof t.length === "number") for (i = 0; i < t.length && out.favourite_teams.length < 12; i++) {
      var c = typeof t[i] === "string" ? trim(t[i]).toUpperCase() : "";
      if (c && out.favourite_teams.indexOf(c) < 0) out.favourite_teams.push(c);
    }
    return out;
  }
  function normAvatar(a) {
    if (a && a.kind === "icon" && typeof a.icon === "string" && AV_ICONS.hasOwnProperty(a.icon)) return { kind: "icon", icon: a.icon };
    if (a && a.kind === "image" && typeof a.url === "string" && /^\/api\/me\/avatar\?v=[0-9a-f]{16}$/.test(a.url)) return { kind: "image", url: a.url };
    return { kind: "letter" };
  }
  function normProfile(o) {
    o = o && typeof o === "object" ? o : {};
    var n = typeof o.display_name === "string" ? trim(o.display_name) : "";
    return { display_name: n || null, avatar: normAvatar(o.avatar) };
  }
  var me = { profile: normProfile(readJSON("watchy.me.profile")), prefs: normPrefs(readJSON("watchy.me.prefs")), img: readJSON("watchy.me.avatar"), gen: 0 };
  function meReset() {
    me.gen++;
    me.profile = normProfile(null); me.prefs = normPrefs(null); me.img = null;
    store("watchy.me.profile", null); store("watchy.me.prefs", null); store("watchy.me.avatar", null);
  }
  function meUser() { return load("watchy.user") || ""; }
  function meName() { return me.profile.display_name || meUser(); }
  // h = h * 31 + code in unsigned 32-bit (exact in doubles; no Math.imul on old Tizen), then % 6.
  function avatarToneIdx(u) {
    var h = 0;
    for (var i = 0; i < u.length; i++) h = (h * 31 + u.charCodeAt(i)) % 4294967296;
    return h % AV_TONES.length;
  }
  function avatarLetter(name) {
    var s = trim(name);
    if (!s) return "?";
    var c = s.charCodeAt(0), first = c >= 0xD800 && c <= 0xDBFF && s.length > 1 ? s.substr(0, 2) : s.charAt(0);
    return first.toUpperCase();
  }
  function favouriteFirst(items, teamsOf, fav) {
    if (!fav || !fav.length) return items;
    var a = [], b = [], i, j;
    for (i = 0; i < items.length; i++) {
      var t = teamsOf(items[i]), hit = false;
      for (j = 0; j < t.length; j++) if (t[j] && fav.indexOf(t[j]) >= 0) hit = true;
      (hit ? a : b).push(items[i]);
    }
    return a.concat(b);
  }
  // The feed Watch plays: the first one for the preferred side (home/away), else the first.
  function pickFeed(g, side) {
    side = side || me.prefs.preferred_feed;
    var want = side === "home" ? 0 : side === "away" ? 1 : -1;
    if (want >= 0) for (var i = 0; i < g.feeds.length; i++) if (role(g.feeds[i]) === want) return g.feeds[i];
    return g.feeds[0];
  }
  function prefsSummary(p) {
    var feed = p.preferred_feed === "home" ? "home broadcast" : p.preferred_feed === "away" ? "away broadcast" : "recommended";
    return "Favourite teams: " + (p.favourite_teams.length ? p.favourite_teams.join(", ") : "none") +
      "  \u00b7  Times: " + (p.time_format === "24h" ? "24-hour" : "12-hour") +
      "  \u00b7  Watch plays: " + feed + "  \u00b7  Opens on: " + (p.start_view === "guide" ? "Guide" : "Home");
  }

  // ---------- icons: Phosphor Bold (MIT), viewBox 256, fill currentColor ----------
  var SVGNS = "http://www.w3.org/2000/svg";
  var ICONS = {
    home: "M222.14,105.85l-80-80a20,20,0,0,0-28.28,0l-80,80A19.86,19.86,0,0,0,28,120v96a12,12,0,0,0,12,12h64a12,12,0,0,0,12-12V164h24v52a12,12,0,0,0,12,12h64a12,12,0,0,0,12-12V120A19.86,19.86,0,0,0,222.14,105.85ZM204,204H164V152a12,12,0,0,0-12-12H104a12,12,0,0,0-12,12v52H52V121.65l76-76,76,76Z",
    guide: "M224,44H32A12,12,0,0,0,20,56V192a20,20,0,0,0,20,20H216a20,20,0,0,0,20-20V56A12,12,0,0,0,224,44ZM44,116H76v24H44Zm56,0H212v24H100ZM212,68V92H44V68ZM44,164H76v24H44Zm56,24V164H212v24Z",
    settings: "M128,76a52,52,0,1,0,52,52A52.06,52.06,0,0,0,128,76Zm0,80a28,28,0,1,1,28-28A28,28,0,0,1,128,156Zm113.86-49.57A12,12,0,0,0,236,98.34L208.21,82.49l-.11-31.31a12,12,0,0,0-4.25-9.12,116,116,0,0,0-38-21.41,12,12,0,0,0-9.68.89L128,37.27,99.83,21.53a12,12,0,0,0-9.7-.9,116.06,116.06,0,0,0-38,21.47,12,12,0,0,0-4.24,9.1l-.14,31.34L20,98.35a12,12,0,0,0-5.85,8.11,110.7,110.7,0,0,0,0,43.11A12,12,0,0,0,20,157.66l27.82,15.85.11,31.31a12,12,0,0,0,4.25,9.12,116,116,0,0,0,38,21.41,12,12,0,0,0,9.68-.89L128,218.73l28.14,15.74a12,12,0,0,0,9.7.9,116.06,116.06,0,0,0,38-21.47,12,12,0,0,0,4.24-9.1l.14-31.34,27.81-15.81a12,12,0,0,0,5.85-8.11A110.7,110.7,0,0,0,241.86,106.43Zm-22.63,33.18-26.88,15.28a11.94,11.94,0,0,0-4.55,4.59c-.54,1-1.11,1.93-1.7,2.88a12,12,0,0,0-1.83,6.31L184.13,199a91.83,91.83,0,0,1-21.07,11.87l-27.15-15.19a12,12,0,0,0-5.86-1.53h-.29c-1.14,0-2.3,0-3.44,0a12.08,12.08,0,0,0-6.14,1.51L93,210.82A92.27,92.27,0,0,1,71.88,199l-.11-30.24a12,12,0,0,0-1.83-6.32c-.58-.94-1.16-1.91-1.7-2.88A11.92,11.92,0,0,0,63.7,155L36.8,139.63a86.53,86.53,0,0,1,0-23.24l26.88-15.28a12,12,0,0,0,4.55-4.58c.54-1,1.11-1.94,1.7-2.89a12,12,0,0,0,1.83-6.31L71.87,57A91.83,91.83,0,0,1,92.94,45.17l27.15,15.19a11.92,11.92,0,0,0,6.15,1.52c1.14,0,2.3,0,3.44,0a12.08,12.08,0,0,0,6.14-1.51L163,45.18A92.27,92.27,0,0,1,184.12,57l.11,30.24a12,12,0,0,0,1.83,6.32c.58.94,1.16,1.91,1.7,2.88A11.92,11.92,0,0,0,192.3,101l26.9,15.33A86.53,86.53,0,0,1,219.23,139.61Z",
    signout: "M124,216a12,12,0,0,1-12,12H48a12,12,0,0,1-12-12V40A12,12,0,0,1,48,28h64a12,12,0,0,1,0,24H60V204h52A12,12,0,0,1,124,216Zm108.49-96.49-40-40a12,12,0,0,0-17,17L195,116H112a12,12,0,0,0,0,24h83l-19.52,19.51a12,12,0,0,0,17,17l40-40A12,12,0,0,0,232.49,119.51Z",
    play: "M234.49,111.07,90.41,22.94A20,20,0,0,0,60,39.87V216.13a20,20,0,0,0,30.41,16.93l144.08-88.13a19.82,19.82,0,0,0,0-33.86ZM84,208.85V47.15L216.16,128Z",
    list: "M76,64A12,12,0,0,1,88,52H216a12,12,0,0,1,0,24H88A12,12,0,0,1,76,64Zm140,52H88a12,12,0,0,0,0,24H216a12,12,0,0,0,0-24Zm0,64H88a12,12,0,0,0,0,24H216a12,12,0,0,0,0-24ZM44,112a16,16,0,1,0,16,16A16,16,0,0,0,44,112Zm0-64A16,16,0,1,0,60,64,16,16,0,0,0,44,48Zm0,128a16,16,0,1,0,16,16A16,16,0,0,0,44,176Z",
    check: "M176.49,95.51a12,12,0,0,1,0,17l-56,56a12,12,0,0,1-17,0l-24-24a12,12,0,1,1,17-17L112,143l47.51-47.52A12,12,0,0,1,176.49,95.51ZM236,128A108,108,0,1,1,128,20,108.12,108.12,0,0,1,236,128Zm-24,0a84,84,0,1,0-84,84A84.09,84.09,0,0,0,212,128Z",
    warn: "M128,20A108,108,0,1,0,236,128,108.12,108.12,0,0,0,128,20Zm0,192a84,84,0,1,1,84-84A84.09,84.09,0,0,1,128,212Zm-12-80V80a12,12,0,0,1,24,0v52a12,12,0,0,1-24,0Zm28,40a16,16,0,1,1-16-16A16,16,0,0,1,144,172Z",
    download: "M228,144v64a12,12,0,0,1-12,12H40a12,12,0,0,1-12-12V144a12,12,0,0,1,24,0v52H204V144a12,12,0,0,1,24,0Zm-108.49,8.49a12,12,0,0,0,17,0l40-40a12,12,0,0,0-17-17L140,115V32a12,12,0,0,0-24,0v83L96.49,95.51a12,12,0,0,0-17,17Z"
  };
  // Brand/App icon (watchy/brand/app-icon.svg).
  var BRAND = [   // [path, fill or stroke colour, stroke width]
    ["M194.56 0H61.44C27.5076 0 0 27.5076 0 61.44V194.56C0 228.492 27.5076 256 61.44 256H194.56C228.492 256 256 228.492 256 194.56V61.44C256 27.5076 228.492 0 194.56 0Z", "#0A0F16"],
    ["M64 20.48H192C216.035 20.48 235.52 39.9645 235.52 64V192C235.52 216.035 216.035 235.52 192 235.52H64C39.9646 235.52 20.48 216.035 20.48 192V64C20.48 39.9645 39.9646 20.48 64 20.48Z", "#5AB4FF", "15.36"],
    ["M194.554 81.209V128.98C194.554 136.614 193.361 143.294 190.976 149.019C188.59 154.744 185.34 159.516 181.225 163.333C177.11 167.149 172.339 170.012 166.911 171.921C161.484 173.829 155.669 174.783 149.467 174.783H106.347C100.145 174.783 94.3301 173.829 88.9029 171.921C83.4757 170.012 78.7344 167.149 74.6789 163.333C70.6234 159.516 67.4029 154.744 65.0173 149.019C62.6318 143.294 61.439 136.614 61.439 128.98V81.209H81.6567V130.769C81.6567 135.063 82.3128 138.851 83.6248 142.131C84.9369 145.411 86.6963 148.124 88.9029 150.271C91.1096 152.419 93.7337 154.029 96.7753 155.102C99.817 156.176 103.008 156.713 106.347 156.713H117.798V81.209H138.195V156.713H149.467C152.926 156.713 156.146 156.176 159.128 155.102C162.11 154.029 164.735 152.419 167.001 150.271C169.267 148.124 171.026 145.411 172.279 142.131C173.531 138.851 174.158 135.063 174.158 130.769V81.209H194.554Z", "#5AB4FF"]
  ];
  function icon(name, size) {
    var s = document.createElementNS(SVGNS, "svg");
    s.setAttribute("viewBox", "0 0 256 256");
    s.setAttribute("width", size); s.setAttribute("height", size);
    s.setAttribute("fill", "currentColor"); s.setAttribute("class", "ic");
    var p = document.createElementNS(SVGNS, "path");
    p.setAttribute("d", ICONS[name] || AV_ICONS[name]);
    s.appendChild(p);
    return s;
  }
  // Brand/App icon (the "w" mark), drawn from its three paths.
  function brandMark(size) {
    var s = document.createElementNS(SVGNS, "svg");
    s.setAttribute("viewBox", "0 0 256 256");
    s.setAttribute("width", size); s.setAttribute("height", size);
    s.setAttribute("class", "brand");
    for (var i = 0; i < BRAND.length; i++) {
      var p = document.createElementNS(SVGNS, "path");
      p.setAttribute("d", BRAND[i][0]);
      if (BRAND[i][2]) { p.setAttribute("fill", "none"); p.setAttribute("stroke", BRAND[i][1]); p.setAttribute("stroke-width", BRAND[i][2]); }
      else p.setAttribute("fill", BRAND[i][1]);
      s.appendChild(p);
    }
    return s;
  }

  // ---------- DOM shell ----------
  // OTA updates replace only this file and the CSS, so the app builds every screen itself.
  // index.html (fresh installs) holds only the splash, the AVPlay object and the scripts;
  // an older index.html (top bar, #setup) is cleared out here.
  var SHELL = [
    '<div id="views">',
    ' <div id="home" class="view">',
    '  <div id="hero"><div id="hero-art"></div><div class="hero-scrim"></div><div class="hero-fade"></div>',
    '   <div id="hero-eyebrow"><span id="hero-badge" class="badge live">LIVE</span><span id="hero-over" class="over"></span></div>',
    '   <div id="hero-title"></div><div id="hero-meta"></div><div id="hero-desc"></div>',
    '   <div id="hero-btns"><div id="h-watch" class="btn pri f" data-key="h-watch"><i data-ic="play" data-sz="32"></i><span>Watch</span></div>',
    '<div id="h-bcast" class="btn sec f" data-key="h-bcast"><i data-ic="list" data-sz="28"></i><span>Broadcasts</span></div></div>',
    '  </div>',
    '  <div id="rows"></div>',
    '  <div id="home-msg" class="msg hidden"><div class="msg-t"></div><div class="msg-s"></div><div id="home-act" class="btn pri f" data-key="home-act"></div></div>',
    '  <div id="home-load" class="spinner hidden"></div>',
    ' </div>',
    ' <div id="guide" class="view hidden">',
    '  <div id="g-detail"><div id="g-title"></div><div id="g-meta"></div></div>',
    '  <div id="g-head"><div class="g-label-head">CHANNEL</div><div id="g-times"></div></div>',
    '  <div id="g-body"><div id="g-rows"></div></div>',
    '  <div class="empty msg" id="guide-empty"></div>',
    ' </div>',
    ' <div id="settings" class="view hidden">',
    '  <div id="s-body"><div class="s-sec">ACCOUNT</div>',
    '   <div id="s-me"><div id="s-av" class="av"></div><div id="s-who"><div id="s-name"></div><div id="s-user"></div></div></div>',
    '   <div id="s-prefs"></div><div id="s-change"></div>',
    '   <div class="s-sec s-sec2">PLAYBACK</div><div class="s-title">Stream format</div>',
    '   <div id="s-formats"><div class="opt f" id="fmt-auto" data-key="fmt-auto">Auto</div><div class="opt f" id="fmt-fmp4" data-key="fmt-fmp4">fMP4</div><div class="opt f" id="fmt-ts" data-key="fmt-ts">MPEG-TS</div></div>',
    '   <div id="s-hint"></div><div id="s-device"></div></div>',
    ' </div>',
    ' <div id="clock" class="hidden"></div>',
    '</div>',
    '<div id="rail-scrim" class="hidden"></div>',
    '<div id="rail">',
    ' <div id="rail-brand"><b data-brand="48"></b><span class="wordmark">watchy</span></div>',
    ' <div id="nav-home" class="nav f" data-key="nav-home"><i data-ic="home" data-sz="28"></i><span>Home</span></div>',
    ' <div id="nav-guide" class="nav f" data-key="nav-guide"><i data-ic="guide" data-sz="28"></i><span>Guide</span></div>',
    ' <div id="nav-settings" class="nav f" data-key="nav-settings"><i data-ic="settings" data-sz="28"></i><span>Settings</span></div>',
    ' <div id="rail-me"><div id="rail-av" class="av"></div><span id="rail-name"></span></div>',
    ' <div id="nav-signout" class="nav f" data-key="nav-signout"><i data-ic="signout" data-sz="28"></i><span>Sign out</span></div>',
    '</div>',
    '<div id="signin" class="hidden">',
    ' <div id="si-code" class="s-load">',
    '  <div class="wordmark si-word">watchy</div>',
    '  <div class="si-h">Sign in to Watchy</div>',
    '  <div id="si-panel" class="f" data-key="si-panel">',
    '   <div class="si-left"><div id="si-qr"></div><div class="si-cap">Scan with your phone\'s camera</div><div class="si-cap2">Opens the Watchy app or <span id="si-host"></span></div></div>',
    '   <div class="si-div"></div>',
    '   <div class="si-right"><div class="si-l">Or go to</div><div id="si-uri"></div><div class="si-l">and enter this code</div>',
    '    <div id="si-code-box"><span id="si-ucode"></span></div>',
    '    <div id="si-wait"><span class="dot"></span>Waiting for approval…</div><div id="si-exp"></div>',
    '    <div id="si-msg"><div id="si-msg-t"></div><div id="si-msg-s"></div></div></div>',
    '   <div id="si-ok"><i data-ic="check" data-sz="64"></i><div class="t">Approved on your phone</div><div class="s">Signing in…</div></div>',
    '  </div>',
    '  <div id="si-new" class="btn sec f" data-key="si-new">Get a new code</div>',
    '  <div id="si-usepw" class="btn sec f" data-key="si-usepw">Use username and password</div>',
    ' </div>',
    ' <div id="si-pass" class="hidden">',
    '  <div class="si-back">‹ Back   Use a code instead</div>',
    '  <div class="pw-panel"><div class="wordmark pw-word">watchy</div><div class="si-h2">Sign in with password</div>',
    '   <input id="user" class="field f" data-key="user" type="text" autocomplete="off" spellcheck="false" placeholder="Username">',
    '   <input id="key" class="field f" data-key="key" type="password" autocomplete="off" placeholder="Password">',
    '   <div id="pw-err" class="hidden"><i data-ic="warn" data-sz="28"></i><span id="pw-err-t"></span></div>',
    '   <div id="pw-go" class="btn pri f" data-key="pw-go">Sign in</div></div>',
    ' </div>',
    '</div>',
    '<div id="picker" class="hidden"><div class="scrim"></div><div id="pk-wrap"><div id="pk-panel"><div class="pk-title">Choose a broadcast</div><div id="pk-sub"></div>',
    '<div id="pk-vp"><div id="pk-list"></div></div></div><div id="pk-hint">Back to close</div></div></div>',
    '<div id="dialog" class="hidden"><div class="scrim"></div><div id="dlg-panel"><div id="dlg-title"></div><div id="dlg-body"></div>',
    '<div id="dlg-a" class="btn f" data-key="dlg-a"></div><div id="dlg-b" class="btn f" data-key="dlg-b"></div></div></div>'
  ].join("");
  var PLAYER = '<div id="osd"><span class="badge live">LIVE</span><div id="osd-title"></div><div id="osd-sub"></div></div><div id="spinner" class="spinner"></div>';

  function fillIcons(root) {
    var list = root.querySelectorAll("[data-ic]"), i;
    for (i = 0; i < list.length; i++) list[i].parentNode.replaceChild(icon(list[i].getAttribute("data-ic"), +list[i].getAttribute("data-sz") || 28), list[i]);
    list = root.querySelectorAll("[data-brand]");
    for (i = 0; i < list.length; i++) list[i].parentNode.replaceChild(brandMark(+list[i].getAttribute("data-brand")), list[i]);
  }

  function buildShell() {
    if ($("ui")) return;
    var old = ["app", "setup", "player"], i;
    for (i = 0; i < old.length; i++) { var o = $(old[i]); if (o) o.parentNode.removeChild(o); }
    if (!$("av")) {
      var obj = document.createElement("object");
      obj.id = "av"; obj.setAttribute("type", "application/avplayer");
      document.body.insertBefore(obj, document.body.firstChild);
    }
    var ui = el("div"); ui.id = "ui"; ui.innerHTML = SHELL;
    var pl = el("div", "hidden"); pl.id = "player"; pl.innerHTML = PLAYER;
    document.body.appendChild(ui);
    document.body.appendChild(pl);
    fillIcons(ui);
  }
  buildShell();

  // ---------- network ----------
  // cb(status, json). status 0 = network error or timeout.
  function xhr(method, url, body, bearer, cb) {
    var x = new XMLHttpRequest(), done = false;
    function fin(st) {
      if (done) return;
      done = true;
      var j = null;
      try { j = JSON.parse(x.responseText); } catch (e) {}
      cb(st, j);
    }
    try {
      x.open(method, url, true);
      x.timeout = 20000;
      if (body != null) x.setRequestHeader("Content-Type", "application/json");
      if (bearer) x.setRequestHeader("Authorization", "Bearer " + bearer);
      x.onreadystatechange = function () { if (x.readyState === 4) fin(x.status); };
      x.ontimeout = function () { fin(0); };
      x.send(body != null ? JSON.stringify(body) : null);
    } catch (e) { fin(0); }
  }

  function deviceInfo() {
    var model = "";
    try { model = trim(webapis.productinfo.getRealModel()); } catch (e) {}
    return { kind: "tv", name: "Samsung TV" + (model ? " " + model : ""), platform: "tizen", version: window.WATCHY_RUNNING || CFG.version || "0.0.0" };
  }

  // ---------- session (sign-in v2: device token; v1 password kept only for old servers) ----------
  // localStorage: watchy.token, .base, .secret, .user, .playlist, .guide (feeds), .pass (v1 fallback only)
  function token() { return load("watchy.token") || ""; }
  function secret() { return load("watchy.secret") || ""; }
  function base() { return (load("watchy.base") || "").replace(/\/+$/, ""); }
  function signedIn() { return !!(secret() && base() && (token() || load("watchy.pass"))); }
  function signOutLocal() {
    var ks = ["token", "secret", "base", "pass", "playlist", "guide"];
    for (var i = 0; i < ks.length; i++) store("watchy." + ks[i], null);
    meReset();
  }
  // Any 200 app success body: {token?, base, secret, username, feeds?}. Never stores a password.
  function saveSession(j) {
    if (j.token) { store("watchy.token", j.token); store("watchy.pass", null); }
    if (j.secret) store("watchy.secret", String(j.secret).replace(/^\/+|\/+$/g, ""));
    if (j.base) store("watchy.base", j.base);
    if (j.username) store("watchy.user", j.username);
    var f = j.feeds || {};
    store("watchy.playlist", f.playlist || null);
    store("watchy.guide", f.guide || null);
    if (mode === "app" && rc) rcStart();   // a v1 install that just got a token starts the remote
  }

  // v1: POST {AUTH_URL} {username,password} -> {base,secret}. Unchanged old path. cb(err, isAuthError)
  function loginV1(user, pass, cb) {
    xhr("POST", AUTH_URL, { username: user, password: pass }, null, function (st, j) {
      if (st === 200 && j && j.secret) {
        store("watchy.user", user); store("watchy.pass", pass);
        store("watchy.secret", String(j.secret).replace(/^\/+|\/+$/g, ""));
        store("watchy.base", j.base || load("watchy.base") || AUTH_URL.split("/auth/")[0]);
        store("watchy.playlist", null); store("watchy.guide", null);
        cb(null);
      } else if (st === 401) cb((j && j.error) || "Wrong username or password", true);
      else cb(st ? ((j && j.error) || "Sign-in failed (" + st + ")") : "Can't reach Watchy");
    });
  }

  // v2 password sign-in with device. Falls back to v1 when the v2 route isn't deployed.
  function loginPassword(user, pass, cb) {
    xhr("POST", ORIGIN + "/api/password", { username: user, password: pass, device: deviceInfo() }, null, function (st, j) {
      if (st === 200 && j && j.token && j.secret) { store("watchy.user", user); saveSession(j); cb(null); }
      else if (st === 401) cb((j && j.error) || "Wrong username or password", true);
      else if (st === 0 || st === 404 || st === 405 || st === 200) loginV1(user, pass, cb);
      else cb((j && j.error) || "Sign-in failed (" + st + ")");
    });
  }

  // Launch check and re-auth on 401/403/404. cb(err, isAuthError); a network error or 5xx keeps the saved key.
  function refreshSession(cb) {
    var t = token();
    if (t) {
      xhr("POST", ORIGIN + "/api/refresh", { device: deviceInfo() }, t, function (st, j) {
        if (st === 200 && j && j.secret) { saveSession(j); cb(null); }
        else if (st === 401) cb("Signed out", true);
        else cb(st ? "Sign-in server error " + st : "Can't reach Watchy");
      });
      return;
    }
    var p = load("watchy.pass"), u = load("watchy.user") || "";
    if (!p) { cb("Signed out", true); return; }
    // In-place upgrade from v1: swap the saved password for a device token once (loginPassword
    // deletes the password on success, and falls back to the old v1 call if v2 isn't there).
    loginPassword(u, p, cb);
  }

  function feedUrl(name) {
    return load("watchy." + name) || (base() + "/" + secret() + "/" + (name === "playlist" ? "playlist.m3u" : "guide.xml"));
  }
  // name: "playlist" | "guide". 401/403/404 -> refresh the session once and retry.
  function get(name, cb, retried) {
    var x = new XMLHttpRequest(), done = false;
    if (!secret() || !base()) { cb("Access key not accepted"); return; }
    var u = feedUrl(name);
    x.open("GET", u + (u.indexOf("?") >= 0 ? "&" : "?") + "t=" + Date.now(), true);
    x.timeout = 20000;
    x.onreadystatechange = function () {
      if (x.readyState !== 4 || done) return;
      done = true;
      if (x.status >= 200 && x.status < 300) cb(null, x.responseText);
      else if (x.status === 401 || x.status === 403 || x.status === 404) {
        if (retried) { cb("Access key not accepted (" + x.status + ")"); return; }
        refreshSession(function (err, auth) { if (err) cb(auth ? "AUTH:" + err : err); else get(name, cb, true); });
      }
      else cb(x.status ? "Stream server error " + x.status : "Can't reach the stream server");
    };
    x.ontimeout = function () { if (!done) { done = true; cb("Can't reach the stream server"); } };
    x.send();
  }

  // ---------- stream format: MPEG-TS or fMP4 HLS ----------
  //   MPEG-TS: {base}/{secret}/ch_xxx/index.m3u8   (what playlist.m3u lists)
  //   fMP4:    {base}/{secret}/fmp4/ch_xxx/index.m3u8
  var FORMATS = { auto: "Auto", fmp4: "fMP4", ts: "MPEG-TS" };
  var HINTS = {
    auto: "Picks the best format for this TV and switches if a channel won't start.",
    fmp4: "Fragmented MP4 HLS. Plays channels with more than one audio track.",
    ts: "Classic HLS. Channels with more than one audio track won't play."
  };
  var DEBUG = CFG.version === "0.0.0" || load("watchy.debug") === "1";
  function dbg(m) { if (DEBUG) { try { console.log("watchy: " + m); } catch (e) {} } }

  function formatSetting() { var v = load("watchy.format"); return FORMATS[v] ? v : "auto"; }

  // Tizen platform version: 2.4 (2016), 3.0 (2017), 4.0 (2018), 5.0 (2019), ... 0 = unknown.
  var tizenVer = (function () {
    var v = null;
    try { v = tizen.systeminfo.getCapability("http://tizen.org/feature/platform.version"); } catch (e) {}
    var n = parseFloat(v);
    if (!isNaN(n)) return n;
    var m = (navigator.userAgent || "").match(/Tizen\s*(\d+(?:\.\d+)?)/i);
    return m ? parseFloat(m[1]) : 0;
  })();

  // Auto's first choice, the one table to change. AVPlay on Tizen 4.0+ (2018+ TVs) plays
  // fMP4 HLS with EXT-X-MAP and multiple audio renditions; older or unknown: MPEG-TS.
  // (Android: android/.../Streams.kt, desktop: mac/lib/streams.dart.)
  function preferredFormat(ver) { return ver >= 4 ? "fmp4" : "ts"; }

  var working = {}; // channel slug -> format that worked this session (Auto only)

  function chooseFormat(slug) {
    var s = formatSetting();
    if (s !== "auto") return [s, "setting"];
    if (working[slug]) return [working[slug], "worked earlier this session"];
    return [preferredFormat(tizenVer), "platform default (Tizen " + (tizenVer || "unknown") + ")"];
  }

  // Only {base}/{secret}/ch_xxx/... URLs are rewritten.
  function streamUrl(tsUrl, fmt, key) {
    if (fmt !== "fmp4" || !key) return tsUrl;
    var m = tsUrl.match(/^([a-zA-Z][\w+.-]*:\/\/[^\/?#]*)(\/[^?#]*)(.*)$/);
    if (!m) return tsUrl;
    var prefix = "/" + key + "/", path = m[2];
    if (path.indexOf(prefix) !== 0 || !/^ch_[0-9a-f]+\//.test(path.slice(prefix.length))) return tsUrl;
    return m[1] + prefix + "fmp4/" + path.slice(prefix.length) + m[3];
  }
  function channelKey(url) { var m = url.match(/\/(ch_[0-9a-f]+)\//); return m ? m[1] : url.split("/").pop(); }

  // ---------- parsing (same rules as the website) ----------
  function parseM3U(text) {
    var out = [], lines = text.split(/\r?\n/), i, j, m;
    for (i = 0; i < lines.length; i++) {
      var line = trim(lines[i]);
      if (line.indexOf("#EXTINF:") !== 0) continue;
      var attrs = {}, re = /([\w-]+)="([^"]*)"/g;
      while ((m = re.exec(line))) attrs[m[1]] = m[2];
      var title = trim(line.replace(/"[^"]*"/g, '""').split(",").slice(1).join(","));
      var url = "";
      for (j = i + 1; j < lines.length; j++) {
        var l = trim(lines[j]);
        if (!l) continue;
        if (l.charAt(0) !== "#") url = l;
        break;
      }
      var id = attrs["tvg-id"];
      if (!url || !id) continue;
      var name = attrs["tvg-name"] || title || id;
      var k = name.indexOf(SEP);
      var game = k === -1 ? name : name.slice(0, k);
      var teams = game.match(/^(\S+)\s+@\s+(\S+)$/);
      out.push({ id: id, name: name, game: game, provider: k === -1 ? "Main feed" : name.slice(k + SEP.length),
        away: teams ? teams[1] : null, home: teams ? teams[2] : null, url: url });
    }
    return out;
  }

  function parseTime(v) {
    var m = trim(v).match(/^(\d{4})(\d{2})(\d{2})(\d{2})(\d{2})(\d{2})?\s*([+-]\d{4})?$/);
    if (!m) return NaN;
    var tz = m[7] || "+0000";
    var off = (tz.charAt(0) === "-" ? -1 : 1) * (+tz.slice(1, 3) * 60 + +tz.slice(3, 5));
    return Date.UTC(+m[1], +m[2] - 1, +m[3], +m[4], +m[5], +(m[6] || 0)) - off * 60000;
  }

  function parseXmltv(xml) {
    var out = [], re = /<programme\s+([^>]*)>([\s\S]*?)<\/programme>/g, m, a;
    function tag(block, name) {
      var r = block.match(new RegExp("<" + name + "[^>]*>([\\s\\S]*?)</" + name + ">"));
      if (!r) return null;
      return trim(r[1].replace(/\s+/g, " ")).replace(/&lt;/g, "<").replace(/&gt;/g, ">").replace(/&quot;/g, '"').replace(/&apos;/g, "'").replace(/&amp;/g, "&");
    }
    while ((m = re.exec(xml))) {
      var attrs = {}, ar = /([\w-]+)="([^"]*)"/g;
      while ((a = ar.exec(m[1]))) attrs[a[1]] = a[2];
      var s = parseTime(attrs.start || ""), e = parseTime(attrs.stop || ""), t = tag(m[2], "title");
      if (!attrs.channel || !t || isNaN(s) || isNaN(e)) continue;
      var soon = /\(starting soon\)\s*$/i.test(t);
      if (soon) t = t.replace(/\s*\(starting soon\)\s*$/i, "");
      out.push({ c: attrs.channel, s: s, e: e, t: t, d: tag(m[2], "desc"), soon: soon });
    }
    return out;
  }

  // ---------- assets ----------
  function isTeam(c) { return !!c && TEAMS.indexOf(c) >= 0; }
  function matchupImg(away, home) {
    if (!isTeam(away) || !isTeam(home) || away === home) return null;
    var k = away + "_vs_" + home;
    return MISSING.indexOf(k) >= 0 ? null : "matchups/" + k + "." + (CFG.img === "jpg" ? "jpg" : "webp");
  }
  var RULES = [
    [/^main feed$/i, "watchy.svg"], [/^espn\s*\+/i, "espn-plus"], [/^espn/i, "espn"],
    [/^(sportsnet|sn)(?=$|[\s+\d]|one|west|east|ontario|pacific)/i, "sportsnet-all"],
    [/^tsn/i, "tsn"], [/^rds/i, "rds"], [/^tva/i, "tva-sports"], [/^bein/i, "bein-sports"], [/^viaplay/i, "viaplay"],
    [/^v\s*sport/i, "v-sport"], [/^nova\s*sport/i, "nova-sport"], [/^chsn/i, "chsn"], [/^nhl\s*(n$|n\b|network)/i, "nhl-network"],
    [/^max\s*sport/i, "max-sport"], [/^premier\s*sports?/i, "premier-sports"], [/^sport\s*tv/i, "sport-tv"],
    [/^(sport\s*5|5\s*stars?|sport\s*five)/i, "sport-five-stars"]
  ];
  function providerLogo(p) {
    p = trim(p);
    for (var i = 0; i < RULES.length; i++) if (RULES[i][0].test(p)) {
      var k = RULES[i][1];
      return "providers/" + (k.indexOf(".") >= 0 ? k : k + (CFG.img === "jpg" ? ".png" : ".webp"));
    }
    return null;
  }
  function initials(label) {
    var w = trim(label).split(/\s+/), s = "";
    for (var i = 0; i < w.length && s.length < 2; i++) if (w[i]) s += w[i].charAt(0).toUpperCase();
    return s || "?";
  }
  function avatar(provider) {
    var a = el("div", "av"), src = providerLogo(provider);
    if (src) {
      var img = el("img");
      img.onerror = function () { a.innerHTML = ""; a.appendChild(document.createTextNode(initials(provider))); };
      img.src = src;
      a.appendChild(img);
    } else a.appendChild(document.createTextNode(initials(provider)));
    return a;
  }

  // Matchup art as a cover background; fallback team-logo pair (or the wordmark).
  function setArt(box, g) {
    var src = matchupImg(g.away, g.home), tok = {};
    box.artTok = tok;
    box.innerHTML = "";
    box.style.backgroundImage = "";
    function pair() {
      if (box.artTok !== tok) return;
      box.innerHTML = "";
      var p = el("div", "pair");
      if (isTeam(g.away) && isTeam(g.home)) {
        var a = el("img"); a.src = "teams/" + g.away + ".svg"; p.appendChild(a);
        p.appendChild(el("span", null, "vs"));
        var b = el("img"); b.src = "teams/" + g.home + ".svg"; p.appendChild(b);
      } else { p.className = "pair wordmark"; p.appendChild(document.createTextNode("watchy")); }
      box.appendChild(p);
    }
    if (!src) { pair(); return; }
    var im = new Image();
    im.onload = function () { if (box.artTok === tok) box.style.backgroundImage = "url(" + src + ")"; };
    im.onerror = pair;
    im.src = src;
  }

  // ---------- games ----------
  function role(c) {
    var p = c.provider.toLowerCase();
    if (/\bhome\b/.test(p) || (c.home && p.indexOf(c.home.toLowerCase()) >= 0)) return 0;
    if (/\baway\b/.test(p) || (c.away && p.indexOf(c.away.toLowerCase()) >= 0)) return 1;
    return 2;
  }
  function buildGames(channels, programmes) {
    var now = Date.now(), order = [], by = {}, ids = {}, prog = {}, i;
    for (i = 0; i < channels.length; i++) {
      var c = channels[i];
      ids[c.id] = c;
      if (!by[c.game]) { by[c.game] = []; order.push(c.game); }
      by[c.game].push(c);
    }
    for (i = 0; i < programmes.length; i++) {
      var p = programmes[i];
      if (p.e < now || p.soon || !ids[p.c]) continue;
      var g = ids[p.c].game;
      if (!prog[g] || p.s < prog[g].s) prog[g] = p;
    }
    var games = [];
    for (i = 0; i < order.length; i++) {
      var feeds = by[order[i]].slice(), pr = prog[order[i]];
      feeds.sort(function (a, b) { return role(a) - role(b); });
      games.push({ title: order[i], feeds: feeds, start: pr ? pr.s : null, end: pr ? pr.e : null,
        live: !pr || now >= pr.s, desc: pr ? pr.d : null, away: feeds[0].away, home: feeds[0].home, idx: i });
    }
    games.sort(function (a, b) {
      if (a.live !== b.live) return a.live ? -1 : 1;
      return ((a.start || 0) - (b.start || 0)) || (a.idx - b.idx);
    });
    return games;
  }

  // Shared naming rule: Home (hero, cards, picker) uses three-letter codes, "EDM @ SEA".
  function heroTitle(g) {
    return TEAM_NAMES[g.away] && TEAM_NAMES[g.home] && g.away !== g.home ? g.away + " @ " + g.home : g.title;
  }
  function matchupText(g) { return g.away && g.home ? g.away + " @ " + g.home : g.title; }
  // The programme on air, when its title says more than the matchup (a period, a show name).
  function progTitle(g) {
    var now = Date.now(), ids = {}, i;
    for (i = 0; i < g.feeds.length; i++) ids[g.feeds[i].id] = 1;
    for (i = 0; i < programmes.length; i++) {
      var p = programmes[i];
      if (!ids[p.c] || p.soon || p.s > now || p.e <= now) continue;
      var t = trim(p.t.split(SEP)[0]);
      // Skip titles that only repeat the matchup ("Flames at Oilers", "CGY @ EDM").
      return t && t !== g.title && !/\s(at|@|vs\.?|v)\s/i.test(t) ? t : "";
    }
    return "";
  }
  function heroMeta(g) {
    var n = g.feeds.length, bc = n + (n === 1 ? " broadcast" : " broadcasts");
    if (g.live) return (progTitle(g) || (g.start ? "Started at " + fmtTime(g.start) : "Live now")) + SEP + bc;
    return (g.start ? "Starts at " + fmtTime(g.start) + SEP : "") + bc;
  }
  function badge(g) { return el("span", "badge " + (g.live ? "live" : "soon"), g.live ? "LIVE" : "SOON"); }

  // ---------- focus engine ----------
  var focused = null;
  var mode = "splash";            // splash | signin | app
  var tab = "home", railOpen = false, pickerOpen = false, dlg = null, passView = false;

  function focusRoot() {
    if (dlg) return $("dlg-panel");
    if (pickerOpen) return $("pk-list");
    if (mode === "signin") return passView ? $("si-pass") : $("si-code");
    if (mode !== "app") return null;
    if (railOpen) return $("rail");
    return $(tab);
  }
  function focusables() {
    var root = focusRoot(), out = [];
    if (!root) return out;
    var all = root.querySelectorAll(".f");
    for (var i = 0; i < all.length; i++) if (all[i].offsetParent !== null) out.push(all[i]);
    return out;
  }
  function blurAll() {
    if (focused) { rmClass(focused, "focus"); if (focused.tagName === "INPUT") focused.blur(); }
    focused = null;
  }
  function setFocus(e) {
    if (!e) return;
    if (focused && focused !== e) { rmClass(focused, "focus"); if (focused.tagName === "INPUT") focused.blur(); }
    focused = e;
    addClass(e, "focus");
    if (e.onfocusin2) e.onfocusin2();
  }
  function rect(e) { return e.getBoundingClientRect(); }
  // Elements may take a direction themselves (.onmove returns true); otherwise geometric.
  // Left with nothing to the left opens the nav rail.
  function move(dir) {
    if (focused && focused.onmove && document.body.contains(focused) && focused.onmove(dir)) return;
    var list = focusables();
    if (!focused || !document.body.contains(focused) || list.indexOf(focused) < 0) {
      if (list.length) setFocus(list[0]); else if (dir === KEY.LEFT) openRail();
      return;
    }
    var r = rect(focused), cx = (r.left + r.right) / 2, cy = (r.top + r.bottom) / 2;
    var best = null, bestScore = Infinity;
    for (var i = 0; i < list.length; i++) {
      var o = list[i];
      if (o === focused) continue;
      var q = rect(o), ox = (q.left + q.right) / 2, oy = (q.top + q.bottom) / 2, main, cross;
      if (dir === KEY.LEFT) { if (q.right > r.left + 2) continue; main = r.left - q.right; cross = Math.abs(oy - cy); }
      else if (dir === KEY.RIGHT) { if (q.left < r.right - 2) continue; main = q.left - r.right; cross = Math.abs(oy - cy); }
      else if (dir === KEY.UP) { if (q.bottom > r.top + 2) continue; main = r.top - q.bottom; cross = overlapX(r, q) ? 0 : Math.abs(ox - cx); }
      else { if (q.top < r.bottom - 2) continue; main = q.top - r.bottom; cross = overlapX(r, q) ? 0 : Math.abs(ox - cx); }
      var score = main + cross * 2;
      if (score < bestScore) { bestScore = score; best = o; }
    }
    if (best) setFocus(best);
    else if (dir === KEY.LEFT) openRail();
  }
  function overlapX(a, b) {
    // Prefer the item under the "now" area for guide rows: overlap with focused cell.
    return b.left < a.right && b.right > a.left;
  }

  // ---------- state ----------
  var channels = [], programmes = [], previews = [], loaded = false, error = null, lastSig = "", keyAtLoad = "";

  function refresh(first) {
    get("playlist", function (err, text) {
      if (mode !== "app") return;
      if (err) {
        if (err.indexOf("AUTH:") === 0) { stop(); signOutLocal(); showSignin(); return; }
        error = err; loaded = true; render(true); return;
      }
      channels = parseM3U(text); error = null; keyAtLoad = secret();
      get("guide", function (e2, xml) {
        if (mode !== "app") return;
        if (!e2) programmes = parseXmltv(xml);
        loaded = true;
        render(first);
        loadPreviews();
      });
    });
  }

  // ---------- game previews (key backend GET /api/previews, watchy/docs/game-previews.md) ----------
  // 401: signed out. Any other failure: no descriptions.
  function loadPreviews() {
    var t = token();
    if (!t) { previews = []; return; }
    xhr("GET", ORIGIN + "/api/previews", null, t, function (st, j) {
      if (mode !== "app") return;
      if (st === 401) { stop(); signOutLocal(); showSignin(); return; }
      previews = st === 200 ? parsePreviews(j) : [];
      render(false);
    });
  }
  // ---------- account sync (see the account block at the top) ----------
  function meAuthLost() { signOutLocal(); if (mode === "app") { stop(); showSignin(); } }
  function syncMe() {
    var t = token();
    if (!t) return;
    var g = ++me.gen, left = 2, changed = false;
    function done() { if (--left || g !== me.gen) return; if (changed) applyMe(); meImage(); }
    function one(path, norm, key, field) {
      xhr("GET", ORIGIN + path, null, t, function (st, j) {
        if (g !== me.gen) return;
        if (st === 401) { me.gen++; meAuthLost(); return; }
        if (st === 200 && j && typeof j === "object") {
          var v = norm(j), sv = JSON.stringify(v);
          if (sv !== JSON.stringify(me[field])) { me[field] = v; store(key, sv); changed = true; }
        }
        done();
      });
    }
    one("/api/me/profile", normProfile, "watchy.me.profile", "profile");
    one("/api/me/prefs", normPrefs, "watchy.me.prefs", "prefs");
  }
  // Uploaded picture: fetched with the token (an <img> can't send it) and kept as a data URL by its
  // URL (which changes with the image, ?v=...). Failures leave the letter.
  function meImage() {
    var a = me.profile.avatar, t = token(), g = me.gen;
    if (a.kind !== "image" || !t || (me.img && me.img.url === a.url)) return;
    var x = new XMLHttpRequest();
    try {
      x.open("GET", ORIGIN + a.url, true);
      x.responseType = "arraybuffer";
      x.timeout = 20000;
      x.setRequestHeader("Authorization", "Bearer " + t);
    } catch (e) { return; }
    x.onreadystatechange = function () {
      if (x.readyState !== 4 || g !== me.gen || x.status !== 200 || !x.response) return;
      var type = (x.getResponseHeader("Content-Type") || "").split(";")[0];
      if (!/^image\/(png|jpeg|webp)$/.test(type)) return;
      var bytes = new Uint8Array(x.response), bin = "", i;
      for (i = 0; i < bytes.length; i += 8192) bin += String.fromCharCode.apply(null, bytes.subarray(i, Math.min(i + 8192, bytes.length)));
      var data = "data:" + type + ";base64," + btoa(bin);
      me.img = { url: a.url, data: data };
      if (data.length < 1000000) store("watchy.me.avatar", JSON.stringify(me.img));
      applyMe();
    };
    try { x.send(); } catch (e2) {}
  }
  function fillAvatar(box, size) {
    var a = me.profile.avatar, name = meName();
    box.innerHTML = "";
    box.style.background = AV_TONES[avatarToneIdx(meUser())];
    box.style.width = box.style.height = size + "px";
    function letter() {
      box.innerHTML = "";
      var l = el("span", "av-l", avatarLetter(name));
      l.style.fontSize = Math.round(size * 0.42) + "px";
      l.style.lineHeight = size + "px";
      box.appendChild(l);
    }
    if (a.kind === "image" && me.img && me.img.url === a.url) {
      var im = el("img");
      im.onerror = letter;
      im.src = me.img.data;
      box.appendChild(im);
    } else if (a.kind === "icon") box.appendChild(icon(a.icon, Math.round(size * 0.55)));
    else letter();
  }
  // Rail (avatar, name while open) and Settings -> Account.
  function renderMe() {
    var ra = $("rail-av"), sa = $("s-av");
    if (ra) fillAvatar(ra, 56);
    if ($("rail-name")) setText($("rail-name"), meName());
    if (sa) fillAvatar(sa, 96);
    if ($("s-name")) setText($("s-name"), meName());
    if ($("s-user")) { setText($("s-user"), meUser()); show($("s-user"), !!(me.profile.display_name && meUser())); }
    if ($("s-prefs")) setText($("s-prefs"), prefsSummary(me.prefs));
    if ($("s-change")) setText($("s-change"), "Change your name, picture and preferences in the Watchy app on your phone or at " +
      ORIGIN.replace(/^https?:\/\//, "") + "/settings.");
  }
  function applyMe() {
    renderMe();
    if (mode !== "app") return;
    tick();
    render(false);
  }

  // "2026-11-29T03:00:00.000Z" (millis optional) -> ms, or null.
  function parseIso(s) {
    var m = /^(\d{4})-(\d{2})-(\d{2})T(\d{2}):(\d{2}):(\d{2})(\.\d+)?Z$/.exec(trim(String(s || "")));
    if (!m) return null;
    return Date.UTC(+m[1], +m[2] - 1, +m[3], +m[4], +m[5], +m[6], m[7] ? Math.round(parseFloat(m[7]) * 1000) : 0);
  }
  function pvStr(v) { return typeof v === "string" && trim(v) ? trim(v) : null; }
  function parsePreviews(j) {
    var out = [], list = j && j.previews, i;
    if (!list || typeof list.length !== "number") return out;
    for (i = 0; i < list.length; i++) {
      var o = list[i] || {}, start = parseIso(o.start);
      var away = pvStr(o.away), home = pvStr(o.home), matchup = pvStr(o.matchup);
      if (!away || !home || !matchup || start === null) continue;
      out.push({ away: away, home: home, start: start, matchup: matchup, streaks: pvStr(o.team_streaks), notes: pvStr(o.player_notes) });
    }
    return out;
  }
  // Same away and home codes; the start closest to the game's (or now).
  function matchPreview(list, g, now) {
    if (!g || !g.away || !g.home) return null;
    var at = g.start || now || Date.now(), best = null, bd = 0, a = g.away.toUpperCase(), h = g.home.toUpperCase();
    for (var i = 0; i < list.length; i++) {
      var p = list[i];
      if (p.away.toUpperCase() !== a || p.home.toUpperCase() !== h) continue;
      var d = Math.abs(p.start - at);
      if (!best || d < bd) { best = p; bd = d; }
    }
    return best;
  }
  function previewLine1(p) { return p.matchup + SEP + fmtTime(p.start); }
  function previewBody(p) {
    var parts = [];
    if (p.streaks) parts.push(p.streaks);
    if (p.notes) parts.push(p.notes);
    return parts.join(" ");
  }

  function render(force) {
    var sig = JSON.stringify([channels, programmes, previews, error, loaded, Math.floor(Date.now() / SLOT), me.prefs]);
    if (!force && sig === lastSig) return;
    lastSig = sig;
    var keep = focused && focused.getAttribute("data-key");
    renderHome();
    renderGuide();
    if (mode !== "app" || dlg || pickerOpen || railOpen) return;
    if (keep) {
      var all = focusables();
      for (var i = 0; i < all.length; i++) if (all[i].getAttribute("data-key") === keep) { setFocus(all[i]); return; }
    }
    defaultFocus();
  }

  function emptyMsg(box, title, sub) {
    box.innerHTML = "";
    if (title === null) { box.appendChild(el("div", "spinner")); box.style.display = ""; return; }
    if (!title) { box.style.display = "none"; return; }
    box.style.display = "";
    box.appendChild(el("div", "msg-t", title));
    if (sub) box.appendChild(el("div", "msg-s", sub));
  }

  function defaultFocus() {
    if (tab === "home") homeDefault();
    else if (tab === "guide") { var c = $("g-rows").querySelector(".f"); if (c) setFocus(c); else blurAll(); }
    else setFocus($("fmt-" + formatSetting()));
  }

  // ---------- home ----------
  var ROW_H = 392, PITCH = 448;
  var games = [], featured = null, homeRows = [], rowScroll = {}, homeMode = "hero", homeRow = 0, heroKey = "";

  function renderHome() {
    var gs = favouriteFirst(buildGames(channels, programmes), function (g) { return [g.away, g.home]; }, me.prefs.favourite_teams), i, k;
    games = gs;
    var rowsEl = $("rows");
    rowsEl.innerHTML = "";
    homeRows = [];
    show($("home-load"), !loaded && !gs.length);
    if (!gs.length) {
      featured = null; homeMode = "hero";
      show($("hero"), false); show(rowsEl, false);
      if (!loaded) { show($("home-msg"), false); return; }
      if (error) homeMsg("Can't reach Watchy", "Check your internet connection. We'll keep trying.", "Try again", function () { refresh(true); });
      else homeMsg("No games today", "Check the Guide for upcoming games.", "Open Guide", function () { showTab("guide"); defaultFocus(); });
      return;
    }
    show($("home-msg"), false); show($("hero"), true); show(rowsEl, true);
    // First live game (a favourite's when there is one), else the next game.
    featured = gs[0];
    for (i = 0; i < gs.length; i++) if (gs[i].live) { featured = gs[i]; break; }
    show($("h-watch"), featured.live);

    var live = [], next = [], defs = [];
    for (i = 0; i < gs.length; i++) (gs[i].live ? live : next).push(gs[i]);
    if (live.length) defs.push({ id: "live", title: "Live now", games: live });
    if (next.length) defs.push({ id: "next", title: "Up next", games: next });
    // By-team rows: teams with 2+ games, favourite teams first, then in order of their first game, at most 6.
    var byTeam = {}, order = [];
    for (i = 0; i < gs.length; i++) {
      var t = [gs[i].away, gs[i].home];
      for (k = 0; k < 2; k++) {
        if (!isTeam(t[k]) || (k === 1 && t[1] === t[0])) continue;
        if (!byTeam[t[k]]) { byTeam[t[k]] = []; order.push(t[k]); }
        byTeam[t[k]].push(gs[i]);
      }
    }
    order = favouriteFirst(order, function (t) { return [t]; }, me.prefs.favourite_teams);
    for (i = 0, k = 0; i < order.length && k < 6; i++) if (byTeam[order[i]].length >= 2) {
      defs.push({ id: "team-" + order[i], title: TEAM_NAMES[order[i]] || order[i], games: byTeam[order[i]] });
      k++;
    }
    for (i = 0; i < defs.length; i++) homeRows.push(buildRow(defs[i], i));
    if (homeRow >= homeRows.length) homeRow = homeRows.length - 1;
    layoutHome();
    if (homeMode === "hero") fillHero(featured, false);
  }

  function homeMsg(title, sub, label, fn) {
    var m = $("home-msg");
    setText(m.querySelector(".msg-t"), title);
    setText(m.querySelector(".msg-s"), sub);
    setText($("home-act"), label);
    $("home-act").onenter = fn;
    show(m, true);
  }

  function buildRow(def, r) {
    var row = el("div", "row"), h = el("div", "rh"), strip = el("div", "strip"), cards = [], n = def.games.length;
    row.style.top = (r * ROW_H) + "px";
    h.appendChild(el("span", "rh-t", def.title));
    h.appendChild(el("span", "rh-n", n + (n === 1 ? " game" : " games")));
    for (var c = 0; c < n; c++) { var card = buildCard(def.games[c], r, c, def.id); strip.appendChild(card); cards.push(card); }
    row.appendChild(h);
    row.appendChild(strip);
    $("rows").appendChild(row);
    var s = rowScroll[def.id] || 0;
    rowScroll[def.id] = Math.max(0, Math.min(s, n - 1));
    tx(strip, "translateX(" + (-rowScroll[def.id] * PITCH) + "px)");
    return { id: def.id, el: row, strip: strip, cards: cards, games: def.games };
  }

  function buildCard(g, r, c, rowId) {
    var card = el("div", "card f"), art = el("div", "art");
    card.setAttribute("data-key", "card:" + rowId + ":" + g.title);
    card.style.left = (c * PITCH) + "px";
    card.appendChild(art);
    setArt(art, g);
    card.appendChild(el("div", "c-scrim"));
    card.appendChild(badge(g));
    card.appendChild(el("div", "c-m", matchupText(g)));
    card.appendChild(el("div", "c-t", g.start ? fmtTime(g.start) : (g.live ? "Live now" : "")));
    card.onenter = function () { play(pickFeed(g)); };
    card.onfocusin2 = function () { focusRowCard(r, c); };
    card.onmove = function (dir) { return cardMove(r, c, dir); };
    return card;
  }

  // The focused card's row sits under the 420 px backdrop; the row scrolls one pitch at a time
  // so the focus ring stays inside x <= 1824.
  function focusRowCard(r, c) {
    var R = homeRows[r];
    if (!R) return;
    var s = rowScroll[R.id] || 0;
    if (c < s) s = c;
    while (s < c && 152 + (c - s) * PITCH + 416 > 1800) s++;
    rowScroll[R.id] = s;
    tx(R.strip, "translateX(" + (-s * PITCH) + "px)");
    homeMode = "rows"; homeRow = r;
    layoutHome();
    fillHero(R.games[c], true);
  }

  function layoutHome() {
    tx($("rows"), "translateY(" + (homeMode === "rows" ? 284 - homeRow * ROW_H : 762) + "px)");
    for (var i = 0; i < homeRows.length; i++) homeRows[i].el.className = "row" + (homeMode === "rows" && i < homeRow ? " above" : "");
    heroClass();
  }
  var heroPv = false;   // the shown game has a description (#hero.pv moves the text up for it)
  function heroClass() {
    $("hero").className = (homeMode === "rows" ? "back" : "") + (heroPv ? (homeMode === "rows" ? " pv" : "pv") : "");
  }

  function fillHero(g, back) {
    var b = $("hero-badge");
    b.className = "badge " + (g.live ? "live" : "soon");
    setText(b, g.live ? "LIVE" : "SOON");
    setText($("hero-over"), back ? "NHL" : g.live ? "NHL" + SEP + "FEATURED" : "STARTING SOON");
    setText($("hero-title"), heroTitle(g));
    var p = matchPreview(previews, g, Date.now()), body = p ? previewBody(p) : "";
    setText($("hero-meta"), p ? previewLine1(p) : heroMeta(g));
    setText($("hero-desc"), body);
    if (heroPv !== !!body) { heroPv = !!body; heroClass(); }
    var k = g.title + "|" + g.away + "|" + g.home;
    if (k !== heroKey) { heroKey = k; setArt($("hero-art"), g); }
  }

  function heroDefault() {
    if (!featured) { homeDefault(); return; }
    homeMode = "hero";
    layoutHome();
    fillHero(featured, false);
    setFocus(featured.live ? $("h-watch") : $("h-bcast"));
  }
  function homeDefault() {
    if (featured) heroDefault();
    else if (!hasClass($("home-msg"), "hidden")) setFocus($("home-act"));
    else blurAll();
  }

  function focusRowCol(r, vis) {
    var R = homeRows[r];
    if (!R) return;
    setFocus(R.cards[Math.min(R.cards.length - 1, (rowScroll[R.id] || 0) + Math.max(0, vis))]);
  }
  function cardMove(r, c, dir) {
    var R = homeRows[r], vis = c - (rowScroll[R.id] || 0);
    if (dir === KEY.LEFT) { if (c > 0) setFocus(R.cards[c - 1]); else openRail(); }
    else if (dir === KEY.RIGHT) { if (c < R.cards.length - 1) setFocus(R.cards[c + 1]); }
    else if (dir === KEY.UP) { if (r > 0) focusRowCol(r - 1, vis); else heroDefault(); }
    else if (r < homeRows.length - 1) focusRowCol(r + 1, vis);
    return true;
  }

  function heroFocused() {
    if (homeMode !== "hero") { homeMode = "hero"; layoutHome(); }
    if (featured) fillHero(featured, false);
  }
  $("h-watch").onfocusin2 = heroFocused;
  $("h-bcast").onfocusin2 = heroFocused;
  $("h-watch").onenter = function () { if (featured) play(pickFeed(featured)); };
  $("h-bcast").onenter = function () { if (featured) openPicker(featured); };
  $("h-watch").onmove = function (d) {
    if (d === KEY.RIGHT) setFocus($("h-bcast"));
    else if (d === KEY.LEFT) openRail();
    else if (d === KEY.DOWN) focusRowCol(0, 0);
    return true;
  };
  $("h-bcast").onmove = function (d) {
    if (d === KEY.LEFT) { if (featured && featured.live) setFocus($("h-watch")); else openRail(); }
    else if (d === KEY.DOWN) focusRowCol(0, 0);
    return true;
  };

  // ---------- broadcast picker ----------
  var pkScroll = 0;
  // Stream tags: HOME or AWAY, plus a two-letter language code when the stream isn't in English
  // ("HOME", "AWAY", "FR", "HOME FR"). Twin of StreamTags.kt, watchy-web src/lib/streamTags.ts and
  // watchy-app mac/lib/stream_tags.dart: keep the rules in step. htv adds the feed in brackets when it
  // isn't the home feed ("ESPN+ (away feed)", "TVA Sports (french)"); national feeds get no HOME/AWAY.
  var LANGS = {
    "french": "FR", "francais": "FR", "fran\u00e7ais": "FR", "spanish": "ES", "espa\u00f1ol": "ES", "espanol": "ES",
    "german": "DE", "deutsch": "DE", "italian": "IT", "portuguese": "PT", "czech": "CS", "slovak": "SK", "polish": "PL",
    "russian": "RU", "ukrainian": "UK", "swedish": "SV", "finnish": "FI", "norwegian": "NO", "danish": "DA", "dutch": "NL",
    "hungarian": "HU", "latvian": "LV", "lithuanian": "LT", "estonian": "ET", "slovenian": "SL", "croatian": "HR",
    "serbian": "SR", "romanian": "RO", "bulgarian": "BG", "greek": "EL", "turkish": "TR", "hebrew": "HE", "arabic": "AR",
    "chinese": "ZH", "japanese": "JA", "korean": "KO", "belarusian": "BE", "kazakh": "KK"
  };
  var FEED_SUFFIX = /\s*\(([^()]*)\)\s*$/;
  // The feed htv put in brackets, lowercased ("away feed", "french"); "home" when a broadcaster has none.
  function feedOf(c) {
    var k = c.name.indexOf(SEP), part = k !== -1 ? c.name.slice(k + SEP.length) : (c.provider !== "Main feed" ? c.provider : "");
    if (!part) return "";
    var m = part.match(FEED_SUFFIX);
    return m ? trim(m[1]).toLowerCase() : "home";
  }
  function streamTags(c) {
    var f = feedOf(c), out = [];
    if (/^home\b/.test(f)) out.push("HOME"); else if (/^away\b/.test(f)) out.push("AWAY");
    if (LANGS.hasOwnProperty(f)) out.push(LANGS[f]);
    return out;
  }
  // The tags as outlined pills (Barlow Condensed), top right of a stream option; null when there are none.
  function tagsEl(c) {
    var t = streamTags(c);
    if (!t.length) return null;
    var box = el("span", "stags");
    for (var i = 0; i < t.length; i++) box.appendChild(el("span", "stag", t[i]));
    return box;
  }
  function feedInfo(c) {
    var name = trim(c.provider), m = name.match(FEED_SUFFIX), tags = streamTags(c);
    if (m) name = trim(name.slice(0, m.index));   // the suffix is in the tags now
    return { name: name || c.provider, tags: tags, sub: tags.join(" ") };
  }
  // "HOME · Sportsnet West", "HOME FR · TVA Sports", "TSN": the guide detail and the player OSD.
  function feedLine(c) { var f = feedInfo(c); return (f.sub ? f.sub + SEP : "") + f.name; }
  function openPicker(g) {
    var list = $("pk-list");
    setText($("pk-sub"), heroTitle(g));
    list.innerHTML = "";
    pkScroll = 0;
    tx(list, "translateY(0)");
    for (var i = 0; i < g.feeds.length; i++) (function (c, k) {
      var row = el("div", "pk-row f"), info = feedInfo(c), txt = el("div", "txt");
      row.setAttribute("data-key", "pk:" + c.id);
      row.appendChild(avatar(info.name));
      txt.appendChild(el("div", "name", info.name));
      row.appendChild(txt);
      var tg = tagsEl(c);
      if (tg) { row.appendChild(tg); addClass(row, "hastags"); }
      if (k === 0) { row.appendChild(el("span", "tag", "Recommended")); addClass(row, "tagged"); }
      row.onenter = function () { closePicker(); play(c); };
      row.onfocusin2 = function () {
        if (k < pkScroll) pkScroll = k; else if (k > pkScroll + 3) pkScroll = k - 3;
        tx(list, "translateY(" + (-pkScroll * 128) + "px)");
      };
      list.appendChild(row);
    })(g.feeds[i], i);
    pickerOpen = true;
    show($("picker"), true);
    setFocus(list.firstChild);
  }
  function closePicker() {
    pickerOpen = false;
    show($("picker"), false);
    setFocus($("h-bcast"));
  }

  // ---------- guide ----------
  var gScroll = 0, gRowsCount = 0, GRID_W = 1920 - 152 - 96 - 600;
  function renderGuide() {
    var now = Date.now(), from = now - now % SLOT, i, j;
    var times = $("g-times"), width = GRID_W;
    function x(t) { return Math.round((Math.max(0, Math.min(SPAN, t - from)) / SPAN) * width); }
    times.innerHTML = "";
    for (i = 0; i < 6; i++) { var d = el("div", null, fmtTime(from + i * SLOT)); d.style.left = x(from + i * SLOT) + "px"; times.appendChild(d); }
    if (now >= from && now <= from + SPAN) { var hl = el("div", "nowline"); hl.style.left = x(now) + "px"; times.appendChild(hl); }

    var rows = $("g-rows");
    rows.innerHTML = "";
    var byCh = {};
    for (i = 0; i < programmes.length; i++) {
      var p = programmes[i];
      if (p.e <= from || p.s >= from + SPAN) continue;
      (byCh[p.c] = byCh[p.c] || []).push(p);
    }
    var gs = buildGames(channels, programmes), n = 0, first = null;
    for (i = 0; i < gs.length; i++) for (j = 0; j < gs[i].feeds.length; j++) {
      var c = gs[i].feeds[j];
      var ps = dedupe((byCh[c.id] || []).sort(function (a, b) { return a.s - b.s; }));
      rows.appendChild(guideRow(c, ps, n++, from, x));
      if (!first) first = [c, ps[0]];
    }
    gRowsCount = n;
    if (!loaded) emptyMsg($("guide-empty"), null);
    else if (!n) emptyMsg($("guide-empty"), error ? "Can't reach Watchy" : "Nothing on right now", error ? "Check your internet connection. We'll keep trying." : null);
    else emptyMsg($("guide-empty"), "");
    if (first) detail(first[0], first[1]); else { $("g-title").innerHTML = ""; $("g-meta").innerHTML = ""; }
    gScroll = 0;
    tx(rows, "translateY(0)");
  }

  function dedupe(ps) {
    var out = [];
    for (var i = 0; i < ps.length; i++) {
      var p = ps[i], last = out[out.length - 1];
      if (last && p.s < last.e) {
        if (last.soon && !p.soon) out[out.length - 1] = { c: p.c, s: Math.max(p.s, last.s), e: p.e, t: p.t, d: p.d, soon: false };
        continue;
      }
      out.push(p);
    }
    return out;
  }

  function guideRow(c, ps, n, from, x) {
    var row = el("div", "g-row");
    var label = el("div", "g-label");
    var info = feedInfo(c), tg = tagsEl(c);
    label.appendChild(avatar(info.name));
    label.appendChild(el("div", "g" + (tg ? " tagged" : ""), c.game));
    label.appendChild(el("div", "p", info.name));
    if (tg) label.appendChild(tg);
    row.appendChild(label);
    var line = el("div", "g-line"), now = Date.now();
    if (now >= from && now <= from + SPAN) { var nl = el("div", "nowline"); nl.style.left = x(now) + "px"; line.appendChild(nl); }
    var blocks = ps.length ? ps : [null];
    for (var i = 0; i < blocks.length; i++) (function (p, k) {
      var s = p ? p.s : from, e = p ? p.e : from + SPAN;
      var cell = el("div", "prog f" + (p && !p.soon && now >= p.s && now <= p.e ? " now" : ""));
      cell.setAttribute("data-key", "prog:" + c.id + ":" + k);
      cell.style.left = x(s) + "px";
      cell.style.width = Math.max(0, x(e) - x(s) - 8) + "px";
      cell.appendChild(el("div", "t", p ? p.t.split(SEP)[0] : c.game));
      var isNow = p && !p.soon && now >= p.s && now <= p.e;
      cell.appendChild(el("div", "m", !p ? "Live stream" : p.soon ? "Starting soon" : (isNow ? "Live" + SEP : "") + fmtTime(p.s) + " – " + fmtTime(p.e)));
      cell.onenter = function () { play(c); };
      cell.onfocusin2 = function () { detail(c, p); scrollGuide(n); };
      // Left/Right stay in this channel's row; Left from its first cell opens the rail.
      cell.onmove = function (d) {
        if (d !== KEY.LEFT && d !== KEY.RIGHT) return false;
        var sib = d === KEY.LEFT ? cell.previousSibling : cell.nextSibling;
        while (sib && !hasClass(sib, "prog")) sib = d === KEY.LEFT ? sib.previousSibling : sib.nextSibling;
        if (sib) setFocus(sib); else if (d === KEY.LEFT) openRail();
        return true;
      };
      line.appendChild(cell);
    })(blocks[i], i);
    row.appendChild(line);
    return row;
  }

  function detail(c, p) {
    setText($("g-title"), p ? p.t.split(SEP)[0] : c.game);
    var f = feedInfo(c), g = { title: c.game, away: c.away, home: c.home };
    var m = feedLine(c) + SEP + heroTitle(g);
    if (p) m += ", " + fmtTime(p.s) + " – " + fmtTime(p.e) + (p.soon || Date.now() < p.s ? SEP + "Starting soon" : "");
    var meta = $("g-meta");
    setText(meta, m);
    if (p && p.d) { meta.appendChild(el("br")); meta.appendChild(document.createTextNode(p.d)); }
  }

  function scrollGuide(n) {
    var visible = 5;
    if (n < gScroll) gScroll = n;
    else if (n >= gScroll + visible) gScroll = n - visible + 1;
    tx($("g-rows"), "translateY(" + (-gScroll * 136) + "px)");
  }

  // ---------- nav rail ----------
  var TABS = ["home", "guide", "settings"], railFrom = null, railFromKey = null;
  function showTab(t) {
    tab = t;
    for (var i = 0; i < TABS.length; i++) {
      var n = TABS[i];
      show($(n), t === n);
      var it = $("nav-" + n);
      if (t === n) addClass(it, "sel"); else rmClass(it, "sel");
    }
    show($("clock"), t !== "home");
    if (t === "settings") renderSettings();
    rcChanged();
  }
  function openRail() {
    if (mode !== "app" || railOpen || dlg || pickerOpen) return;
    railFrom = focused;
    railFromKey = focused && focused.getAttribute("data-key");
    railOpen = true;
    addClass($("rail"), "open");
    show($("rail-scrim"), true);
    setFocus($("nav-" + tab));
  }
  function closeRail(restore) {
    railOpen = false;
    rmClass($("rail"), "open");
    show($("rail-scrim"), false);
    if (focused) rmClass(focused, "focus");
    focused = null;
    if (!restore) return;
    var list = focusables(), i;
    for (i = 0; i < list.length; i++) if (list[i] === railFrom) { setFocus(railFrom); return; }
    if (railFromKey) for (i = 0; i < list.length; i++) if (list[i].getAttribute("data-key") === railFromKey) { setFocus(list[i]); return; }
    defaultFocus();
  }
  function navTo(t) { return function () { closeRail(false); showTab(t); defaultFocus(); }; }
  for (var ti = 0; ti < TABS.length; ti++) $("nav-" + TABS[ti]).onenter = navTo(TABS[ti]);
  $("nav-signout").onenter = function () {
    openDialog("Sign out of Watchy?", "You'll need to sign in again with a code or your password.",
      { label: "Cancel", fn: function () { closeDialog(); setFocus($("nav-signout")); } },
      { label: "Sign out", pri: true, fn: function () { closeDialog(); closeRail(false); doSignOut(); } });
  };
  (function () {
    var items = ["nav-home", "nav-guide", "nav-settings", "nav-signout"];
    function railMove(d) { if (d === KEY.RIGHT) { closeRail(true); return true; } return d === KEY.LEFT; }
    for (var i = 0; i < items.length; i++) $(items[i]).onmove = railMove;
  })();

  // ---------- dialogs: sign-out confirm, update ----------
  // a = top button (focused), b = second; each {label, pri, icon, fn}. Back runs a.fn unless onBack given.
  function openDialog(title, body, a, b, onBack) {
    var btns = [[$("dlg-a"), a], [$("dlg-b"), b]];
    setText($("dlg-title"), title);
    setText($("dlg-body"), body);
    for (var i = 0; i < 2; i++) {
      var e = btns[i][0], o = btns[i][1];
      e.className = "btn f " + (o.pri ? "pri" : "sec");
      setText(e, o.label);
      if (o.icon) e.insertBefore(icon(o.icon, 28), e.firstChild);
      e.onenter = o.fn;
    }
    dlg = { back: onBack || a.fn, prev: focused };
    show($("dialog"), true);
    setFocus($("dlg-a"));
  }
  function closeDialog() {
    dlg = null;
    show($("dialog"), false);
  }

  var pendingUpdate = null;
  // Called by boot.js when a newer over-the-air copy has been downloaded.
  window.WatchyUpdated = function (v) { pendingUpdate = v; offerUpdate(); };
  function offerUpdate() {
    if (!pendingUpdate || mode !== "app" || playing || dlg || pickerOpen || railOpen) return;
    var v = pendingUpdate;
    function later() { var p = dlg && dlg.prev; pendingUpdate = null; closeDialog(); if (p && document.body.contains(p)) setFocus(p); else defaultFocus(); }
    openDialog("Update available", "Watchy " + v + " is ready. Update now, or it updates the next time you open Watchy.",
      { label: "Update", pri: true, icon: "download", fn: function () { window.location.reload(); } },
      { label: "Later", fn: later }, later);
  }

  function doSignOut() {
    var t = token();
    if (t) xhr("POST", ORIGIN + "/api/signout", null, t, function () {});
    stop();
    signOutLocal();
    showSignin();
  }

  // ---------- settings: Stream format ----------
  function renderSettings() {
    var cur = formatSetting();
    renderMe();
    for (var k in FORMATS) if (FORMATS.hasOwnProperty(k)) {
      var o = $("fmt-" + k);
      o.className = "opt f" + (k === cur ? " sel" : "") + (focused === o ? " focus" : "");
    }
    setText($("s-hint"), HINTS[cur]);
    setText($("s-device"), deviceInfo().name + SEP + "Tizen " + (tizenVer ? tizenVer.toFixed(1) : "version unknown") +
      SEP + "Watchy " + (window.WATCHY_RUNNING || CFG.version || "0.0.0"));
  }
  for (var fk in FORMATS) if (FORMATS.hasOwnProperty(fk)) (function (k) {
    $("fmt-" + k).onenter = function () { store("watchy.format", k); renderSettings(); };
  })(fk);
  renderSettings();

  // ---------- sign-in: QR + short code (device flow), password fallback ----------
  var si = { gen: 0, dc: null, interval: 5, expires: 0, pollT: null, tickT: null, state: "" };
  setText($("si-host"), ORIGIN.replace(/^https?:\/\//, ""));

  function siStop() { si.gen++; clearTimeout(si.pollT); clearInterval(si.tickT); si.pollT = si.tickT = null; }
  // st: load | code | dead (expired, failed, offline) | ok (approved)
  function siState(st, title, sub) {
    si.state = st;
    $("si-code").className = "s-" + st;
    $("si-panel").className = st === "ok" ? "" : "f";
    $("si-new").className = "btn f " + (st === "dead" ? "pri" : "sec");
    if (title) { setText($("si-msg-t"), title); setText($("si-msg-s"), sub); }
    if (mode !== "signin" || passView) return;
    if (st === "ok") blurAll();
    else if (st === "dead") setFocus($("si-new"));
    else if (!focused || focused === $("si-panel") || !document.body.contains(focused)) setFocus($("si-panel"));
  }
  function startCode() {
    siStop();
    var g = si.gen;
    setText($("si-ucode"), "");
    setText($("si-uri"), ORIGIN.replace(/^https?:\/\//, "") + "/link");
    $("si-qr").innerHTML = "";
    siState("load");
    xhr("POST", ORIGIN + "/api/device/start", { device: deviceInfo() }, null, function (st, j) {
      if (g !== si.gen) return;
      if (st !== 200 || !j || !j.device_code || !j.user_code) {
        siState("dead", "Can't reach Watchy", "Check your internet connection and try again.");
        return;
      }
      si.dc = j.device_code;
      si.interval = Math.max(1, +j.interval || 5);
      si.expires = Date.now() + (+j.expires_in || 600) * 1000;
      var uri = j.verification_uri || ORIGIN + "/link";
      setText($("si-uri"), uri.replace(/^https?:\/\//, ""));
      setText($("si-ucode"), j.user_code);
      drawQR($("si-qr"), j.verification_uri_complete || uri);
      siState("code");
      siTick();
      si.tickT = setInterval(siTick, 1000);
      siPoll(g);
    });
  }
  function siTick() {
    var left = Math.max(0, Math.ceil((si.expires - Date.now()) / 1000));
    setText($("si-exp"), "Code expires in " + Math.floor(left / 60) + ":" + pad(left % 60));
    if (!left && si.state === "code") { siStop(); siState("dead", "This code has expired", "Get a new code to keep signing in."); }
  }
  function siFailed() { siState("dead", "Couldn't sign in", "Something went wrong after approval. Try again with a new code."); }
  function siPoll(g) {
    si.pollT = setTimeout(function () {
      if (g !== si.gen) return;
      xhr("POST", ORIGIN + "/api/device/poll", { device_code: si.dc }, null, function (st, j) {
        if (g !== si.gen) return;
        if (st === 200) {
          siStop();
          if (!j || !j.secret) { siFailed(); return; }
          saveSession(j);
          siState("ok");
          setTimeout(function () { if (mode === "signin" && si.state === "ok") enterApp(); }, 1200);
        } else if (st === 410) {
          siStop();
          if (j && j.error === "denied") siFailed();
          else siState("dead", "This code has expired", "Get a new code to keep signing in.");
        } else if (st === 400 || st === 404) { siStop(); siFailed(); }
        else { if (st === 429) si.interval += 5; siPoll(g); }   // 202 pending, 5xx, offline: keep polling
      });
    }, si.interval * 1000);
  }
  function siResume() {
    if (si.state === "load") { startCode(); return; }
    if (si.state !== "code") return;
    if (Date.now() >= si.expires) { siTick(); return; }
    siStop();
    si.tickT = setInterval(siTick, 1000);
    siTick();
    siPoll(si.gen);
  }

  function drawQR(box, data) {
    box.innerHTML = "";
    var q;
    try { q = qrcode(0, "M"); q.addData(data); q.make(); } catch (e) { return; }
    var n = q.getModuleCount(), total = n + 8, S = 440, cv = document.createElement("canvas"), ctx = null;
    cv.width = S; cv.height = S;
    try { ctx = cv.getContext("2d"); } catch (e) {}
    if (!ctx) return;
    ctx.fillStyle = "#EEF4FA";
    ctx.fillRect(0, 0, S, S);
    ctx.fillStyle = "#0A0F16";
    for (var r = 0; r < n; r++) for (var c = 0; c < n; c++) if (q.isDark(r, c)) {
      var x0 = Math.round((c + 4) * S / total), x1 = Math.round((c + 5) * S / total);
      var y0 = Math.round((r + 4) * S / total), y1 = Math.round((r + 5) * S / total);
      ctx.fillRect(x0, y0, x1 - x0, y1 - y0);
    }
    box.appendChild(cv);
  }

  function showSignin() {
    mode = "signin";
    rcStop();
    railOpen = false; pickerOpen = false; dlg = null;
    rmClass($("rail"), "open");
    show($("rail-scrim"), false); show($("picker"), false); show($("dialog"), false);
    show($("views"), false); show($("rail"), false);
    show($("signin"), true);
    blurAll();
    showCode();
  }
  function showCode() {
    passView = false;
    show($("si-pass"), false); show($("si-code"), true);
    blurAll();
    startCode();
  }
  function showPassword() {
    siStop();
    passView = true;
    show($("si-code"), false); show($("si-pass"), true);
    pwError(null);
    $("user").value = load("watchy.user") || "";
    setFocus($("user").value ? $("key") : $("user"));
  }
  function pwError(msg, field) {
    rmClass($("user"), "err"); rmClass($("key"), "err");
    show($("pw-err"), !!msg);
    if (!msg) return;
    setText($("pw-err-t"), msg);
    addClass($(field), "err");
    setFocus($(field));
  }
  $("si-panel").onenter = function () {};
  $("si-new").onenter = function () { startCode(); };
  $("si-usepw").onenter = showPassword;
  $("user").onenter = function () { $("user").focus(); };
  $("key").onenter = function () { $("key").focus(); };
  var pwBusy = false;
  $("pw-go").onenter = function () {
    if (pwBusy) return;
    var u = trim($("user").value), p = $("key").value;
    if (!u || !p) { pwError("Enter your username and password.", u ? "key" : "user"); return; }
    pwBusy = true;
    setText($("pw-go"), "Signing in…");
    show($("pw-err"), false);
    loginPassword(u, p, function (err, auth) {
      pwBusy = false;
      setText($("pw-go"), "Sign in");
      if (mode !== "signin" || !passView) return;
      if (err) { pwError(auth ? "Wrong username or password" : err, "key"); return; }
      $("key").value = "";
      enterApp();
    });
  };

  // ---------- player ----------
  var queue = [], qi = 0, osdTimer = null, av = null, video = null, playing = false, paused = false, buffering = false;
  try { av = window.webapis && webapis.avplay; } catch (e) { av = null; }

  function play(c) {
    queue = [];
    var gs = buildGames(channels, programmes);
    for (var i = 0; i < gs.length; i++) for (var j = 0; j < gs[i].feeds.length; j++) queue.push(gs[i].feeds[j]);
    qi = 0;
    for (i = 0; i < queue.length; i++) if (queue[i].id === c.id) qi = i;
    playing = true;
    document.body.className = "playing";
    $("player").className = "";
    tune();
    rcChanged();
  }

  // The player spinner; `buffering` mirrors it for the remote-control state.
  function spin(on) {
    $("spinner").style.display = on ? "" : "none";
    if (buffering !== on) { buffering = on; rcChanged(); }
  }

  // Auto-recovery: the server's HLS muxer restarts when an upstream mirror hiccups
  // (same URL, back within ~1-2 s). Retry quietly instead of showing an error.
  var BACKOFF = [0, 1000, 2000, 4000, 5000], RETRY_WINDOW = 60000, STABLE_MS = 10000;
  var attempt = 0, retryStart = 0, retryTimer = null, stableTimer = null, gen = 0;
  // Format for the current channel (see "stream format" above).
  var START_WINDOW = 10000;
  var fmt = "ts", autoFmt = true, fallbackUsed = false, started = false, startedAt = 0, authTried = false, probing = false;

  function resetRetries() { clearTimeout(retryTimer); clearTimeout(stableTimer); retryTimer = null; attempt = 0; authTried = false; }

  // The channel URL in the current format, with the current key (a re-auth may have changed it).
  function urlOf(c) {
    var k = secret(), u = c.url;
    if (keyAtLoad && k && k !== keyAtLoad) u = u.split("/" + keyAtLoad + "/").join("/" + k + "/");
    return streamUrl(u, fmt, k);
  }

  // AVPlay doesn't say why a stream failed, so ask the server about the manifest first:
  // 401/403 -> re-auth; 404/5xx -> switch format (Auto) or explain (forced MPEG-TS); else retry.
  function failed(c, myGen, reason) {
    if (myGen !== gen || !playing || probing) return;   // stale callback: user left or changed channel
    var early = !started || Date.now() - startedAt < START_WINDOW;
    if (!early && !(autoFmt && !fallbackUsed && fmt === "ts")) { retryLater(c, myGen, reason); return; }
    probing = true;
    var x = new XMLHttpRequest(), done = false;
    function finish(code) {
      if (done) return;
      done = true; probing = false;
      if (myGen !== gen || !playing) return;
      decide(c, myGen, reason, early, code);
    }
    try {
      x.open("GET", urlOf(c), true);
      x.timeout = 8000;
      x.onreadystatechange = function () { if (x.readyState === 4) finish(x.status); };
      x.ontimeout = function () { finish(0); };
      x.send();
    } catch (e) { finish(0); }
  }

  function decide(c, myGen, reason, early, code) {
    if (code === 401 || code === 403) { reauth(c, myGen, reason); return; }
    var badManifest = code === 404 || code >= 500;
    if (autoFmt && !fallbackUsed && ((code === 404 && fmt === "ts") || (!started && badManifest) || (early && code === 200))) {
      var from = fmt;
      fmt = fmt === "ts" ? "fmp4" : "ts";
      fallbackUsed = true; started = false;
      if (attempt === 0) retryStart = Date.now();
      attempt++;  // the switch counts as one of the retries
      dbg("format fallback " + FORMATS[from] + " -> " + FORMATS[fmt] + " for " + channelKey(c.url) + " (" + (code === 200 ? reason : "http " + code) + ")");
      open(c, true);
      return;
    }
    // Forced MPEG-TS: index.m3u8 404s while the source has more than one audio track. Not an
    // auth problem. Two quick retries first, since a muxer restart also 404s briefly.
    if (!autoFmt && fmt === "ts" && code === 404 && !started && attempt >= 2) {
      clearTimeout(retryTimer); retryTimer = null;
      spin(false);
      osd("This channel isn't available in MPEG-TS", "Try Auto or fMP4 in Settings → Stream format  ·  press OK to retry", true);
      return;
    }
    retryLater(c, myGen, reason);
  }

  // 401/403 on the stream: refresh the session (v1: sign in again), once per stable session.
  function reauth(c, myGen, reason) {
    if (authTried) { spin(false); osd(c.game, "Stream unavailable · press OK to retry", true); return; }
    authTried = true;
    refreshSession(function (err, auth) {
      if (auth) { stop(); signOutLocal(); showSignin(); return; }
      if (myGen === gen && playing) retryLater(c, myGen, reason);
    });
  }

  function retryLater(c, myGen, reason) {
    if (myGen !== gen || !playing) return;
    clearTimeout(stableTimer);
    var now = Date.now();
    if (attempt === 0) retryStart = now;
    if (now - retryStart > RETRY_WINDOW) {
      spin(false);
      osd(c.game, "Stream unavailable · press OK to retry", true);
      return;
    }
    var wait = BACKOFF[Math.min(attempt, BACKOFF.length - 1)];
    attempt++;
    try { console.log("watchy: auto-retry #" + attempt + " in " + wait + "ms (" + reason + ")"); } catch (e) {}
    spin(true);
    clearTimeout(retryTimer);
    retryTimer = setTimeout(function () { retryTimer = null; if (myGen === gen && playing) open(c, true); }, wait);
  }

  function tune() {
    resetRetries();
    var c = queue[qi], pick = chooseFormat(channelKey(c.url));
    // New channel (or a manual retry): pick the format afresh.
    fmt = pick[0]; autoFmt = formatSetting() === "auto"; fallbackUsed = false; probing = false;
    dbg("format " + FORMATS[fmt] + " for " + channelKey(c.url) + " (" + pick[1] + ")");
    open(c, false);
  }

  function open(c, retry) {
    var myGen = ++gen, url = urlOf(c);
    if (!retry) started = false;
    paused = false;
    if (!retry) {
    osd(c.game, feedLine(c), false);
    }
    spin(true);
    if (av) {
      try { av.stop(); av.close(); } catch (e) {}
      try {
        av.open(url);
        av.setDisplayRect(0, 0, 1920, 1080);
        av.setListener({
          onbufferingstart: function () { spin(true); },
          onbufferingcomplete: function () { if (!retryTimer) spin(false); },
          onstreamcompleted: function () { failed(c, myGen, "source ended"); },
          onerror: function (e) { failed(c, myGen, "error " + e); }
        });
        av.prepareAsync(function () {
            if (myGen !== gen) return;
            spin(false); av.play(); rcChanged();
            if (!started) {
              started = true; startedAt = Date.now();
              if (autoFmt) working[channelKey(c.url)] = fmt;
              dbg("playing " + channelKey(c.url) + " as " + FORMATS[fmt]);
            }
            clearTimeout(stableTimer);
            stableTimer = setTimeout(function () { if (myGen === gen) { attempt = 0; authTried = false; } }, STABLE_MS);
          },
          function (e) { failed(c, myGen, "prepare failed " + ((e && e.name) || "")); });
      } catch (e) { failed(c, myGen, "open failed " + (e && e.name)); }
    } else {
      // Desktop browser preview only (Safari plays HLS natively).
      if (!video) { video = el("video"); video.style.cssText = "position:absolute;left:0;top:0;width:1920px;height:1080px;background:#000"; video.autoplay = true; $("player").insertBefore(video, $("player").firstChild); }
      video.src = url;
      video.oncanplay = function () { spin(false); };
    }
  }

  function stop() {
    var was = playing;
    playing = false; paused = false; buffering = false;
    gen++; resetRetries();
    if (av) { try { av.stop(); av.close(); } catch (e) {} }
    if (video) { video.removeAttribute("src"); try { video.load(); } catch (e) {} }
    $("player").className = "hidden";
    document.body.className = "";
    clearTimeout(osdTimer);
    if (was) setTimeout(offerUpdate, 0);
    rcChanged();
  }

  function osd(title, sub, sticky) {
    setText($("osd-title"), title);
    setText($("osd-sub"), sub);
    $("osd").className = "";
    clearTimeout(osdTimer);
    if (!sticky) osdTimer = setTimeout(function () { $("osd").className = "off"; }, 4000);
  }

  // Pause or resume (TV remote and phone remote alike). Throws if the player refuses.
  function setPaused(on) {
    if (av) { if (on) av.pause(); else av.play(); }
    else if (video) { if (on) video.pause(); else video.play(); }
    paused = on;
    if (on) osd($("osd-title").textContent, "Paused", true);
    else $("osd").className = "off";
    rcChanged();
  }

  function togglePause() {
    if (!playing) return;
    try {
      var st = av ? av.getState() : (video && !video.paused ? "PLAYING" : "PAUSED");
      setPaused(st === "PLAYING");
    } catch (e) {}
  }

  // ---------- remote control: receiver over the relay ----------
  // The phone app sends commands through the relay (ORIGIN/api/remote/ws); this TV joins as
  // "receiver", acks each command and publishes its state. Never log the token.
  var RELAY_URL = CFG.relay || ORIGIN.replace(/^http/, "ws") + "/api/remote/ws";
  var RC_BACKOFF = [1, 2, 5, 10, 30, 60];
  var rc = { gen: 0, ws: null, ready: false, id: null, retry: 0, timer: null, pubT: null, beat: null,
    sig: "", toasted: false, volTried: false, toastT: null,
    pubAt: 0, pubForce: false, tok: 15, tokAt: 0, acks: [], ackT: null };
  var RC_RATE = 15;   // outbound frames/s (token bucket); the relay closes 4429 above 20/s

  function rcStart() {
    if (!window.WebSocket || mode !== "app" || !token() || rc.ws) return;
    clearTimeout(rc.timer); rc.timer = null;
    rc.retry = 0;
    if (!rc.volTried) {
      rc.volTried = true;
      try { window.tizen.tvaudiocontrol.setVolumeChangeListener(function () { rcChanged(); }); } catch (e) {}
    }
    rcConnect();
  }

  function rcStop() {
    rc.gen++;
    clearTimeout(rc.timer); clearTimeout(rc.pubT); clearTimeout(rc.ackT); clearInterval(rc.beat);
    rc.timer = rc.pubT = rc.ackT = rc.beat = null;
    rc.ready = false; rc.sig = ""; rc.pubForce = false; rc.acks = [];
    var w = rc.ws;
    rc.ws = null;
    if (w) { try { w.onopen = w.onmessage = w.onclose = w.onerror = null; w.close(); } catch (e) {} }
  }

  function rcConnect() {
    var g = ++rc.gen, w;
    try { w = new window.WebSocket(RELAY_URL); } catch (e) { rc.ws = null; rcRetry(null); return; }
    rc.ws = w; rc.ready = false;
    w.onopen = function () {
      if (g !== rc.gen) return;
      rcSend({ type: "join", token: token(), role: "receiver", name: deviceInfo().name });
    };
    w.onmessage = function (ev) {
      if (g !== rc.gen) return;
      var f = null;
      try { f = JSON.parse(ev.data); } catch (e) { return; }
      rcHandle(f);
    };
    w.onclose = function (ev) { if (g === rc.gen) rcClosed(ev && ev.code); };
  }

  function rcClosed(code) {
    rc.ws = null; rc.ready = false; rc.sig = ""; rc.pubForce = false; rc.acks = [];
    clearInterval(rc.beat); clearTimeout(rc.pubT); clearTimeout(rc.ackT); rc.beat = rc.pubT = rc.ackT = null;
    dbg("relay closed " + code);
    if (code === 4401) {   // token rejected: same as a 401
      if (mode === "app") { rcStop(); stop(); signOutLocal(); showSignin(); }
      return;
    }
    // 4409: replaced by another socket of this device. Stop; the next rcStart reconnects.
    if (code === 4409) return;
    // 4429: rate limited. Wait 60 s.
    rcRetry(code === 4429 ? 60000 : null);
  }

  // Reconnect after ms, or after the next backoff step (1, 2, 5, 10, 30, 60 s, +-20 % jitter).
  function rcRetry(ms) {
    if (mode !== "app" || document.hidden) return;
    if (ms == null) {
      ms = RC_BACKOFF[Math.min(rc.retry, RC_BACKOFF.length - 1)] * 1000;
      ms = Math.round(ms * (0.8 + Math.random() * 0.4));
      rc.retry++;
    }
    var g = rc.gen;
    clearTimeout(rc.timer);
    rc.timer = setTimeout(function () {
      rc.timer = null;
      if (g === rc.gen && !rc.ws && mode === "app" && !document.hidden && token()) rcConnect();
    }, ms);
  }

  // Token bucket: RC_RATE frames/s, refilled by elapsed time.
  function rcTake() {
    var now = Date.now();
    rc.tok = Math.min(RC_RATE, rc.tok + (now - (rc.tokAt || now)) * RC_RATE / 1000);
    rc.tokAt = now;
    if (rc.tok < 1) return false;
    rc.tok--;
    return true;
  }

  // Sends one frame. Out of tokens: an ack is queued (at most 20) and flushed shortly; other
  // frames return false (rcPublish then re-arms the coalesce timer).
  function rcSend(o) {
    var w = rc.ws;
    if (!w || w.readyState !== 1) return false;
    if (!rcTake()) {
      if (o.type === "send" && o.msg && o.msg.type === "ack") {
        if (rc.acks.length < 20) rc.acks.push(o);
        rcFlushLater();
      }
      return false;
    }
    try { w.send(JSON.stringify(o)); return true; } catch (e) { return false; }
  }

  function rcFlushLater() {
    if (rc.ackT) return;
    var g = rc.gen;
    rc.ackT = setTimeout(function () {
      rc.ackT = null;
      if (g !== rc.gen) return;
      var w = rc.ws;
      if (!w || w.readyState !== 1) { rc.acks = []; return; }
      while (rc.acks.length && rcTake()) {
        try { w.send(JSON.stringify(rc.acks.shift())); } catch (e) {}
      }
      if (rc.acks.length) rcFlushLater();
    }, 100);
  }

  function rcAudio() { try { return (window.tizen && window.tizen.tvaudiocontrol) || null; } catch (e) { return null; } }

  function rcState() {
    var screen = mode === "signin" ? "signin" : playing ? "player" : tab === "guide" ? "guide" : "home";
    var c = screen === "player" ? queue[qi] : null, a = rcAudio(), vol = null, muted = null, can = false;
    if (a) {
      try { vol = a.getVolume(); can = true; } catch (e) { vol = null; }
      try { muted = !!a.isMute(); } catch (e) { muted = null; }
      if (typeof vol !== "number") vol = null;
    }
    return { type: "state", screen: screen, playing: playing && !paused, buffering: playing && buffering,
      channel: c ? c.id : null, title: c ? c.game : null, feed: c ? feedLine(c) : null,
      volume: vol, muted: muted, can_volume: can, at: Date.now() };
  }

  function rcPublish(force) {
    if (!rc.ready) return;
    var s = rcState(), at = s.at;
    s.at = 0;
    var sig = JSON.stringify(s);
    s.at = at;
    if (!force && sig === rc.sig) return;
    if (rcSend({ type: "publish", msg: s })) { rc.sig = sig; rc.pubAt = Date.now(); }
    else if (rc.ready && rc.ws && rc.ws.readyState === 1) {   // out of tokens: re-arm the coalesce timer
      if (force) rc.pubForce = true;
      if (!rc.pubT) rcArm(250);
    }
  }

  // Coalesced: at most one state frame per 250 ms (the relay allows 20 frames/s). force (ready,
  // get_state) publishes even when unchanged; it goes at once when no publish went in 250 ms.
  function rcChanged(force) {
    if (!rc || !rc.ready) return;
    if (force) rc.pubForce = true;
    if (rc.pubT) return;
    var wait = 250;
    if (force) {
      wait = 250 - (Date.now() - rc.pubAt);
      if (wait <= 0) { rc.pubForce = false; rcPublish(true); return; }
    }
    rcArm(wait);
  }

  function rcArm(ms) {
    rc.pubT = setTimeout(function () {
      var f = rc.pubForce;
      rc.pubT = null; rc.pubForce = false;
      rcPublish(f);
    }, ms);
  }

  function rcToast() {
    if (rc.toasted) return;
    rc.toasted = true;
    var t = $("toast");
    if (!t) { t = el("div"); t.id = "toast"; document.body.appendChild(t); }
    t.innerHTML = "";
    t.appendChild(el("div", "toast-t", "Remote connected"));
    t.appendChild(el("div", "toast-s", "A Watchy device on your account is controlling this TV"));
    addClass(t, "on");
    clearTimeout(rc.toastT);
    rc.toastT = setTimeout(function () { rmClass(t, "on"); }, 4000);
  }

  // One parsed relay frame.
  function rcHandle(f) {
    if (!f || typeof f !== "object") return;
    if (f.type === "ready") {
      rc.id = f.device_id || null; rc.retry = 0; rc.ready = true; rc.sig = "";
      clearInterval(rc.beat);
      rc.beat = setInterval(function () { if (playing) rcPublish(true); }, 15000);
      rc.pubAt = 0;
      rcChanged(true);   // the first publish after ready goes at once and opens no 250 ms window
      rc.pubAt = 0;
      return;
    }
    if (f.type === "error") { dbg("relay error " + (f.code || f.error || "")); return; }
    if (f.type !== "msg" || !f.msg || typeof f.msg !== "object") return;
    var m = f.msg, from = f.from;
    rcToast();
    if (typeof m.id !== "string") { if (m.type === "get_state") rcChanged(true); return; }
    var err = null;
    try { err = rcCommand(m); } catch (e) { err = "failed"; }
    var ack = { type: "ack", id: m.id, ok: !err };
    if (err) ack.error = err;
    rcSend({ type: "send", to: from, msg: ack });
    rcChanged(m.type === "get_state");
  }

  function rcClamp(n) { return Math.max(0, Math.min(100, Math.round(n))); }
  function rcNum(n) { return typeof n === "number" && isFinite(n); }

  // Runs one command; returns null (ok) or an error code.
  function rcCommand(m) {
    var t = m.type, a, i;
    if (t === "get_state") return null;
    if (t === "open") {
      if (mode !== "app" || !signedIn()) return "signed_out";
      var c = null;
      for (i = 0; i < channels.length; i++) if (channels[i].id === m.channel) { c = channels[i]; break; }
      if (!c) return "unknown_channel";
      if (dlg) closeDialog();
      if (pickerOpen) closePicker();
      if (railOpen) closeRail(false);
      play(c);
      return null;
    }
    if (t === "play" || t === "pause") {
      if (!playing) return "not_playing";
      setPaused(t === "pause");
      return null;
    }
    if (t === "stop") {
      if (playing) stop();
      if (mode === "app" && !dlg) {
        if (pickerOpen) closePicker();
        if (railOpen) closeRail(false);
        showTab("home"); homeDefault();
      }
      return null;
    }
    if (t === "volume" || t === "volume_step" || t === "mute") {
      if (t === "volume" && !rcNum(m.level)) return "failed";
      if (t === "volume_step" && (!rcNum(m.delta) || m.delta < -10 || m.delta > 10)) return "failed";
      if (t === "mute" && typeof m.on !== "boolean") return "failed";
      a = rcAudio();
      if (!a) return "unsupported";
      try {
        if (t === "mute") a.setMute(m.on);
        else a.setVolume(rcClamp(t === "volume" ? m.level : a.getVolume() + m.delta));
      } catch (e) {
        if (e && (e.name === "SecurityError" || e.name === "NotSupportedError")) return "unsupported";
        return "failed";
      }
      return null;
    }
    return "unsupported";
  }

  // ---------- keys ----------
  function exitApp() { try { tizen.application.getCurrentApplication().exit(); } catch (e) {} }

  function back() {
    if (dlg) { dlg.back(); return; }
    if (pickerOpen) { closePicker(); return; }
    if (railOpen) { closeRail(true); return; }
    if (mode === "signin") { if (passView) showCode(); else exitApp(); return; }
    if (mode !== "app") return;
    if (tab !== "home") { showTab("home"); homeDefault(); return; }
    if (featured && homeMode === "rows") { heroDefault(); return; }   // from a row: back to the top
    exitApp();
  }

  document.addEventListener("keydown", function (ev) {
    var k = ev.keyCode;
    if (mode === "splash") { ev.preventDefault(); return; }   // no focus, Back ignored
    if (playing) {
      ev.preventDefault();
      if (k === KEY.BACK || k === KEY.ESC || k === KEY.STOP || k === KEY.BKSP) stop();
      else if (k === KEY.UP || k === KEY.CH_UP) { if (queue.length > 1) { qi = (qi - 1 + queue.length) % queue.length; tune(); } }
      else if (k === KEY.DOWN || k === KEY.CH_DOWN) { if (queue.length > 1) { qi = (qi + 1) % queue.length; tune(); } }
      else if (k === KEY.ENTER) { if (hasClass($("osd"), "off")) osd($("osd-title").textContent, $("osd-sub").textContent, false); else if (!retryTimer) tune(); }
      else if (k === KEY.PLAY) { try { setPaused(false); } catch (e) {} }
      else if (k === KEY.PAUSE) { try { setPaused(true); } catch (e) {} }
      else if (k === KEY.PLAYPAUSE) togglePause();
      return;
    }
    var act = document.activeElement;
    if (mode === "signin" && (act === $("user") || act === $("key"))) {
      if (k === KEY.IME_DONE || k === KEY.ENTER || k === KEY.DOWN) { act.blur(); setFocus(act === $("user") ? $("key") : $("pw-go")); ev.preventDefault(); }
      else if (k === KEY.IME_CANCEL || k === KEY.BACK) { act.blur(); ev.preventDefault(); }
      return;
    }
    if (k >= KEY.LEFT && k <= KEY.DOWN) { ev.preventDefault(); move(k); return; }
    if (k === KEY.ENTER) { ev.preventDefault(); if (focused && focused.onenter) focused.onenter(); return; }
    if (k === KEY.BACK || k === KEY.ESC) { ev.preventDefault(); back(); }
  });

  try {
    var want = ["ChannelUp", "ChannelDown", "MediaPlayPause", "MediaPlay", "MediaPause", "MediaStop"];
    for (var w = 0; w < want.length; w++) tizen.tvinputdevice.registerKey(want[w]);
  } catch (e) {}

  document.addEventListener("visibilitychange", function () {
    if (document.hidden) {
      if (playing) stop();
      if (mode === "signin") siStop();
      rcStop();
    } else if (mode === "signin" && !passView) siResume();
    else if (mode === "app") { rcStart(); syncMe(); }
  });

  // ---------- vendored: QR Code Generator for JavaScript, Kazuhiko Arase (MIT) ----------
  // Copied unchanged from qrcode-generator (only its UMD export footer is left out), so it ships
  // with over-the-air updates. Defines `qrcode`, used by drawQR(). Licence header follows.
//---------------------------------------------------------------------
//
// QR Code Generator for JavaScript
//
// Copyright (c) 2009 Kazuhiko Arase
//
// URL: http://www.d-project.com/
//
// Licensed under the MIT license:
//  http://www.opensource.org/licenses/mit-license.php
//
// The word 'QR Code' is registered trademark of
// DENSO WAVE INCORPORATED
//  http://www.denso-wave.com/qrcode/faqpatent-e.html
//
//---------------------------------------------------------------------

var qrcode = function() {

  //---------------------------------------------------------------------
  // qrcode
  //---------------------------------------------------------------------

  /**
   * qrcode
   * @param typeNumber 1 to 40
   * @param errorCorrectionLevel 'L','M','Q','H'
   */
  var qrcode = function(typeNumber, errorCorrectionLevel) {

    var PAD0 = 0xEC;
    var PAD1 = 0x11;

    var _typeNumber = typeNumber;
    var _errorCorrectionLevel = QRErrorCorrectionLevel[errorCorrectionLevel];
    var _modules = null;
    var _moduleCount = 0;
    var _dataCache = null;
    var _dataList = [];

    var _this = {};

    var makeImpl = function(test, maskPattern) {

      _moduleCount = _typeNumber * 4 + 17;
      _modules = function(moduleCount) {
        var modules = new Array(moduleCount);
        for (var row = 0; row < moduleCount; row += 1) {
          modules[row] = new Array(moduleCount);
          for (var col = 0; col < moduleCount; col += 1) {
            modules[row][col] = null;
          }
        }
        return modules;
      }(_moduleCount);

      setupPositionProbePattern(0, 0);
      setupPositionProbePattern(_moduleCount - 7, 0);
      setupPositionProbePattern(0, _moduleCount - 7);
      setupPositionAdjustPattern();
      setupTimingPattern();
      setupTypeInfo(test, maskPattern);

      if (_typeNumber >= 7) {
        setupTypeNumber(test);
      }

      if (_dataCache == null) {
        _dataCache = createData(_typeNumber, _errorCorrectionLevel, _dataList);
      }

      mapData(_dataCache, maskPattern);
    };

    var setupPositionProbePattern = function(row, col) {

      for (var r = -1; r <= 7; r += 1) {

        if (row + r <= -1 || _moduleCount <= row + r) continue;

        for (var c = -1; c <= 7; c += 1) {

          if (col + c <= -1 || _moduleCount <= col + c) continue;

          if ( (0 <= r && r <= 6 && (c == 0 || c == 6) )
              || (0 <= c && c <= 6 && (r == 0 || r == 6) )
              || (2 <= r && r <= 4 && 2 <= c && c <= 4) ) {
            _modules[row + r][col + c] = true;
          } else {
            _modules[row + r][col + c] = false;
          }
        }
      }
    };

    var getBestMaskPattern = function() {

      var minLostPoint = 0;
      var pattern = 0;

      for (var i = 0; i < 8; i += 1) {

        makeImpl(true, i);

        var lostPoint = QRUtil.getLostPoint(_this);

        if (i == 0 || minLostPoint > lostPoint) {
          minLostPoint = lostPoint;
          pattern = i;
        }
      }

      return pattern;
    };

    var setupTimingPattern = function() {

      for (var r = 8; r < _moduleCount - 8; r += 1) {
        if (_modules[r][6] != null) {
          continue;
        }
        _modules[r][6] = (r % 2 == 0);
      }

      for (var c = 8; c < _moduleCount - 8; c += 1) {
        if (_modules[6][c] != null) {
          continue;
        }
        _modules[6][c] = (c % 2 == 0);
      }
    };

    var setupPositionAdjustPattern = function() {

      var pos = QRUtil.getPatternPosition(_typeNumber);

      for (var i = 0; i < pos.length; i += 1) {

        for (var j = 0; j < pos.length; j += 1) {

          var row = pos[i];
          var col = pos[j];

          if (_modules[row][col] != null) {
            continue;
          }

          for (var r = -2; r <= 2; r += 1) {

            for (var c = -2; c <= 2; c += 1) {

              if (r == -2 || r == 2 || c == -2 || c == 2
                  || (r == 0 && c == 0) ) {
                _modules[row + r][col + c] = true;
              } else {
                _modules[row + r][col + c] = false;
              }
            }
          }
        }
      }
    };

    var setupTypeNumber = function(test) {

      var bits = QRUtil.getBCHTypeNumber(_typeNumber);

      for (var i = 0; i < 18; i += 1) {
        var mod = (!test && ( (bits >> i) & 1) == 1);
        _modules[Math.floor(i / 3)][i % 3 + _moduleCount - 8 - 3] = mod;
      }

      for (var i = 0; i < 18; i += 1) {
        var mod = (!test && ( (bits >> i) & 1) == 1);
        _modules[i % 3 + _moduleCount - 8 - 3][Math.floor(i / 3)] = mod;
      }
    };

    var setupTypeInfo = function(test, maskPattern) {

      var data = (_errorCorrectionLevel << 3) | maskPattern;
      var bits = QRUtil.getBCHTypeInfo(data);

      // vertical
      for (var i = 0; i < 15; i += 1) {

        var mod = (!test && ( (bits >> i) & 1) == 1);

        if (i < 6) {
          _modules[i][8] = mod;
        } else if (i < 8) {
          _modules[i + 1][8] = mod;
        } else {
          _modules[_moduleCount - 15 + i][8] = mod;
        }
      }

      // horizontal
      for (var i = 0; i < 15; i += 1) {

        var mod = (!test && ( (bits >> i) & 1) == 1);

        if (i < 8) {
          _modules[8][_moduleCount - i - 1] = mod;
        } else if (i < 9) {
          _modules[8][15 - i - 1 + 1] = mod;
        } else {
          _modules[8][15 - i - 1] = mod;
        }
      }

      // fixed module
      _modules[_moduleCount - 8][8] = (!test);
    };

    var mapData = function(data, maskPattern) {

      var inc = -1;
      var row = _moduleCount - 1;
      var bitIndex = 7;
      var byteIndex = 0;
      var maskFunc = QRUtil.getMaskFunction(maskPattern);

      for (var col = _moduleCount - 1; col > 0; col -= 2) {

        if (col == 6) col -= 1;

        while (true) {

          for (var c = 0; c < 2; c += 1) {

            if (_modules[row][col - c] == null) {

              var dark = false;

              if (byteIndex < data.length) {
                dark = ( ( (data[byteIndex] >>> bitIndex) & 1) == 1);
              }

              var mask = maskFunc(row, col - c);

              if (mask) {
                dark = !dark;
              }

              _modules[row][col - c] = dark;
              bitIndex -= 1;

              if (bitIndex == -1) {
                byteIndex += 1;
                bitIndex = 7;
              }
            }
          }

          row += inc;

          if (row < 0 || _moduleCount <= row) {
            row -= inc;
            inc = -inc;
            break;
          }
        }
      }
    };

    var createBytes = function(buffer, rsBlocks) {

      var offset = 0;

      var maxDcCount = 0;
      var maxEcCount = 0;

      var dcdata = new Array(rsBlocks.length);
      var ecdata = new Array(rsBlocks.length);

      for (var r = 0; r < rsBlocks.length; r += 1) {

        var dcCount = rsBlocks[r].dataCount;
        var ecCount = rsBlocks[r].totalCount - dcCount;

        maxDcCount = Math.max(maxDcCount, dcCount);
        maxEcCount = Math.max(maxEcCount, ecCount);

        dcdata[r] = new Array(dcCount);

        for (var i = 0; i < dcdata[r].length; i += 1) {
          dcdata[r][i] = 0xff & buffer.getBuffer()[i + offset];
        }
        offset += dcCount;

        var rsPoly = QRUtil.getErrorCorrectPolynomial(ecCount);
        var rawPoly = qrPolynomial(dcdata[r], rsPoly.getLength() - 1);

        var modPoly = rawPoly.mod(rsPoly);
        ecdata[r] = new Array(rsPoly.getLength() - 1);
        for (var i = 0; i < ecdata[r].length; i += 1) {
          var modIndex = i + modPoly.getLength() - ecdata[r].length;
          ecdata[r][i] = (modIndex >= 0)? modPoly.getAt(modIndex) : 0;
        }
      }

      var totalCodeCount = 0;
      for (var i = 0; i < rsBlocks.length; i += 1) {
        totalCodeCount += rsBlocks[i].totalCount;
      }

      var data = new Array(totalCodeCount);
      var index = 0;

      for (var i = 0; i < maxDcCount; i += 1) {
        for (var r = 0; r < rsBlocks.length; r += 1) {
          if (i < dcdata[r].length) {
            data[index] = dcdata[r][i];
            index += 1;
          }
        }
      }

      for (var i = 0; i < maxEcCount; i += 1) {
        for (var r = 0; r < rsBlocks.length; r += 1) {
          if (i < ecdata[r].length) {
            data[index] = ecdata[r][i];
            index += 1;
          }
        }
      }

      return data;
    };

    var createData = function(typeNumber, errorCorrectionLevel, dataList) {

      var rsBlocks = QRRSBlock.getRSBlocks(typeNumber, errorCorrectionLevel);

      var buffer = qrBitBuffer();

      for (var i = 0; i < dataList.length; i += 1) {
        var data = dataList[i];
        buffer.put(data.getMode(), 4);
        buffer.put(data.getLength(), QRUtil.getLengthInBits(data.getMode(), typeNumber) );
        data.write(buffer);
      }

      // calc num max data.
      var totalDataCount = 0;
      for (var i = 0; i < rsBlocks.length; i += 1) {
        totalDataCount += rsBlocks[i].dataCount;
      }

      if (buffer.getLengthInBits() > totalDataCount * 8) {
        throw 'code length overflow. ('
          + buffer.getLengthInBits()
          + '>'
          + totalDataCount * 8
          + ')';
      }

      // end code
      if (buffer.getLengthInBits() + 4 <= totalDataCount * 8) {
        buffer.put(0, 4);
      }

      // padding
      while (buffer.getLengthInBits() % 8 != 0) {
        buffer.putBit(false);
      }

      // padding
      while (true) {

        if (buffer.getLengthInBits() >= totalDataCount * 8) {
          break;
        }
        buffer.put(PAD0, 8);

        if (buffer.getLengthInBits() >= totalDataCount * 8) {
          break;
        }
        buffer.put(PAD1, 8);
      }

      return createBytes(buffer, rsBlocks);
    };

    _this.addData = function(data, mode) {

      mode = mode || 'Byte';

      var newData = null;

      switch(mode) {
      case 'Numeric' :
        newData = qrNumber(data);
        break;
      case 'Alphanumeric' :
        newData = qrAlphaNum(data);
        break;
      case 'Byte' :
        newData = qr8BitByte(data);
        break;
      case 'Kanji' :
        newData = qrKanji(data);
        break;
      default :
        throw 'mode:' + mode;
      }

      _dataList.push(newData);
      _dataCache = null;
    };

    _this.isDark = function(row, col) {
      if (row < 0 || _moduleCount <= row || col < 0 || _moduleCount <= col) {
        throw row + ',' + col;
      }
      return _modules[row][col];
    };

    _this.getModuleCount = function() {
      return _moduleCount;
    };

    _this.make = function() {
      if (_typeNumber < 1) {
        var typeNumber = 1;

        for (; typeNumber < 40; typeNumber++) {
          var rsBlocks = QRRSBlock.getRSBlocks(typeNumber, _errorCorrectionLevel);
          var buffer = qrBitBuffer();

          for (var i = 0; i < _dataList.length; i++) {
            var data = _dataList[i];
            buffer.put(data.getMode(), 4);
            buffer.put(data.getLength(), QRUtil.getLengthInBits(data.getMode(), typeNumber) );
            data.write(buffer);
          }

          var totalDataCount = 0;
          for (var i = 0; i < rsBlocks.length; i++) {
            totalDataCount += rsBlocks[i].dataCount;
          }

          if (buffer.getLengthInBits() <= totalDataCount * 8) {
            break;
          }
        }

        _typeNumber = typeNumber;
      }

      makeImpl(false, getBestMaskPattern() );
    };

    _this.createTableTag = function(cellSize, margin) {

      cellSize = cellSize || 2;
      margin = (typeof margin == 'undefined')? cellSize * 4 : margin;

      var qrHtml = '';

      qrHtml += '<table style="';
      qrHtml += ' border-width: 0px; border-style: none;';
      qrHtml += ' border-collapse: collapse;';
      qrHtml += ' padding: 0px; margin: ' + margin + 'px;';
      qrHtml += '">';
      qrHtml += '<tbody>';

      for (var r = 0; r < _this.getModuleCount(); r += 1) {

        qrHtml += '<tr>';

        for (var c = 0; c < _this.getModuleCount(); c += 1) {
          qrHtml += '<td style="';
          qrHtml += ' border-width: 0px; border-style: none;';
          qrHtml += ' border-collapse: collapse;';
          qrHtml += ' padding: 0px; margin: 0px;';
          qrHtml += ' width: ' + cellSize + 'px;';
          qrHtml += ' height: ' + cellSize + 'px;';
          qrHtml += ' background-color: ';
          qrHtml += _this.isDark(r, c)? '#000000' : '#ffffff';
          qrHtml += ';';
          qrHtml += '"/>';
        }

        qrHtml += '</tr>';
      }

      qrHtml += '</tbody>';
      qrHtml += '</table>';

      return qrHtml;
    };

    _this.createSvgTag = function(cellSize, margin, alt, title) {

      var opts = {};
      if (typeof arguments[0] == 'object') {
        // Called by options.
        opts = arguments[0];
        // overwrite cellSize and margin.
        cellSize = opts.cellSize;
        margin = opts.margin;
        alt = opts.alt;
        title = opts.title;
      }

      cellSize = cellSize || 2;
      margin = (typeof margin == 'undefined')? cellSize * 4 : margin;

      // Compose alt property surrogate
      alt = (typeof alt === 'string') ? {text: alt} : alt || {};
      alt.text = alt.text || null;
      alt.id = (alt.text) ? alt.id || 'qrcode-description' : null;

      // Compose title property surrogate
      title = (typeof title === 'string') ? {text: title} : title || {};
      title.text = title.text || null;
      title.id = (title.text) ? title.id || 'qrcode-title' : null;

      var size = _this.getModuleCount() * cellSize + margin * 2;
      var c, mc, r, mr, qrSvg='', rect;

      rect = 'l' + cellSize + ',0 0,' + cellSize +
        ' -' + cellSize + ',0 0,-' + cellSize + 'z ';

      qrSvg += '<svg version="1.1" xmlns="http://www.w3.org/2000/svg"';
      qrSvg += !opts.scalable ? ' width="' + size + 'px" height="' + size + 'px"' : '';
      qrSvg += ' viewBox="0 0 ' + size + ' ' + size + '" ';
      qrSvg += ' preserveAspectRatio="xMinYMin meet"';
      qrSvg += (title.text || alt.text) ? ' role="img" aria-labelledby="' +
          escapeXml([title.id, alt.id].join(' ').trim() ) + '"' : '';
      qrSvg += '>';
      qrSvg += (title.text) ? '<title id="' + escapeXml(title.id) + '">' +
          escapeXml(title.text) + '</title>' : '';
      qrSvg += (alt.text) ? '<description id="' + escapeXml(alt.id) + '">' +
          escapeXml(alt.text) + '</description>' : '';
      qrSvg += '<rect width="100%" height="100%" fill="white" cx="0" cy="0"/>';
      qrSvg += '<path d="';

      for (r = 0; r < _this.getModuleCount(); r += 1) {
        mr = r * cellSize + margin;
        for (c = 0; c < _this.getModuleCount(); c += 1) {
          if (_this.isDark(r, c) ) {
            mc = c*cellSize+margin;
            qrSvg += 'M' + mc + ',' + mr + rect;
          }
        }
      }

      qrSvg += '" stroke="transparent" fill="black"/>';
      qrSvg += '</svg>';

      return qrSvg;
    };

    _this.createDataURL = function(cellSize, margin) {

      cellSize = cellSize || 2;
      margin = (typeof margin == 'undefined')? cellSize * 4 : margin;

      var size = _this.getModuleCount() * cellSize + margin * 2;
      var min = margin;
      var max = size - margin;

      return createDataURL(size, size, function(x, y) {
        if (min <= x && x < max && min <= y && y < max) {
          var c = Math.floor( (x - min) / cellSize);
          var r = Math.floor( (y - min) / cellSize);
          return _this.isDark(r, c)? 0 : 1;
        } else {
          return 1;
        }
      } );
    };

    _this.createImgTag = function(cellSize, margin, alt) {

      cellSize = cellSize || 2;
      margin = (typeof margin == 'undefined')? cellSize * 4 : margin;

      var size = _this.getModuleCount() * cellSize + margin * 2;

      var img = '';
      img += '<img';
      img += '\u0020src="';
      img += _this.createDataURL(cellSize, margin);
      img += '"';
      img += '\u0020width="';
      img += size;
      img += '"';
      img += '\u0020height="';
      img += size;
      img += '"';
      if (alt) {
        img += '\u0020alt="';
        img += escapeXml(alt);
        img += '"';
      }
      img += '/>';

      return img;
    };

    var escapeXml = function(s) {
      var escaped = '';
      for (var i = 0; i < s.length; i += 1) {
        var c = s.charAt(i);
        switch(c) {
        case '<': escaped += '&lt;'; break;
        case '>': escaped += '&gt;'; break;
        case '&': escaped += '&amp;'; break;
        case '"': escaped += '&quot;'; break;
        default : escaped += c; break;
        }
      }
      return escaped;
    };

    var _createHalfASCII = function(margin) {
      var cellSize = 1;
      margin = (typeof margin == 'undefined')? cellSize * 2 : margin;

      var size = _this.getModuleCount() * cellSize + margin * 2;
      var min = margin;
      var max = size - margin;

      var y, x, r1, r2, p;

      var blocks = {
        '██': '█',
        '█ ': '▀',
        ' █': '▄',
        '  ': ' '
      };

      var blocksLastLineNoMargin = {
        '██': '▀',
        '█ ': '▀',
        ' █': ' ',
        '  ': ' '
      };

      var ascii = '';
      for (y = 0; y < size; y += 2) {
        r1 = Math.floor((y - min) / cellSize);
        r2 = Math.floor((y + 1 - min) / cellSize);
        for (x = 0; x < size; x += 1) {
          p = '█';

          if (min <= x && x < max && min <= y && y < max && _this.isDark(r1, Math.floor((x - min) / cellSize))) {
            p = ' ';
          }

          if (min <= x && x < max && min <= y+1 && y+1 < max && _this.isDark(r2, Math.floor((x - min) / cellSize))) {
            p += ' ';
          }
          else {
            p += '█';
          }

          // Output 2 characters per pixel, to create full square. 1 character per pixels gives only half width of square.
          ascii += (margin < 1 && y+1 >= max) ? blocksLastLineNoMargin[p] : blocks[p];
        }

        ascii += '\n';
      }

      if (size % 2 && margin > 0) {
        return ascii.substring(0, ascii.length - size - 1) + Array(size+1).join('▀');
      }

      return ascii.substring(0, ascii.length-1);
    };

    _this.createASCII = function(cellSize, margin) {
      cellSize = cellSize || 1;

      if (cellSize < 2) {
        return _createHalfASCII(margin);
      }

      cellSize -= 1;
      margin = (typeof margin == 'undefined')? cellSize * 2 : margin;

      var size = _this.getModuleCount() * cellSize + margin * 2;
      var min = margin;
      var max = size - margin;

      var y, x, r, p;

      var white = Array(cellSize+1).join('██');
      var black = Array(cellSize+1).join('  ');

      var ascii = '';
      var line = '';
      for (y = 0; y < size; y += 1) {
        r = Math.floor( (y - min) / cellSize);
        line = '';
        for (x = 0; x < size; x += 1) {
          p = 1;

          if (min <= x && x < max && min <= y && y < max && _this.isDark(r, Math.floor((x - min) / cellSize))) {
            p = 0;
          }

          // Output 2 characters per pixel, to create full square. 1 character per pixels gives only half width of square.
          line += p ? white : black;
        }

        for (r = 0; r < cellSize; r += 1) {
          ascii += line + '\n';
        }
      }

      return ascii.substring(0, ascii.length-1);
    };

    _this.renderTo2dContext = function(context, cellSize) {
      cellSize = cellSize || 2;
      var length = _this.getModuleCount();
      for (var row = 0; row < length; row++) {
        for (var col = 0; col < length; col++) {
          context.fillStyle = _this.isDark(row, col) ? 'black' : 'white';
          context.fillRect(row * cellSize, col * cellSize, cellSize, cellSize);
        }
      }
    }

    return _this;
  };

  //---------------------------------------------------------------------
  // qrcode.stringToBytes
  //---------------------------------------------------------------------

  qrcode.stringToBytesFuncs = {
    'default' : function(s) {
      var bytes = [];
      for (var i = 0; i < s.length; i += 1) {
        var c = s.charCodeAt(i);
        bytes.push(c & 0xff);
      }
      return bytes;
    }
  };

  qrcode.stringToBytes = qrcode.stringToBytesFuncs['default'];

  //---------------------------------------------------------------------
  // qrcode.createStringToBytes
  //---------------------------------------------------------------------

  /**
   * @param unicodeData base64 string of byte array.
   * [16bit Unicode],[16bit Bytes], ...
   * @param numChars
   */
  qrcode.createStringToBytes = function(unicodeData, numChars) {

    // create conversion map.

    var unicodeMap = function() {

      var bin = base64DecodeInputStream(unicodeData);
      var read = function() {
        var b = bin.read();
        if (b == -1) throw 'eof';
        return b;
      };

      var count = 0;
      var unicodeMap = {};
      while (true) {
        var b0 = bin.read();
        if (b0 == -1) break;
        var b1 = read();
        var b2 = read();
        var b3 = read();
        var k = String.fromCharCode( (b0 << 8) | b1);
        var v = (b2 << 8) | b3;
        unicodeMap[k] = v;
        count += 1;
      }
      if (count != numChars) {
        throw count + ' != ' + numChars;
      }

      return unicodeMap;
    }();

    var unknownChar = '?'.charCodeAt(0);

    return function(s) {
      var bytes = [];
      for (var i = 0; i < s.length; i += 1) {
        var c = s.charCodeAt(i);
        if (c < 128) {
          bytes.push(c);
        } else {
          var b = unicodeMap[s.charAt(i)];
          if (typeof b == 'number') {
            if ( (b & 0xff) == b) {
              // 1byte
              bytes.push(b);
            } else {
              // 2bytes
              bytes.push(b >>> 8);
              bytes.push(b & 0xff);
            }
          } else {
            bytes.push(unknownChar);
          }
        }
      }
      return bytes;
    };
  };

  //---------------------------------------------------------------------
  // QRMode
  //---------------------------------------------------------------------

  var QRMode = {
    MODE_NUMBER :    1 << 0,
    MODE_ALPHA_NUM : 1 << 1,
    MODE_8BIT_BYTE : 1 << 2,
    MODE_KANJI :     1 << 3
  };

  //---------------------------------------------------------------------
  // QRErrorCorrectionLevel
  //---------------------------------------------------------------------

  var QRErrorCorrectionLevel = {
    L : 1,
    M : 0,
    Q : 3,
    H : 2
  };

  //---------------------------------------------------------------------
  // QRMaskPattern
  //---------------------------------------------------------------------

  var QRMaskPattern = {
    PATTERN000 : 0,
    PATTERN001 : 1,
    PATTERN010 : 2,
    PATTERN011 : 3,
    PATTERN100 : 4,
    PATTERN101 : 5,
    PATTERN110 : 6,
    PATTERN111 : 7
  };

  //---------------------------------------------------------------------
  // QRUtil
  //---------------------------------------------------------------------

  var QRUtil = function() {

    var PATTERN_POSITION_TABLE = [
      [],
      [6, 18],
      [6, 22],
      [6, 26],
      [6, 30],
      [6, 34],
      [6, 22, 38],
      [6, 24, 42],
      [6, 26, 46],
      [6, 28, 50],
      [6, 30, 54],
      [6, 32, 58],
      [6, 34, 62],
      [6, 26, 46, 66],
      [6, 26, 48, 70],
      [6, 26, 50, 74],
      [6, 30, 54, 78],
      [6, 30, 56, 82],
      [6, 30, 58, 86],
      [6, 34, 62, 90],
      [6, 28, 50, 72, 94],
      [6, 26, 50, 74, 98],
      [6, 30, 54, 78, 102],
      [6, 28, 54, 80, 106],
      [6, 32, 58, 84, 110],
      [6, 30, 58, 86, 114],
      [6, 34, 62, 90, 118],
      [6, 26, 50, 74, 98, 122],
      [6, 30, 54, 78, 102, 126],
      [6, 26, 52, 78, 104, 130],
      [6, 30, 56, 82, 108, 134],
      [6, 34, 60, 86, 112, 138],
      [6, 30, 58, 86, 114, 142],
      [6, 34, 62, 90, 118, 146],
      [6, 30, 54, 78, 102, 126, 150],
      [6, 24, 50, 76, 102, 128, 154],
      [6, 28, 54, 80, 106, 132, 158],
      [6, 32, 58, 84, 110, 136, 162],
      [6, 26, 54, 82, 110, 138, 166],
      [6, 30, 58, 86, 114, 142, 170]
    ];
    var G15 = (1 << 10) | (1 << 8) | (1 << 5) | (1 << 4) | (1 << 2) | (1 << 1) | (1 << 0);
    var G18 = (1 << 12) | (1 << 11) | (1 << 10) | (1 << 9) | (1 << 8) | (1 << 5) | (1 << 2) | (1 << 0);
    var G15_MASK = (1 << 14) | (1 << 12) | (1 << 10) | (1 << 4) | (1 << 1);

    var _this = {};

    var getBCHDigit = function(data) {
      var digit = 0;
      while (data != 0) {
        digit += 1;
        data >>>= 1;
      }
      return digit;
    };

    _this.getBCHTypeInfo = function(data) {
      var d = data << 10;
      while (getBCHDigit(d) - getBCHDigit(G15) >= 0) {
        d ^= (G15 << (getBCHDigit(d) - getBCHDigit(G15) ) );
      }
      return ( (data << 10) | d) ^ G15_MASK;
    };

    _this.getBCHTypeNumber = function(data) {
      var d = data << 12;
      while (getBCHDigit(d) - getBCHDigit(G18) >= 0) {
        d ^= (G18 << (getBCHDigit(d) - getBCHDigit(G18) ) );
      }
      return (data << 12) | d;
    };

    _this.getPatternPosition = function(typeNumber) {
      return PATTERN_POSITION_TABLE[typeNumber - 1];
    };

    _this.getMaskFunction = function(maskPattern) {

      switch (maskPattern) {

      case QRMaskPattern.PATTERN000 :
        return function(i, j) { return (i + j) % 2 == 0; };
      case QRMaskPattern.PATTERN001 :
        return function(i, j) { return i % 2 == 0; };
      case QRMaskPattern.PATTERN010 :
        return function(i, j) { return j % 3 == 0; };
      case QRMaskPattern.PATTERN011 :
        return function(i, j) { return (i + j) % 3 == 0; };
      case QRMaskPattern.PATTERN100 :
        return function(i, j) { return (Math.floor(i / 2) + Math.floor(j / 3) ) % 2 == 0; };
      case QRMaskPattern.PATTERN101 :
        return function(i, j) { return (i * j) % 2 + (i * j) % 3 == 0; };
      case QRMaskPattern.PATTERN110 :
        return function(i, j) { return ( (i * j) % 2 + (i * j) % 3) % 2 == 0; };
      case QRMaskPattern.PATTERN111 :
        return function(i, j) { return ( (i * j) % 3 + (i + j) % 2) % 2 == 0; };

      default :
        throw 'bad maskPattern:' + maskPattern;
      }
    };

    _this.getErrorCorrectPolynomial = function(errorCorrectLength) {
      var a = qrPolynomial([1], 0);
      for (var i = 0; i < errorCorrectLength; i += 1) {
        a = a.multiply(qrPolynomial([1, QRMath.gexp(i)], 0) );
      }
      return a;
    };

    _this.getLengthInBits = function(mode, type) {

      if (1 <= type && type < 10) {

        // 1 - 9

        switch(mode) {
        case QRMode.MODE_NUMBER    : return 10;
        case QRMode.MODE_ALPHA_NUM : return 9;
        case QRMode.MODE_8BIT_BYTE : return 8;
        case QRMode.MODE_KANJI     : return 8;
        default :
          throw 'mode:' + mode;
        }

      } else if (type < 27) {

        // 10 - 26

        switch(mode) {
        case QRMode.MODE_NUMBER    : return 12;
        case QRMode.MODE_ALPHA_NUM : return 11;
        case QRMode.MODE_8BIT_BYTE : return 16;
        case QRMode.MODE_KANJI     : return 10;
        default :
          throw 'mode:' + mode;
        }

      } else if (type < 41) {

        // 27 - 40

        switch(mode) {
        case QRMode.MODE_NUMBER    : return 14;
        case QRMode.MODE_ALPHA_NUM : return 13;
        case QRMode.MODE_8BIT_BYTE : return 16;
        case QRMode.MODE_KANJI     : return 12;
        default :
          throw 'mode:' + mode;
        }

      } else {
        throw 'type:' + type;
      }
    };

    _this.getLostPoint = function(qrcode) {

      var moduleCount = qrcode.getModuleCount();

      var lostPoint = 0;

      // LEVEL1

      for (var row = 0; row < moduleCount; row += 1) {
        for (var col = 0; col < moduleCount; col += 1) {

          var sameCount = 0;
          var dark = qrcode.isDark(row, col);

          for (var r = -1; r <= 1; r += 1) {

            if (row + r < 0 || moduleCount <= row + r) {
              continue;
            }

            for (var c = -1; c <= 1; c += 1) {

              if (col + c < 0 || moduleCount <= col + c) {
                continue;
              }

              if (r == 0 && c == 0) {
                continue;
              }

              if (dark == qrcode.isDark(row + r, col + c) ) {
                sameCount += 1;
              }
            }
          }

          if (sameCount > 5) {
            lostPoint += (3 + sameCount - 5);
          }
        }
      };

      // LEVEL2

      for (var row = 0; row < moduleCount - 1; row += 1) {
        for (var col = 0; col < moduleCount - 1; col += 1) {
          var count = 0;
          if (qrcode.isDark(row, col) ) count += 1;
          if (qrcode.isDark(row + 1, col) ) count += 1;
          if (qrcode.isDark(row, col + 1) ) count += 1;
          if (qrcode.isDark(row + 1, col + 1) ) count += 1;
          if (count == 0 || count == 4) {
            lostPoint += 3;
          }
        }
      }

      // LEVEL3

      for (var row = 0; row < moduleCount; row += 1) {
        for (var col = 0; col < moduleCount - 6; col += 1) {
          if (qrcode.isDark(row, col)
              && !qrcode.isDark(row, col + 1)
              &&  qrcode.isDark(row, col + 2)
              &&  qrcode.isDark(row, col + 3)
              &&  qrcode.isDark(row, col + 4)
              && !qrcode.isDark(row, col + 5)
              &&  qrcode.isDark(row, col + 6) ) {
            lostPoint += 40;
          }
        }
      }

      for (var col = 0; col < moduleCount; col += 1) {
        for (var row = 0; row < moduleCount - 6; row += 1) {
          if (qrcode.isDark(row, col)
              && !qrcode.isDark(row + 1, col)
              &&  qrcode.isDark(row + 2, col)
              &&  qrcode.isDark(row + 3, col)
              &&  qrcode.isDark(row + 4, col)
              && !qrcode.isDark(row + 5, col)
              &&  qrcode.isDark(row + 6, col) ) {
            lostPoint += 40;
          }
        }
      }

      // LEVEL4

      var darkCount = 0;

      for (var col = 0; col < moduleCount; col += 1) {
        for (var row = 0; row < moduleCount; row += 1) {
          if (qrcode.isDark(row, col) ) {
            darkCount += 1;
          }
        }
      }

      var ratio = Math.abs(100 * darkCount / moduleCount / moduleCount - 50) / 5;
      lostPoint += ratio * 10;

      return lostPoint;
    };

    return _this;
  }();

  //---------------------------------------------------------------------
  // QRMath
  //---------------------------------------------------------------------

  var QRMath = function() {

    var EXP_TABLE = new Array(256);
    var LOG_TABLE = new Array(256);

    // initialize tables
    for (var i = 0; i < 8; i += 1) {
      EXP_TABLE[i] = 1 << i;
    }
    for (var i = 8; i < 256; i += 1) {
      EXP_TABLE[i] = EXP_TABLE[i - 4]
        ^ EXP_TABLE[i - 5]
        ^ EXP_TABLE[i - 6]
        ^ EXP_TABLE[i - 8];
    }
    for (var i = 0; i < 255; i += 1) {
      LOG_TABLE[EXP_TABLE[i] ] = i;
    }

    var _this = {};

    _this.glog = function(n) {

      if (n < 1) {
        throw 'glog(' + n + ')';
      }

      return LOG_TABLE[n];
    };

    _this.gexp = function(n) {

      while (n < 0) {
        n += 255;
      }

      while (n >= 256) {
        n -= 255;
      }

      return EXP_TABLE[n];
    };

    return _this;
  }();

  //---------------------------------------------------------------------
  // qrPolynomial
  //---------------------------------------------------------------------

  function qrPolynomial(num, shift) {

    if (typeof num.length == 'undefined') {
      throw num.length + '/' + shift;
    }

    var _num = function() {
      var offset = 0;
      while (offset < num.length && num[offset] == 0) {
        offset += 1;
      }
      var _num = new Array(num.length - offset + shift);
      for (var i = 0; i < num.length - offset; i += 1) {
        _num[i] = num[i + offset];
      }
      return _num;
    }();

    var _this = {};

    _this.getAt = function(index) {
      return _num[index];
    };

    _this.getLength = function() {
      return _num.length;
    };

    _this.multiply = function(e) {

      var num = new Array(_this.getLength() + e.getLength() - 1);

      for (var i = 0; i < _this.getLength(); i += 1) {
        for (var j = 0; j < e.getLength(); j += 1) {
          num[i + j] ^= QRMath.gexp(QRMath.glog(_this.getAt(i) ) + QRMath.glog(e.getAt(j) ) );
        }
      }

      return qrPolynomial(num, 0);
    };

    _this.mod = function(e) {

      if (_this.getLength() - e.getLength() < 0) {
        return _this;
      }

      var ratio = QRMath.glog(_this.getAt(0) ) - QRMath.glog(e.getAt(0) );

      var num = new Array(_this.getLength() );
      for (var i = 0; i < _this.getLength(); i += 1) {
        num[i] = _this.getAt(i);
      }

      for (var i = 0; i < e.getLength(); i += 1) {
        num[i] ^= QRMath.gexp(QRMath.glog(e.getAt(i) ) + ratio);
      }

      // recursive call
      return qrPolynomial(num, 0).mod(e);
    };

    return _this;
  };

  //---------------------------------------------------------------------
  // QRRSBlock
  //---------------------------------------------------------------------

  var QRRSBlock = function() {

    var RS_BLOCK_TABLE = [

      // L
      // M
      // Q
      // H

      // 1
      [1, 26, 19],
      [1, 26, 16],
      [1, 26, 13],
      [1, 26, 9],

      // 2
      [1, 44, 34],
      [1, 44, 28],
      [1, 44, 22],
      [1, 44, 16],

      // 3
      [1, 70, 55],
      [1, 70, 44],
      [2, 35, 17],
      [2, 35, 13],

      // 4
      [1, 100, 80],
      [2, 50, 32],
      [2, 50, 24],
      [4, 25, 9],

      // 5
      [1, 134, 108],
      [2, 67, 43],
      [2, 33, 15, 2, 34, 16],
      [2, 33, 11, 2, 34, 12],

      // 6
      [2, 86, 68],
      [4, 43, 27],
      [4, 43, 19],
      [4, 43, 15],

      // 7
      [2, 98, 78],
      [4, 49, 31],
      [2, 32, 14, 4, 33, 15],
      [4, 39, 13, 1, 40, 14],

      // 8
      [2, 121, 97],
      [2, 60, 38, 2, 61, 39],
      [4, 40, 18, 2, 41, 19],
      [4, 40, 14, 2, 41, 15],

      // 9
      [2, 146, 116],
      [3, 58, 36, 2, 59, 37],
      [4, 36, 16, 4, 37, 17],
      [4, 36, 12, 4, 37, 13],

      // 10
      [2, 86, 68, 2, 87, 69],
      [4, 69, 43, 1, 70, 44],
      [6, 43, 19, 2, 44, 20],
      [6, 43, 15, 2, 44, 16],

      // 11
      [4, 101, 81],
      [1, 80, 50, 4, 81, 51],
      [4, 50, 22, 4, 51, 23],
      [3, 36, 12, 8, 37, 13],

      // 12
      [2, 116, 92, 2, 117, 93],
      [6, 58, 36, 2, 59, 37],
      [4, 46, 20, 6, 47, 21],
      [7, 42, 14, 4, 43, 15],

      // 13
      [4, 133, 107],
      [8, 59, 37, 1, 60, 38],
      [8, 44, 20, 4, 45, 21],
      [12, 33, 11, 4, 34, 12],

      // 14
      [3, 145, 115, 1, 146, 116],
      [4, 64, 40, 5, 65, 41],
      [11, 36, 16, 5, 37, 17],
      [11, 36, 12, 5, 37, 13],

      // 15
      [5, 109, 87, 1, 110, 88],
      [5, 65, 41, 5, 66, 42],
      [5, 54, 24, 7, 55, 25],
      [11, 36, 12, 7, 37, 13],

      // 16
      [5, 122, 98, 1, 123, 99],
      [7, 73, 45, 3, 74, 46],
      [15, 43, 19, 2, 44, 20],
      [3, 45, 15, 13, 46, 16],

      // 17
      [1, 135, 107, 5, 136, 108],
      [10, 74, 46, 1, 75, 47],
      [1, 50, 22, 15, 51, 23],
      [2, 42, 14, 17, 43, 15],

      // 18
      [5, 150, 120, 1, 151, 121],
      [9, 69, 43, 4, 70, 44],
      [17, 50, 22, 1, 51, 23],
      [2, 42, 14, 19, 43, 15],

      // 19
      [3, 141, 113, 4, 142, 114],
      [3, 70, 44, 11, 71, 45],
      [17, 47, 21, 4, 48, 22],
      [9, 39, 13, 16, 40, 14],

      // 20
      [3, 135, 107, 5, 136, 108],
      [3, 67, 41, 13, 68, 42],
      [15, 54, 24, 5, 55, 25],
      [15, 43, 15, 10, 44, 16],

      // 21
      [4, 144, 116, 4, 145, 117],
      [17, 68, 42],
      [17, 50, 22, 6, 51, 23],
      [19, 46, 16, 6, 47, 17],

      // 22
      [2, 139, 111, 7, 140, 112],
      [17, 74, 46],
      [7, 54, 24, 16, 55, 25],
      [34, 37, 13],

      // 23
      [4, 151, 121, 5, 152, 122],
      [4, 75, 47, 14, 76, 48],
      [11, 54, 24, 14, 55, 25],
      [16, 45, 15, 14, 46, 16],

      // 24
      [6, 147, 117, 4, 148, 118],
      [6, 73, 45, 14, 74, 46],
      [11, 54, 24, 16, 55, 25],
      [30, 46, 16, 2, 47, 17],

      // 25
      [8, 132, 106, 4, 133, 107],
      [8, 75, 47, 13, 76, 48],
      [7, 54, 24, 22, 55, 25],
      [22, 45, 15, 13, 46, 16],

      // 26
      [10, 142, 114, 2, 143, 115],
      [19, 74, 46, 4, 75, 47],
      [28, 50, 22, 6, 51, 23],
      [33, 46, 16, 4, 47, 17],

      // 27
      [8, 152, 122, 4, 153, 123],
      [22, 73, 45, 3, 74, 46],
      [8, 53, 23, 26, 54, 24],
      [12, 45, 15, 28, 46, 16],

      // 28
      [3, 147, 117, 10, 148, 118],
      [3, 73, 45, 23, 74, 46],
      [4, 54, 24, 31, 55, 25],
      [11, 45, 15, 31, 46, 16],

      // 29
      [7, 146, 116, 7, 147, 117],
      [21, 73, 45, 7, 74, 46],
      [1, 53, 23, 37, 54, 24],
      [19, 45, 15, 26, 46, 16],

      // 30
      [5, 145, 115, 10, 146, 116],
      [19, 75, 47, 10, 76, 48],
      [15, 54, 24, 25, 55, 25],
      [23, 45, 15, 25, 46, 16],

      // 31
      [13, 145, 115, 3, 146, 116],
      [2, 74, 46, 29, 75, 47],
      [42, 54, 24, 1, 55, 25],
      [23, 45, 15, 28, 46, 16],

      // 32
      [17, 145, 115],
      [10, 74, 46, 23, 75, 47],
      [10, 54, 24, 35, 55, 25],
      [19, 45, 15, 35, 46, 16],

      // 33
      [17, 145, 115, 1, 146, 116],
      [14, 74, 46, 21, 75, 47],
      [29, 54, 24, 19, 55, 25],
      [11, 45, 15, 46, 46, 16],

      // 34
      [13, 145, 115, 6, 146, 116],
      [14, 74, 46, 23, 75, 47],
      [44, 54, 24, 7, 55, 25],
      [59, 46, 16, 1, 47, 17],

      // 35
      [12, 151, 121, 7, 152, 122],
      [12, 75, 47, 26, 76, 48],
      [39, 54, 24, 14, 55, 25],
      [22, 45, 15, 41, 46, 16],

      // 36
      [6, 151, 121, 14, 152, 122],
      [6, 75, 47, 34, 76, 48],
      [46, 54, 24, 10, 55, 25],
      [2, 45, 15, 64, 46, 16],

      // 37
      [17, 152, 122, 4, 153, 123],
      [29, 74, 46, 14, 75, 47],
      [49, 54, 24, 10, 55, 25],
      [24, 45, 15, 46, 46, 16],

      // 38
      [4, 152, 122, 18, 153, 123],
      [13, 74, 46, 32, 75, 47],
      [48, 54, 24, 14, 55, 25],
      [42, 45, 15, 32, 46, 16],

      // 39
      [20, 147, 117, 4, 148, 118],
      [40, 75, 47, 7, 76, 48],
      [43, 54, 24, 22, 55, 25],
      [10, 45, 15, 67, 46, 16],

      // 40
      [19, 148, 118, 6, 149, 119],
      [18, 75, 47, 31, 76, 48],
      [34, 54, 24, 34, 55, 25],
      [20, 45, 15, 61, 46, 16]
    ];

    var qrRSBlock = function(totalCount, dataCount) {
      var _this = {};
      _this.totalCount = totalCount;
      _this.dataCount = dataCount;
      return _this;
    };

    var _this = {};

    var getRsBlockTable = function(typeNumber, errorCorrectionLevel) {

      switch(errorCorrectionLevel) {
      case QRErrorCorrectionLevel.L :
        return RS_BLOCK_TABLE[(typeNumber - 1) * 4 + 0];
      case QRErrorCorrectionLevel.M :
        return RS_BLOCK_TABLE[(typeNumber - 1) * 4 + 1];
      case QRErrorCorrectionLevel.Q :
        return RS_BLOCK_TABLE[(typeNumber - 1) * 4 + 2];
      case QRErrorCorrectionLevel.H :
        return RS_BLOCK_TABLE[(typeNumber - 1) * 4 + 3];
      default :
        return undefined;
      }
    };

    _this.getRSBlocks = function(typeNumber, errorCorrectionLevel) {

      var rsBlock = getRsBlockTable(typeNumber, errorCorrectionLevel);

      if (typeof rsBlock == 'undefined') {
        throw 'bad rs block @ typeNumber:' + typeNumber +
            '/errorCorrectionLevel:' + errorCorrectionLevel;
      }

      var length = rsBlock.length / 3;

      var list = [];

      for (var i = 0; i < length; i += 1) {

        var count = rsBlock[i * 3 + 0];
        var totalCount = rsBlock[i * 3 + 1];
        var dataCount = rsBlock[i * 3 + 2];

        for (var j = 0; j < count; j += 1) {
          list.push(qrRSBlock(totalCount, dataCount) );
        }
      }

      return list;
    };

    return _this;
  }();

  //---------------------------------------------------------------------
  // qrBitBuffer
  //---------------------------------------------------------------------

  var qrBitBuffer = function() {

    var _buffer = [];
    var _length = 0;

    var _this = {};

    _this.getBuffer = function() {
      return _buffer;
    };

    _this.getAt = function(index) {
      var bufIndex = Math.floor(index / 8);
      return ( (_buffer[bufIndex] >>> (7 - index % 8) ) & 1) == 1;
    };

    _this.put = function(num, length) {
      for (var i = 0; i < length; i += 1) {
        _this.putBit( ( (num >>> (length - i - 1) ) & 1) == 1);
      }
    };

    _this.getLengthInBits = function() {
      return _length;
    };

    _this.putBit = function(bit) {

      var bufIndex = Math.floor(_length / 8);
      if (_buffer.length <= bufIndex) {
        _buffer.push(0);
      }

      if (bit) {
        _buffer[bufIndex] |= (0x80 >>> (_length % 8) );
      }

      _length += 1;
    };

    return _this;
  };

  //---------------------------------------------------------------------
  // qrNumber
  //---------------------------------------------------------------------

  var qrNumber = function(data) {

    var _mode = QRMode.MODE_NUMBER;
    var _data = data;

    var _this = {};

    _this.getMode = function() {
      return _mode;
    };

    _this.getLength = function(buffer) {
      return _data.length;
    };

    _this.write = function(buffer) {

      var data = _data;

      var i = 0;

      while (i + 2 < data.length) {
        buffer.put(strToNum(data.substring(i, i + 3) ), 10);
        i += 3;
      }

      if (i < data.length) {
        if (data.length - i == 1) {
          buffer.put(strToNum(data.substring(i, i + 1) ), 4);
        } else if (data.length - i == 2) {
          buffer.put(strToNum(data.substring(i, i + 2) ), 7);
        }
      }
    };

    var strToNum = function(s) {
      var num = 0;
      for (var i = 0; i < s.length; i += 1) {
        num = num * 10 + chatToNum(s.charAt(i) );
      }
      return num;
    };

    var chatToNum = function(c) {
      if ('0' <= c && c <= '9') {
        return c.charCodeAt(0) - '0'.charCodeAt(0);
      }
      throw 'illegal char :' + c;
    };

    return _this;
  };

  //---------------------------------------------------------------------
  // qrAlphaNum
  //---------------------------------------------------------------------

  var qrAlphaNum = function(data) {

    var _mode = QRMode.MODE_ALPHA_NUM;
    var _data = data;

    var _this = {};

    _this.getMode = function() {
      return _mode;
    };

    _this.getLength = function(buffer) {
      return _data.length;
    };

    _this.write = function(buffer) {

      var s = _data;

      var i = 0;

      while (i + 1 < s.length) {
        buffer.put(
          getCode(s.charAt(i) ) * 45 +
          getCode(s.charAt(i + 1) ), 11);
        i += 2;
      }

      if (i < s.length) {
        buffer.put(getCode(s.charAt(i) ), 6);
      }
    };

    var getCode = function(c) {

      if ('0' <= c && c <= '9') {
        return c.charCodeAt(0) - '0'.charCodeAt(0);
      } else if ('A' <= c && c <= 'Z') {
        return c.charCodeAt(0) - 'A'.charCodeAt(0) + 10;
      } else {
        switch (c) {
        case ' ' : return 36;
        case '$' : return 37;
        case '%' : return 38;
        case '*' : return 39;
        case '+' : return 40;
        case '-' : return 41;
        case '.' : return 42;
        case '/' : return 43;
        case ':' : return 44;
        default :
          throw 'illegal char :' + c;
        }
      }
    };

    return _this;
  };

  //---------------------------------------------------------------------
  // qr8BitByte
  //---------------------------------------------------------------------

  var qr8BitByte = function(data) {

    var _mode = QRMode.MODE_8BIT_BYTE;
    var _data = data;
    var _bytes = qrcode.stringToBytes(data);

    var _this = {};

    _this.getMode = function() {
      return _mode;
    };

    _this.getLength = function(buffer) {
      return _bytes.length;
    };

    _this.write = function(buffer) {
      for (var i = 0; i < _bytes.length; i += 1) {
        buffer.put(_bytes[i], 8);
      }
    };

    return _this;
  };

  //---------------------------------------------------------------------
  // qrKanji
  //---------------------------------------------------------------------

  var qrKanji = function(data) {

    var _mode = QRMode.MODE_KANJI;
    var _data = data;

    var stringToBytes = qrcode.stringToBytesFuncs['SJIS'];
    if (!stringToBytes) {
      throw 'sjis not supported.';
    }
    !function(c, code) {
      // self test for sjis support.
      var test = stringToBytes(c);
      if (test.length != 2 || ( (test[0] << 8) | test[1]) != code) {
        throw 'sjis not supported.';
      }
    }('\u53cb', 0x9746);

    var _bytes = stringToBytes(data);

    var _this = {};

    _this.getMode = function() {
      return _mode;
    };

    _this.getLength = function(buffer) {
      return ~~(_bytes.length / 2);
    };

    _this.write = function(buffer) {

      var data = _bytes;

      var i = 0;

      while (i + 1 < data.length) {

        var c = ( (0xff & data[i]) << 8) | (0xff & data[i + 1]);

        if (0x8140 <= c && c <= 0x9FFC) {
          c -= 0x8140;
        } else if (0xE040 <= c && c <= 0xEBBF) {
          c -= 0xC140;
        } else {
          throw 'illegal char at ' + (i + 1) + '/' + c;
        }

        c = ( (c >>> 8) & 0xff) * 0xC0 + (c & 0xff);

        buffer.put(c, 13);

        i += 2;
      }

      if (i < data.length) {
        throw 'illegal char at ' + (i + 1);
      }
    };

    return _this;
  };

  //=====================================================================
  // GIF Support etc.
  //

  //---------------------------------------------------------------------
  // byteArrayOutputStream
  //---------------------------------------------------------------------

  var byteArrayOutputStream = function() {

    var _bytes = [];

    var _this = {};

    _this.writeByte = function(b) {
      _bytes.push(b & 0xff);
    };

    _this.writeShort = function(i) {
      _this.writeByte(i);
      _this.writeByte(i >>> 8);
    };

    _this.writeBytes = function(b, off, len) {
      off = off || 0;
      len = len || b.length;
      for (var i = 0; i < len; i += 1) {
        _this.writeByte(b[i + off]);
      }
    };

    _this.writeString = function(s) {
      for (var i = 0; i < s.length; i += 1) {
        _this.writeByte(s.charCodeAt(i) );
      }
    };

    _this.toByteArray = function() {
      return _bytes;
    };

    _this.toString = function() {
      var s = '';
      s += '[';
      for (var i = 0; i < _bytes.length; i += 1) {
        if (i > 0) {
          s += ',';
        }
        s += _bytes[i];
      }
      s += ']';
      return s;
    };

    return _this;
  };

  //---------------------------------------------------------------------
  // base64EncodeOutputStream
  //---------------------------------------------------------------------

  var base64EncodeOutputStream = function() {

    var _buffer = 0;
    var _buflen = 0;
    var _length = 0;
    var _base64 = '';

    var _this = {};

    var writeEncoded = function(b) {
      _base64 += String.fromCharCode(encode(b & 0x3f) );
    };

    var encode = function(n) {
      if (n < 0) {
        // error.
      } else if (n < 26) {
        return 0x41 + n;
      } else if (n < 52) {
        return 0x61 + (n - 26);
      } else if (n < 62) {
        return 0x30 + (n - 52);
      } else if (n == 62) {
        return 0x2b;
      } else if (n == 63) {
        return 0x2f;
      }
      throw 'n:' + n;
    };

    _this.writeByte = function(n) {

      _buffer = (_buffer << 8) | (n & 0xff);
      _buflen += 8;
      _length += 1;

      while (_buflen >= 6) {
        writeEncoded(_buffer >>> (_buflen - 6) );
        _buflen -= 6;
      }
    };

    _this.flush = function() {

      if (_buflen > 0) {
        writeEncoded(_buffer << (6 - _buflen) );
        _buffer = 0;
        _buflen = 0;
      }

      if (_length % 3 != 0) {
        // padding
        var padlen = 3 - _length % 3;
        for (var i = 0; i < padlen; i += 1) {
          _base64 += '=';
        }
      }
    };

    _this.toString = function() {
      return _base64;
    };

    return _this;
  };

  //---------------------------------------------------------------------
  // base64DecodeInputStream
  //---------------------------------------------------------------------

  var base64DecodeInputStream = function(str) {

    var _str = str;
    var _pos = 0;
    var _buffer = 0;
    var _buflen = 0;

    var _this = {};

    _this.read = function() {

      while (_buflen < 8) {

        if (_pos >= _str.length) {
          if (_buflen == 0) {
            return -1;
          }
          throw 'unexpected end of file./' + _buflen;
        }

        var c = _str.charAt(_pos);
        _pos += 1;

        if (c == '=') {
          _buflen = 0;
          return -1;
        } else if (c.match(/^\s$/) ) {
          // ignore if whitespace.
          continue;
        }

        _buffer = (_buffer << 6) | decode(c.charCodeAt(0) );
        _buflen += 6;
      }

      var n = (_buffer >>> (_buflen - 8) ) & 0xff;
      _buflen -= 8;
      return n;
    };

    var decode = function(c) {
      if (0x41 <= c && c <= 0x5a) {
        return c - 0x41;
      } else if (0x61 <= c && c <= 0x7a) {
        return c - 0x61 + 26;
      } else if (0x30 <= c && c <= 0x39) {
        return c - 0x30 + 52;
      } else if (c == 0x2b) {
        return 62;
      } else if (c == 0x2f) {
        return 63;
      } else {
        throw 'c:' + c;
      }
    };

    return _this;
  };

  //---------------------------------------------------------------------
  // gifImage (B/W)
  //---------------------------------------------------------------------

  var gifImage = function(width, height) {

    var _width = width;
    var _height = height;
    var _data = new Array(width * height);

    var _this = {};

    _this.setPixel = function(x, y, pixel) {
      _data[y * _width + x] = pixel;
    };

    _this.write = function(out) {

      //---------------------------------
      // GIF Signature

      out.writeString('GIF87a');

      //---------------------------------
      // Screen Descriptor

      out.writeShort(_width);
      out.writeShort(_height);

      out.writeByte(0x80); // 2bit
      out.writeByte(0);
      out.writeByte(0);

      //---------------------------------
      // Global Color Map

      // black
      out.writeByte(0x00);
      out.writeByte(0x00);
      out.writeByte(0x00);

      // white
      out.writeByte(0xff);
      out.writeByte(0xff);
      out.writeByte(0xff);

      //---------------------------------
      // Image Descriptor

      out.writeString(',');
      out.writeShort(0);
      out.writeShort(0);
      out.writeShort(_width);
      out.writeShort(_height);
      out.writeByte(0);

      //---------------------------------
      // Local Color Map

      //---------------------------------
      // Raster Data

      var lzwMinCodeSize = 2;
      var raster = getLZWRaster(lzwMinCodeSize);

      out.writeByte(lzwMinCodeSize);

      var offset = 0;

      while (raster.length - offset > 255) {
        out.writeByte(255);
        out.writeBytes(raster, offset, 255);
        offset += 255;
      }

      out.writeByte(raster.length - offset);
      out.writeBytes(raster, offset, raster.length - offset);
      out.writeByte(0x00);

      //---------------------------------
      // GIF Terminator
      out.writeString(';');
    };

    var bitOutputStream = function(out) {

      var _out = out;
      var _bitLength = 0;
      var _bitBuffer = 0;

      var _this = {};

      _this.write = function(data, length) {

        if ( (data >>> length) != 0) {
          throw 'length over';
        }

        while (_bitLength + length >= 8) {
          _out.writeByte(0xff & ( (data << _bitLength) | _bitBuffer) );
          length -= (8 - _bitLength);
          data >>>= (8 - _bitLength);
          _bitBuffer = 0;
          _bitLength = 0;
        }

        _bitBuffer = (data << _bitLength) | _bitBuffer;
        _bitLength = _bitLength + length;
      };

      _this.flush = function() {
        if (_bitLength > 0) {
          _out.writeByte(_bitBuffer);
        }
      };

      return _this;
    };

    var getLZWRaster = function(lzwMinCodeSize) {

      var clearCode = 1 << lzwMinCodeSize;
      var endCode = (1 << lzwMinCodeSize) + 1;
      var bitLength = lzwMinCodeSize + 1;

      // Setup LZWTable
      var table = lzwTable();

      for (var i = 0; i < clearCode; i += 1) {
        table.add(String.fromCharCode(i) );
      }
      table.add(String.fromCharCode(clearCode) );
      table.add(String.fromCharCode(endCode) );

      var byteOut = byteArrayOutputStream();
      var bitOut = bitOutputStream(byteOut);

      // clear code
      bitOut.write(clearCode, bitLength);

      var dataIndex = 0;

      var s = String.fromCharCode(_data[dataIndex]);
      dataIndex += 1;

      while (dataIndex < _data.length) {

        var c = String.fromCharCode(_data[dataIndex]);
        dataIndex += 1;

        if (table.contains(s + c) ) {

          s = s + c;

        } else {

          bitOut.write(table.indexOf(s), bitLength);

          if (table.size() < 0xfff) {

            if (table.size() == (1 << bitLength) ) {
              bitLength += 1;
            }

            table.add(s + c);
          }

          s = c;
        }
      }

      bitOut.write(table.indexOf(s), bitLength);

      // end code
      bitOut.write(endCode, bitLength);

      bitOut.flush();

      return byteOut.toByteArray();
    };

    var lzwTable = function() {

      var _map = {};
      var _size = 0;

      var _this = {};

      _this.add = function(key) {
        if (_this.contains(key) ) {
          throw 'dup key:' + key;
        }
        _map[key] = _size;
        _size += 1;
      };

      _this.size = function() {
        return _size;
      };

      _this.indexOf = function(key) {
        return _map[key];
      };

      _this.contains = function(key) {
        return typeof _map[key] != 'undefined';
      };

      return _this;
    };

    return _this;
  };

  var createDataURL = function(width, height, getPixel) {
    var gif = gifImage(width, height);
    for (var y = 0; y < height; y += 1) {
      for (var x = 0; x < width; x += 1) {
        gif.setPixel(x, y, getPixel(x, y) );
      }
    }

    var b = byteArrayOutputStream();
    gif.write(b);

    var base64 = base64EncodeOutputStream();
    var bytes = b.toByteArray();
    for (var i = 0; i < bytes.length; i += 1) {
      base64.writeByte(bytes[i]);
    }
    base64.flush();

    return 'data:image/gif;base64,' + base64;
  };

  //---------------------------------------------------------------------
  // returns qrcode function.

  return qrcode;
}();

// multibyte support
!function() {

  qrcode.stringToBytesFuncs['UTF-8'] = function(s) {
    // http://stackoverflow.com/questions/18729405/how-to-convert-utf8-string-to-byte-array
    function toUTF8Array(str) {
      var utf8 = [];
      for (var i=0; i < str.length; i++) {
        var charcode = str.charCodeAt(i);
        if (charcode < 0x80) utf8.push(charcode);
        else if (charcode < 0x800) {
          utf8.push(0xc0 | (charcode >> 6),
              0x80 | (charcode & 0x3f));
        }
        else if (charcode < 0xd800 || charcode >= 0xe000) {
          utf8.push(0xe0 | (charcode >> 12),
              0x80 | ((charcode>>6) & 0x3f),
              0x80 | (charcode & 0x3f));
        }
        // surrogate pair
        else {
          i++;
          // UTF-16 encodes 0x10000-0x10FFFF by
          // subtracting 0x10000 and splitting the
          // 20 bits of 0x0-0xFFFFF into two halves
          charcode = 0x10000 + (((charcode & 0x3ff)<<10)
            | (str.charCodeAt(i) & 0x3ff));
          utf8.push(0xf0 | (charcode >>18),
              0x80 | ((charcode>>12) & 0x3f),
              0x80 | ((charcode>>6) & 0x3f),
              0x80 | (charcode & 0x3f));
        }
      }
      return utf8;
    }
    return toUTF8Array(s);
  };

}();
  // ---------- end of vendored QR Code Generator ----------

  // ---------- start ----------
  function tick() { setText($("clock"), fmtTime(Date.now())); }
  var appStarted = false;   // intervals are set up once (the player has its own `started`)
  function start() {
    showTab(me.prefs.start_view === "guide" ? "guide" : "home");
    homeMode = "hero";
    render(true);
    refresh(true);
    if (appStarted) return;
    appStarted = true;
    tick();
    setInterval(tick, 10000);
    setInterval(function () { if (mode === "app") refresh(false); }, 120000);
    setInterval(function () { if (!playing && mode === "app") render(false); }, 60000);
  }

  function enterApp() {
    siStop();
    mode = "app";
    passView = false;
    channels = []; programmes = []; loaded = false; error = null; lastSig = "";
    show($("signin"), false);
    show($("views"), true); show($("rail"), true);
    blurAll();
    renderMe();
    start();
    syncMe();
    offerUpdate();
    rcStart();
    rcChanged();
  }

  // Splash (static DOM in index.html, fresh installs only): fade in 300 ms, hold at least
  // 500 ms after it and until the session check ends (at most 3 s), then crossfade (250 ms).
  function launch() {
    var sp = $("splash"), holdUntil = T0 + (sp ? 800 : 0), checked = !signedIn(), gone = false;
    function go(force) {
      if (gone || (!force && (!checked || Date.now() < holdUntil))) return;
      gone = true;
      if (sp) {
        addClass($("ui"), "fadein");
        addClass(sp, "out");
        setTimeout(function () { if (sp.parentNode) sp.parentNode.removeChild(sp); }, 300);
      }
      if (signedIn()) enterApp(); else showSignin();
    }
    if (!checked) {
      // Every launch: token refresh (or the one-time v1 upgrade). 401 signs out; offline keeps the key.
      refreshSession(function (err, auth) {
        checked = true;
        if (auth) { signOutLocal(); if (gone && mode === "app") { stop(); showSignin(); } }
        go(false);
      });
    }
    if (!sp && signedIn()) go(true);   // older install without a splash: open Home at once, as before
    setTimeout(function () { go(false); }, Math.max(0, holdUntil - Date.now()));
    setTimeout(function () { go(true); }, sp ? Math.max(0, T0 + 3000 - Date.now()) : 0);
  }

  window.WatchyTest = { parseM3U: parseM3U, parseXmltv: parseXmltv, buildGames: buildGames,
    streamUrl: streamUrl, channelKey: channelKey, preferredFormat: preferredFormat,
    refreshSession: refreshSession, loginPassword: loginPassword, doSignOut: doSignOut, get: get,
    startCode: startCode, signedIn: signedIn, token: token,
    parsePreviews: parsePreviews, matchPreview: matchPreview, previewLine1: previewLine1, previewBody: previewBody,
    me: me, syncMe: syncMe, normPrefs: normPrefs, normProfile: normProfile, avatarToneIdx: avatarToneIdx, avatarLetter: avatarLetter,
    favouriteFirst: favouriteFirst, pickFeed: pickFeed, fmtTime: fmtTime, prefsSummary: prefsSummary,
    remote: { start: rcStart, stop: rcStop, state: rcState, handle: rcHandle } };
  launch();
})();
