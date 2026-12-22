#!/usr/bin/env python3
"""The test APK carries the owner's own key before it is published (RK-074, 22 Dec 2026).

Without the keystore secret the dev build falls back to the runner's throwaway debug key, and the APK was published all the
same: the phone then refuses the update and Google sign-in stops. The right certificate is already public, in
web/khata/.well-known/assetlinks.json (the file the khata links are checked with), so nothing secret is needed here.

    apksigner verify --print-certs app.apk | python3 -I scripts/check_apk_signer.py com.innovation313.roshankhata.dev
    python3 -I scripts/check_apk_signer.py --self-test
"""
import json
import pathlib
import re
import sys

LINKS = pathlib.Path(__file__).resolve().parent.parent / "web/khata/.well-known/assetlinks.json"
CERT = re.compile(r"certificate SHA-256 digest:\s*([0-9a-fA-F]{64})\b")


def known(links, package):
    return {f.replace(":", "").lower() for row in links if row["target"].get("package_name") == package
            for f in row["target"]["sha256_cert_fingerprints"]}


def problem(said, right, package):
    found = {c.lower() for c in CERT.findall(said)}
    if not right:
        return "no certificate is written down for %s in assetlinks.json" % package
    if not found:
        return "apksigner named no certificate: the APK is not signed"
    if found - right:
        return ("%s is signed with a key that is not the owner's (RELEASE_KEYSTORE_BASE64 missing or changed?): the phone "
                "would refuse the update, so it is not published" % package)
    return None


def self_test():
    a, b = "ab" * 32, "cd" * 32
    links = [{"target": {"package_name": "x.dev", "sha256_cert_fingerprints": [":".join(["AB"] * 32)]}}]
    right = known(links, "x.dev")
    assert right == {a}
    assert problem("Signer #1 certificate SHA-256 digest: %s\n" % a, right, "x.dev") is None
    assert "not the owner's" in problem("Signer #1 certificate SHA-256 digest: %s\n" % b, right, "x.dev")
    assert "not signed" in problem("DOES NOT VERIFY", right, "x.dev")
    assert "written down" in problem("", known(links, "other"), "other")
    assert known(json.loads(LINKS.read_text()), "com.innovation313.roshankhata.dev"), "assetlinks.json names the dev app's key"
    print("APK signer self-test: OK")


def main(argv):
    if argv == ["--self-test"]:
        self_test()
        return 0
    if len(argv) != 1:
        print(__doc__)
        return 2
    why = problem(sys.stdin.read(), known(json.loads(LINKS.read_text()), argv[0]), argv[0])
    if why:
        print("::error title=APK key::" + why)
        return 1
    print("APK key: the owner's own")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
