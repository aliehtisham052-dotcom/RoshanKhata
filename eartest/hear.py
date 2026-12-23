#!/usr/bin/env python3
"""hear.py <engine> <model path> <wav dir> <out.tsv> [threads]: one model hears every wav once. engine: gguf | omni | whisper | shruti | onnxasr.
Last lines (#) carry load time, seconds of work per second of speech and peak memory (whole process, Python included)."""
import glob, os, resource, sys, time
import numpy as np, soundfile as sf
eng, M, D, out = sys.argv[1:5]; T = int(sys.argv[5]) if len(sys.argv) > 5 else 2
base = resource.getrusage(resource.RUSAGE_SELF).ru_maxrss / 1024; t0 = time.time()
if eng == "gguf":
    import transcribe_cpp
    ses = transcribe_cpp.Model(M).session(n_threads=T); hear = lambda x: ses.run(x).text
elif eng == "shruti":   # its documented call takes a file, so the time holds the reading of the file too
    from shruti_onnx import Shruti
    m = Shruti.load("urdu"); hear = lambda x: m.transcribe(cur)["text"]
elif eng == "onnxasr":
    import onnx_asr
    m = onnx_asr.load_model(M, quantization="int8"); hear = lambda x: m.recognize(x, sample_rate=16000)
else:
    import sherpa_onnx
    R = sherpa_onnx.OfflineRecognizer
    if eng == "omni": rec = R.from_omnilingual_asr_ctc(model=M + "/model.int8.onnx", tokens=M + "/tokens.txt", num_threads=T)
    else:
        g = lambda p: glob.glob(f"{M}/*{p}")[0]
        rec = R.from_whisper(encoder=g("encoder.int8.onnx"), decoder=g("decoder.int8.onnx"), tokens=g("tokens.txt"), language="ur", num_threads=T)
    def hear(x):
        s = rec.create_stream(); s.accept_waveform(16000, x); rec.decode_stream(s); return s.result.text
load = time.time() - t0; audio = work = 0.0; lat = []
with open(out + ".part", "w", encoding="utf-8") as f:
    for p in sorted(glob.glob(D + "/*.wav")):
        cur = p; x, sr = sf.read(p, dtype="float32"); assert sr == 16000; t = time.time(); h = hear(np.ascontiguousarray(x)); d = time.time() - t
        audio += len(x) / sr; work += d; lat.append(d); f.write(os.path.basename(p)[:-4] + "\t" + " ".join(h.split()) + "\n"); f.flush()
    peak = resource.getrusage(resource.RUSAGE_SELF).ru_maxrss / 1024
    f.write(f"#\tload_s={load:.2f} audio_s={audio:.0f} work_s={work:.1f} work_per_audio_s={work/audio:.3f} median_s={sorted(lat)[len(lat)//2]:.2f} peak_mb={peak:.0f} before_mb={base:.0f} threads={T}\n")
os.replace(out + ".part", out); print(out, open(out, encoding="utf-8").read().splitlines()[-1])
