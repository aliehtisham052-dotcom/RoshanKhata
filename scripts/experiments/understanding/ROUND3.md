# Round 3, 1 Jan 2027 (third and last training)
Material: 5,865 new free sentences (9 languages, every subject x kind of question counted), old 11,822 kept with 48 labels corrected
(16 of them said "open X's khata" = do; that was why "Aslam ka khata batao" failed). Mishearing lists, joint decoding (2,627 whole answers).
Sealed exam 3: 500 new questions, two writers, a blind judge agreed on 493 before seeing the answers. Near-copies (38) taken out of training.
All three were AI helpers; no native speaker checked Sindhi, Bengali, Arabic, Persian or Indonesian.

| | right | money side wrong |
|---|---|---|
| round 2 on its exam of 300 | 252 (84.0%) | 13 |
| round 3 on exam 3 | 442/500 (88.4%) | 12 |
| same, int8 46.7 MB | 437/500 (87.4%) | 11 |

Pass mark was 90% and 0 wrong money sides: NOT PASSED as an answerer of everything.
Only when sure: >=0.8 390/500 answered, 98.5% right, 1 wrong side; >=0.9 296/500, 99.0%, 0 wrong sides. (Dev exams 1+2: >=0.9 318/600, 95.9%, 2 wrong sides.)
Right answer among its first three: 475/500 (95.0%).
The sure lines above were measured with the full model, not int8, and read off after the marking. Not measured: speed on a phone, live use.
Phone form (int8) with joint decoding: 438/500, 11 wrong sides; sure >=0.9: 287 answered, 98.6% right, 1 wrong side; >=0.8: 384, 97.1%, 2; first three 476/500.
16 plain daily sentences tried by hand (Roman Urdu, Urdu, Hindi): 16 right, "Aslam ka khata batao" among them.
