# Models of the laptop bake-off (track C): exact file names, sizes, licences

Written 19 Dec 2026. Rule of the plan (section 5): a fact that can change is checked on its official page before it is used. This workspace cannot
reach huggingface.co (the proxy refuses it), so the pages were read through the web-fetch tool, which returned stored copies (dates in the last
column). Anything marked NOT VERIFIED is checked again on the laptop: `download_models.py` prints every URL before it fetches, prints the real
byte size of every file it got, writes `models/download_log.tsv` (URL, host, bytes, SHA-256), and the pack reads the licence from the model's own
README.md or LICENSE after the download (`v2b_common.licence_line`), never from this file.

## Contender 2: untrained Qwen3-0.6B

| Item | Official page | Exact file | Size | Licence line (as the page shows it) | Status |
|---|---|---|---|---|---|
| Qwen3-0.6B, official GGUF | https://huggingface.co/Qwen/Qwen3-0.6B-GGUF | `Qwen3-0.6B-Q8_0.gguf` (the repo holds exactly: `.gitattributes`, `LICENSE` 11.5 kB, `Qwen3-0.6B-Q8_0.gguf`, `README.md` 6.24 kB, `params`) | 639 MB | `license: apache-2.0` | VERIFIED on the page (stored copies 29 Nov and 1 Dec 2026). **Only Q8_0 exists there: there is NO Q4_K_M in the official repo.** |
| Qwen3-0.6B Q4_K_M, third party | https://huggingface.co/unsloth/Qwen3-0.6B-GGUF | `Qwen3-0.6B-Q4_K_M.gguf` (the repo also lists Q4_0 382 MB, Q8_0 639 MB, BF16 1.2 GB, many UD-* files) | 397 MB | `apache-2.0` (page metadata) | VERIFIED on the page (stored copy 29 Nov 2026). A third party's re-pack of the official weights: the pack records its SHA-256, nothing else vouches for it. |
| Q4_K_M made here from the official Q8_0 | tool: llama.cpp `llama-quantize` | `Qwen3-0.6B-Q4_K_M.gguf` (written by `download_models.py quantize`) | measured after the run; about 397 MB is expected, NOT VERIFIED | same as the source (apache-2.0) | Needs `--allow-requantize` because the source is already Q8_0; the result is a little worse than a Q4_K_M made from F16 or BF16 (the official repo has neither). |
| llama.cpp (runtime and `llama-quantize`, `llama-server`) | https://github.com/ggml-org/llama.cpp | the Windows x64 CPU zip of the latest release, picked by `download_models.py llama-cpp` from the GitHub release list | NOT VERIFIED (the stored copy of the releases page was old and showed no asset names) | MIT (repository page) | The script reads the real list at run time, prints the one zip it will fetch and its size, and waits for a second yes. |
| llama-cpp-python (in-process route) | https://pypi.org/project/llama-cpp-python/ | pip package | PyPI lists 0.3.38 as the latest (checked with pip here) and only the source file, so a Windows wheel must come from the project's own wheel index | MIT (PyPI metadata) | The wheel index address in `requirements-llama.txt` is NOT VERIFIED. If it does not work, route B (llama-server) needs no Python package. A bundled llama.cpp too old for the `qwen3` architecture would say "unknown model architecture"; then use route B. |

## Contender 2b: untrained Qwen3.5-0.8B (added 20 Dec 2026, the owner's yes)

| Item | Official page | Exact file | Size | Licence line (as the page shows it) | Status |
|---|---|---|---|---|---|
| Qwen3.5-0.8B, unsloth GGUF (IQ4_XS) | https://huggingface.co/unsloth/Qwen3.5-0.8B-GGUF | `Qwen3.5-0.8B-IQ4_XS.gguf` (the repo lists 21 files: Q4_K_M 533 MB, Q4_0 507 MB, IQ4_XS 493 MB, Q3_K_M 470 MB, Q8_0 812 MB, UD-Q4_K_XL 559 MB, mmproj files) | 493 MB as listed on the page, 20 Dec 2026; NOT VERIFIED here (no download) | `apache-2.0` | third party, not downloaded here |
| Model card | https://huggingface.co/Qwen/Qwen3.5-0.8B | - | about 0.8-0.9B parameters | Apache-2.0; "201 languages and dialects" claimed, Urdu, Hindi and Arabic are NOT named on the card | read 20 Dec 2026 |

Why IQ4_XS and not Q4_K_M: the standard Q4_K_M of that repo is 533 MB, over the 500 MB cap of the gate (`model_size_cap_mb`); IQ4_XS (493 MB) is the largest 4-bit file under it. Its quantisation differs from the Qwen3-0.6B file (Q4_K_M), so the comparison is "each model at the largest size that fits the cap", not an equal quantisation. The chat template of the card ends the prompt with an empty think block when thinking is off or unset (`<think>\n\n</think>\n\n`), the same text the pack writes (`v2b_prompt.to_qwen_prompt`). The architecture is new: use `"backend": "llama_server"` with a recent llama.cpp. Get the file by hand after your yes: `download_models.bat qwen35-iq4xs-unsloth`.

**Size rule.** The owner's cap for an optional download is about 0.5 GB. The pack never trusts a number from a web page for this: every contender
writes `model_size_bytes` from `os.stat` of the real file, and the gate printout shows `OVER CAP` if it is above `device_targets.model_size_cap_mb`
(500 MB). If the Q4_K_M made by `quantize` or the third-party one is over the cap, the table says so.

## Contender 3: the small encoder

| Item | Official page | Files the pack asks for | Size | Licence line | Status |
|---|---|---|---|---|---|
| `distilbert/distilbert-base-multilingual-cased` (default) | https://huggingface.co/distilbert/distilbert-base-multilingual-cased | `config.json`, `model.safetensors`, `tokenizer.json`, `tokenizer_config.json`, `vocab.txt`, `README.md` | 134M parameters (page: "0.1B params", description 134M), 104 languages; about 0.5 GB as float32 is an ESTIMATE (134M x 4 bytes), the real size is printed after the download | `apache-2.0` (metadata) | Licence, parameters and languages VERIFIED on the page (stored copy 2 Dec 2026). The page did not list file names or sizes: the file names are NOT VERIFIED; a 404 is printed per URL and `download_models.py custom --repo ... --file ...` takes any other name. |
| `google/muril-base-cased` (the MuRIL class option) | https://huggingface.co/google/muril-base-cased | not fixed: use `download_models.py custom` after reading the Files tab | page gives no size | `apache-2.0` (metadata) | Page says: Urdu and Hindi among 17 Indian languages, and trained on transliterated data (so Roman Urdu is covered in principle). Parameter count NOT stated on the page. To use it set `encoder.model_id` and `encoder.model_dir` in `config.local.json`. |

The encoder's saved file (`out/encoder/encoder.pt`, float32) and a float16 copy (`encoder_fp16.pt`) are measured from disk after training; the table
prints the float32 file that actually ran, and the fp16 size is in the meta notes (the accuracy of the fp16 file is NOT measured).

## What a model download is NOT

No model is part of the app or of this repository. Nothing here is a decision to ship: the plan's gate G decides, and only the winner of this
bake-off is ever integrated (as an optional separate download of at most about 0.5 GB, never in the base app).
