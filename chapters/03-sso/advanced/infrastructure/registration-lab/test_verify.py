"""Fast verifier regressions, no services, sockets or real user data."""
import json
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch
import verify


class VerifierTest(unittest.TestCase):
    def test_form_fields_and_relative_action(self):
        body = b'<form id="kc-form-login" action="/auth"><input name="username"><input name="password"></form>'
        attrs, fields = verify.form_at(body, lambda a, f: a.get("id") == "kc-form-login")
        self.assertEqual("/auth", attrs["action"])
        self.assertEqual({"username": "", "password": ""}, fields)

    def test_follow_disallows_external_redirect(self):
        with patch.object(verify, "exchange", return_value=(302, {"Location": "http://example.invalid/"}, b"")) as exchange:
            with self.assertRaises(AssertionError):
                verify.follow(None, "http://app-a:8080/home")
            self.assertEqual(1, exchange.call_count)

    def test_post_form_disallows_external_action(self):
        with patch.object(verify, "exchange") as exchange:
            with self.assertRaises(AssertionError):
                verify.post_form(None, "http://keycloak:8080/login", ({"action": "https://example.invalid"}, {}))
            exchange.assert_not_called()

    def test_database_assertions_require_exact_winners(self):
        with tempfile.TemporaryDirectory() as root, patch.object(verify, "EVIDENCE", Path(root)):
            base = Path(root)
            rows = [["app-a", f"lab_{i}", f"lab_{i}@example.invalid", f"id-{i}", "t"] for i in range(13)]
            results = [{"winner": dict(zip(("app", "username", "email"), row[:3])), "remote_id": row[3]}
                       for row in rows]
            (base / "race-results.json").write_text(json.dumps(results))
            (base / "db-users.tsv").write_text("\n".join("\t".join(row) for row in rows))
            (base / "db-journal.tsv").write_text("\n".join("\t".join(row[:3] + ["COMPLETED", row[3]]) for row in rows))
            verify.verify_db()
            with (base / "db-users.tsv").open("a") as stream:
                stream.write("\napp-b\textra\textra@example.invalid\tother-id\tt")
            with self.assertRaises(AssertionError):
                verify.verify_db()


if __name__ == "__main__":
    unittest.main()
