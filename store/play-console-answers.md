# What the Play Console says

The answers given in the Play Console live only there, so nobody can compare them with the app. This is their copy.
**UNKNOWN** means the owner has not sent the page yet: it is not an answer, and nothing here is guessed.
When he sends a screenshot, write the answer as the page words it and the day it was seen. `scripts/check_data_flows.py`
reads this table: a row is UNKNOWN with no day, or an answer with its day. What the app really sends is in
`docs/data-flows.tsv` (the flows named in the last column).

| Page | Question | Answer | Seen on | Compare with |
|---|---|---|---|---|
| Data safety | Does the app collect or share any of the required user data types? | UNKNOWN | - | F01-drive F02-relay-cloudflare F03-relay-hosting F05-fcm F06-khata-page F17-mlkit |
| Data safety | Is all user data encrypted in transit? | UNKNOWN | - | F01-drive F06-khata-page F07-time-stamps |
| Data safety | Can users ask for their data to be deleted? | UNKNOWN | - | F01-drive F06-khata-page |
| Data safety | Data types ticked | UNKNOWN | - | F05-fcm F06-khata-page F16-speech F17-mlkit |
| Financial features | Which features are declared? | UNKNOWN | - | none |
| Contacts | Why does the app read contacts? | UNKNOWN | - | none |
