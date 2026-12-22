#!/usr/bin/env python3
"""The Play bundle keeps every language in every install (RK-061, 22 Dec 2026).

A bundle is split by language unless it says otherwise, and Play then sends only the languages in the phone's own
settings. This app has its own language picker: an English phone would have kept English after "Urdu" was picked. The test
APK is whole, so no test of an APK can show it. This reads BundleConfig.pb out of the built .aab and fails unless the
language split is there and switched off.

    python3 -I scripts/check_bundle_languages.py app-release.aab
    python3 -I scripts/check_bundle_languages.py --self-test

BundleConfig (bundletool's config.proto): optimizations = 2 > splits_config = 1 > repeated split_dimension = 1
{ value = 1 (LANGUAGE is 3), negate = 2 (true: no split on this) }.
"""
import sys
import zipfile

LANGUAGE = 3


def fields(data):
    """[(field number, value)] of one protobuf message: an int for a varint, bytes for a length-delimited field."""
    out, i = [], 0

    def varint(i):
        value, shift = 0, 0
        while True:
            if i >= len(data) or shift > 63:
                raise ValueError("cut short")
            b = data[i]
            i += 1
            value |= (b & 0x7F) << shift
            shift += 7
            if not b & 0x80:
                return value, i

    while i < len(data):
        key, i = varint(i)
        kind = key & 7
        if kind == 0:
            value, i = varint(i)
        elif kind == 2:
            size, i = varint(i)
            value, i = data[i:i + size], i + size
        elif kind in (1, 5):
            size = 8 if kind == 1 else 4
            value, i = data[i:i + size], i + size
        else:
            raise ValueError("wire type %d" % kind)
        if i > len(data):
            raise ValueError("cut short")
        out.append((key >> 3, value))
    return out


def problem(config):
    """None when the language split is switched off, else why not."""
    try:
        said = None
        for n, optimizations in fields(config):
            if n != 2:
                continue
            for m, splits in fields(optimizations):
                if m != 1:
                    continue
                for k, dimension in fields(splits):
                    if k != 1:
                        continue
                    d = dict(fields(dimension))
                    if d.get(1) == LANGUAGE:
                        said = bool(d.get(2))
    except (ValueError, TypeError) as e:
        return "BundleConfig.pb cannot be read (%s)" % e
    if said is None:
        return "nothing is said about languages, so Play splits by language (the default)"
    if not said:
        return "the language split is on"
    return None


def self_test():
    def msg(n, body):
        return bytes([n << 3 | 2, len(body)]) + body

    def config(*dimensions):
        return msg(1, b"\x12\x061.18.1") + msg(2, msg(1, b"".join(msg(1, d) for d in dimensions)))

    abi, lang_on, lang_off = b"\x08\x01", b"\x08\x03", b"\x08\x03\x10\x01"
    assert problem(config(lang_off)) is None
    assert problem(config(abi, lang_off)) is None
    # Planted faults: the October bundle's empty splits, a language split left on, only another dimension switched off, noise.
    assert problem(config()) and problem(config(lang_on)) and problem(config(b"\x08\x01\x10\x01")) and problem(b"")
    assert "cannot be read" in problem(b"\x12\x7f\x00")
    print("bundle languages self-test: OK")


def main(argv):
    if argv == ["--self-test"]:
        self_test()
        return 0
    if len(argv) != 1:
        print(__doc__)
        return 2
    with zipfile.ZipFile(argv[0]) as z:
        why = problem(z.read("BundleConfig.pb"))
    if why:
        print("::error::%s: %s. An install from Play would miss the language the shopkeeper picks: "
              "bundle { language { enableSplit = false } } in app/build.gradle.kts." % (argv[0], why))
        return 1
    print("bundle languages: every install carries all of them")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
