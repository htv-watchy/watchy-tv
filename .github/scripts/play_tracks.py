#!/usr/bin/env python3
"""List the Google Play tracks of a package and check that one exists.

Usage: play_tracks.py <package> [<track>]
Reads the service account JSON key from $PLAY_SERVICE_ACCOUNT_JSON. Opens a Play edit, lists its
tracks (form factor tracks are prefixed, e.g. "tv:internal"), and deletes the edit, so nothing changes.
Exits 1 if the package isn't reachable or <track> isn't one of its tracks. Stdlib + openssl only.
"""
import base64, json, os, subprocess, sys, tempfile, time, urllib.error, urllib.parse, urllib.request

API = "https://androidpublisher.googleapis.com/androidpublisher/v3/applications/"


def b64(data):
    return base64.urlsafe_b64encode(data).rstrip(b"=")


def token(sa):
    now = int(time.time())
    head = b64(json.dumps({"alg": "RS256", "typ": "JWT"}).encode())
    claims = b64(json.dumps({
        "iss": sa["client_email"], "scope": "https://www.googleapis.com/auth/androidpublisher",
        "aud": sa["token_uri"], "iat": now, "exp": now + 600}).encode())
    msg = head + b"." + claims
    with tempfile.NamedTemporaryFile("w", delete=False) as k:
        k.write(sa["private_key"])
    try:
        sig = subprocess.run(["openssl", "dgst", "-sha256", "-sign", k.name], input=msg,
                             capture_output=True, check=True).stdout
    finally:
        os.unlink(k.name)
    body = urllib.parse.urlencode({"grant_type": "urn:ietf:params:oauth:grant-type:jwt-bearer",
                                   "assertion": (msg + b"." + b64(sig)).decode()}).encode()
    with urllib.request.urlopen(sa["token_uri"], body) as r:
        return json.load(r)["access_token"]


def call(method, url, tok):
    req = urllib.request.Request(url, method=method, headers={"Authorization": "Bearer " + tok})
    if method == "POST":
        req.data = b""
    with urllib.request.urlopen(req) as r:
        raw = r.read()
        return json.loads(raw) if raw else {}


def main():
    pkg = sys.argv[1]
    want = sys.argv[2] if len(sys.argv) > 2 else None
    tok = token(json.loads(os.environ["PLAY_SERVICE_ACCOUNT_JSON"]))
    try:
        edit = call("POST", API + pkg + "/edits", tok)["id"]
    except urllib.error.HTTPError as e:
        print("::error::Play API can't open %s (HTTP %s): %s. Check the package exists and the service "
              "account has access to it in Play Console > Users and permissions." % (pkg, e.code, e.read().decode()[:300]))
        return 1
    try:
        tracks = call("GET", API + pkg + "/edits/" + edit + "/tracks", tok).get("tracks", [])
    finally:
        try:
            call("DELETE", API + pkg + "/edits/" + edit, tok)
        except urllib.error.HTTPError:
            pass
    print("Tracks for %s:" % pkg)
    for t in tracks:
        latest = [(r.get("name"), r.get("status"), r.get("versionCodes")) for r in t.get("releases", [])]
        print("  %-24s %s" % (t["track"], latest))
    if want and want not in [t["track"] for t in tracks]:
        print("::error::Track \"%s\" is not one of: %s" % (want, ", ".join(t["track"] for t in tracks)))
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
