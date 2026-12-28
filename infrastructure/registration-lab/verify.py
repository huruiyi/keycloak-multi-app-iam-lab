"""Isolated lab only. No external addresses, no environment credential inputs."""
import base64
import concurrent.futures
import http.cookiejar
import json
import pathlib
import sys
import threading
import time
import urllib.error
import urllib.parse
import urllib.request
from html.parser import HTMLParser

KC = "http://keycloak:8080"
REALM = "registration-lab"
ADMIN = KC + "/admin/realms/" + REALM
MARKER = "ssoRegistrationAttempt"
PASSWORD = "Lab-test-password-123!"
EVIDENCE = pathlib.Path("/evidence")


class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        return None


def opener(jar=None):
    handlers = [urllib.request.ProxyHandler({}), NoRedirect()]
    if jar is not None:
        handlers.append(urllib.request.HTTPCookieProcessor(jar))
    return urllib.request.build_opener(*handlers)


def exchange(url, *, method="GET", form=None, payload=None, token=None, session=None, timeout=20, accept="application/json"):
    headers = {"Accept": accept}
    body = None
    if form is not None:
        body = urllib.parse.urlencode(form).encode()
        headers["Content-Type"] = "application/x-www-form-urlencoded"
    if payload is not None:
        body = json.dumps(payload).encode()
        headers["Content-Type"] = "application/json"
    if token:
        headers["Authorization"] = "Bearer " + token
    req = urllib.request.Request(url, body, headers, method=method)
    try:
        with (session or opener()).open(req, timeout=timeout) as response:
            return response.status, response.headers, response.read()
    except urllib.error.HTTPError as err:
        with err:
            return err.code, err.headers, err.read()


def json_ok(result, allowed=(200,)):
    status, _, body = result
    if status not in allowed:
        raise AssertionError(f"Unexpected HTTP {status} (response body withheld)")
    return json.loads(body) if body else None


def token(realm, client, username, password):
    return json_ok(exchange(
        KC + "/realms/" + realm + "/protocol/openid-connect/token",
        method="POST", form={"grant_type": "password", "client_id": client,
                             "username": username, "password": password}))["access_token"]


def admin_token():
    return token("master", "admin-cli", "regadmin", "regadmin-only-password")


def wait(url, seconds=180):
    limit = time.monotonic() + seconds
    while time.monotonic() < limit:
        try:
            if exchange(url, timeout=3, accept="text/html" if "/users/register" in url else "application/json")[0] == 200:
                return
        except (OSError, urllib.error.URLError):
            pass
        time.sleep(2)
    raise AssertionError(f"Service did not become ready: {url}")


def setup():
    wait(KC + "/realms/" + REALM + "/.well-known/openid-configuration")
    admin = admin_token()
    realm = json_ok(exchange(ADMIN, token=admin))
    assert realm["realm"] == REALM and realm["duplicateEmailsAllowed"] is False
    assert realm["attributes"].get("userProfileEnabled") == "true"
    profile = json_ok(exchange(ADMIN + "/users/profile", token=admin))
    # Lab form only supplies username, email and password; no mandatory first/last name.
    for attr in profile["attributes"]:
        if attr["name"] in ("firstName", "lastName"):
            attr.pop("required", None)
    profile["attributes"] = [a for a in profile["attributes"] if a["name"] != MARKER]
    profile["attributes"].append({"name": MARKER, "displayName": "Registration ownership",
                                  "permissions": {"view": ["admin"], "edit": ["admin"]},
                                  })
    profile.setdefault("groups", [])
    json_ok(exchange(ADMIN + "/users/profile", method="PUT", payload=profile, token=admin), (200, 204))
    observed = json_ok(exchange(ADMIN + "/users/profile", token=admin))
    marker = next(a for a in observed["attributes"] if a["name"] == MARKER)
    assert marker["permissions"] == {"view": ["admin"], "edit": ["admin"]}
    print("PASS isolated Realm configured: unique email, admin-only marker", flush=True)


class Csrf(HTMLParser):
    value = None
    key = None

    def handle_starttag(self, tag, attrs):
        attrs = dict(attrs)
        if tag.lower() == "input" and attrs.get("name") == "_csrf":
            self.value = attrs.get("value")
        if tag.lower() == "input" and attrs.get("name") == "registrationKey":
            self.key = attrs.get("value")


def register(app, username, email, barrier=None):
    session = opener(http.cookiejar.CookieJar())
    url = "http://" + app + ":8080/users/register"
    status, _, body = exchange(url, session=session, accept="text/html")
    assert status == 200, f"{app} registration form HTTP {status}"
    parser = Csrf()
    parser.feed(body.decode())
    assert parser.value and parser.key, f"{app} form did not render CSRF/idempotency fields"
    if barrier:
        barrier.wait(timeout=45)
    status, headers, _ = exchange(url, method="POST", session=session, timeout=180, accept="text/html",
                                  form={"_csrf": parser.value, "registrationKey": parser.key, "username": username, "email": email,
                                        "password": PASSWORD, "confirmPassword": PASSWORD})
    assert status in (302, 303), f"{app} registration POST HTTP {status}"
    path = urllib.parse.urlsplit(headers.get("Location", "")).path
    assert path in ("/users/register", "/users/registration-success"), (app, status, path)
    return {"app": app, "username": username, "email": email, "status": status,
            "location": path, "success": path.endswith("/registration-success")}


def exact_users(admin, field, val):
    url = ADMIN + "/users?" + urllib.parse.urlencode({field: val, "exact": "true"})
    return [u for u in json_ok(exchange(url, token=admin))
            if u.get(field, "").lower() == val.lower()]


def user_by_id(admin, user_id):
    return json_ok(exchange(ADMIN + "/users/" + user_id, token=admin))


def race(label, left, right):
    barrier = threading.Barrier(2)
    with concurrent.futures.ThreadPoolExecutor(max_workers=2) as pool:
        futures = [pool.submit(register, *args, barrier) for args in (left, right)]
        results = [f.result(timeout=200) for f in futures]
    winners = [r for r in results if r["success"]]
    assert len(winners) == 1, (label, results)
    winner = winners[0]
    loser = next(r for r in results if not r["success"])
    admin = admin_token()
    remote = exact_users(admin, "email", winner["email"])
    assert len(remote) == 1 and remote[0]["username"] == winner["username"], label
    user = user_by_id(admin, remote[0]["id"])
    assert user["enabled"] is True, label
    assert user["attributes"][MARKER][0].startswith(winner["app"] + ":"), label
    access = token(REALM, "reg-login", winner["username"], PASSWORD)
    part = access.split(".")[1]
    payload = json.loads(base64.urlsafe_b64decode(part + "=" * (-len(part) % 4)))
    assert payload["sub"] == user["id"] and MARKER not in payload, label
    if winner["username"] != loser["username"]:
        assert not exact_users(admin, "username", loser["username"]), label
    # Try registering again in the other app using the very same synthetic account.
    other = "app-b" if winner["app"] == "app-a" else "app-a"
    duplicate = register(other, winner["username"], winner["email"])
    assert not duplicate["success"], label
    after = user_by_id(admin_token(), user["id"])
    assert after["enabled"] and after["attributes"][MARKER] == user["attributes"][MARKER], label
    assert token(REALM, "reg-login", winner["username"], PASSWORD)
    print(f"PASS {label} winner={winner['app']} loser={loser['app']} remote_id={user['id']}", flush=True)
    return {"case": label, "requests": results, "winner": winner, "duplicate": duplicate,
            "remote_id": user["id"]}


def race_suite():
    for app in ("app-a", "app-b"):
        wait("http://" + app + ":8080/users/register")
    # Fixed synthetic identifiers are safe because each invocation uses fresh volumes.
    cases = [
        ("app_a_same_username_email", ("app-a", "lab_same_a", "a@example.invalid"),
         ("app-a", "lab_same_a", "a@example.invalid")),
        ("app_b_same_username_email", ("app-b", "lab_same_b", "b@example.invalid"),
         ("app-b", "lab_same_b", "b@example.invalid")),
        ("cross_app_same_username_email", ("app-a", "lab_cross", "cross@example.invalid"),
         ("app-b", "lab_cross", "cross@example.invalid")),
        ("cross_app_same_email", ("app-a", "lab_email_a", "shared@example.invalid"),
         ("app-b", "lab_email_b", "shared@example.invalid")),
        ("app_a_same_email", ("app-a", "lab_mail_a1", "localmail@example.invalid"),
         ("app-a", "lab_mail_a2", "localmail@example.invalid")),
        ("app_b_same_email", ("app-b", "lab_mail_b1", "localmailb@example.invalid"),
         ("app-b", "lab_mail_b2", "localmailb@example.invalid")),
    ]
    results = []
    for label, left, right in cases:
        results.append(race(label, left, right))
        (EVIDENCE / "race-results.json").write_text(json.dumps(results, indent=2) + "\n")


def verify_db():
    results = json.loads((EVIDENCE / "race-results.json").read_text())
    assert len(results) == 6
    users = [line.split("\t") for line in (EVIDENCE / "db-users.tsv").read_text().splitlines() if line]
    journals = [line.split("\t") for line in (EVIDENCE / "db-journal.tsv").read_text().splitlines() if line]
    expected = sorted([r["winner"]["app"], r["winner"]["username"], r["winner"]["email"],
                       r["remote_id"], "t"] for r in results)
    assert sorted(users) == expected, ("Unexpected local associations", users)
    completed = sorted([row[0], row[1], row[2], row[4]] for row in journals if row[3] == "COMPLETED")
    assert completed == sorted([r[0], r[1], r[2], r[3]] for r in expected), "Completion mismatch"
    assert all(row[3] in ("COMPLETED", "REJECTED") for row in journals), "Unexpected pending/compensated state"
    print("PASS database verification: 6 winners, 6 completed journals, matching Keycloak IDs "
          "and BCrypt hashes; no additional local users or unresolved saga rows", flush=True)


if __name__ == "__main__":
    {"setup": setup, "race": race_suite, "verify-db": verify_db}[sys.argv[1]]()
