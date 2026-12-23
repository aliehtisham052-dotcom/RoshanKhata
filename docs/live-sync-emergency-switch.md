# Live sync emergency switch: exact steps (23 Dec 2026)

Status: **prepared, not switched on, not tried.** Nothing here deploys or changes a server by itself. Each step that does is
marked OWNER'S YES and waits for it. Checked at base commit fe2dbee4: the release `live-control` does **not** exist on the
repository (its releases today: screen-proof, signature-proof, kmp-test, desktop-test, release-aab, poster-proof,
store-screenshots, release-test, latest), so `live.json` answers 404, which the apps read as "live sync runs".

## What can stop live sync (four levers, all already in the code)

| Lever | Reaches | Speed | Switched by |
| --- | --- | --- | --- |
| A. `live.json` on the `live-control` release (`LiveControl.kt`) | every phone and computer, every app version that has LiveControl | each app reads it at most every 6 hours, at once after the app is closed and opened (a new process reads first); a missed read is tried again after 10 minutes | `scripts/live_switch.py` (below) or by hand |
| B. Cloudflare relay: variable `LIVE` = `"0"` (`cloud/worker`) | every device whose rounds use that relay: the relay answers 503 `halted`, the live line closes with 4503 | at once | wrangler.toml + `cloud-worker.yml` with "deploy" ticked |
| C. Supabase relay: secret `RK_LIVE` = `0` (`supabase/functions/daakiya`) | same, for that relay | at once if the function reads the secret on its next start (not proved: look at its health after) | `supabase secrets set` |
| D. Owner's hosting relay: an empty file named `halt` in the relay's store folder (`web/relay/index.php`) | same, for that relay | at once | hPanel File Manager |

A relay that answers 503 is passed over by the app, as one that cannot be reached; the books on the devices are never touched. A
relay's health then says `{"ok":true,"live":false,...}`, and relay-health.yml says "HALTED" in its run and opens no issue.
Stop everything: A alone is enough for phones that read it; B, C and D together stop everything for phones that never update or
cannot read GitHub. Use A first (it also shows the state "stopped for everyone" on screen), then the relays if the fault is in a relay.

## Lever A, exact steps (OWNER'S YES before step 3)

1. Look: `python3 scripts/live_switch.py show` (reads the public address only). Today: "no file (404): live sync runs".
2. See what would happen: `python3 scripts/live_switch.py off` prints the file it would write and changes nothing.
3. OWNER'S YES: `python3 scripts/live_switch.py off --apply` on a computer where `gh` is signed in as the repository owner.
   It makes the `live-control` release if there is none (a pre-release, never "Latest"), uploads `live.json` with `--clobber`,
   reads the public address back and says "Done" only if the file there is the one it wrote.
4. Turn live sync on again: `python3 scripts/live_switch.py on --apply`. (Deleting the asset also works: a 404 means live.)
5. `--seal off` additionally stops the book seal's time-stamp requests (`{"seal": false}`); the default keeps them on.
By hand instead: release `live-control`, asset `live.json`, text `{"live": false}`.

## Levers B, C, D, exact steps (each OWNER'S YES)

- B, Cloudflare: in `cloud/worker/wrangler.toml` set `LIVE = "0"`, run the "Cloud relay" workflow by hand with deploy ticked. Back: `"1"`
  and deploy again. Editing the variable only on Cloudflare's dashboard is lost by the next deploy (a deploy keeps wrangler.toml's variables).
- C, Supabase: `supabase secrets set RK_LIVE=0 --project-ref tcztkeyliletxshhkhnz`; back: `supabase secrets unset RK_LIVE --project-ref tcztkeyliletxshhkhnz`
  (the code halts only on the exact text `0`). Then ask `https://tcztkeyliletxshhkhnz.supabase.co/functions/v1/daakiya/v1/health`: it must say `"live":false`.
  If it still says true, the function did not pick the secret up: deploy it again with the "Relays" workflow (deploy ticked).
- D, hosting: hPanel > File Manager > the store folder (`rk-relay-data/` beside `public_html`, else `public_html/r/data/`) > new empty file `halt`.
  Delete the file to resume. Check `https://ehtisham.shop/r/v1/health` says `"live":false`.

## To try it once with the owner (a drill that harms nobody)

1. D only, five minutes: create `halt`, run "Relay health" by hand (Actions > Relay health > Run workflow): expect a yellow
   warning "hosting is HALTED", no `relay-down` issue; the app uses the other two relays. Delete `halt`, run it again: no warning.
2. A: `show`, then `off`, then `off --apply`, then close and open the app on the owner's own phone and look at Live sync's
   status (it must say live sync is stopped for everyone), then `on --apply`, close and open again: it runs again. Phones that
   are not restarted keep what they last read for up to 6 hours, so the drill is seen on the owner's phone only; say so before.
3. Write the result (what each status said, how many minutes GitHub took to show the new file) here, under this line.

## What is NOT proved

- That GitHub serves a replaced release asset at once (not measured; the tool reads it back and says if it is still the old one).
- That Supabase takes a changed secret without a deploy.
- That the owner's phone shows the right words when A is on (the code returns `Result.Halted`; not looked at on a screen).
- The relay-health workflow runs hourly only from the default branch (main): until it is merged there, nothing is asked.
