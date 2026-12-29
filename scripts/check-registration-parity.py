"""Prevent App A/B registration implementations/tests from silently drifting."""
from pathlib import Path
import sys

ROOT = Path(__file__).resolve().parent.parent

def files(app):
    base = ROOT / "backend" / ("app-" + app) / "src"
    pkg = "app" + app
    paths = []
    for subtree in ("main", "test"):
        paths.extend((base / subtree / "java/com/example" / pkg / "service/registration").glob("*.java"))
    paths.extend(base.glob("main/resources/mapper/RegistrationAttemptMapper.xml"))
    paths.extend(base.glob(f"main/java/com/example/{pkg}/mapper/RegistrationAttemptMapper.java"))
    paths.extend(base.glob(f"main/java/com/example/{pkg}/service/KeycloakService.java"))
    return {str(p.relative_to(base)).replace(pkg, "appX"): p for p in paths}

def normalized(p, app):
    return (p.read_text(encoding="utf-8").replace("concurrent-app-a-b", "concurrent-cross-app").replace("app"+app, "appX")
            .replace("app-"+app, "app-X").replace("db"+("1" if app=="a" else "2"), "dbX")
            .replace('"app-b"' if app=="a" else '"app-a"', '"app-peer"'))

a, b = files("a"), files("b")
if not a or not b:
    sys.exit("Missing registration sources for App A or B")
errors = sorted(set(a) ^ set(b))
for name in sorted(set(a) & set(b)):
    if normalized(a[name], "a") != normalized(b[name], "b"):
        errors.append(name)
if errors:
    print("Registration parity mismatch:", *errors, sep="\n", file=sys.stderr)
    sys.exit(1)
print(f"PASS registration parity: {len(a)} mirrored source/test/mapper files")
