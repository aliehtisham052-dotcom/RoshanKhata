#!/usr/bin/env python3
"""make_sound.py <piper voice dir> <out dir> [noise dir]: SYNTHETIC speech of sentences.tsv, 16 kHz mono.
One MIT voice (piper ur_PK fasih) at three pitches/speeds, so it is one man, not a crowd: easier than a real shop.
noise10 / noise5: babble of six other synthetic voices + CC BY everyday sounds (ESC-10) mixed in at 10 dB and 5 dB."""
import csv, glob, os, pathlib, sys
import numpy as np, soundfile as sf
from piper import PiperVoice, SynthesisConfig   # test tool only (GPL): never part of the app
V, O = sys.argv[1], pathlib.Path(sys.argv[2]); ND = sys.argv[3] if len(sys.argv) > 3 else None
H = pathlib.Path(__file__).parent; rng = np.random.default_rng(23122026)
tts = PiperVoice.load(glob.glob(V + "/*.onnx")[0])
def to16(x, sr, pitch=1.0):
    n = int(len(x) * 16000 / (sr * pitch)); X = np.fft.rfft(x); m = n // 2 + 1
    Y = np.zeros(m, complex); k = min(m, len(X)); Y[:k] = X[:k]
    return np.fft.irfft(Y, n).astype(np.float32) * (n / len(x))
rows = list(csv.DictReader(open(H / "sentences.tsv", encoding="utf-8"), delimiter="\t")); wav = {}
for i, r in enumerate(rows):
    pitch, speed = [(1.0, 1.0), (1.12, 1.05), (0.92, 1.15)][i % 3]
    c = list(tts.synthesize(r["text"], SynthesisConfig(length_scale=pitch / speed)))
    x = to16(np.concatenate([a.audio_float_array for a in c]), c[0].sample_rate, pitch)
    wav[r["id"]] = np.concatenate([np.zeros(4800, np.float32), x / (abs(x).max() + 1e-9) * 0.5, np.zeros(4800, np.float32)])
allx = list(wav.values()); extra = []
if ND:
    want = {l.split(",")[0] for l in open(ND + "/meta/esc50.csv") if l.split(",")[3] in ("crying_baby", "dog", "rooster", "rain") and l.split(",")[4] == "True"}
    for f in sorted(want)[:40]:
        y, sr = sf.read(f"{ND}/audio/{f}", dtype="float32"); extra.append(to16(y, sr))
def fit(y, n):
    y = np.tile(y, n // len(y) + 2); s = rng.integers(0, len(y) - n); return y[s:s + n]
rms = lambda y: float(np.sqrt((y ** 2).mean()) + 1e-9)
for c in ("clean", "noise10", "noise5"): (O / c).mkdir(parents=True, exist_ok=True)
for k, x in wav.items():
    n = len(x); b = sum(fit(allx[j], n) for j in rng.integers(0, len(allx), 6)); z = b / rms(b)
    if extra: e = fit(extra[rng.integers(0, len(extra))], n); z = z + 0.7 * e / rms(e)
    z = z / rms(z); sp = rms(x[4800:-4800])
    for c, db in (("clean", None), ("noise10", 10), ("noise5", 5)):
        y = x if db is None else x + z * sp * 10 ** (-db / 20)
        sf.write(O / c / f"{k}.wav", y / max(1.0, abs(y).max()), 16000, subtype="PCM_16")
print("sound seconds", sum(len(x) for x in wav.values()) / 16000)
