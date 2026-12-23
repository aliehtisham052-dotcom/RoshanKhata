# Release runbook

What to do on a release day, and when an update turns out bad (22 Dec 2026, RK-063).

## Before a Play bundle

1. In `app/build.gradle.kts` raise `versionCode` by one and `versionName` with it. Two releases never share a name.
2. Push. Wait for four green runs on that very commit: Android CI, Windows app, Strings, On-device tests (API 30).
3. By hand, Actions > On-device tests > Run workflow: once with `api_level` 24 (the lowest supported) and once with 36 (the target).
4. Actions > Release AAB > Run workflow. It refuses by itself when Strings or On-device tests are not green on the commit, when the
   versionCode or versionName did not move, when a Room schema changed, when the golden answers skipped themselves (the 1st of a
   month, the first day of the week, near midnight: run it on another day), when a language would be left out, or when R8 did too little.
5. Install `RoshanKhata-release-test.apk` from the `release-test` release and walk through sign-in, backup, restore, PDF, App Lock, QR scan.
6. Upload `RoshanKhata-release.aab` from the `release-aab` release to internal testing first. Install it from Play on an English phone,
   choose Urdu in the app with the internet off: every screen must turn Urdu.

Every run also keeps its own release, `play-v<versionCode>`: the bundle, the R8 map, their SHA-256 and the commit. These are never
overwritten or deleted.

## Before ANY APK or MSI is handed to the owner: look at the pictures of that commit (23 Dec 2026)

The owner found an overlap that was plain in the CI pictures, which nobody had downloaded. So: **no APK, MSI or bundle is handed over
until the pictures made from that very commit have been downloaded and looked at, screen by screen, by a person or an agent that says
what it saw.** A green run is not that: the tests cannot see an overlap.

1. Take the commit (`git rev-parse HEAD`) and the run's number. The pictures on a release are replaced by every run, so first check
   the release names your commit: Windows `version.json` has `"commit"`; the phone's `screen-proof` release notes say "made ... from <sha>".
2. In a new empty folder (never inside the repository), download and unpack. Public releases need no sign-in:

       mkdir /tmp/look && cd /tmp/look
       B=https://github.com/aliehtisham052-dotcom/RoshanKhata/releases/download
       curl -sSL -o version.json $B/desktop-test/version.json && cat version.json     # the commit must be yours
       curl -sSL -o screen-proof.zip $B/screen-proof/screen-proof.zip && unzip -q screen-proof.zip -d phone
       # Windows pictures are single files on desktop-test; list them, then fetch the ones of the pages you changed, or all:
       curl -sSL https://api.github.com/repos/aliehtisham052-dotcom/RoshanKhata/releases/tags/desktop-test \
         | python3 -c "import sys,json;[print(a['browser_download_url']) for a in json.load(sys.stdin)['assets'] if a['name'].endswith('.png')]" > urls.txt
       mkdir win && (cd win && xargs -n1 curl -sSLO < ../urls.txt)

3. Look at them (open each picture): every screen the commit touched, in English and Urdu, day and night, at 150% text, and the
   sideways ones (they must be wider than tall). Look for words cut or overlapping, a figure cut to "Rs", a row pushed off the
   screen, dark on dark. Write down what was seen; an overlap is a fault, whatever the tests said.
4. If the phone's zip holds no picture or is from another commit, the run failed or did not run: the pictures are NOT looked at, so
   nothing is handed over. With `scripts/screen_diff.py` the changes against the last good set are listed (exit 1 = look at the sheets,
   exit 2 = could not compare, never "fine").

## Rolling out

Production, staged: 10% for two days, then 50%, then 100%. Before each step look at Android vitals (crashes and ANRs of the new
versionCode only) and at the reviews. When either is clearly worse than the version before: halt.

## When a release is bad

There is no way back to a lower version. Play refuses a lower versionCode, Android has no downgrade of the book, and the computer
refuses a book from a newer app on purpose, because an older app would misread it. Recovery is always a NEW, HIGHER build.

1. Play Console > Production > Halt the rollout. New installs stop getting it; phones that have it keep it.
2. Find the last good commit in its `play-v<versionCode>` release.
3. Revert the faulty code to it. **Keep the database: never lower `KHATA_DB_VERSION`, never remove a migration or a schema file.** A phone
   that opened the bad version already has the newer book.
4. Raise `versionCode` and `versionName`, go through "Before a Play bundle", and release to 100% once internal testing is right.
5. To read a crash from the bad version, use the R8 map of its own `play-v` release.

## The computer's app

`desktop-test` holds one MSI. Its SHA-256 is in the release notes and in `version.json`. An installed app is told of a new build only
once `version.json` changes, and that file goes up last. A bad build is answered with a new push, never by putting an older MSI back:
Windows refuses the lower version. A push from another line of work does not replace the file; run the workflow by hand to do it.
