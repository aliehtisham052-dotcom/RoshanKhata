# e5-small really trained, on the old 67-meaning sentences (1 Jan 2027)

Trial outside the app. 25,013 sentences (bank + additions, 61 meanings mapped to parts), 3 passes, vocabulary cut to 19,763 pieces, 29.3M numbers.
- Held-out sentences of the SAME 61 meanings: all parts right 96.6 percent, meaning 93.1 percent.
- The 70 frozen sentences over the whole app (`../map/set.tsv`, never trained on): door and subject both right e5 40, untrained Gemma 4 E2B with the app's map 54. Talk door 6 against 10.
- Int8: 29.7 MB, about 71 MB memory added, 3.6 ms a sentence, on this cloud machine. Not measured on a phone.

Reading: the body is light and learns; the 67-meaning material is what fails on a new question ("naya bill banao" became today's bills). More sentences of
the same meanings cannot cure that. A held-out score on the same meanings must never again be quoted as understanding.
