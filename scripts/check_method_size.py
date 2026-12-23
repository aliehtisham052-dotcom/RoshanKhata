#!/usr/bin/env python3
"""No compiled method near the JVM's limit of 65,535 bytes (BC-2980, 23 Dec 2026: BookMerge.apply outgrew it and no build could be made).

  python3 -I scripts/check_method_size.py <class folder>...      warns from 40,000 bytes, fails from 55,000
  python3 -I scripts/check_method_size.py --self-test
"""
import pathlib, struct, sys
WARN, FAIL = 40_000, 55_000

def methods(b):
    o, n, cp, i = 10, struct.unpack(">H", b[8:10])[0], {}, 1
    while i < n:
        t = b[o]
        if t == 1:
            size = struct.unpack(">H", b[o + 1:o + 3])[0]; cp[i] = b[o + 3:o + 3 + size].decode("utf-8", "replace"); o += 3 + size
        elif t in (7, 8, 16, 19, 20): o += 3
        elif t == 15: o += 4
        elif t in (5, 6): o += 9; i += 1
        else: o += 5
        i += 1
    o += 6; o += 2 + 2 * struct.unpack(">H", b[o:o + 2])[0]
    for _ in range(2):
        count = struct.unpack(">H", b[o:o + 2])[0]; o += 2
        for _ in range(count):
            name = cp[struct.unpack(">H", b[o + 2:o + 4])[0]]; attrs = struct.unpack(">H", b[o + 6:o + 8])[0]; o += 8
            for _ in range(attrs):
                kind = cp[struct.unpack(">H", b[o:o + 2])[0]]; size = struct.unpack(">I", b[o + 2:o + 6])[0]
                if kind == "Code": yield name, struct.unpack(">I", b[o + 10:o + 14])[0]
                o += 6 + size

def verdict(found):
    """(lines to print, exit code) for [(bytes, class, method)]; nothing found is a fault of the call, not a pass."""
    if not found: return ["no class file found: wrong folder?"], 1
    out = [f"{'TOO LARGE' if s >= FAIL else '::warning::near the limit'}: {c}.{m} {s} bytes (limit 65535): cut it into steps" for s, c, m in sorted(found, reverse=True) if s >= WARN]
    top = max(found)
    return out + [f"methods: {len(found)}, largest {top[1]}.{top[2]} {top[0]} bytes"], int(top[0] >= FAIL)

def main(args):
    if args == ["--self-test"]:
        assert verdict([])[1] == 1 and verdict([(100, "A", "x")])[1] == 0 and verdict([(41_000, "A", "x")])[1] == 0
        assert len(verdict([(41_000, "A", "x")])[0]) == 2 and verdict([(60_000, "A", "x"), (1, "B", "y")])[1] == 1
        print("method size self-test OK"); return 0
    found = [(s, f.stem, m) for a in args for f in pathlib.Path(a).rglob("*.class") for m, s in methods(f.read_bytes())]
    lines, code = verdict(found); print("\n".join(lines)); return code

if __name__ == "__main__": sys.exit(main(sys.argv[1:]))
