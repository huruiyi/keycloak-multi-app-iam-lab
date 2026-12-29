"""Configure the registration fields on the local Docker lab only."""
import json
import os
import time
from urllib.error import URLError
from urllib.parse import urlencode
from urllib.request import Request, urlopen

base = "http://keycloak:8080"
for attempt in range(90):
    try:
        with urlopen(base + "/realms/fairy.vip/.well-known/openid-configuration", timeout=3):
            break
    except URLError:
        if attempt == 89:
            raise
        time.sleep(2)

form = urlencode(dict(client_id="admin-cli", grant_type="password", username="regadmin",
                      password=os.environ["KEYCLOAK_ADMIN_PASSWORD"])).encode()
with urlopen(base + "/realms/master/protocol/openid-connect/token", form, timeout=15) as response:
    headers = {"Authorization": "Bearer " + json.load(response)["access_token"]}
url = base + "/admin/realms/fairy.vip/users/profile"
with urlopen(Request(url, headers=headers), timeout=15) as response:
    profile = json.load(response)
fields = profile["attributes"]
for field in fields:
    if field["name"] in ("firstName", "lastName"):
        field.pop("required", None)
marker = next((f for f in fields if f["name"] == "ssoRegistrationAttempt"), None)
if marker is None:
    marker = {"name": "ssoRegistrationAttempt", "displayName": "Registration ownership"}
    fields.append(marker)
marker["permissions"] = {"view": ["admin"], "edit": ["admin"]}
headers["Content-Type"] = "application/json"
with urlopen(Request(url, json.dumps(profile).encode(), headers, method="PUT"), timeout=15):
    print("Local registration profile configured")
