# Release register

What a release stands on, in one place (22 Dec 2026). The steps of a release day are in `docs/release-runbook.md`; this page says what
is inside the app, who holds the keys, which number comes next, which workflow does what and what is still open. This repository is
public: no key, password, phone number or address is ever written here.

## 1. Version numbers

| | Now in the source | Next release | Rule |
| --- | --- | --- | --- |
| Android `versionName` (`app/build.gradle.kts`) | 1.2.0 | **1.3.0** (the owner's decision, 22 Dec 2026) | Two releases never share a name. `aab.yml` refuses a new code under the last name. |
| Android `versionCode` | 4 | 5, or 4 if no bundle numbered 4 was ever uploaded: read it in Play Console > App bundle explorer first | Always one higher than the highest number Play has seen, on any track. It never goes back and is never used twice. |
| Windows `packageVersion` (`desktop/build.gradle.kts`) | 1.20.0 | MAJOR.MINOR by hand, BUILD by CI | `desktop.yml` stamps the run number as BUILD, so each MSI installs over the last. MAJOR stays above 0. |
| Windows `upgradeUuid` | fixed | never changed | Windows knows the app by it. Changed, the new version lands beside the old one. |
| Database `KHATA_DB_VERSION` | see `KhataDatabase.kt` | only ever up | With a migration and its schema file. Never lowered, not even in a rollback. |
| Backup `FORMAT_VERSION` | 21 | only ever up | An older app refuses a newer file (TOO_NEW) and says so. |

Misaal: Play has 4. The next bundle is 5 / 1.3.0. If 5 turns out bad, the repair is 6 / 1.3.1, never 4 again.

The 1.3.0 change itself is made on the release day, in a commit of its own.

## 2. Signing keys (the process, never the keys)

| Key | Where it lives | Who can use it | If it is lost or leaked |
| --- | --- | --- | --- |
| Android upload key | The owner's own offline copy, and GitHub Actions secrets `RELEASE_KEYSTORE_BASE64`, `RELEASE_STORE_PASSWORD`, `RELEASE_KEY_ALIAS`, `RELEASE_KEY_PASSWORD` | The build jobs of `build.yml` and `aab.yml` only. Those jobs cannot write to the repository; the publish jobs can, and hold no key | Play Console > App integrity > request an upload key reset. The app and its users are not touched |
| Android app signing key | Google Play (Play App Signing) | Google only | Nothing for us to lose |
| Windows signature | None yet: the MSI is not signed, and Windows warns. SHA-256 is in the release notes and `version.json` | - | Store or certificate before the public launch (owner's decision, 22 Dec 2026) |
| Firebase, Cloudflare, Supabase secrets | GitHub Actions secrets, by name in the workflows | The relay deploy jobs; the Firebase config also the Android builds | Make a new one at the provider, replace the secret, run the workflow again |

Rules: a key is never in a file of this repository, a log, a screenshot or a chat. The owner keeps two offline copies of the keystore in
two places, with the passwords apart from it. Once a year, and before a new computer replaces an old one, he opens the copy and checks
that it works. After a release, compare the upload certificate's SHA-256 in Play Console with the one `scripts/check_apk_signer.py`
expects. **To be confirmed by the owner:** that both offline copies exist today; nothing in the repository can show it.

## 3. Rollback

No store takes an app back to a lower version, and an older app must not open a newer book. A rollback is always the last good code under a
NEW, HIGHER number, with the database left as it is.

### Play

1. Play Console > Production > the release > **Halt rollout**. Phones that have it keep it.
2. Find the last good commit in its own release, `play-v<versionCode>` (bundle, R8 map, SHA-256, commit; never overwritten).
3. Revert the faulty code to it. Keep `KHATA_DB_VERSION`, every migration and every schema file.
4. Raise `versionCode` by one and the last part of `versionName`. Go through the runbook's checks.
5. Internal testing, then production, staged again.
6. A fault in shared data (live sync, a relay): turn the thing off at the relay first; that reaches phones that never update. Exact steps and the four levers: `docs/live-sync-emergency-switch.md` (prepared, not yet tried).

### MSI

1. The `desktop-test` release holds one MSI. Do not put an older file there: Windows refuses a lower version, and the app's own update check
   would offer something that cannot be installed.
2. Revert on the branch, push, and let `desktop.yml` build it: the run number makes it the higher version. `version.json` goes up last, so
   nobody is told of a build that is not there.
3. Check the MSI's SHA-256 against the release notes, install it over the bad version on one computer, open the book, look at the totals.
4. If one computer cannot wait: back up in the app, uninstall, install the new MSI, restore. An older MSI opens no book a newer one has
   upgraded; it says so and changes nothing.

There is no separate, stable Windows link yet; it is wanted before the public launch.

## 4. Workflow map

| File | Name | Starts on | What it does | Needed for a release |
| --- | --- | --- | --- | --- |
| `strings.yml` | Strings | push, pull request, hand | Nine languages and every script check, this register's bug classes among them | yes, green on the commit |
| `build.yml` | Android CI | push to `main` and `kmp-*`, pull request to `main`, hand | Android and shared tests; the test APK (`main`: latest, `kmp-*`: `kmp-test`) | yes |
| `instrumented.yml` | On-device tests | push to `main` and `kmp-*`, hand (`api_level`) | A real Android with R8 on | yes: 30 on the commit, 24 and 36 by hand |
| `desktop.yml` | Windows app | push to `main` and `kmp-*`, hand | Shared and computer tests, then the MSI and `version.json` on `desktop-test` | yes |
| `aab.yml` | Release AAB | hand only | The signed Play bundle, the minified test APK, and the kept `play-v` release | it is the release |
| `cloud-worker.yml` | Cloud relay | push to its folder, hand | Checks and deploys the Cloudflare relay | only when the relay changed |
| `relays.yml` | Relays | push to its folders, hand | Checks the PHP and Supabase relays, deploys Supabase. The PHP file is uploaded by the owner | only when a relay changed |
| `relay-health.yml` | Relay health | every hour, hand | Asks each relay whether it lives. The clock runs only from the default branch | no |
| `khata-web.yml` | Customer page | push to its folder, hand | Checks the customer's web page | only when it changed |
| `keyboard.yml` | Keyboard check | push to `main`, `kmp-*`, `keyboard-*`, hand | Fields stay in sight above the keyboard | look at it |
| `screen-proof.yml` | Screen proof | push to `kmp-*`, hand | Pictures of the screens | look at it |
| `screenshots.yml`, `poster3d-probe.yml`, `signature-proof.yml` | Store screenshots, Poster proof, Signature proof | hand (the last also `signature-*`) | Pictures | no |
| `firebase-check.yml`, `tsa-check.yml` | Firebase config check, TSA check | hand | One outside service each | when that service is in doubt |

## 5. Dependencies and licences

Read from the three build files on 22 Dec 2026. The licence is the one the project is known to publish; the machine this page was written on
could not open Google's or Maven's servers, so **no licence text was opened again that day**. "Verify" marks what a person must read first.

### In the phone's app

| What | Version | Licence |
| --- | --- | --- |
| Kotlin standard library, kotlinx-coroutines | 2.4.21, 1.9.0 | Apache 2.0 |
| AndroidX: core 1.13.1, splashscreen 1.0.1, exifinterface 1.3.7, appcompat 1.7.0, constraintlayout 2.1.4, recyclerview 1.3.2, viewpager2 1.1.0, lifecycle 2.8.2, activity 1.9.0, biometric 1.1.0, cardview 1.0.0, credentials 1.3.0, work 2.9.0, room 2.7.1 | as named | Apache 2.0 |
| Compose Multiplatform (runtime, foundation, material3) | 1.11.1 | Apache 2.0 |
| Material Components | 1.12.0 | Apache 2.0 |
| Filament and gltfio | 1.72.1 | Apache 2.0 |
| ZXing core | 3.5.3 | Apache 2.0 |
| OkHttp, Guava | 4.12.0, 33.4.0 | Apache 2.0 |
| Google API client for Android, Drive v3 | 2.2.0, rev20220815-2.0.0 | Apache 2.0 |
| Firebase Messaging (BoM 35.0.2) | from the BoM | Apache 2.0 for the client; Google's terms for the service |
| Play services: code scanner 16.1.0, text recognition 19.0.1, document scanner 16.0.0, auth 21.6.0; googleid 1.1.1 | as named | Android SDK licence and Google APIs terms: free to use, not open source. Verify |
| Play In-App Review, Install Referrer | 2.0.2, 2.2 | Play Core and Android SDK terms. Verify |

### Only in the computer's app

| What | Version | Licence |
| --- | --- | --- |
| Compose Desktop with Skiko and Skia | 1.11.1 | Apache 2.0; Skia BSD 3-clause |
| AndroidX SQLite bundled | 2.5.1 | Apache 2.0; SQLite itself is public domain |
| Gson | 2.11.0 | Apache 2.0 |
| org.json | 20250517 | Public domain |
| JNA | 5.17.0 | Apache 2.0 or LGPL 2.1, at our choice: we take Apache 2.0 |
| Apache PDFBox | 3.0.4 | Apache 2.0 |
| The Java 17 runtime packed into the MSI (Temurin) | the runner's | GPL 2 with the Classpath Exception: may be shipped with any app; its own licence files stay in the runtime folder |

### In the tests and the tools only, never shipped

JUnit 4.13.2 (EPL 1.0), Robolectric 4.16 (MIT), AndroidX Test (Apache 2.0), ICU4J 77.1 (Unicode License v3), wrangler 4.40.0 (MIT or
Apache 2.0), TypeScript 5.6.3 (Apache 2.0).

### Fonts, pictures, models, sentences

| What | Licence |
| --- | --- |
| Noto Nastaliq Urdu, Noto Naskh Arabic, Manrope, Sora, Playfair Display, IBM Plex Mono, Aref Ruqaa | SIL Open Font License 1.1 (`InvoiceFonts.kt`, `store/fonts/README.md`) |
| `google_sans_medium.ttf` | **Verify before the release**: no file in the repository says where this copy came from or under which licence |
| The posters' 3D models (`assets/poster3d`) | made by the scripts in `store/poster3d` |
| `isrg_root_x1.pem` | Let's Encrypt's public root certificate |
| The assistant's data | its own register, `docs/hudhud-rights-register.tsv`, and `docs/knowledge-licence-register.tsv` |

**Gap:** no page of either app lists these licences. Apache 2.0, BSD and the font licence ask that their notice goes with the app. A plain
"Open-source licences" page in About, on the phone and the computer, closes it. It is a recommendation, not built.

When a version in a build file changes, its line here changes in the same commit.

## 6. Open bug classes

`python3 scripts/check_bug_classes.py` counts them on every push. On 23 Dec 2026: 1412 classes in the register, **26 open**
(hudhud 20, money 1, release 2, backup 1, build 1, sync 1). Before a final APK the owner is told this count and these names.

| Id | Area | What | Waits for |
| --- | --- | --- | --- |
| BC-1116 | hudhud | Money collected this month: held back or read as today's sales (Arabic, Farsi, Indonesian) | model bakeoff |
| BC-1117 | hudhud | A dated or whole-book summary read as today's (Arabic, Bangla) | model bakeoff |
| BC-1118 | hudhud | Today's expenses read as sales (Farsi, Indonesian) | model bakeoff |
| BC-1119 | hudhud | Profit read as collections or sales (Indonesian, Sindhi) | model bakeoff |
| BC-1120 | hudhud | Ticket count read as the week's sales (Arabic) | model bakeoff |
| BC-1121 | hudhud | Goods that came in read as returns or a summary (Arabic, Indonesian) | model bakeoff |
| BC-1124 | hudhud | 'Which entry changed' read as the how-to page (Roman Urdu) | model bakeoff |
| BC-1126 | hudhud | Credit room left read as a list of names (Sindhi) | model bakeoff |
| BC-1127 | hudhud | Purchase invoices read as sales invoices (Arabic) | model bakeoff |
| BC-1128 | hudhud | 'Late payment': which side is asked back (Bangla) | owner |
| BC-1129 | hudhud | The owner's name read as the assistant's (Farsi) | model bakeoff |
| BC-1130 | hudhud | 'When does he pay' read as the last payment (Arabic) | model bakeoff |
| BC-1131 | hudhud | A privacy question read as the shop's details (Indonesian) | model bakeoff |
| BC-1250 | hudhud | The bank's five Sindhi 'kamai' rows carry an unsure label | model bakeoff |
| BC-1390 | money | Zakat: which debts are deducted | scholar |
| BC-1432 | hudhud | A retrained sense that read sales as profit was not shipped; the cause is not yet isolated | model bakeoff |
| BC-1445 | hudhud | 19 duplicate rows in the training bank | sense relearn |
| BC-1500 | release | Where an optional model and its runtime would be downloaded from | gate g |
| BC-1501 | release | The one test link cannot try a Play-delivered module | gate g |
| BC-1502 | hudhud | No official small model file under the size limit | gate g |
| BC-1560 | hudhud | Replies longer than the manner rules allow (147 soft, 0 hard) | golden regen |
| BC-1521 | hudhud | 'Whom should I ask for money today' read as who usually pays (Farsi) | done 23 Dec under his general instruction; he may reverse it |
| BC-1570 | build | Kinds of break the local gate cannot catch without a real runtime | runtimes |
| BC-1574 | backup | A phone's book recovery may take a damaged file at the book's name for a healthy one (suspected) | device |
| BC-1580 | sync | A script playing both devices of a shared book can still fill a relay's store | bounded in code 23 Dec; the relays in use need his upload (web/relay) and deploy (Worker, Supabase) |
| BC-2100 | hudhud | The 32 cards on how the app makes its own figures are drafts and answer nothing | review of each card |

One thing the count does not show: the golden-answer test skips itself on the 1st of a month, the first day of a week and near midnight, so a
green run on such a day proves less. `aab.yml` refuses a release built then.

## 7. The golden-ledger pack

Tests in `:shared` (`desktopTest`) that stop a release when two pages say different money. Invented books only.

| Test | What it does |
| --- | --- |
| `GoldenStoriesTest` | 200 small shops from fixed seeds, 30 acts each; after every act each main figure is read by every road (`GoldenLedger`), held to the rules between figures (`GoldenRules`) and set beside a second bookkeeper |
| `GoldenStoryTest` | One shop's two days with every figure worked out by hand |
| `GoldenBooksTest`, `GoldenRandomBooksTest` | Eight books by hand and twelve long random ones (BC-2300) |
| `RestoreFuzzTest`, `ImportFuzzTest` | Damaged backups and lists |

A failure names its shop and act; the same seed gives it again. A figure is never changed to make this pack pass: the cause is found first.
Not covered: a customer with counter tickets made a supplier (BC-2624, open, the owner's to decide).
