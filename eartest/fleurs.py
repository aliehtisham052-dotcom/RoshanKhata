#!/usr/bin/env python3
"""fleurs.py <out dir> [n]: REAL Urdu speech: the first n clips of FLEURS ur_pk test (Google, CC BY 4.0; read news-like sentences, no shop talk).
For the runner: it fetches from huggingface.co. Writes wavs and ref.tsv (id, text)."""
import io, pathlib, sys, tarfile
import soundfile as sf
from huggingface_hub import hf_hub_download as get
O = pathlib.Path(sys.argv[1]); n = int(sys.argv[2]) if len(sys.argv) > 2 else 120; (O / "wav").mkdir(parents=True, exist_ok=True)
ref = {}
for l in open(get("google/fleurs", "data/ur_pk/test.tsv", repo_type="dataset"), encoding="utf-8"):
    c = l.rstrip("\n").split("\t"); ref.setdefault(c[1], c[2])
done = []
with tarfile.open(get("google/fleurs", "data/ur_pk/audio/test.tar.gz", repo_type="dataset")) as t:
    for m in t:   # read in memory, nothing is unpacked to a path the archive names
        k = m.name.rsplit("/", 1)[-1]
        if not m.isfile() or k not in ref: continue
        x, sr = sf.read(io.BytesIO(t.extractfile(m).read()), dtype="float32"); assert sr == 16000
        sf.write(O / "wav" / f"f{len(done):03d}.wav", x, 16000, subtype="PCM_16"); done.append(ref[k])
        if len(done) == n: break
assert done, "no clip found"
(O / "ref.tsv").write_text("".join(f"f{i:03d}\t{t}\n" for i, t in enumerate(done)), encoding="utf-8"); print(len(done), "clips")
