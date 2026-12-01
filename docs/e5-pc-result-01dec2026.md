# e5-small PC check: result (1 Dec 2026, owner's HP EliteBook)

Raw file: `docs/e5-pc-results-hp-elitebook-01dec2026.json` (produced by `e5_check.py` v1.1 through the one-click pack; the pack's own scan found no user name, PC name or folder path; checked again here).
Run: Windows 10, Intel i5-10310U (8 logical CPUs), Python 3.12.10, onnxruntime 1.32.0, torch 2.15.0, transformers 4.57.6, optimum 2.1.0, optimum-onnx 0.1.0, all 8 stages in 22.9 minutes on the charger. `errors` is empty.

## Against the runbook's "how to read the numbers" table

| Item | Expected | Measured | Verdict |
|---|---|---|---|
| INT8 model file (`model_quantized.onnx`, AVX2 build) | 110 to 125 MB | 118.09 MB (118,086,396 bytes) | matches |
| fp32 ONNX | about 470 MB | 470.22 MB | matches |
| tokenizer.json / sentencepiece.bpe.model | 17.1 MB / 5.07 MB | 17.08 MB / 5.07 MB (exact bytes in the json) | matches |
| Whole e5 in the app (C4) | about 127 to 145 MB | 118.09 + 5.07 (SentencePiece only) or + 17.08 (tokenizer.json) = 123.2 to 135.2 MB before about 4 to 10 MB of runtime, so about 127 to 145 MB | consistent; runtime part still a guess |
| Tokenizer parity, 20 fixed | 20 of 20 | 20 of 20 (fast vs exported), 20 of 20 (fast vs slow SentencePiece) | PASS |
| Tokenizer parity, 1,000 generated | not required | 1,000 of 1,000 same | extra evidence |
| Speed, 1 sentence at a time | no limit written | median 8.2 to 8.7 ms, p95 10.4 to 11.2 ms (default threads); one thread: median 8.57 ms, p95 10.92 ms | reference only (PC, not a phone) |
| 32 sentences at a time | none | 5.3 s for 1,000 (about 5.3 ms each) | reference only |
| RAM of the program | none | before model 902.9 MB, after load 1036.0, after speed test 1063.2, peak 1125.1 MB; the model's own share is about 160 MB (1063.2 - 902.9) | reference only |
| INT8 vs fp32 cosine (20 sentences) | not in the table | min 0.98597, mean 0.99054 | INT8 keeps the sentence meaning closely on these 20; not an accuracy test of the chatbot |

## What this settles and what it does not

- P0-8 (e5 INT8 size, tokenizer parity, PC side): PASS.
- P0-1 (sandbox and PC check): the e5 timing, size and tokenizer part is now measured; "can we train on this CPU" and RAM while training are still not measured (runbook step 11, `train_time.py` not written). So P0-1 stays PARTIAL, not PASS.
- Android half of tokenizer parity (C3/C4 required test) is not done; the phone will be slower than these PC numbers; the INT8 file measured here is the AVX2 PC build, the phone build uses `--arm64` and is a different file.
- The 20-sentence cosine check is a smoke check only; the 1,000 sentences are invented by the script and are not saved.
- Finding from the run: on his laptop the package install crashed until the Visual C++ 2015-2022 x64 runtime was installed (diag run: registry key absent, torch `shm.dll` WinError 126); the pack now needs a runtime check in stage 1 (open recommendation).
