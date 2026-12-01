# PC runbook: multilingual-e5-small on your laptop (30 Nov 2026)

For P0 tasks 1 and 8 of the kickoff brief (plan section 9, outside the repo). Docs only: nothing in the app changes.
Not covered by steps 1 to 10 (still open): P0-1's "can we train on this CPU" timing, and RAM while training; both need a later run, described in step 11 (script `train_time.py` and the one-click pack written 1 Dec 2026, owner-timed, not yet run). Steps 1 to 10 ran on his laptop on 1 Dec 2026 (results in `docs/e5-pc-result-01dec2026.md`). (RAM while the model answers one sentence IS measured in step 9.)
You do 10 small steps (plus step 11, the training-time run) on your HP EliteBook (Windows). After each step, send Claude **"ho gaya"** (or a screenshot of what
you see) and wait for the next step. If anything looks wrong, stop and send a screenshot of the red text. Do not guess.

Everything here is free. No account, no key, no card. Nothing is uploaded: the only thing that leaves your PC is the one
small file `results.json` that you choose to send (step 10).

## 0. Facts first (what was checked, and what was not)

| Item | Fact | Status |
|---|---|---|
| Model | `intfloat/multilingual-e5-small`: 12 layers, 384 numbers per sentence, about 0.1 B parameters, MIT license, long text cut at 512 tokens | VERIFIED (Hugging Face model card, fetched 30 Nov 2026) |
| Prefix | Every input must start with `query: ` (or `passage: `); the card's FAQ says use `query: ` alone for similarity and for features used by a classifier; no prefix = worse results | VERIFIED (model card). The script uses `query: ` |
| Official files in the model repo | `sentencepiece.bpe.model` 5.07 MB, `tokenizer.json` 17.1 MB, `model.safetensors` 471 MB; in `onnx/`: `model.onnx` 470 MB, `model_O4.onnx` 235 MB, `model_qint8_avx512_vnni.onnx` 118 MB | VERIFIED (Hugging Face file listing, fetched 30 Nov 2026). So the "118 MB" in the plan is now confirmed by the official repo, not only by a mirror |
| Export command | `optimum-cli export onnx --model <id or folder> --task <task> --library-name transformers <output folder>`; for a local folder give `--task` (else the bare architecture is exported) | VERIFIED (Optimum docs help text: `feature-extraction` and `--library-name {transformers,...}` are listed). Without `--library-name`, the downloaded `sentence_bert_config.json` makes optimum guess `sentence_transformers` and fall back to `transformers` with a warning (VERIFIED in the optimum 2.1.0 / optimum-onnx 0.1.0 source); the flag removes the guess |
| Install package | `pip install "optimum-onnx[onnxruntime]"` (Python 3.9 or newer). optimum-onnx 0.1.0 requires `optimum~=2.1.0` (which brings `optimum-cli` and `torch>=1.11`), `transformers>=4.36,<4.58`, `onnx`, and `onnxruntime>=1.18` | VERIFIED (optimum-onnx README, PyPI page, and the package metadata of optimum-onnx 0.1.0 and optimum 2.1.0). That export "moved" from `optimum` is not stated on those pages: ASSUMPTION |
| Quantise command | `optimum-cli onnxruntime quantize --onnx_model <folder> --avx2 -o <folder>`; the help text lists `--arm64`, `--avx2`, `--avx512`, `--avx512_vnni`, `--tensorrt` (choose one) | VERIFIED (Optimum quantisation guide). Why `--avx2`: the i5-10310U has SSE4.1, SSE4.2 and AVX2 only, no AVX-512 (Intel spec page); the `--avx2` config uses U8U8 (no saturation), while `--avx512_vnni` (the official 118 MB file) uses U8S8, which ONNX Runtime warns may saturate on AVX2 CPUs without VNNI (VERIFIED: optimum-onnx source, ONNX Runtime quantisation page). The output is `model_quantized.onnx` (VERIFIED: default suffix in the source). The phone build will later use `--arm64`: a different file |
| ONNX Runtime | `pip install onnxruntime` (CPU); on Windows it needs the Visual C++ 2019 (or newer) runtime; dynamic quantisation is the recommended kind for transformers | VERIFIED (onnxruntime.ai docs) |
| Python | PyTorch page: Windows supports Python 3.10 to 3.14, and its note says the latest stable needs 3.11 or newer. We ask for 3.11, 3.12 or 3.13 | partly VERIFIED; 3.14 for the other packages is ASSUMPTION |
| Downloading | `snapshot_download(repo_id=..., local_dir=..., allow_patterns=[...], ignore_patterns=[...])` | VERIFIED (huggingface_hub docs) |
| Privacy switches | `HF_HUB_DISABLE_TELEMETRY=1` turns off Hugging Face usage statistics; `HF_HUB_DISABLE_SYMLINKS_WARNING=1` hides a harmless Windows warning | VERIFIED (huggingface_hub docs) |

Not verified (ASSUMPTION), listed once here so you can ignore them while working:

1. `pip install torch` on Windows gives a CPU-only build (no GPU needed). (optimum pulls torch in anyway; step 4 also names it.)
2. (now VERIFIED, see the install row) -
3. (now VERIFIED: `model_quantized.onnx`) The script finds it by itself (any `.onnx` file in the int8 folder).
4. The export also saves the tokenizer files next to `model.onnx`. If not, the script says so in `results.json`.
5. (now VERIFIED on Intel's spec page: AVX2, no AVX-512) `--avx2` is the right flag.
6. The folder `e5env` takes about 2 to 3 GB, the downloads about 1 GB; you need roughly 5 GB free on C:.
7. The PowerShell commands `$env:NAME = "1"` and running `.\e5env\Scripts\...exe` directly are standard Windows usage, not taken from the fetched pages.
8. optimum-onnx keeps `transformers` below 4.58 (VERIFIED), where the "slow" SentencePiece tokenizer should still load (ASSUMPTION); if not, the script writes a note and carries on. The main parity check (fast vs exported) still runs.
9. Download size and speed of each step depend on your internet; times given are guesses.

## 1. What the plan expects (brief, section 5, lines 211 to 250)

Use this table when the numbers come back. The plan sets **size** expectations only; it sets **no time limit** for e5.
The plan says the timeout number will be decided from a cheap-phone measurement and has not been invented yet (section 5, "Speed aur ANR").
So the PC time below is a reference only, never a pass or fail. A phone will be slower than your laptop.

| What you will measure | What the plan says | How Claude will read it |
|---|---|---|
| INT8 model file | about 118 MB (plan: 118 MB; embedding table 250,037 x 384 = about 96 M of about 118 M parameters) | 110 to 125 MB = matches. Far smaller or bigger = Claude investigates |
| Tokenizer files | `tokenizer.json` 17.1 MB, `sentencepiece.bpe.model` 5.07 MB (plan: "5.07 se 17.1 MB") | exact bytes are recorded; the app needs only one of the two |
| Whole e5 in the app (C4, Smart Pack) | about 127 to 145 MB = 118 MB model + 5.07 to 17.1 MB tokenizer + about 4 to 10 MB runtime. "Not measured" in the plan | your numbers replace the guess for the first two parts |
| Trimmed e5 (C3) | about 25 to 30 MB, ASSUMPTION, only possible by cutting the vocabulary | this runbook does NOT test C3; it only gives the full-size baseline |
| App today | about 22 MB; C1 target 2 MB or less | for comparison: a 118 MB model is about 5 times the app |
| Tokenizer parity | "SentencePiece byte for byte on Android and Windows" is a required test for C3 and C4 | the 20 fixed sentences must give 20 of 20 identical token ids. This run is only the PC half: the fast tokenizer vs its exported copy (expected equal) and vs the SentencePiece-based slow tokenizer (the meaningful check); the Android side is a later test. One difference is a finding, not a failure; Claude then looks at it |
| Speed | the current engine reads one question in 6.36 ms (median over 4,652 questions, 2-core Linux runner, re-measured 30 Nov at 7eeb7da; the 29 Nov handover figure 6.1 ms was held-out only; not a phone). No e5 limit written | median and p95 per sentence on this PC. "p95" = 95 of every 100 sentences were faster than this |

Misaal of how you will hear the result: "Model 118.3 MB (plan 118), tokenizer.json 17.1 MB, parity 20 of 20, median 12 ms,
p95 20 ms on the PC; the phone will be slower; next we measure on the Oppo."

## 2. The steps

Rules for all steps: laptop **plugged into the charger**; close browsers and other big programs from step 8 on; type or
paste commands exactly; press Enter after each. Commands are in English on purpose.

### Step 1: open PowerShell and make a work folder

Roman Urdu: Pehle aik kaali/neeli window (PowerShell) kholni hai aur C: mein `e5work` naam ka folder banana hai; baaqi sab kaam isi folder mein hoga.

1. Press the Windows key, type `PowerShell`, press Enter.
2. Paste this and press Enter:

```
mkdir C:\e5work
cd C:\e5work
```

You should see: the line before your cursor now ends with `C:\e5work>` (or `PS C:\e5work>`). If it says the folder already exists, that is fine.

Send back: **"ho gaya"**.

### Step 2: check that Python and pip work

Roman Urdu: Dekhna hai ke aap ke PC par Python aur pip maujood aur theek hain; ye do chhoti commands hain.

```
python --version
python -m pip --version
```

You should see two lines, for example:

```
Python 3.12.7
pip 24.3.1 from C:\Users\...\site-packages\pip (python 3.12)
```

- Python 3.11, 3.12 or 3.13: good, go to step 3.
- Python 3.9, 3.10 or 3.14: do not go on; send the screenshot (Claude decides).
- Message "Python was not found" or the Microsoft Store opens: type `py --version` and press Enter. If that prints a good version (3.11, 3.12 or 3.13), Python is installed: in step 3 type `py` in place of `python` in the first line only, and tell Claude. If `py` also fails, Python is not installed: do **Step 2b** below, then repeat this step.

Send back: a **screenshot of these two lines** (or "Python was not found").

#### Step 2b (only if Python is missing)

Roman Urdu: Python install karna hai; sirf official website se, aur "Add python.exe to PATH" ka khana tick karna hai.

1. In your browser open the official site `https://www.python.org/downloads/windows/` (the real Python Software Foundation site; it is safe, but check the address bar says `python.org`).
2. Download the newest **Python 3.12.x or 3.13.x** "Windows installer (64-bit)". (ASSUMPTION: page layout and button names may have changed; the Windows page may now offer a "Python install manager" instead of a plain installer. If it is confusing, send a screenshot.)
3. Run it. On the first screen tick the box **Add python.exe to PATH** (ASSUMPTION about the exact words), then click **Install Now**.
4. Close PowerShell, open it again (step 1), then repeat step 2.

Send back: the screenshot from step 2.

### Step 3: make a private Python room (virtual environment) and set two switches

Roman Urdu: Hum is kaam ke packages aik alag "kamray" (e5env) mein rakhte hain taake aap ke PC ka baaqi Python kharab na ho; teen switches bhi on karte hain (Hugging Face ko usage ka data na jaye, aur Urdu/ajeeb huroof ki ghalti na aaye).

```
python -m venv e5env
.\e5env\Scripts\python.exe -m pip install --upgrade pip
$env:HF_HUB_DISABLE_TELEMETRY = "1"
$env:HF_HUB_DISABLE_SYMLINKS_WARNING = "1"
$env:PYTHONUTF8 = "1"
```

You should see: no red text. The `pip install --upgrade pip` line prints `Successfully installed pip-...` or says "Requirement already satisfied". The three `$env:` lines print nothing; that is correct (`PYTHONUTF8` stops odd-letter errors in the PowerShell window).

Important: the three `$env:` switches work **only in this window**. If you close PowerShell and open it again later, type `cd C:\e5work` and paste the three `$env:` lines again before steps 4 to 9.

Also, before step 9: on the laptop, Settings, System, Power, set "Power mode" to **Best performance** (plugged in). Names may differ a little; if you cannot find it, skip it and tell Claude.

If PowerShell says that running scripts is disabled: you did not need any activation here (we never "activate" the room), so check that you pasted exactly the lines above and send a screenshot.

Send back: **"ho gaya"**.

### Step 4: install the packages (the long wait)

Roman Urdu: Ab zaroori packages install honge (ONNX export, ONNX Runtime, PyTorch, tokenizer). Ye 5 se 20 minute le sakta hai aur bada download hai; window band mat karna.

```
.\e5env\Scripts\python.exe -m pip install --retries 10 --default-timeout 100 "optimum-onnx[onnxruntime]" transformers torch sentencepiece huggingface_hub numpy
```

You should see: many lines of "Downloading ..." and "Collecting ...", then a last line starting with `Successfully installed` that lists many names, including `optimum-onnx`, `onnxruntime`, `torch`, `transformers`. (Downloads about 1 GB: ASSUMPTION.) Red text in the middle that starts with "WARNING" is usually harmless; red text that ends with `ERROR:` is not. If it stops with a "timed out" or "ProxyError" or "SSL" message, your internet or antivirus cut it: run the same line once more (it continues where it stopped).

Send back: **"ho gaya"** if the last line says `Successfully installed`; otherwise a screenshot of the **last 15 lines**.

### Step 5: download the model from Hugging Face (task b)

Roman Urdu: Model ke asli files Hugging Face (free, bina account) se `models\e5_hf` folder mein utarte hain; sirf zaroori files (config, tokenizer, weights), ONNX wale bade extra files nahi.

```
.\e5env\Scripts\python.exe -c "from huggingface_hub import snapshot_download; snapshot_download(repo_id='intfloat/multilingual-e5-small', local_dir='models/e5_hf', allow_patterns=['*.json','*.safetensors','sentencepiece.bpe.model'], ignore_patterns=['onnx/*','openvino/*'])"
dir models\e5_hf
```

You should see: download bars (about 0.5 GB), then a folder listing. In the listing find these (official sizes from the Hugging Face page, so yours should be close):

- `model.safetensors` about 471 MB (about 470,000,000 bytes)
- `tokenizer.json` about 17.1 MB
- `sentencepiece.bpe.model` about 5.07 MB
- also `config.json`, `tokenizer_config.json`, `special_tokens_map.json`, `modules.json`

If there is no internet or Hugging Face is blocked on your network, you will see a red `ConnectionError`: send a screenshot.

Send back: a **screenshot of the `dir` listing**.

### Step 6: convert to ONNX (task c, part 1)

Roman Urdu: Model ko ONNX shakal mein badalna hai (ye woh format hai jo phone/PC par chalta hai); abhi ye bada "fp32" version banega, chhota INT8 agle step mein.

```
.\e5env\Scripts\optimum-cli.exe export onnx --model models\e5_hf --task feature-extraction --library-name transformers models\e5_onnx_fp32
dir models\e5_onnx_fp32
```

You should see: a few minutes of text; near the end lines that check the exported model against the original and a success message (the exact words are ASSUMPTION; look for no `Traceback` and no `ERROR`). Then the listing should contain `model.onnx` of about **470 MB** (the official repo's own `model.onnx` is 470 MB) and tokenizer files (`tokenizer.json`, `tokenizer_config.json`, ...).

Warnings in yellow/red about "opset", "TracerWarning" or "deprecated" are normal. A `Traceback` that ends in an error line is not: send a screenshot of the last 20 lines.

Send back: **screenshot of the `dir` listing**.

### Step 7: shrink it to INT8 (task c, part 2)

Roman Urdu: Ab bade model ko INT8 mein chhota karte hain; hamari asli sawal yahi hai ke e5 ka INT8 size kitna aata hai (plan ka andaza 118 MB).

```
.\e5env\Scripts\optimum-cli.exe onnxruntime quantize --onnx_model models\e5_onnx_fp32 --avx2 -o models\e5_onnx_int8
dir models\e5_onnx_int8
```

You should see: a short run (1 to 3 minutes), then a listing with one `.onnx` file, `model_quantized.onnx`, of roughly **110 to 125 MB**. Plan says 118 MB; the official AVX-512 INT8 file is 118 MB too, an AVX2 one should be close (ASSUMPTION).

If it complains that `--avx2` is not known or that the CPU does not support something, send the screenshot; do not change the flag yourself.

Send back: **screenshot of the `dir` listing** (the Length column is what Claude needs).

### Step 8: put the check script on your PC

Roman Urdu: Ye aik hi Python script hai jo size, parity aur speed naapti hai; usay Notepad mein paste karke `e5_check.py` naam se save karna hai.

1. In PowerShell run:

```
notepad e5_check.py
```

2. Notepad asks "Do you want to create a new file?" (ASSUMPTION about the exact words): click **Yes**.
3. Copy **everything** in the grey box in section 3 below (from `"""e5_pc_check.py` down to the last line `sys.exit(main())`), paste it into Notepad, press **Ctrl+S**, close Notepad.
4. Check it was saved correctly (this prints nothing when it is fine):

```
.\e5env\Scripts\python.exe -m py_compile e5_check.py
(Get-Content e5_check.py).Count
```

You should see: the first command prints nothing; the second prints a number close to **462** (the original has 462 lines; a difference of a few lines is OK, Notepad may add or drop a blank line). A `SyntaxError` means something was cut or changed while pasting: send a screenshot. If it says `can't open file` or you see `e5_check.py.txt` in `dir`, Notepad saved it with the wrong name: send a screenshot.

Send back: the **number** that the second command printed (and "ho gaya").

### Step 9: run the check (tasks d, e, f, g)

Roman Urdu: Ab asli naap: sizes, 20 jumlon ka tokenizer match, 1,000 jumlon ki speed (2 baar). Laptop charger par, baaqi programs band; 1 se 5 minute lagte hain.

```
.\e5env\Scripts\python.exe e5_check.py --hf-dir models\e5_hf --fp32-dir models\e5_onnx_fp32 --int8-dir models\e5_onnx_int8
```

You should see (the numbers will be yours), printed one after another:

```
int8 model: 118.xx MB
tokenizer.json: 17.1 MB, sentencepiece.bpe.model: 5.07 MB
tokenizer parity (20 fixed): 20 of 20 same (fast vs exported)
tokenizer parity (20 fixed): 20 of 20 same (fast vs slow SentencePiece)
speed pass 1: median NN.N ms, p95 NN.N ms (end to end, 1 sentence at a time)
speed pass 2: median NN.N ms, p95 NN.N ms (end to end, 1 sentence at a time)
speed one CPU thread: median NN.N ms, p95 NN.N ms (end to end, 1 sentence at a time)
RAM of this program: before model NNN MB, after speed test NNN MB, peak NNN MB

DONE. Result file: results.json
```

- It may print a few harmless lines from `transformers` first.
- If it says `MISSING OR BROKEN PACKAGES: ...` or `FOLDER NOT FOUND: ...`: a step before did not finish, or you are not in `C:\e5work`; send a screenshot.
- If it prints "Some parts had errors": the error lines are printed under it (and also saved in `results.json`); send a screenshot of them, then still do step 10.
- Do not touch the laptop for the 1 to 5 minutes (a busy laptop gives slower, noisy times).

What the script does, in plain words: it measures the files you made, tokenizes 20 fixed invented sentences with the Hugging Face tokenizer and with the tokenizer saved next to the exported model, and compares the token numbers; then it warms up on 40 sentences (not counted), embeds 1,000 generated invented sentences one by one (like a phone answering one question), twice, and notes median and p95; it repeats 300 of them with only one CPU thread (closer to a cheap phone); it embeds them in groups of 32; it notes how much memory (RAM) its own program uses; and it compares INT8 against fp32 on the 20 sentences. It makes **no internet connection** (it is switched off inside the script; the only download in this whole runbook is step 5 and the `pip` lines of step 4). It prints only counts and times, never a sentence.

Send back: a **screenshot of the printed lines**.

### Step 10: send the one small result file (task g)

Roman Urdu: Aakhri step: `results.json` (chhoti file, koi personal data nahi) mujhe bhej dein; pehle Notepad mein khol kar khud dekh sakte hain.

```
notepad results.json
```

What is inside: Python and package versions, the CPU model name and Windows version, file names and sizes, token counts, timings, RAM figures. **No** PC name, no user name, no folder paths, no sentences from your shop or customers (the 20 + 1,000 sentences are invented by the script and not saved in the file). Check it yourself in Notepad if you wish.

Send back: the file `C:\e5work\results.json` itself (attach it in the chat), plus one line: "ho gaya".

After this, do **not** delete `C:\e5work`. Claude may ask for a repeat run later (for example on battery or with the other CPU mode), using the same folder.

### Step 11 (P0-1 CPU-training time; owner-timed on the HP EliteBook; script written 1 Dec 2026, NOT yet run on Windows)

Roman Urdu: Is step mein laptop par ek chhoti, tay-shuda training ka waqt naapa jata hai ("is CPU par training ho sakti hai ya nahi"). Aap ko kuch type nahi karna: sirf ek double-click.

What it is: pack v2 (files `run_train_time.bat`, `run_train_time.ps1`, `train_time.py`, next to `run_e5.bat` v2; Claude hands them to you; keep them all in one folder). Run `run_e5.bat` (v2) first, because it makes the Python room, the packages and the model folder; this step only reuses them. What `train_time.py` does (invented sentences only, made by the script with seed 313, never printed, never saved):

- A) loads the fp32 e5-small files (`models\e5_hf`);
- B) embeds 3,000 sentences with PyTorch (sentences per second; this is the cost of turning training rows into numbers);
- C) trains two small classifier heads (one Linear layer, one 256-unit MLP) on those embeddings, 20 epochs each;
- D) fine-tunes the e5 model itself for 60 steps of 16 sentences (2 epochs of 480 sentences; word-embedding table frozen, AdamW, lr 2e-5), takes the median step time and projects one epoch over 10,000 and over 50,000 rows;
- notes the RAM of the program and the total minutes. A safety stop skips later parts after 20 minutes.

Conditions (same as step 9): charger plugged in, other programs closed, nothing else touched while it runs, do not click inside the black window. No internet is used (switched off inside the script). It reads only the model folder; it writes `train_results.json` and `train_time_log.txt` in `C:\Users\<you>\e5work` and puts ONE copy, `e5_train_results.json`, into Downloads (Explorer opens with it selected). It never overwrites a different file there (it then adds a date-time to the name), and if Downloads is synced to OneDrive it copies nothing and opens the e5work folder instead. The pack scans the file for your user name, PC name and folder paths before it does so.

Send back: `e5_train_results.json` (attach it in the chat from the laptop's Claude app) and a photo of the last screen (the lines "A)", "B)", "C)", "D)", `TotalMinutes`, epochs, peak RAM). Run it once on the charger; Claude may ask for one more run on battery. The result answers one question only: how many minutes small fixed training runs take on this laptop (embedding rows, head training, full fine-tuning), so the plan can say yes or no to training on this CPU. It is a timing, not an accuracy test, and there is no pass limit written for it.

Tested here on Linux only (2 cores): the script ran end to end on a random-weight BERT with the same shape as e5-small (12 layers, 384 numbers, the same 250,037-word table size; real weights could not be downloaded on Claude's test machine), and on a tiny stand-in; the Windows `.ps1` was checked by a syntax parser and by reading, not run on Windows.

## 3. The script (copy all of it into Notepad in step 8)

```python
"""e5_pc_check.py - measures multilingual-e5-small (ONNX INT8) on this PC.

Does steps (d) to (g) of the runbook:
  d) real file sizes (model + tokenizer)
  e) time to embed 1,000 short invented sentences (median, p95)
  f) tokenizer parity on 20 fixed invented sentences
  g) writes results.json (no personal data, no paths, no PC name)

Usage (from the work folder):
  python e5_check.py --hf-dir models\\e5_hf --fp32-dir models\\e5_onnx_fp32 --int8-dir models\\e5_onnx_int8
"""
import argparse
import glob
import json
import os
import platform
import random
import statistics
import sys
import time

# Hard guarantee: no network call from this script (the model files are
# already on disk; nothing is downloaded or sent from here).
os.environ["HF_HUB_OFFLINE"] = "1"
os.environ["TRANSFORMERS_OFFLINE"] = "1"
os.environ["HF_HUB_DISABLE_TELEMETRY"] = "1"

# Imports are guarded, so this file also compiles and starts on a PC
# where a package is missing or broken (it then says which one).
IMPORT_ERR = {}
try:
    import numpy as np
except Exception as _e:
    np = None
    IMPORT_ERR["numpy"] = _e
try:
    import onnxruntime as ort
except Exception as _e:
    ort = None
    IMPORT_ERR["onnxruntime"] = _e
try:
    from transformers import AutoTokenizer
except Exception as _e:
    AutoTokenizer = None
    IMPORT_ERR["transformers"] = _e

SCRIPT_VERSION = "1.1"
PREFIX = "query: "  # e5 needs this prefix (model card)

# 20 fixed, invented sentences. Urdu-script ones are written as escapes
# so that this file stays plain ASCII.
FIXED_20 = [
    "Bashir ne Zaid ko paanch sau rupay diye",
    "Zaid ne Bashir ko paanch sau rupay diye",
    "show me the balance of Nadir",
    "Nadir ka hisaab dikhao",
    "aaj ki sale kitni hui",
    "how much did we sell this month",
    "Tariq se do hazar wapas mile",
    "Tariq ko do hazar nahi diye",
    "add a new customer called Fahad",
    "naya customer Fahad ka banao",
    "kal ka cashbook batao",
    "who owes me money",
    "kis ne mujhe paisay dene hain",
    "send a reminder to Salman",
    "Salman ko yaad dahani bhejo",
    "do not delete anything yet",
    "abhi kuch delete mat karo",
    "\u0639\u0644\u06cc \u0646\u06d2 \u0627\u062d\u0645\u062f \u06a9\u0648 \u067e\u0627\u0646\u0686 \u0633\u0648 \u0631\u0648\u067e\u06d2 \u062f\u06cc\u06d2",
    "\u0645\u06cc\u0631\u0627 \u062d\u0633\u0627\u0628 \u062f\u06a9\u06be\u0627\u0624",
    "\u0622\u062c \u06a9\u06cc \u06a9\u0644 \u0641\u0631\u0648\u062e\u062a \u06a9\u062a\u0646\u06cc \u06c1\u06d2",
]

NAMES = ["Bashir", "Zaid", "Nadir", "Tariq", "Fahad", "Salman", "Kamran",
         "Imran", "Rashid", "Usman", "Waqas", "Haroon", "Danish", "Shoaib"]
ITEMS = ["cheeni", "chawal", "daal", "sabun", "tel", "chai", "biscuit", "atta"]
VERBS = ["diye", "liye", "wapas mile", "udhaar diye", "jama kiye"]
TEMPLATES = [
    "{a} ne {b} ko {n} rupay {v}",
    "{a} ka hisaab dikhao",
    "{n} rupay ki {i} {a} ko bechi",
    "show the balance of {a}",
    "how much does {a} owe",
    "{a} se {n} rupay {v}",
    "add {n} kilo {i} to the stock",
    "{a} ko reminder bhejo",
    "kal {a} ne {i} khareedi",
    "is mahine ki sale batao",
    "did {a} pay {n} rupees",
    "{i} ka rate kya hai",
]


def make_1000():
    """1,000 generated invented sentences, always the same (seed 313)."""
    rng = random.Random(313)
    out = []
    for _ in range(1000):
        t = rng.choice(TEMPLATES)
        out.append(t.format(a=rng.choice(NAMES), b=rng.choice(NAMES),
                            n=rng.choice([50, 100, 250, 500, 1000, 2500, 5000]),
                            v=rng.choice(VERBS), i=rng.choice(ITEMS)))
    return out


def clean(text):
    """Remove this PC's folder and user name from any error text."""
    text = str(text)
    for bad in (os.getcwd(), os.path.expanduser("~"), os.getcwd().replace("\\", "/"), os.path.expanduser("~").replace("\\", "/")):
        if bad and len(bad) > 3:
            text = text.replace(bad, "<dir>")
    return text[:300]


def file_sizes(folder):
    """{relative file name: bytes} for one folder (names only, no full path)."""
    res = {}
    if not os.path.isdir(folder):
        return res
    for root, _dirs, files in os.walk(folder):
        for f in files:
            full = os.path.join(root, f)
            rel = os.path.relpath(full, folder).replace("\\", "/")
            if rel.startswith(".cache/"):
                continue
            res[rel] = os.path.getsize(full)
    return res


def mb(n):
    return round(n / 1e6, 2)


def pct(sorted_vals, p):
    """Simple nearest-rank percentile on an already sorted list."""
    k = max(0, min(len(sorted_vals) - 1, int(round(p / 100.0 * len(sorted_vals) + 0.5)) - 1))
    return sorted_vals[k]


def find_model(folder, prefer_quant):
    cands = sorted(glob.glob(os.path.join(folder, "*.onnx")))
    if not cands:
        return None
    if prefer_quant:
        q = [c for c in cands if "quant" in os.path.basename(c).lower()]
        if q:
            return q[0]
    return cands[0]


def ram_mb():
    """(current, peak) memory of THIS process in MB, or (None, None)."""
    try:
        if os.name == "nt":
            import ctypes
            from ctypes import wintypes

            class PMC(ctypes.Structure):
                _fields_ = [("cb", wintypes.DWORD),
                            ("PageFaultCount", wintypes.DWORD),
                            ("PeakWorkingSetSize", ctypes.c_size_t),
                            ("WorkingSetSize", ctypes.c_size_t),
                            ("QuotaPeakPagedPoolUsage", ctypes.c_size_t),
                            ("QuotaPagedPoolUsage", ctypes.c_size_t),
                            ("QuotaPeakNonPagedPoolUsage", ctypes.c_size_t),
                            ("QuotaNonPagedPoolUsage", ctypes.c_size_t),
                            ("PagefileUsage", ctypes.c_size_t),
                            ("PeakPagefileUsage", ctypes.c_size_t)]
            k32 = ctypes.WinDLL("kernel32", use_last_error=True)
            k32.GetCurrentProcess.restype = wintypes.HANDLE
            k32.K32GetProcessMemoryInfo.argtypes = [wintypes.HANDLE, ctypes.POINTER(PMC), wintypes.DWORD]
            k32.K32GetProcessMemoryInfo.restype = wintypes.BOOL
            pmc = PMC()
            pmc.cb = ctypes.sizeof(PMC)
            if not k32.K32GetProcessMemoryInfo(k32.GetCurrentProcess(), ctypes.byref(pmc), pmc.cb):
                return None, None
            return round(pmc.WorkingSetSize / 1e6, 1), round(pmc.PeakWorkingSetSize / 1e6, 1)
        cur = peak = None
        with open("/proc/self/status") as f:
            for line in f:
                if line.startswith("VmRSS:"):
                    cur = round(int(line.split()[1]) / 1000.0, 1)
                elif line.startswith("VmHWM:"):
                    peak = round(int(line.split()[1]) / 1000.0, 1)
        return cur, peak
    except Exception:
        return None, None


def make_session(path, threads=0):
    so = ort.SessionOptions()
    so.intra_op_num_threads = threads  # 0 = ONNX Runtime default (all cores)
    return ort.InferenceSession(path, sess_options=so, providers=["CPUExecutionProvider"])


def pool_and_normalise(hidden, mask):
    m = mask[..., None].astype(np.float32)
    summed = (hidden * m).sum(axis=1)
    counts = np.clip(m.sum(axis=1), 1e-9, None)
    vec = summed / counts
    norm = np.clip(np.linalg.norm(vec, axis=1, keepdims=True), 1e-12, None)
    return vec / norm


def run_session(sess, enc):
    names = [i.name for i in sess.get_inputs()]
    feed = {}
    for n in names:
        if n in enc:
            feed[n] = enc[n].astype(np.int64)
        elif n == "token_type_ids":
            feed[n] = np.zeros_like(enc["input_ids"], dtype=np.int64)
    out = sess.run(None, feed)
    return out[0]


def embed(sess, tok, texts):
    enc = tok([PREFIX + t for t in texts], padding=True, truncation=True,
              max_length=512, return_tensors="np")
    hidden = run_session(sess, enc)
    return pool_and_normalise(hidden, enc["attention_mask"])


def time_pass(sess, tok, sentences):
    """Batch size 1, like a phone answering one question."""
    total_ms, run_ms = [], []
    for s in sentences:
        t0 = time.perf_counter()
        enc = tok([PREFIX + s], padding=True, truncation=True,
                  max_length=512, return_tensors="np")
        t1 = time.perf_counter()
        hidden = run_session(sess, enc)
        pool_and_normalise(hidden, enc["attention_mask"])
        t2 = time.perf_counter()
        total_ms.append((t2 - t0) * 1000.0)
        run_ms.append((t2 - t1) * 1000.0)
    a, b = sorted(total_ms), sorted(run_ms)
    return {
        "n": len(sentences),
        "end_to_end_ms_median": round(statistics.median(a), 2),
        "end_to_end_ms_p95": round(pct(a, 95), 2),
        "end_to_end_ms_max": round(a[-1], 2),
        "model_only_ms_median": round(statistics.median(b), 2),
        "model_only_ms_p95": round(pct(b, 95), 2),
    }


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--hf-dir", default=os.path.join("models", "e5_hf"))
    ap.add_argument("--fp32-dir", default=os.path.join("models", "e5_onnx_fp32"))
    ap.add_argument("--int8-dir", default=os.path.join("models", "e5_onnx_int8"))
    ap.add_argument("--out", default="results.json")
    args = ap.parse_args()

    missing = []
    if np is None:
        missing.append("numpy")
    if ort is None:
        missing.append("onnxruntime")
    if AutoTokenizer is None:
        missing.append("transformers")
    if missing:
        print("MISSING OR BROKEN PACKAGES: " + ", ".join(missing))
        for k, v in IMPORT_ERR.items():
            print("  %s: %s" % (k, clean(v)[:200]))
        if "onnxruntime" in IMPORT_ERR:
            print("If it says DLL load failed: install the free Microsoft 'Visual C++ Redistributable' (x64), then run this again.")
        print("Otherwise go back to the install step (step 4) of the runbook and run it again.")
        return 2

    for label, folder in (("hf-dir (step 5)", args.hf_dir), ("fp32-dir (step 6)", args.fp32_dir),
                          ("int8-dir (step 7)", args.int8_dir)):
        if not os.path.isdir(folder):
            print("FOLDER NOT FOUND: %s  -> %s . Did you start from C:\\e5work, and did that step finish?" % (label, folder))
            return 3

    res = {"script_version": SCRIPT_VERSION, "errors": {}}

    # ---- environment (no PC name, no user name, no folders) ----
    def ver(name):
        try:
            from importlib.metadata import version
            return version(name)
        except Exception:
            return None
    res["environment"] = {
        "python": platform.python_version(),
        "os": platform.system() + " " + platform.release(),
        "machine": platform.machine(),
        "cpu": platform.processor(),
        "logical_cpus": os.cpu_count(),
        "onnxruntime": ver("onnxruntime"),
        "transformers": ver("transformers"),
        "optimum": ver("optimum"),
        "optimum-onnx": ver("optimum-onnx"),
        "torch": ver("torch"),
        "numpy": ver("numpy"),
        "sentencepiece": ver("sentencepiece"),
        "ort_providers": ort.get_available_providers(),
    }

    # ---- (d) real file sizes ----
    try:
        sizes = {}
        for label, folder in (("hf_download", args.hf_dir),
                              ("onnx_fp32", args.fp32_dir),
                              ("onnx_int8", args.int8_dir)):
            fs = file_sizes(folder)
            sizes[label] = {"files_bytes": fs, "total_mb": mb(sum(fs.values()))}
        int8_path = find_model(args.int8_dir, True)
        fp32_path = find_model(args.fp32_dir, False)
        tok_names = ["tokenizer.json", "sentencepiece.bpe.model",
                     "tokenizer_config.json", "special_tokens_map.json"]
        tok_hf = {n: sizes["hf_download"]["files_bytes"].get(n) for n in tok_names}
        tok_ex = {n: sizes["onnx_fp32"]["files_bytes"].get(n) for n in tok_names}
        sizes["summary"] = {
            "int8_model_file": os.path.basename(int8_path) if int8_path else None,
            "int8_model_mb": mb(os.path.getsize(int8_path)) if int8_path else None,
            "fp32_model_file": os.path.basename(fp32_path) if fp32_path else None,
            "fp32_model_mb": mb(os.path.getsize(fp32_path)) if fp32_path else None,
            "tokenizer_files_hf_bytes": tok_hf,
            "tokenizer_files_export_bytes": tok_ex,
            "tokenizer_json_mb": mb(tok_hf.get("tokenizer.json") or 0),
            "sentencepiece_model_mb": mb(tok_hf.get("sentencepiece.bpe.model") or 0),
        }
        res["sizes"] = sizes
        if sizes["summary"]["int8_model_mb"] is None:
            print("int8 model: NOT FOUND (step 7 did not finish)")
        else:
            print("int8 model: %s MB" % sizes["summary"]["int8_model_mb"])
        print("tokenizer.json: %s MB, sentencepiece.bpe.model: %s MB" % (
            sizes["summary"]["tokenizer_json_mb"], sizes["summary"]["sentencepiece_model_mb"]))
    except Exception as e:
        res["errors"]["sizes"] = clean(e)
        int8_path = fp32_path = None

    sentences_1000 = make_1000()

    # ---- (f) tokenizer parity ----
    tok_hf_obj = None
    try:
        tok_hf_obj = AutoTokenizer.from_pretrained(args.hf_dir, local_files_only=True)
        tok_ex_obj = AutoTokenizer.from_pretrained(args.fp32_dir, local_files_only=True)
        a = [PREFIX + s for s in FIXED_20]
        ids_a = tok_hf_obj(a)["input_ids"]
        ids_b = tok_ex_obj(a)["input_ids"]
        bad20 = [i for i in range(len(a)) if ids_a[i] != ids_b[i]]
        b1000 = [PREFIX + s for s in sentences_1000]
        i1 = tok_hf_obj(b1000)["input_ids"]
        i2 = tok_ex_obj(b1000)["input_ids"]
        bad1000 = [i for i in range(len(b1000)) if i1[i] != i2[i]]
        par = {
            "compared": "fast tokenizer of the HF download folder vs tokenizer saved next to the exported ONNX; and vs the slow SentencePiece tokenizer of the HF folder",
            "fixed_20_same": len(a) - len(bad20),
            "fixed_20_total": len(a),
            "fixed_20_mismatch_index": bad20,
            "generated_1000_same": len(b1000) - len(bad1000),
            "generated_1000_total": len(b1000),
            "token_count_fixed_20": [len(x) for x in ids_a],
        }
        # extra: slow SentencePiece tokenizer (closest to what a phone would use)
        try:
            tok_slow = AutoTokenizer.from_pretrained(args.hf_dir, use_fast=False,
                                                     local_files_only=True)
            ids_s = tok_slow(a)["input_ids"]
            bad_s = [i for i in range(len(a)) if ids_a[i] != ids_s[i]]
            par["slow_sentencepiece_fixed_20_same"] = len(a) - len(bad_s)
            par["slow_sentencepiece_mismatch_index"] = bad_s
        except Exception as e:
            par["slow_sentencepiece_note"] = "not run: " + clean(e)
        res["tokenizer_parity"] = par
        print("tokenizer parity (20 fixed): %d of %d same (fast vs exported)" % (par["fixed_20_same"], len(a)))
        if "slow_sentencepiece_fixed_20_same" in par:
            print("tokenizer parity (20 fixed): %d of %d same (fast vs slow SentencePiece)" % (
                par["slow_sentencepiece_fixed_20_same"], len(a)))
        else:
            print("slow SentencePiece check: not run (reason is inside results.json)")
    except Exception as e:
        res["errors"]["tokenizer_parity"] = clean(e)

    # ---- (e) speed of the INT8 model ----
    try:
        if not int8_path:
            raise RuntimeError("no .onnx file found in the int8 folder")
        if tok_hf_obj is None:
            raise RuntimeError("tokenizer did not load, see tokenizer_parity error")
        ram_before, _ = ram_mb()
        t0 = time.perf_counter()
        sess = make_session(int8_path)
        load_ms = (time.perf_counter() - t0) * 1000.0
        ram_loaded, _ = ram_mb()
        for s in FIXED_20 + sentences_1000[:20]:  # warm-up, not counted
            embed(sess, tok_hf_obj, [s])
        passes = [time_pass(sess, tok_hf_obj, sentences_1000) for _ in range(2)]
        t0 = time.perf_counter()
        for i in range(0, 1000, 32):
            embed(sess, tok_hf_obj, sentences_1000[i:i + 32])
        batch_s = time.perf_counter() - t0
        vec = embed(sess, tok_hf_obj, FIXED_20[:1])
        ram_after, ram_peak = ram_mb()
        lens = sorted(len(x) for x in tok_hf_obj([PREFIX + t for t in sentences_1000])["input_ids"])
        # same model, but only ONE CPU thread (closer to a cheap phone)
        sess1 = make_session(int8_path, 1)
        for s in sentences_1000[:10]:  # warm-up, not counted
            embed(sess1, tok_hf_obj, [s])
        one_thread = time_pass(sess1, tok_hf_obj, sentences_1000[:300])
        del sess1
        res["speed_int8"] = {
            "provider": "CPUExecutionProvider",
            "threads_default_pass": "ONNX Runtime default (all cores), logical cpus = %s" % os.cpu_count(),
            "model_load_ms": round(load_ms, 1),
            "embedding_dim": int(vec.shape[1]),
            "tokens_per_sentence_median": lens[len(lens) // 2],
            "tokens_per_sentence_max": lens[-1],
            "batch_size_1_pass_1": passes[0],
            "batch_size_1_pass_2": passes[1],
            "batch_size_1_one_thread_300_sentences": one_thread,
            "batch_32_total_seconds_for_1000": round(batch_s, 2),
            "ram_mb_before_model_load": ram_before,
            "ram_mb_after_model_load": ram_loaded,
            "ram_mb_after_speed_test": ram_after,
            "ram_mb_peak_whole_process_so_far": ram_peak,
            "note": "PC numbers only; a phone will be slower. RAM = this Python process (includes Python and tokenizer, so the model's own share is about after_speed_test minus before_model_load)",
        }
        for k, p in (("pass 1", passes[0]), ("pass 2", passes[1]), ("one CPU thread", one_thread)):
            print("speed %s: median %s ms, p95 %s ms (end to end, 1 sentence at a time)" % (
                k, p["end_to_end_ms_median"], p["end_to_end_ms_p95"]))
        print("RAM of this program: before model %s MB, after speed test %s MB, peak %s MB" % (
            ram_before, ram_after, ram_peak))
    except Exception as e:
        res["errors"]["speed_int8"] = clean(e)

    # ---- extra: how close is INT8 to FP32 on the 20 fixed sentences ----
    try:
        if int8_path and fp32_path and tok_hf_obj is not None:
            s32 = make_session(fp32_path)
            s8 = make_session(int8_path)
            v32 = embed(s32, tok_hf_obj, FIXED_20)
            v8 = embed(s8, tok_hf_obj, FIXED_20)
            cos = (v32 * v8).sum(axis=1)
            res["int8_vs_fp32_cosine_fixed_20"] = {
                "min": round(float(cos.min()), 5),
                "mean": round(float(cos.mean()), 5),
            }
    except Exception as e:
        res["errors"]["int8_vs_fp32"] = clean(e)

    with open(args.out, "w", encoding="ascii") as f:
        json.dump(res, f, indent=2, ensure_ascii=True)
    print("")
    print("DONE. Result file: " + args.out)
    if res["errors"]:
        print("Some parts had errors (also written inside the file). Send a screenshot of these lines:")
        for k, v in res["errors"].items():
            print("  ERROR in %s: %s" % (k, v[:200]))
    return 0


if __name__ == "__main__":
    sys.exit(main())
```

## 4. If something goes wrong (short list)

| What you see | What to do |
|---|---|
| `python` is not recognised / Store opens | Step 2b |
| Red `ERROR:` during step 4 | screenshot of the last 15 lines; do not retry more than once |
| Step 5 `ConnectionError` | check internet; try once more; else screenshot |
| Step 6 `ModuleNotFoundError: No module named '...'` | screenshot; Claude gives the one `pip install` line for that name |
| Step 6 or 7 says out of memory or disk full | free about 5 GB on C: and run the same line again; else screenshot |
| Step 9 shows a very high median (over 200 ms) | close other programs, plug in the charger, run step 9 once more; send both screenshots |
| `DLL load failed` (onnxruntime) | the free Microsoft "Visual C++ Redistributable (x64)" is missing: send a screenshot, Claude gives the official link |
| An error with a very long file path, or "No such file or directory" during step 4 | send a screenshot (Windows long-path setting; Claude gives the fix) |
| Antivirus pops up or deletes a file while installing | do not turn the antivirus off yourself; send a screenshot |
| `pip` says "not recognised" | never type plain `pip`; always use the full `.\e5env\Scripts\python.exe -m pip ...` line from step 4 |
| `$env:` lines forgotten after closing PowerShell | harmless; only Hugging Face usage statistics and a warning come back |

## 5. Sources checked (30 Nov 2026)

- Model card: `https://huggingface.co/intfloat/multilingual-e5-small` (parameters, prefix rule, license) and its file lists `.../tree/main` and `.../tree/main/onnx` (sizes).
- Optimum export guide: `https://huggingface.co/docs/optimum/exporters/onnx/usage_guides/export_a_model` and the optimum-onnx page `https://github.com/huggingface/optimum-onnx` (install, export command); PyPI pages for `optimum` and `optimum-onnx` (move to `optimum-onnx`, Python 3.9 or newer).
- Optimum quantisation guide: `https://huggingface.co/docs/optimum/onnxruntime/usage_guides/quantization` (`optimum-cli onnxruntime quantize`, `--arm64` / `--avx2` / `--avx512` / `--avx512_vnni` / `--tensorrt`).
- Package metadata and source of optimum-onnx 0.1.0 and optimum 2.1.0 from PyPI (dependencies, `--avx2` = U8U8, `model_quantized.onnx`, library guess), read by the 30 Nov review.
- Intel spec page for the i5-10310U: `https://www.intel.com/content/www/us/en/products/sku/201892/intel-core-i510310u-processor-6m-cache-up-to-4-40-ghz/specifications.html` (SSE4.1, SSE4.2, AVX2).
- ONNX Runtime: `https://onnxruntime.ai/docs/install/` and `https://onnxruntime.ai/docs/performance/model-optimizations/quantization.html`.
- PyTorch: `https://pytorch.org/get-started/locally/` (Python versions for Windows).
- huggingface_hub: `https://huggingface.co/docs/huggingface_hub/guides/download` and `.../package_reference/environment_variables`.
- Plan numbers: `Kickoff_Brief_Chatbot_Training_30Nov2026.md`, section 5, lines 211 to 250.

The script was syntax-checked with `python3 -m py_compile` and smoke-tested in the sandbox (Linux, Python 3.13, transformers 5.x, onnxruntime 1.32) on a tiny stand-in model and tokenizer
(sandbox cannot reach huggingface.co), also with all network calls forced to fail (it still ran), and with a missing folder, a missing onnxruntime and a missing int8 file (each gives a clear message). It has **not** been run on Windows or with the real e5 files: that is what steps 4 to 9 are for.
The Windows RAM reading (`GetProcessMemoryInfo` through `ctypes`) is untested on Windows; if the RAM numbers come out as `None`, Claude reads RAM from Task Manager in a later run. The optimum 2.1 / transformers below 4.58 combination is also untested here.
