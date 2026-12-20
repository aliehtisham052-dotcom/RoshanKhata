# Decisions of 20 Dec 2026 (owner, one question at a time, each with Claude's recommendation; he took the recommended option every time)

| Id | Question (invented example) | Decision | Consequence |
|---|---|---|---|
| D97 | Pins of the frozen sets: whole row, or the sentence columns only? | Input columns only (option A of decisions-19dec2026.md). | `pin_sha` in scripts/hudhud_review_gold.py; docs/gold-change-log.tsv holds every gold change; the pins are new hashes of the SAME files (whole-file hashes equal the old pins), so no noise run. |
| D99 | HudhudConfirm.kt (209 lines, no caller): keep or remove? | Remove. | Delete file + HudhudConfirmTest, drop its row in docs/hudhud-version-parts.tsv; BC-741 is closed by the read-only rule (BC-027) instead. |
| D100 | "Bank se 5 lakh loan lun to kya sahi hai?" | Refuse plainly: Hudhud keeps the book and does not advise on loans or interest; ask an expert or a scholar. | Engine + answer text + exam cases (a harness run and CI follow). |
| D101 | "Aaj gala kitna hua?" (sales 12,000: 8,000 cash, 4,000 credit) | Answer the drawer cash (8,000) with one line: "Aaj ki kul bikri 12,000, udhaar 4,000." | Engine/answer; a sales question stays a sales question. |
| D102 | "sale batao" with no period | Today's sales and this month's together. | Engine/answer. |
| D103 | Add Qwen3.5-0.8B to the laptop bake-off? (Apache-2.0, 201 languages claimed, Urdu not named on the card) | Yes, beside Qwen3-0.6B (within the plan's two model attempts). Claude's correction: the file is IQ4_XS, 493 MB, not 436 MB; the unsloth Q4_K_M is 533 MB (over the 500 MB cap). | Contender `qwen35` in scripts/experiments/v2_bakeoff (config, download set `qwen35-iq4xs-unsloth`, run_all, tests); the download is by his hand on his laptop. |

Status 20 Dec 2026: D97 and the HudhudConfirm removal are built (this commit); D100, D101 and D102 are built (commit 62e7d6cb, CI green on all six jobs; harness: only the 2 gold rows and 1 old drawer test moved, floors held); D103 is built in the pack.
