# Recycle Bin: deleted accounts stay until the owner deletes them (D54, 3 Dec 2026)

The owner's decision D54 (docs/decisions-02dec2026.md): a deleted customer or supplier account and its entries never
leave the Recycle Bin by themselves. They stay until he chooses Delete forever for that account and answers two
questions. Single deleted entries keep the 30 days. Restore is unchanged. Phone and Windows follow the same rule.

## Before

- Phone: `RecycleBinActivity.purgeExpired` ran every time the bin was opened. It called `purgeBinKinds`,
  `purgeOldEntries` and **`purgeOldParties(cutoff)`**. The last one hard-deletes every binned party deleted more than
  30 days ago, and the cascade on `transactions.partyId` takes all its entries with it.
- Windows: the same `purgeOldParties(cutoff)` ran every time a book opened (`Main.kt`, `Book`'s first `LaunchedEffect`).
- Delete forever on an account: one question (the account's name, plus the balance if it was not zero). Windows also asked
  for the typed word. Empty bin: one general question that named no account.

## The rule (one for both platforms)

`shared/.../data/RecycleBinRule.kt` (plain Kotlin) holds the decision. `shared/.../data/RecycleBinSweep.kt`
(`KhataDao.binSweep`) is the only automatic sweep, and both platforms call it.

| Binned row | `RecycleBinRule.Held` | Automatic sweep |
|---|---|---|
| Account (customer or supplier, `parties.isDeleted = 1`) | `ACCOUNT` | never |
| Entry deleted together with its account | `WITH_ACCOUNT` | never |
| Entry deleted on its own *before* its account was deleted | `EARLIER_UNDER_ACCOUNT` | never while the account is in the bin |
| Entry deleted on its own while its account is alive | `ALONE` | after 30 days (`deletedAt < now − 30 days`) |
| Cashbook line, cheque, bill or document | (their own sweep) | after 30 days, as before; cheques and bills of an account in the bin are not swept (`purgeBinKinds` already takes only those whose party is alive) |

**How the entries deleted with the account are told apart.** `KhataDao.softDeleteParties` bins the party and all its
live entries with one `now`, so an entry whose `deletedAt` equals the party's `deletedAt` was deleted with the account.
An entry deleted on its own earlier keeps its earlier `deletedAt`. A difference of even 1 ms counts as a separate
delete. `restoreEntriesOfParty` already restores by exactly this equality, so the rule and the restore agree. If the
party has no `deletedAt` (an account binned before that field was kept), nothing can be matched to it, and everything
under it is kept.

**Why this rule is safe.** The sweep never needs to tell the two kinds of entry apart. Its SQL (`purgeOldEntryRows`)
takes only entries whose party is alive (`partyId IN (SELECT id FROM parties WHERE isDeleted = 0)`). So nothing under
a binned account is ever swept, whichever way it was deleted. When the owner deletes the account forever, the whole
account goes, including the earlier entries. The second question counts them all (`binnedPartyEntryCount` counts every
row of the party).

**Delete forever, asked twice:**
- Phone: `confirmDeleteForever` (the old question, unchanged) → `confirmAccountForeverAgain`. The second question reads
  the balance and entry count again on IO, because another device may have changed them, and names the account, its
  balance in its side's words and its entries: "Delete the account of X forever? owes Rs 500 · 12 entries. …". Only
  then `deleteForever` → `purgeFromBin`.
- Windows: the first `AskDialog` (with the typed word) → `purgeAgain`, a second `AskDialog` titled "Last check" with
  the same sentence → `runPurge`.
- Empty bin, both platforms: when the bin holds accounts, a second question lists every account with its balance and
  entries. When it holds none, the bin empties as before. If the bin cannot be read, nothing is deleted
  (`bin_read_failed`).

**Restore:** unchanged (`restoreFromBin` → `restorePartyWithEntries`).

**Wording:** both bins show `bin_retention_note_keep` in place of the old "kept for 30 days" note. Six new keys exist
in all nine languages: `bin_retention_note_keep`, `bin_account_forever_title`, `bin_account_forever_second`,
`bin_account_settled`, `empty_bin_accounts_second`, `bin_read_failed`. The Windows app reads them through `W.`.

## Other paths checked

- **Photos:** `BillPhoto.purgingOrphans` and the computer's `Photos.purgingOrphans` delete a picture only when no row
  of the book points at it any more. They read rows including binned ones, so a kept account's photos stay. The
  computer's automatic sweep now runs inside `Photos.purgingOrphans` as the phone's does. Before, its entry sweep left
  the photos of purged single entries on disk. It also now runs the other kinds before the entries, which is the order
  `purgeBinKinds`' comment asks for.
- **Backups:** the backup carries `isDeleted` and `deletedAt` for parties and entries (`BackupCodec`), so a kept account
  survives backup and restore, and stays in the bin afterwards. Merge leaves the copy's bin out (unchanged). A replace
  restore is the owner's own choice.
- **Off the main thread:** the phone sweeps on `AppScope` (IO) and the computer inside `withContext(Dispatchers.IO)`.
  The second questions read their figures on IO.
- **Hudhud:** cannot delete anything (check_hudhud_no_dao_writes: 0 violations).

## Open points (not changed here)

1. **Live sync with an older build.** A device that syncs this book and still runs a build from before this change
   will still erase accounts after 30 days. Live sync carries deletes ("a delete wins"), so that erase would reach this
   device too. Update every synced device.
2. **An earlier single entry after its account is restored.** It comes back to the bin as a single entry with its
   original `deletedAt`. If that date is more than 30 days ago, the next sweep takes it without the owner seeing it in
   the list again. This matches D54 as written, but a safer version would restart its 30 days at the restore. That
   needs a write in `restorePartyWithEntries` (outside this change's lock), so it is the owner's decision.
3. **Old wording elsewhere.** `delete_party_confirm`, the several-customers delete plural and the bill-delete texts
   still say "You can restore them within 30 days". That is no longer false for accounts, only less than the truth.
   These strings belong to the delete screens, which are outside this change. `bin_retention_note` is no longer used.
4. **Accounts with nothing in them.** An account left empty by a duplicate merge (`mergeParty` bins it) now also
   stays until it is deleted forever.
5. CLAUDE.md's Windows line "the bin purges after 30 days" is out of date.

## Tests

- `shared/src/desktopTest/.../data/RecycleBinRuleTest.kt`: the decision, plain JVM. It compiles with
  `RecycleBinRule.kt` alone and ran here through `scripts/shared_harness/run.sh <RecycleBinRule.kt> <test>` (6 tests).
- `shared/src/desktopTest/.../data/RecycleBinKeepAccountsTest.kt`: a real book (Room, CI only). Uses the rule as the
  oracle for every binned entry. Covers an account 400 days in the bin, swept again 10 years on; restore; Delete forever
  still taking everything under the account; a binned account's cheque.
- `app/src/test/.../RecycleBinKeepAccountsSourceTest.kt`: the source of both platforms. No main source calls
  `purgeOldParties`; both sweeps go through `binSweep` off the main thread with their photo rule; both platforms ask
  twice; the note and the six keys are present in nine languages (8 tests).
