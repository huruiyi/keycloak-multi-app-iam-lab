"""Isolated lab only. No external addresses, no environment credential inputs."""
import base64
import concurrent.futures
import http.cookiejar
import http.client
import socket
import uuid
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
    assert realm.get("editUsernameAllowed") is False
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


def prepare(app, username, email, password=PASSWORD):
    session = opener(http.cookiejar.CookieJar())
    url = "http://" + app + ":8080/users/register"
    status, _, body = exchange(url, session=session, accept="text/html")
    assert status == 200, f"{app} registration form HTTP {status}"
    parser = Csrf()
    parser.feed(body.decode())
    assert parser.value and parser.key, f"{app} form did not render CSRF/idempotency fields"
    form={"_csrf": parser.value, "registrationKey": parser.key, "username": username, "email": email,
          "password": password, "confirmPassword": password}
    return session, url, form


def submit(session, url, form):
    status, headers, _ = exchange(url, method="POST", session=session, timeout=180, accept="text/html",form=form)
    app = urllib.parse.urlsplit(url).hostname
    assert status in (302, 303), f"{app} registration POST HTTP {status}"
    path = urllib.parse.urlsplit(headers.get("Location", "")).path
    assert path in ("/users/register", "/users/registration-success"), (app, status, path)
    return {"app": app, "username": form["username"].lower(), "email": form["email"].lower(), "status": status,
            "location": path, "success": path.endswith("/registration-success")}


def repeat_completed(context):
    session, url, form = context
    assert submit(*context)["success"]
    status_url = url + "/status?" + urllib.parse.urlencode({"key": form["registrationKey"]})
    assert json_ok(exchange(status_url, session=session)) == {"status": "COMPLETED"}
    assert exchange(status_url)[0] == 404


def register(app, username, email, barrier=None, password=PASSWORD, retain=False):
    context = prepare(app, username, email, password)
    if barrier:
        barrier.wait(timeout=90)
    result = submit(*context)
    return (result, context) if retain else result


def exact_users(admin, field, val):
    url = ADMIN + "/users?" + urllib.parse.urlencode({field: val, "exact": "true"})
    return [u for u in json_ok(exchange(url, token=admin))
            if u.get(field, "").lower() == val.lower()]


def user_by_id(admin, user_id):
    return json_ok(exchange(ADMIN + "/users/" + user_id, token=admin))


def race(label, *participants):
    count=len(participants)
    barrier=threading.Barrier(count)
    passwords=[PASSWORD+"-"+str(i) for i in range(count)]
    with concurrent.futures.ThreadPoolExecutor(max_workers=count) as pool:
        futures=[pool.submit(register,*args,barrier,passwords[i],True) for i,args in enumerate(participants)]
        pairs=[f.result(timeout=240) for f in futures]
    results=[pair[0] for pair in pairs]
    winners=[i for i,r in enumerate(results) if r["success"]]
    assert len(winners)==1,(label,results)
    wi=winners[0];winner=results[wi]
    repeat_completed(pairs[wi][1])
    admin=admin_token()
    remote=exact_users(admin,"username",winner["username"])
    assert len(remote)==1 and remote[0]["email"].lower()==winner["email"],label
    user=user_by_id(admin,remote[0]["id"])
    assert user["enabled"] is True,label
    assert user["attributes"][MARKER][0].startswith(winner["app"]+":"),label
    access=token(REALM,"reg-login",winner["username"],passwords[wi])
    part=access.split(".")[1]
    payload=json.loads(base64.urlsafe_b64decode(part+"="*(-len(part)%4)))
    assert payload["sub"]==user["id"] and MARKER not in payload,label
    loser_indexes=[i for i in range(count) if i!=wi]
    for i in (loser_indexes if count<=2 else loser_indexes[:2]):
        rejected=exchange(KC+"/realms/"+REALM+"/protocol/openid-connect/token",method="POST",
            form={"grant_type":"password","client_id":"reg-login","username":winner["username"],"password":passwords[i]})
        assert rejected[0] in (400,401),label
    for username in {r["username"] for r in results}-{winner["username"]}:
        assert not exact_users(admin,"username",username),label
    for email in {r["email"] for r in results}-{winner["email"]}:
        assert not exact_users(admin,"email",email),label
    other="app-b" if winner["app"]=="app-a" else "app-a"
    duplicate=register(other,winner["username"],winner["email"])
    assert not duplicate["success"],label
    after=user_by_id(admin_token(),user["id"])
    assert after["enabled"] and after["attributes"][MARKER]==user["attributes"][MARKER],label
    assert token(REALM,"reg-login",winner["username"],passwords[wi])
    print(f"PASS {label} contenders={count} winner={winner['app']} remote_id={user['id']}",flush=True)
    return {"case":label,"requests":results,"winner":winner,"winner_index":wi,"duplicate":duplicate,"remote_id":user["id"]}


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
        ("cross_same_name_diff_email",("app-a","lab_name","namea@example.invalid"),("app-b","lab_name","nameb@example.invalid")),
        ("app_a_same_name_diff_email",("app-a","lab_only_a","oa1@example.invalid"),("app-a","lab_only_a","oa2@example.invalid")),
        ("app_b_same_name_diff_email",("app-b","lab_only_b","ob1@example.invalid"),("app-b","lab_only_b","ob2@example.invalid")),
        ("cross_case_normalization",("app-a","LAB_CASE","CASE@example.invalid"),("app-b","lab_case","case@example.invalid")),
        ("cross_email_case", ("app-a","lab_case_mail_a","EmailCase@example.invalid"), ("app-b","lab_case_mail_b","emailcase@example.invalid")),
        ("pressure_50", *[("app-a" if i%2==0 else "app-b","lab_pressure50","pressure50@example.invalid") for i in range(50)]),
        ("pressure_100", *[("app-a" if i%2==0 else "app-b","lab_pressure100","pressure100@example.invalid") for i in range(100)]),
    ]
    results = []
    for label, *participants in cases:
        results.append(race(label, *participants))
        (EVIDENCE / "race-results.json").write_text(json.dumps(results, indent=2) + "\n")


def verify_db():
    results = json.loads((EVIDENCE / "race-results.json").read_text())
    assert len(results) == 13
    users = [line.split("\t") for line in (EVIDENCE / "db-users.tsv").read_text().splitlines() if line]
    journals = [line.split("\t") for line in (EVIDENCE / "db-journal.tsv").read_text().splitlines() if line]
    expected = sorted([r["winner"]["app"], r["winner"]["username"], r["winner"]["email"],
                       r["remote_id"], "t"] for r in results)
    assert sorted(users) == expected, ("Unexpected local associations", users)
    completed = sorted([row[0], row[1], row[2], row[4]] for row in journals if row[3] == "COMPLETED")
    assert completed == sorted([r[0], r[1], r[2], r[3]] for r in expected), "Completion mismatch"
    assert all(row[3] in ("COMPLETED", "REJECTED") for row in journals), "Unexpected pending/compensated state"
    print(f"PASS database verification: {len(results)} winners, {len(results)} completed journals, matching Keycloak IDs "
          "and BCrypt hashes; no additional local users or unresolved saga rows", flush=True)


def session_status(session, app):
    url = "http://" + app + ":8080/api/session/status"
    result = exchange(url, session=session)
    # The existing ConcurrentSessionFilter expires a backchannel-invalidated
    # session on its next request and redirects to /; re-read after invalidation.
    if result[0] in (302, 303) and urllib.parse.urlsplit(result[1].get("Location", "")).path == "/":
        result = exchange(url, session=session)
    return json_ok(result)


def follow(session, url, result=None):
    """Explicitly follow redirects only to the three synthetic lab hosts."""
    for _ in range(20):
        parsed = urllib.parse.urlsplit(url)
        assert parsed.scheme == "http" and parsed.netloc in (
            "keycloak:8080", "app-a:8080", "app-b:8080"), "Unexpected redirect target"
        status, headers, body = result or exchange(url, session=session, accept="text/html")
        result = None
        if status not in (301, 302, 303, 307, 308):
            return url, status, body
        url = urllib.parse.urljoin(url, headers["Location"])
    raise AssertionError("Redirect loop")


class Forms(HTMLParser):
    def __init__(self):
        super().__init__()
        self.forms = []
        self.current = None

    def handle_starttag(self, tag, attrs):
        attrs = dict(attrs)
        if tag == "form":
            self.current = [attrs, {}]
            self.forms.append(self.current)
        elif tag == "input" and self.current and attrs.get("name"):
            self.current[1][attrs["name"]] = attrs.get("value", "")

    def handle_endtag(self, tag):
        if tag == "form":
            self.current = None


def form_at(body, predicate):
    parser = Forms()
    parser.feed(body.decode())
    return next((f for f in parser.forms if predicate(f[0], f[1])), None)


def post_form(session, page_url, form, updates=None):
    attrs, fields = form
    url = urllib.parse.urljoin(page_url, attrs.get("action", page_url))
    parsed = urllib.parse.urlsplit(url)
    assert parsed.scheme == "http" and parsed.netloc in ("keycloak:8080", "app-a:8080", "app-b:8080")
    return follow(session, url, exchange(url, method="POST", form={**fields, **(updates or {})},
                                          session=session, accept="text/html"))


def browser_and_profile():
    results = json.loads((EVIDENCE / "race-results.json").read_text())
    for origin, other in (("app-a", "app-b"), ("app-b", "app-a")):
        fixture = next(r for r in results if r["winner"]["app"] == origin)
        username = fixture["winner"]["username"]
        password = PASSWORD + "-" + str(fixture["winner_index"])
        remote_id = fixture["remote_id"]
        session = opener(http.cookiejar.CookieJar())
        assert not session_status(session, origin)["authenticated"]
        url, status, body = follow(session, "http://" + origin + ":8080/home")
        assert status == 200 and urllib.parse.urlsplit(url).hostname == "keycloak"
        login = form_at(body, lambda a, f: a.get("id") == "kc-form-login")
        assert login, "Keycloak login form missing"
        url, status, body = post_form(session, url, login, {"username": username, "password": password})
        assert status == 200 and urllib.parse.urlsplit(url).hostname == origin
        assert session_status(session, origin)["userId"] == remote_id
        url, status, _ = follow(session, "http://" + other + ":8080/home")
        assert status == 200 and urllib.parse.urlsplit(url).hostname == other, "SSO prompted for credentials"
        assert session_status(session, other)["userId"] == remote_id
        # Standard account API with the real user's access token (not an admin token).
        user_token = token(REALM, "reg-login", username, password)
        account = KC + "/realms/" + REALM + "/account/"
        profile = json_ok(exchange(account, token=user_token))
        assert MARKER not in (profile.get("attributes") or {}) and MARKER not in profile
        before = user_by_id(admin_token(), remote_id)
        changed = {k: profile[k] for k in ("username", "email", "firstName", "lastName") if k in profile}
        changed["attributes"] = {**(profile.get("attributes") or {}), MARKER: ["forged-lab-marker"]}
        result = exchange(account, method="POST", token=user_token, payload=changed)
        assert result[0] in (200, 204, 400, 403), f"Account mutation HTTP {result[0]}"
        after = user_by_id(admin_token(), remote_id)
        assert before["attributes"][MARKER] == after["attributes"][MARKER]
        assert after["enabled"] is True
        url, status, body = follow(session, "http://" + origin + ":8080/home")
        logout = form_at(body, lambda a, f: urllib.parse.urlsplit(a.get("action", "")).path == "/logout")
        assert status == 200 and logout and logout[1].get("_csrf")
        url, status, body = post_form(session, url, logout)
        confirm = form_at(body, lambda a, f: a.get("id") == "kc-logout-confirm" or "session_code" in f)
        if urllib.parse.urlsplit(url).hostname == "keycloak" and confirm:
            url, status, body = post_form(session, url, confirm)
        assert status == 200 and urllib.parse.urlsplit(url).hostname == origin
        deadline = time.monotonic() + 30
        while time.monotonic() < deadline:
            if not session_status(session, origin)["authenticated"] and not session_status(session, other)["authenticated"]:
                break
            time.sleep(1)
        else:
            raise AssertionError("Backchannel logout did not clear both sessions")
        for app in (origin, other):
            url, status, body = follow(session, "http://" + app + ":8080/home")
            assert status == 200 and urllib.parse.urlsplit(url).hostname == "keycloak"
            assert form_at(body, lambda a, f: a.get("id") == "kc-form-login")
        print(f"PASS OIDC/SSO/SLO {origin}->{other}; account mutation HTTP {result[0]}, ownership unchanged", flush=True)


def request_replay():
    for app in ("app-a", "app-b"):
        u = "lab_replay_" + app[-1]
        context = prepare(app, u, u + "@example.invalid")
        with concurrent.futures.ThreadPoolExecutor(max_workers=2) as pool:
            gate = threading.Barrier(2)
            def run():
                gate.wait(timeout=10)
                return submit(*context)
            jobs = [pool.submit(run) for _ in range(2)]
            replies = [j.result(timeout=210) for j in jobs]
        assert any(r["success"] for r in replies)
        repeat_completed(context)
        assert len(exact_users(admin_token(), "username", u)) == 1
        # Send a complete HTTP request but close the client socket without reading
        # any response bytes; the durable result is polled with the original cookie.
        u = "lab_dropped_" + app[-1]
        session, url, form = prepare(app, u, u + "@example.invalid")
        req = urllib.request.Request(url)
        # CookieProcessor uses its jar to add the same session cookie.
        cookie_processor = next(h for h in session.handlers if isinstance(h, urllib.request.HTTPCookieProcessor))
        cookie_processor.cookiejar.add_cookie_header(req)
        conn = http.client.HTTPConnection(app, 8080, timeout=15)
        conn.request("POST", "/users/register", urllib.parse.urlencode(form),
                     {"Content-Type": "application/x-www-form-urlencoded", "Cookie": req.get_header("Cookie")})
        conn.sock.shutdown(socket.SHUT_WR)
        conn.close()
        status_url = url + "/status?" + urllib.parse.urlencode({"key": form["registrationKey"]})
        deadline = time.monotonic() + 150
        while time.monotonic() < deadline:
            result = exchange(status_url, session=session)
            if result[0] == 200 and json_ok(result)["status"] == "COMPLETED":
                break
            time.sleep(1)
        else:
            raise AssertionError("Dropped response did not reach durable completion")
        repeat_completed((session, url, form))
        assert len(exact_users(admin_token(), "username", u)) == 1
        print(f"PASS {app} concurrent same key and client response dropped; completed replay", flush=True)


def fixture(prefix):
    """Emit SQL only to stdout (piped into ephemeral psql), never evidence."""
    assert prefix in ("pg", "kc")
    admin = admin_token()
    records = []
    for app in ("app-a", "app-b"):
        schema = app.replace("-", "_")
        print(f"SET search_path TO {schema};")
        for i in range(12):
            attempt, ownership = str(uuid.uuid4()), str(uuid.uuid4())
            u = f"lab_restart_{prefix}_{app[-1]}_{i}"
            state = "RESERVED" if i else "CREATING"
            remote_id = None
            if not i:
                payload = {"username": u, "email": u + "@example.invalid", "enabled": False,
                           "attributes": {MARKER: [app + ":" + ownership]}}
                status, _, _ = exchange(ADMIN + "/users", method="POST", payload=payload, token=admin)
                assert status == 201
                matches = exact_users(admin, "username", u)
                assert len(matches) == 1
                remote_id = matches[0]["id"]
            print("INSERT INTO registration_attempt(attempt_id,ownership_token,app_owner,keycloak_target,username,email,state,next_attempt_at) "
                  f"VALUES ('{attempt}','{ownership}','{app}','{KC}|{REALM}','{u}','{u}@example.invalid','{state}',clock_timestamp()-interval '1 second');")
            records.append({"app": app, "username": u, "attempt": attempt, "remote_id": remote_id})
    (EVIDENCE / f"restart-{prefix}.json").write_text(json.dumps(records, indent=2) + "\n")


def verify_restart(prefix):
    rows = [line.split("\t") for line in (EVIDENCE / f"restart-{prefix}.tsv").read_text().splitlines()]
    fixtures = json.loads((EVIDENCE / f"restart-{prefix}.json").read_text())
    assert sorted(rows) == sorted([[r["app"], r["attempt"], "COMPENSATED", r["remote_id"] or ""] for r in fixtures])
    admin = admin_token()
    for r in fixtures:
        assert not exact_users(admin, "username", r["username"])
    print(f"PASS {prefix} restart: {len(fixtures)} recovered attempts across A/B; no owned orphan remains", flush=True)


def review_fixture():
    admin = admin_token()
    records = []
    for app in ("app-a", "app-b"):
        schema = app.replace("-", "_")
        print(f"SET search_path TO {schema};")
        for case in ("delete_done", "delete_pending", "enable_done", "enable_pending"):
            attempt, ownership = str(uuid.uuid4()), str(uuid.uuid4())
            u = f"lab_review_{app[-1]}_{case}"
            payload = {"username": u, "email": u + "@example.invalid", "enabled": case == "enable_done",
                       "attributes": {MARKER: [app + ":" + ownership]}}
            assert exchange(ADMIN + "/users", method="POST", payload=payload, token=admin)[0] == 201
            matches = exact_users(admin, "username", u)
            assert len(matches) == 1
            remote_id = matches[0]["id"]
            assert str(uuid.UUID(remote_id)) == remote_id
            enable = case.startswith("enable")
            if case == "delete_done":
                assert exchange(ADMIN + "/users/" + remote_id, method="DELETE", token=admin)[0] == 204
            if enable:
                print(f"INSERT INTO users(username,email,password,keycloak_user_id) VALUES ('{u}','{u}@example.invalid','synthetic-no-login','{remote_id}');")
            error = "LOCAL_COMMITTED:TEST_REVIEW" if enable else "COMPENSATING:TEST_REVIEW"
            print("INSERT INTO registration_attempt(attempt_id,ownership_token,app_owner,keycloak_target,username,email,state,keycloak_user_id,last_error) "
                  f"VALUES ('{attempt}','{ownership}','{app}','{KC}|{REALM}','{u}','{u}@example.invalid','REVIEW_REQUIRED','{remote_id}','{error}');")
            records.append({"schema":schema,"attempt":attempt,"case":case,"remote_id":remote_id,
                            "action":"confirm_enable" if enable else "confirm_delete"})
    (EVIDENCE / "review-fixtures.json").write_text(json.dumps(records, indent=2) + "\n")


def review_commands():
    for r in json.loads((EVIDENCE / "review-fixtures.json").read_text()):
        print(r["schema"], r["attempt"], r["action"])


def verify_review():
    records = json.loads((EVIDENCE / "review-fixtures.json").read_text())
    rows = [line.split("\t") for line in (EVIDENCE / "review-results.tsv").read_text().splitlines()]
    expected = []
    admin = admin_token()
    for r in records:
        case = r["case"]
        status, _, body = exchange(ADMIN + "/users/" + r["remote_id"], token=admin)
        if case == "delete_done":
            assert status == 404
        else:
            assert status == 200 and json.loads(body)["enabled"] == (case == "enable_done")
        state = {"delete_done":"COMPENSATED","enable_done":"COMPLETED"}.get(case,"REVIEW_REQUIRED")
        expected.append([r["schema"],r["attempt"],state,"1"])
    assert sorted(rows) == sorted(expected), "Manual confirmation or audit mismatch"
    print("PASS actual review SQL: both actions, confirmed and unconfirmed cases, audit event; no remote replay", flush=True)


def verify_reports():
    import xml.etree.ElementTree as ET
    for app in ("app-a", "app-b"):
        paths = sorted(pathlib.Path("/source", "backend", app, "target", "surefire-reports").glob("TEST-*.xml"))
        assert paths, f"No Surefire XML for {app}"
        suites = {p.name: ET.parse(p).getroot() for p in paths}
        isolated = [r for name,r in suites.items() if name.endswith("RegistrationIsolatedTest.xml")]
        assert len(isolated) == 1 and int(isolated[0].attrib["tests"]) >= 22
        for key in ("failures","errors","skipped"):
            assert sum(int(r.get(key, 0)) for r in suites.values()) == 0, (app,key)
        print(f"PASS {app} Surefire tests={sum(int(r.attrib['tests']) for r in suites.values())}, isolated={isolated[0].attrib['tests']}", flush=True)


if __name__ == "__main__":
    modes = {"setup": setup, "race": race_suite, "verify-db": verify_db, "browser": browser_and_profile,
             "replay": request_replay, "fixture": fixture, "verify-restart": verify_restart,
             "review-fixture": review_fixture, "review-commands": review_commands, "verify-review": verify_review,
             "verify-reports": verify_reports}
    modes[sys.argv[1]](*sys.argv[2:])
