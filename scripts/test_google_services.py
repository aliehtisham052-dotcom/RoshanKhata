"""google_services.py: a build may go without the wake-up, the Play bundle may not (RK-074, 22 Dec 2026)."""
import json
import os
import pathlib
import subprocess
import sys
import tempfile
import unittest

SCRIPT = pathlib.Path(__file__).resolve().parent / "google_services.py"


def config(*packages):
    return json.dumps({"project_info": {"project_id": "made-up"},
                       "client": [{"client_info": {"android_client_info": {"package_name": p}}} for p in packages]})


BOTH = config("com.innovation313.roshankhata", "com.innovation313.roshankhata.dev")


class GoogleServices(unittest.TestCase):
    def run_it(self, secret, *args):
        with tempfile.TemporaryDirectory() as d:
            os.mkdir(os.path.join(d, "app"))
            env = {**os.environ, "GOOGLE_SERVICES_JSON": secret}
            r = subprocess.run([sys.executable, "-I", str(SCRIPT), *args], cwd=d, env=env, capture_output=True, text=True)
            return r.returncode, os.path.isfile(os.path.join(d, "app", "google-services.json")), r.stdout

    def test_required_fails_without_secret(self):
        for bad in ("", "not json", config("com.innovation313.roshankhata")):
            code, written, _ = self.run_it(bad, "--required")
            self.assertEqual((1, False), (code, written), bad)

    def test_without_required_the_build_goes_on(self):
        for bad in ("", "not json", config("com.innovation313.roshankhata")):
            code, written, _ = self.run_it(bad)
            self.assertEqual((0, False), (code, written), bad)

    def test_a_right_secret_is_written_and_never_printed(self):
        for args in ((), ("--required",)):
            code, written, said = self.run_it(BOTH, *args)
            self.assertEqual((0, True), (code, written))
            self.assertNotIn("client_info", said)


if __name__ == "__main__":
    unittest.main()
