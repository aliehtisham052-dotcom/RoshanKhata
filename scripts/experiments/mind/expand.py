#!/usr/bin/env python3
"""Rows for the first stage: the patterns of shared/hudhud/mind, the example bank, and open data where its folder is given.
usage: expand.py <repo> <out.tsv> [<open data folder> [<MASSIVE data folder> <massive test.tsv>]] ; a row is: group, label, language, sentence. Fixed seed: the same rows every time.
The open sets and their licences are named in shared/hudhud/mind/CREDITS.md."""
import csv, glob, hashlib, json, os, random, re, sys
repo, out, opened = sys.argv[1], sys.argv[2], (sys.argv[3] if len(sys.argv) > 3 else None)
R = random.Random(313)
PER_PATTERN = 24
NAMES = ["{NAME}"] * 14 + ["khush {NAME}", "umeed {NAME}", "haji {NAME}", "{NAME} bhai", "{NAME} sahab", "dost {NAME}", "yar {NAME}", "allah {NAME}", "chaudhry {NAME}", "{NAME} traders", "{NAME} store", "malik {NAME}"]
NAMES_UR = ["{NAME}"] * 10 + ["حاجی {NAME}", "{NAME} بھائی", "{NAME} صاحب", "امید {NAME}", "خوش {NAME}"]
NAMES_HI = ["{NAME}"] * 10 + ["हाजी {NAME}", "{NAME} भाई", "{NAME} साहब", "उम्मीद {NAME}"]
FILL = {
 "ur-Latn": {"N": NAMES, "I": ["{ITEM}"] * 6 + ["cheeni", "chawal", "ghee", "sabun", "atta", "chai patti", "do {ITEM}", "5 bori {ITEM}"],
   "A": ["500", "3000", "1650", "12000", "250 rupay", "2,500", "paanch sau", "do hazar", "dhai hazar", "teen sau rupay", "ek lakh", "derh sau", "paanch hazar", "barah sau"],
   "D": ["kal", "aaj", "parso", "abhi", "pichle hafte", "subah", "is hafte", "jumme ko"],
   "C": ["yaar", "yar", "bhai", "dost", "jani", "ustad", "janab", "bhai jan", "jaan", "bhaiya", "sir", "ji", "buddy"]},
 "ur": {"N": NAMES_UR, "I": ["{ITEM}"] * 5 + ["چینی", "چاول", "گھی", "آٹا"], "A": ["500", "3000", "2,500", "پانچ سو", "دو ہزار", "ڈھائی ہزار", "ایک لاکھ", "تین سو روپے"],
   "D": ["کل", "آج", "پرسوں", "ابھی", "پچھلے ہفتے"], "C": ["یار", "بھائی", "دوست", "جناب", "استاد", "جی", "بھائی جان"]},
 "hi": {"N": NAMES_HI, "I": ["{ITEM}"] * 5 + ["चीनी", "चावल", "आटा"], "A": ["500", "3000", "2,500", "पांच सौ", "दो हजार", "ढाई हजार", "एक लाख"],
   "D": ["कल", "आज", "परसों", "अभी", "पिछले हफ्ते"], "C": ["यार", "भाई", "दोस्त", "जी", "उस्ताद", "भैया"]},
 "en": {"N": ["{NAME}"] * 8 + ["mr {NAME}", "{NAME} bhai", "{NAME} traders"], "I": ["{ITEM}"] * 5 + ["sugar", "rice", "soap"], "A": ["500", "3000", "2,500", "five hundred", "two thousand", "rs 1200"],
   "D": ["yesterday", "today", "last week", "just now", "this week"], "C": ["friend", "buddy", "bro", "my friend", "dear", "sir", "man", "yaar"]},
 "other": {"N": ["{NAME}"], "I": ["{ITEM}"], "A": ["500"], "D": [""], "C": [""]},
}
def one(p, f):
    s = re.sub(r"\[([^\]]*)\]", lambda m: R.choice(m.group(1).split("|")), p)
    s = re.sub(r"\{([NIADC])\}", lambda m: R.choice(f[m.group(1)]), s)
    return re.sub(r"\s+", " ", s).strip()
rows, seen = [], set()
def add(g, l, lang, s):
    k = (l, s.lower())
    if s and k not in seen:
        seen.add(k); rows.append((g, l, lang, s))
for path in sorted(glob.glob(repo + "/shared/hudhud/mind/*.txt")):
    lang = os.path.basename(path)[:-4]; label = None
    for n, line in enumerate(open(path, encoding="utf-8")):
        line = line.strip()
        if not line or line[0] == "#": continue
        if line[0] == "@": label = line[1:]; continue
        for _ in range(PER_PATTERN * 2):
            before = len(rows); add(f"p:{lang}:{n}", label, lang, one(line, FILL[lang]))
            if sum(1 for r in rows[-PER_PATTERN * 2:] if r[0] == f"p:{lang}:{n}") >= PER_PATTERN: break
BANK = {"salaam": "social.greet", "hello": "social.greet", "how_are_you": "social.wellbeing", "thanks": "social.thanks", "bye": "social.bye", "praise": "social.praise", "address": "social.calling",
 "who_are_you": "assistant.who", "maker": "assistant.who", "app_about": "assistant.can", "abilities": "assistant.can", "can_talk": "assistant.can", "languages": "assistant.can", "privacy": "assistant.can",
 "owner_name": "assistant.who", "act_fly": "assistant.act", "act_dance": "assistant.act", "act_jump": "assistant.act", "help_howto": "howto.app", "entry_gave": "entry.gave", "entry_got": "entry.got"}
for path in sorted(glob.glob(repo + "/shared/hudhud/*.tsv") + glob.glob(repo + "/shared/hudhud/more/*.tsv")):
    lang = os.path.basename(path)[:-4]
    for line in open(path, encoding="utf-8"):
        c = line.rstrip("\n").split("\t")
        if len(c) < 2 or line[0] == "#": continue
        l = BANK.get(c[0]) or ("figure.party" if c[0].startswith("party_") else "figure.goods" if c[0].startswith("goods_") else "figure.shop")
        add("b:" + hashlib.sha256(c[1].encode()).hexdigest()[:8], l, lang, c[1])
# The W5 pool: Claude-written questions of the shop in nine languages (docs/hudhud-rights-register.tsv RS-56); never the 220 rows another AI wrote.
W5 = repo + "/docs/archive/w5-class-bank/"
other_ai = {l.split("\t")[2].strip().lower() for l in open(W5 + "w5-pool-OWNERAI.tsv", encoding="utf-8") if l.count("\t") > 2}
for line in open(W5 + "additions-w5.tsv", encoding="utf-8"):
    c = line.rstrip("\n").split("\t")
    if len(c) < 3 or line[0] == "#" or c[2].strip().lower() in other_ai: continue
    l = BANK.get(c[1]) or ("figure.party" if c[1].startswith("party_") else "figure.goods" if c[1].startswith("goods_") else "figure.shop")
    add("w:" + hashlib.sha256(c[2].encode()).hexdigest()[:8], l, c[0], c[2])
if opened:
    WHO = "what_is_your_name are_you_a_bot how_old_are_you who_made_you where_are_you_from do_you_have_pets what_are_your_hobbies who_do_you_work_for".split()
    WORLD = "weather fun_fact flip_coin roll_dice recipe book_flight book_hotel translate meaning_of_life calories cook_time directions distance flight_status restaurant_suggestion restaurant_reviews traffic travel_suggestion timezone vaccines gas_type nutrition_info ingredient_substitution measurement_conversion plug_type jump_start oil_change_how tire_pressure uber car_rental movie next_holiday credit_score".split()
    DEVICE = "alarm timer play_music next_song what_song smart_home make_call text find_phone share_location current_location update_playlist whisper_mode".split()
    M = {"greeting": "social.greet", "goodbye": "social.bye", "thank_you": "social.thanks", "tell_joke": "social.joke", "what_can_i_ask_you": "assistant.can"}
    M.update({k: "assistant.who" for k in WHO}); M.update({k: "outside.world" for k in WORLD}); M.update({k: "outside.device" for k in DEVICE})
    d = json.load(open(opened + "/clinc_full.json"))
    for part in ("train", "val", "oos_train", "oos_val"):
        for s, y in d[part]:
            l = "outside.world" if y == "oos" else M.get(y)
            if l and (l[:7] != "outside" or y == "oos" or R.random() < 0.35): add("c:" + hashlib.sha256(s.encode()).hexdigest()[:8], l, "en", s)
    for r in csv.DictReader(open(opened + "/htop_train.tsv", encoding="utf-8"), delimiter="\t", quoting=csv.QUOTE_NONE):
        if r["domain"] in ("alarm", "music", "navigation", "timer", "weather", "event", "messaging"):
            l = "outside.world" if r["domain"] in ("weather", "event", "navigation") else "outside.device"
            add("h:" + hashlib.sha256(r["en_query"].encode()).hexdigest()[:8], l, "ur-Latn", r["cs_query"])
if len(sys.argv) > 5:
    # MASSIVE 1.1 (Amazon, CC BY 4.0). Lists, calendar and orders are left out: a shop says such things of its own book. Its test part is only measured.
    def massive(i):
        if i in ("general_greet", "general_joke"): return "social." + i[8:]
        if i == "datetime_query": return "figure.shop"
        if i.split("_")[0] in ("alarm", "iot", "play", "music", "email"): return "outside.device"
        if i.split("_")[0] in ("weather", "news", "qa", "recommendation", "cooking", "transport", "social"): return "outside.world"
    n = {}
    with open(sys.argv[5], "w", encoding="utf-8") as test:
        for lang, loc in (("ur", "ur-PK"), ("hi", "hi-IN"), ("en", "en-US"), ("bn", "bn-BD"), ("fa", "fa-IR"), ("ar", "ar-SA"), ("id", "id-ID")):
            for line in open(f"{sys.argv[4]}/{loc}.jsonl", encoding="utf-8"):
                r = json.loads(line); l = massive(r["intent"]); s = re.sub(r"\s+", " ", r["utt"]).strip()
                if not l: continue
                if r["partition"] == "test": test.write(f"m:{r['id']}\t{l}\tmassive-{lang}\t{s}\n")
                elif r["partition"] == "train" and n.get((lang, r["intent"]), 0) < 40:
                    n[lang, r["intent"]] = n.get((lang, r["intent"]), 0) + 1; add(f"m:{r['id']}", l, lang, s)
with open(out, "w", encoding="utf-8") as f:
    for r in rows: f.write("\t".join(r) + "\n")
from collections import Counter
print(len(rows), "rows", dict(Counter(r[1] for r in rows)), dict(Counter(r[2] for r in rows)))
