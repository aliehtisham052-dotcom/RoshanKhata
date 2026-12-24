# Roshan Khata — project instructions

A Kotlin-native Android ledger for a Pakistani shopkeeper, specifically an
agri-chemical dealer (pesticides, seeds, feed). Brand: Innovation-313.

No account, no ads. The book stays on the device: what leaves it does so only by the owner's choice and is named in
the privacy policy's section 24 (Google Drive backup, sealed live-sync parcels through the relays, a customer's khata
page, the seal's time stamps, Google's speech recogniser after the owner's yes).

> This repository is **public**. Never commit tokens, keystores, API keys,
> customer data, phone numbers or personal email addresses to it — including
> into this file.

---

## Shape of the project

- Three modules (Kotlin Multiplatform since 18 Oct 2026):
  - `:app` — the Android app, 258 Kotlin files, ~64,700 lines (counted 8 Nov 2026, main only)
  - `:shared` — everything that does not need Android, ~37,800 lines (`:desktop` ~33,800
    more; tests not counted; counted 8 Nov 2026): sums, voice parsing, search, dates, the Room database, the
    backup format, the shared Compose screens. Android and Windows both run it.
  - `:desktop` — Roshan Khata for Windows (Compose Desktop, MSI)
- About 3,531 string lines (3,525 translatable keys checked by `scripts/check_strings.py`) and 75 plurals in
  values/strings.xml (counted 14 Nov 2026; earlier counts are in git) × 9 locales — English, Urdu, Roman Urdu (`b+ur+Latn`), Sindhi,
  Arabic, Farsi, Hindi, Bengali, Indonesian (`in`)
- Room database, version 47 (47: invoice_items.batchNumber and the trades' tools - see below, 24 Dec 2026; 46: cashbook.createdBy and sales.heldUid with its index, 17 Nov 2026; 45: transactions.entryKind and products.otherNames, 16 Nov 2026; 44: book_seals, 5 Nov 2026; 43: a party's private note, a cashbook row's and a cheque's picture path, 4 Nov 2026; 42: one covering index in place of another, 3 Nov 2026; 41: indexes only, 30 Oct 2026; schema JSON checked in: only app/schemas/.../31.json, 46.json and 47.json exist; files 32-45 were never committed (CI writes them when it builds), so a migration test that needs one of them cannot read it from the repository);
  backup format 21 (the cashbook's writer and a sale's held ticket, 17 Nov 2026; 20 entry kind and a product's other names, 16 Nov 2026; 19 the seals, 5 Nov 2026; 18 the note and the two picture paths, 4 Nov 2026; 17 documents, 29 Oct 2026; 16 the payment reference; 15 the bill photo path); every backup ends with a check sum of its own text since 22 Dec 2026
  (`BackupSum`, no format bump: a file without one is an older release's and is read as before; a test that edits a
  backup and expects it taken removes both of its keys)
- **The trades' tools (24 Dec 2026, schema 47, no new table):** `ShopTools` says which a shop's screens show (the owner's switch
  `tool_*` in book_settings, else the book already uses it, else the trade). Services: `products.isService`; `Stock.of` leaves them
  out, a page that LISTS products reads `Stock.listed`. Job card: a held ticket with `sales.jobState` (`JobCard`, `JobDraft`,
  `KhataDao.saveJob`); "billed" is never written, it is a done sale whose `heldUid` is the card's uid; its advance is a khata
  "I got". Serials and warranty on `sale_items` (`Serials`, `DayNumber` = plain date 20270115). Price lists: `PriceTier`
  (counter: `CounterDraft.priceOf`, khata forms: `PriceTier.forCustomer`). Sizes and colours: `VariantMaker` over parentId/variant.
  Commission: `sales.soldBy` and that day's percent, `Commission.between` feeds every `Payroll.month` call.
- CI builds the **dev** APK on every push to `main` and publishes it to the
  rolling `latest` release: the release code with R8 and resource shrinking,
  ARM only, package `.dev` ("Roshan Khata TEST"). The on-device workflow
  monkeys the same build on the emulator (x86_64 kept with
  `-PdevAllAbis=true`) and checks in the APK that the trade goods lists and
  all nine languages survived the shrinker. `kmp-*` branches build too; their
  APK goes to the `kmp-test` pre-release, never `latest`.
- `desktop.yml` builds the Windows MSI on GitHub's Windows runner and puts it
  on the `desktop-test` pre-release (not signed yet).
- The Windows app (`desktop/src/main/kotlin/.../desktop/`) opens maximised on
  **Home** (1.8.0, 20 Oct redesign, `HomePane.kt`): the phone's Home made wide —
  Net balance card with the eye, get/give, late payers (MainActivity.observeLate's
  rule), today's chips, the four slides, the three tile grids in the phone's
  order. The header (`Shell.kt`, `AppHeader`) is the phone's: shop button,
  Back up now, From phone, bell, More (Data / Display / Help groups, with a
  Theme choice kept in app.properties), and one green Add Party. The rail is
  grouped as the phone's Home (Every day, Business, Tools) with the computer's
  own pages folded under More; colours beyond the shared palette live in
  `Look` (Panes.kt) and dark is read from the theme (`isDark()`), never only
  from Windows. Invoices are list + page: a click shows the invoice in its own
  design beside the list. Khata has the phone's tabs (All / Customers /
  Suppliers), side pills, its five orders and a several-at-once delete
  (`KhataControls.kt`, KhataActivity.rank's rule); the open customer has the
  WhatsApp reminder; More → Text size has the phone's four steps (a font
  scale over Windows' own). The bell and Home's chips come from
  `LedgerAlerts` (:shared — cheques, plans, bills, expiry, cash gap; the
  phone's HomeAlerts calls it and adds its backup and update rows around it);
  the backup chip shows the newest daily copy's time; the open customer shows
  the promised day and season record and has the phone's entry search and
  newest/oldest order; Ctrl+F jumps to the Khata search. Khata's list has
  no date filter on either platform (RK-111, 22 Dec 2026); invoices have the due date and the phone's Invoice settings
  switches (kept in app.properties; a field already filled always shows);
  a nameless shop is asked its name on opening (ShopNameActivity's question). The shop's trade
  (`TradeKit.kt`) is required on Windows (the owner, 20 Oct): a book with none
  gets the phone's 25-card picker before anything else (More → Shop type to
  change it); `LocalTrade` gives every form the phone's TradeVocab words from
  strings.xml — item and unit hints, starter goods and unit pills, product
  types — and TradeFeatures' switches: Seasons only for agri, Stock register
  and Register only for agri/medical, harvest-day choices only for agri. App Lock on Windows
  (`AppLock.kt`, More → Security): the owner's 4-8 digit PIN, kept only as a
  salted PBKDF2 hash in app.properties; nothing of the book is composed until
  it is typed; five misses wait 30 s. Unlike the phone (Android's own screen
  lock) it is the app's PIN, because a JVM cannot reach Windows Hello; it
  hides the ledger, it does not encrypt the file — the screen says so. A customer's
  statement dialog shows the phone's Report figures first (gave, got, net in
  the window; the whole account's closing balance). A first-run walkthrough
  (`Tour.kt`, the phone's coach words) shows once after trade and name. A shop picture
  (logo, signature, stamp, QR) is cropped before it is kept (`ImageCrop.kt`,
  the phone's Adjust crop: corners resize, inside moves; signature, stamp and
  QR start at their ink). Esc closes every dialog window (`escCloses`). Laptop fit (1.8.2, the owner's photos of 1366x768 at 125%, about 1093 dp): no label may wrap letter by letter — pill and chip rows scroll sideways (`horizontalScroll`, `maxLines = 1, softWrap = false`), the header below 1180 dp keeps only icons with hover tips, Home and the rail are tighter; the Home banner turns every 3 s (the phone's TURN_MS) with a cross-fade; an invoice's ten designs are stepped through with ‹ › (`DesignStepper`, Apply keeps one via `updateInvoice`). ScreenProofTest also draws the laptop size. Motion and contrast (1.8.3, `Motion.kt`): every click target uses `Modifier.press` (hand pointer, a hover wash `Look.hover`, ripple) instead of bare `clickable`; chosen colours ease over 160 ms (`eased`), pages cross-fade over 200 ms, Home rises once; nothing bounces. Control edges are `Look.edge` (3:1 on page, card and rail — `Look.line` is only for dividers and card edges) and chosen pills `Look.pickedFill`/`onPicked` (light green by night); `LookContrastTest` measures them. Proof pictures render a second in so animations have ended. PDFs on the computer (1.8.4, `PdfPreview.kt`): every PDF / Statement / Print button (`StatementPrint.show`) opens the sheet in the app's own preview first (pages, zoom), with Save PDF, Print (Windows' dialog, `printDialog`) and Open folder; `Sheets` reads a Printable or an invoice design's own page sizes; `PdfFiles` writes Documents\Roshan Khata\<title>_<date>.pdf with Apache PDFBox 3.0.4, each page a 3.5 px/pt JPEG (about 250 dpi) (looks exactly as printed, Urdu safe; words not selectable), then opens it in Windows' viewer. PdfFilesTest's PDFs go to desktop-test. The MSI adds java.logging for PDFBox's commons-logging — not exercised by the Gradle tests (full JDK), so check a saved PDF on the laptop. MSI size (1.8.1): ICU4J is
  gone from the MSI (14.7 MB, used only for plural rules — the computer's own
  `pluralCategory` covers the nine languages; PluralRulesDesktopTest holds it
  to ICU4J for 0..10,000, ICU4J is test-only); on the Windows runner a Gradle
  artifact transform drops sqlite-bundled's Linux/macOS natives (4.7 MB). No
  ProGuard yet: Room, Compose and reflection would need a run-time smoke test
  first (lesson 17).
  `ScreenProofTest`
  draws the window (Home, English/Urdu, light/dark, made-up shop) to
  build/screen-proof, put on desktop-test — look at it after any UI change.
  The scrolling section rail (each section wears the
  phone's own tile icon, synced from `app/src/main/res` at build time — plus
  the header glyphs ic_storefront, ic_bell, ic_eye_*, ic_phone, ic_search;
  `TileIconsTest` reads them all) holds: Khata (master-detail, newest dealing first, statement for the whole
  ledger or a period), Follow-up (WhatsApp reminders via wa.me), Cashbook,
  Cheques, Plans, Staff, Seasons, Schemes, Supplier Bills (new bills via
  `insertSupplierBill`), Expiry, Stock register, Products (edit, who bought),
  Purchase rates, Price list, Invoices (new + print, one plain design), Khata
  Report, Register, Cash flow, Insights, Zakat, Calculator, Duplicates, Daily
  copies, Help, Business Profile; Businesses on the header (one book per
  shop: `khata.db` / `khata_b<id>.db`, Business 1 never deleted).
  Money-moving writes that the phone did step by step are DAO transactions
  here (`clearCheque`, `recordPlanPayment`); any new DAO write needs
  `scripts/gen_viewer_dao.py` or `ViewerDaoTest` fails.
  Bump `packageVersion` in `desktop/build.gradle.kts` for every MSI the owner
  installs, or Windows will not upgrade it; the MSIX takes its version from
  the same line. Material's own colours come from `RoshanTheme` (dark mode
  once hid typed text). Entries carry date, goods, payment method, Qarz-e-Hasna and recovery; the bin purges after 30 days. Counter shortcuts: F1 Khata, F2/F3 gave/got,
  Ctrl+N, Ctrl+P. The Khata page exports every party to Excel (CSV), prints
  every statement as one job, and imports customers from another app's CSV
  (`CsvImport`: name, phone, balance -> one opening entry each, in one
  `importOpeningBalances` transaction; the owner picks the file's sign before
  anything is written). Daily copies can also go to a chosen folder (USB,
  Google Drive for Desktop), rewritten on open and on close. Receipts print on
  a Windows-installed thermal printer as an ESC/POS picture (`ThermalReceipt`,
  raw through the spooler; not yet tried on a real printer). Bills and invoices
  are edited (`editSupplierBill`, `saveBillLine`, `updateInvoiceWithItems`);
  sales carry rate type, paid-now pairing (`recordCashForSale`), a batch and
  the payment day (Party.harvestPromise); Expiring traces a batch to its buyers.
  A customer card's QR typed by a USB scanner opens that customer.
  **The phone's printed designs run unchanged on the computer**: invoices
  (InvoicePdfExport, InvoiceTemplateKit), business cards (CardTemplates,
  CardLogo) and posters (PosterKit, PosterDesigns, PosterFlat,
  PosterGlyphs, PosterNewStock, PosterFoot, PosterEmblems (written from the trade icons), PosterWords, PosterMotion, poster3d's Hero,
  CoinFace, SealFace, data's Poster and PosterFields) are COPIED by
  `scripts/gen_desktop_invoice.py`, `gen_desktop_cards.py` and
  `gen_desktop_poster.py` (Strings CI fails if stale — re-run after
  touching the phone's files) and drawn on `desktop/.../gfx`, a small
  android.graphics stand-in over Java2D (StaticLayout, shadows and blur,
  Path.op, SweepGradient, PathParser, drawBitmapMesh, Canvas(bitmap) since
  20 Oct). Posters are drawn flat on the computer (the 3D heroes are
  Filament's); proof pictures go to desktop-test (PosterDesignsTest).
  **Phone to computer over WiFi** (`data/WifiSync`, shared): the computer's
  "From phone" window shows a QR (its LAN addresses, a port, a fresh secret);
  the phone's Backup screen scans it and sends its backup sealed with
  AES-GCM over a plain socket (no HTTP: Android blocks clear text); the
  computer hands it to the usual restore confirmation. The other way (later
  20 Oct) is a pull: the phone's Backup screen asks the computer ("RKG1"
  frame) and gets its book sealed the same way, then shows its own restore
  confirmation — a whole copy each way, never a merge.
  **1.9.0 (20 Oct, the shortfall list):** `BookHealth` runs SQLite's
  quick_check before Room opens the book; a bad file is kept as
  `khata.db.corrupt-<time>` and the book is rebuilt from the newest daily
  copy that parses (own folder, then the outside one), told once in a
  dialog. `Reminders` says the bell's rows and a week-old backup once a day
  as a Windows tray notification (the phone's ReminderWorker). `UpdateCheck`
  reads `version.json` from the desktop-test release once a day (desktop.yml
  writes it) and puts a newer version in the bell. Today's daily copy is
  rewritten every hour while the app is open. A receipt can be saved as a
  PNG from the printer choice. More → Report a problem (`ReportProblem.kt`,
  with `CrashLog` writing uncaught exceptions to `logs/errors.log`) opens
  the mail program or copies the report. Proof pictures of every design go
  to the desktop-test release. Shop pictures (logo, signature, stamp, QR) and
  photos live per computer (the text backup carries none). The MSI's Java
  runtime has only the modules in desktop/build.gradle.kts (no java.prefs).
  **1.10.0 (20 Oct, the Fluent face):** the window is drawn as Windows 11
  draws its own, after the owner's Figma mockups (file "Roshan Khata Windows —
  Fluent redesign", 11 screens, the colourful Home chosen). `Fluent.kt` holds
  the controls every pane now reaches for: `FluentButton` (32 dp, 4 dp
  corners; ACCENT / STANDARD / SUBTLE / DANGER), `IconAction`, `FluentPill`,
  `FluentField` (a label above a 32 dp box, the accent line along its foot
  while focused; `big` for an amount), `FluentCard`, `PageHeader` (26 sp
  title, its line, the page's actions on the end side), `StatCard` (the
  figure cards with a soft gradient of their tint), `Avatar`, `TableHead`,
  `MonoTile` (a tile glyph in one colour) — `StatCard`, `MonoTile`,
  `GlyphChip` and Panes' `TotalCard` were removed 29 Oct 2026 as unused
  (Marhala 2 replaced them). `Look` (Panes.kt) gained the
  surfaces — base, layer, layerAlt, subtle, control, strokeCard — the accent
  (#1A7F50 by day: Figma's #1F8F5C fell short of 4.5:1 for white words;
  #5FD9A3 by night), the four tints and `ctl`/`card` corners; the edge and
  chosen colours still pass LookContrastTest. The rail is a NavigationView
  (224 dp, 36 dp rows, a 3 dp accent bar on the open one, glyphs in ink), the
  header one flat band on `Look.base` with the shop, 32 dp buttons, the bell's
  badge and the one accent button; the content area sits on `Look.layerAlt`
  with its top start corner rounded. Home is the mockup: the day as the title,
  three figure cards (will get, will give, cash in hand — the cashbook's two
  sums, `homeFigures`), today's entries as a table (`entriesInRange`; the
  recent customers when the day has none), the bell's rows and six quick
  actions beside it; the slides and the tile grids are gone (the rail holds
  every section). Khata got a page head and card rows (avatar, name, phone ·
  last dealing, the balance and which way it runs); Add Party and the entry
  editor use FluentField (the amount big with the currency sign, the day as a
  date box). Three strings were added in all nine languages
  (home_cash_in_hand — removed 29 Oct 2026, unused since Marhala 2 —,
  home_quick_actions, home_col_time). Phase 2 (the same
  evening, the owner: one theme on every Windows screen, no generic page):
  Fluent.kt also holds the frames — `FluentPage` (head + actions, 24/18 dp),
  `ListCard`/`ListHead`, `EmptyState` (tile on a disc, a line, the one
  action), `DialogFrame` (a ContentDialog inside a DialogWindow: title,
  scrolling body, footer band), `FigureCard`, `DateBox`, `PartyPicker`,
  `Tag`, `Modifier.card()`, and `Outlined` — Material's OutlinedTextField in
  Fluent's colours and corners for the forms not yet on FluentField (every
  pane's `OutlinedTextField(` became `Outlined(`). Cashbook and Cheques were
  rebuilt (figure cards, tables, pills, the forms in DialogFrame with the
  party picker and the date box); RecordsPanes' `RecordList` (Bills,
  Products, Expiry, Plans, Purchase rates) is a FluentPage with an empty
  state; Invoice is list + page on cards with the accent Print; Khata Report
  has date boxes, period pills, three figure cards and a table; Business
  Profile is three cards of paired fields. A mechanical pass put every other
  pane on `.card()`, `Rule()`, 14 sp semibold rows, Fluent pills for its
  choices and subtle/danger buttons for its text buttons. ScreenProofTest
  also draws Cashbook, Cheques and the Report from a small temporary book.
  Still Material-shaped then: the AlertDialogs (confirmations, small forms) and
  the DialogWindows not yet on DialogFrame (bill, scheme, staff, product) —
  all on the app's dialogs since Marhala 4 (part 10, 25 Oct 2026).
  Not on Windows: the posters' 3D heroes and video, voice entry
  (no free offline Urdu recognition), Google Drive sign-in (the backup
  folder can be a Google Drive for Desktop folder instead).

### The counter (POS, 21 Oct 2026 — Phases 1–9, branch kmp-desktop-14)

Built in one night to the owner's plan ("POS system ka plan do with all
check and balance"), for every trade, both platforms, all nine languages.
The rules every piece keeps: **money and stock are movements, never
stored totals** (every figure is summed from rows); **delete nothing,
reverse it** (a void bins what it posted, a return is a credit note); every
document is **numbered from the highest ever used** (S-, R-, PO-) and
**immutable once posted**; every write that a shopkeeper would answer for
leaves an **audit row** with the signed-in name.

- **Schema 32→35, backup format 8→11.** `Schema32`/`33`/`34`/`35` are the one
  SQL list each the phone's `MIGRATION_n` and the computer's
  (`DesktopDatabase.MIGRATIONS` — the laptop's 1.10.0 book must open, never
  be rebuilt) both run. `SchemaRewind` (app tests) takes a file back a
  version so `SalesMigrationTest`, `ReturnsDaoTest`, `InventoryDaoTest` and
  the old `EntryItemsMigrationTest` open real older files through the chain.
  **Any new column or table: add it to the newest Schema list, bump the
  version, and extend SchemaRewind.** `app/schemas/35.json` is written by
  CI's KSP run; the checked-in folder still holds 31 (no local Gradle).
- **Sale** (`Sale.kt`): a document over the ledger. A customer's ticket is a
  khata "I gave" with the goods as entry_items (stock and statements see it
  as any sale) and an "I got" per payment (cash/bank/cheque/online — a
  split is several); a walk-in's payments are cashbook income with their
  method, and its lines are counted in stock by `walkInSoldPerProductUnit`
  (`Stock.of` is the one call every stock figure makes). `postSale`
  recomputes totals, runs `SaleMath.check` again and writes it all in one
  transaction; `voidSale` bins exactly the rows the sale remembers.
  `CounterDraft` is the ticket state both counters draw; `Counter.post`.
- **Products** gained barcode (unique among live products, checked in the
  DAO), costPrice, lowStockLevel. `ProductCsv` both ways (import never
  deletes). `Barcodes.internalEan13` for labels; `LabelSheet` (Windows,
  zxing) prints 50×25 mm labels. Low stock is a bell row (Kind.STOCK).
- **Returns** (`SaleReturn.kt`): a customer's is a khata "I got" with goods
  lines (+ an "I gave" refund in its method); a walk-in's a cashbook refund
  (category Return) with its lines counted back. A line may not come back
  more than it was sold (`returnedOfSale`). `ReturnForm` is shared Compose.
- **Day report** (`ZReport`): sales by method, on account, discounts, tax,
  voids, returns, cash in/out, the drawer (DayClose) and profit. Close the
  day refuses an unexplained difference. Kind.DRAWER says when yesterday
  was never counted. `DayCloseMath.dayOf/startOf` is the shared day rule.
- **Access** (`Access.kt`): owner (null), manager, cashier — `Staff.role`,
  PIN as PBKDF2 (`PinHash`, now shared with App Lock). A cashier's void,
  return, discount past 5%, price change, export, import, stock adjustment
  and credit-limit breach wait for a manager's PIN (`OverrideDialog` /
  `AccessUi.allowed`), logged as MANAGER_OVERRIDE. Who did what: `AuditPane`
  (Windows) and `AuditActivity` over the shared `AuditScreen`.
- **Inventory** (`Inventory.kt`): `StockAdjustment` (signed, reason
  required; counts write only the differences — `recordCount`),
  `Valuation` (cost price, else last purchase rate, nothing guessed),
  `PurchaseOrder` → `receiveOrder` makes a supplier bill through
  `insertSupplierBill`. Windows: Stock on hand and Purchase orders pages;
  phone: Count stock, Stock value, Adjust stock and Purchase orders
  (`OrdersActivity` over the shared `OrdersScreen`; `OrderDraft` and
  `orderText` are shared) from Products' more button.
- **Sales report** (`SalesReport`, `SoldLine`): by day/item/category/
  customer/cashier/hour, tax, P&L (cost known for how much of revenue is
  said), dead stock (90 days). `reportRows` gives both platforms the same
  rows; Windows page + phone tile.
- **Printing on the phone:** `TextReceipt` draws text as a picture the
  roll's width for the paired Bluetooth ESC/POS printer (the entry receipt's
  path).

### The counter's second night (21 Oct 2026 — the owner's critical review, "implement all these one by one")

- **Schema 36/37, backup format 12/13.** Every money/stock row gained a
  `uid` (random, kept by every backup and restore — `Uid.next()`; the
  migration fills old rows with `randomblob`); `book_settings` (settings
  that travel with the book: owner PIN hash, prices-include-tax, loyalty,
  scale labels), `loyalty`, `shifts`; products' packs, tax rate, variant
  (`parentId`, `variant`); sale lines' own tax; the audit log's seal;
  stock_adjustments.billItemId (37). **A schema version once pushed — even
  in a test build — never changes again: a fix is the next version.**
- **Security** (`Access.kt`, `AccessUi` on the phone, `Gate.kt`/`Gates` on
  Windows): the owner's counter PIN lives in the book as a PBKDF2 hash with
  a recovery code (hash only); counter mode per device (a locked counter
  can do nothing until someone signs in); PIN waits 30 s doubling to 15 min
  after five misses, kept across restarts; screens and buttons gated by
  permission (VOID, RETURN, DISCOUNT_ANY, PRICE_EDIT, EXPORT, STOCK_ADJUST,
  SETTINGS, BACKUP, STAFF, CREDIT_OVER, EDIT_BOOK, REPORTS; owner-only:
  SETTINGS, BACKUP, STAFF). The audit log is a SHA-256 chain (`AuditChain`)
  — it shows an edited row; it cannot stop a whole file being rewritten.
- **Restore safety** (`RestoreCheck`): before a copy replaces the book, what
  would be lost is counted (by uid, else by content), said in figures and
  ticked; the book is kept first (phone `Snapshots.keepNow`, Windows a
  "before-restore" daily copy). **Merge** (`BookMerge`, "Add what is new"
  beside Replace): only rows this book lacks, by uid, with what they point
  at (customers by name+phone, products by name, lines, payments, a
  ticket's khata/cashbook rows); a used number takes the next free one and
  keeps the old in the note; rows both have stay as here (counted as
  changed); the copy's bin and held tickets are left out; plans, seasons,
  schemes, attendance and day closes are not merged; a copy with no shared
  row or no uids is refused. One transaction (`mergeBook`).
- **FEFO and packs** (`Fefo`, `Units`, `Cost`): a line is written once per
  batch, soonest expiry first, money split exactly; an expired lot is
  refused (`Counter.ExpiredStock`) until written off (Expiry page / batch
  dialog). Packs convert to the product's own unit (mixed units → no figure
  rather than a wrong one). Cost: cost price, else weighted average
  purchase, else last rate. Line tax inside or on top (`SaleMath.lineTaxes`).
- **Counter extras**: a ticket as an A4 invoice (`SaleInvoice`); shifts and
  the time clock (`ShiftMath`, shared `ShiftScreen`); receipt printer per
  device — 80 mm, logo dithered (`EscPos.dither`), cash drawer kick
  (`EscPos.DRAWER_KICK`); loyalty points (`Loyalty`, spent as a discount,
  checked in `postSale`, undone by void/return); weighing-scale labels
  (`ScaleCode`, prefix 21 by default, weight or price); the item grid with
  variants (`ItemGroups`); the customer's screen (Windows second window;
  the shop's QR carries no amount — said on screen); stock between the
  owner's shops (`StockTransfer`, Windows); today's copy rewritten a minute
  after the last sale (both). **`Counter.post` now records the signed-in
  name** (it passed null until 21 Oct: every ticket read as the owner's).
- **Reports**: the sales report's own dates and a chart (`SalesReport.bars`:
  hours / days ≤ 62 / months; time runs from the reading side in RTL);
  dues by age (`Aging`: 0–30/31–60/61–90/90+, payments clear the oldest
  first) — phone `AgingActivity` (Follow-up, report menu), Windows page.
- **Not built (as of 21 Oct):** live multi-device sync (built 22 Oct, below),
  country tax packs (FBR/ZATCA e-invoicing), a dynamic payment QR with the
  amount (needs the bank's merchant service), device-own number series
  (merge renumbers instead), customer display and stock transfer on the
  phone. Nothing above was tested on a real device, printer, drawer, scale
  or second monitor — CI only.

### Live sync (22 Oct 2026, branch kmp-desktop-15 — the owner: "implement karna hai")

The phone and the computer keep one book together, change by change. Nothing
of it was tried on two real devices yet — CI only.

- **Schema 38, backup format 14** (`Schema38`): a `uid` on the 15 tables that
  had none (parties, products, plans, instalments, bill/invoice/entry items,
  day_close, schemes, staff, attendance, sale lines and payments, return and
  order lines) and an index on every uid table (27). Frozen once pushed.
- **The door to SQLite** (`SyncSql`, expect/actual): the phone through
  `runInTransaction` + the open helper, the computer through
  `useWriterConnection { immediateTransaction }`. Raw SQL, types 'I'/'R'/'T'.
- **The engine** (`LiveSync`, `SyncSchema`): triggers (`rksync_ins/upd/del_<t>`)
  write `sync_log` in the same transaction; `sync_mute` stops echoes while a
  parcel is written. Rows travel by uid with their links as uids; photo paths
  never travel; natural keys (product nameKey, party qrToken, day_close day,
  attendance staff+day) meet by the lower uid and an alias. A row both sides
  changed is decided alike on both (higher device id wins, the other kept in
  `sync_conflict`, a delete wins). A gap asks again; `fingerprint` (SHA-256 of
  canonical rows) says whether the two books are the same. `SyncSchema` must
  list every uid table (LiveSyncTest holds it to Schema38).
- **WiFi road** (`LiveWire`, `LiveRound`): port 47313, QR `rklive:1?`.
  Pairing (RKA1, sealed with the code's secret): the phone sends its sync
  identity and whole book; the computer shows the usual restore
  confirmation (no merge for a live pairing), and on yes disables, restores,
  `LiveDesk.join` (enable(adopt) + the phone as peer at its seq). Rounds
  (RKL1, sealed with the book key, AES-256-GCM): request → answer → take.
  Phone: `LiveRunner` (a round every 4 s while the app is on screen, a
  fingerprint every 30 min), a card on Backup. Computer: `LiveDesk`
  (listens while the book syncs), More → Live sync window; a replace
  restore of a syncing book turns live sync off first.
- **Relay road** (`LiveCloud`, `cloud/worker`): a Cloudflare Worker with one
  SQLite Durable Object per book; it carries the same sealed messages and can
  open none. Pass = HMAC-SHA256(book key, "rk-relay-v1:" + book), set by the
  first hello. Parcels go once the others acked them, or after 7 days.
  Optional FCM wake-up (data only). **Closed until `LiveCloud.base` is set**;
  `cloud-worker.yml` type-checks and smoke tests it on every push and
  deploys only by hand with `CLOUDFLARE_API_TOKEN`/`CLOUDFLARE_ACCOUNT_ID`.
- **Kill switch** (`LiveControl`): `live.json` on the `live-control`
  release, `{"live":false}` halts everyone; a 404 means live. Read every 6 h.
- **Document numbers per device** (`NumberMark`): while a book syncs, each
  device's numbers carry its letter after the number — the book's maker A,
  a joiner the letter the phone gave it in the offer (else one from its id,
  never A): RK-000013-B, S-000013-A, INV-, R-, PO- alike. After, not before:
  every "highest" query casts the digits after the prefix and SQLite stops
  at the "-", so the series runs on across devices and older versions.
  Off: numbers exactly as before. Set when a book opens (the phone's
  onOpen callback, the computer's LiveDesk.attach) and on join/stop.
- Pairing copies are the same book: the backup carries each customer's card
  QR (`qrToken`); LivePairingTest compares a restored copy row by row.
- The phone finds a computer whose address changed (UDP call on 47313 with a
  tag from the book key); the computer keeps 47313 across restarts
  (exclusive bind off, the phone closes first); the window lists conflicts.
- **Wake-up (FCM, 22 Oct 2026):** the owner registered both packages in the
  Firebase project `roshan-khata` (Spark, free) and keeps google-services.json
  as the secret `GOOGLE_SERVICES_JSON`; `scripts/google_services.py` writes it
  in build.yml, instrumented.yml and aab.yml only when it names both packages,
  and `app/build.gradle.kts` applies the google-services plugin (4.5.0) only
  when the file is there — without it the app builds as before, no wake-up.
  Firebase BoM 35.0.2 (messaging only, no Analytics). Messaging's auto-init is
  off in the manifest: `PushWake.address` asks for a token only from a round
  that found the relay on, `LiveCloud.tellWake` leaves it at the relay once per
  token and book (sync_meta "cloud_wake", reset by every hello), and turning
  the relay off on the phone deletes the token (`PushWake.off`). `WakeService`
  takes "rk-wake" and runs up to five relay rounds within 15 s for the open
  book (`PushWake.roundNow`; nothing while `LiveRunner.running`). **Data
  safety:** Firebase Installations sends Google an installation ID, the app's
  version and device basics — declare "Device or other IDs" (app
  functionality), not shared; the privacy policy says so (section 17).
  Not tried on a real phone yet. Since 17 Nov 2026 a wake-up also runs rounds for up to 3 shops that are not open
  and have the relay on (`WakeRoute`, `PushWake.eachOther`, one shop at a time).
- **Three relays (22 Oct 2026, the owner's plan: never rely on one):**
  Cloudflare (`cloud/worker`), Supabase (`supabase/functions/daakiya`, project
  `tcztkeyliletxshhkhnz`, Deno + Postgres in schema `rk_relay` with RLS on and
  no policy, JWT check off — the book's pass is the check) and the owner's
  hosting (`web/relay`, PHP + one SQLite per book in `rk-relay-data` beside
  public_html, uploaded by hand to `public_html/r`). All three speak the same
  paths and answers; `scripts/test_relay.py` holds each to the same 32 checks
  (relays.yml for PHP and Supabase, cloud-worker.yml for the Worker). The
  token goes as `Authorization: RK` and `X-RK-Pass` (hostings drop the first).
  `LiveCloud.roundAll`: the first relay that answers takes this device's
  changes and gives the others'; later relays are read by time
  (`OTHERS_MS`, 2 min) and also sent to while a parcel came from them within 24 h — a phone that cannot reach Cloudflare still meets a computer
  that can. Cursors per relay in sync_meta (`cloud_<tag>_after:<book>`;
  Cloudflare's tag is "" so old books keep their place). A relay answering
  503 is passed over; the kill switch still stops all. Supabase pauses a free
  project after 7 quiet days: the Worker's daily cron (`KEEP_ALIVE`, 04:23
  UTC) calls its health, which runs a query and lets idle books go. Deploy
  Supabase with relays.yml (deploy = true, `SUPABASE_ACCESS_TOKEN`: Edge
  Functions read-write on that one project, expires 21 Oct 2027). Upstash was
  dropped (22 Oct): a phone could only use it with its master key or another
  server to mint per-book keys, so it could never be an independent road.
- Not yet: the audit chain stays per device; the wake-up through Supabase or the hosting (only
  Cloudflare sends FCM). The wake-up for a shop that is not open was built 17 Nov 2026 (`WakeRoute`).

### The review (22 Oct 2026, kmp-desktop-15 — the owner: "critical analysis karo, drawbacks fix karo")

Two days' work (the counter, live sync, the customer page) read by six
reviewers and fixed in six parts, each point read in the code first, each
part with its test class (LiveSyncReviewTest, CounterReviewTest,
CustomerLinkTest + scripts/test_khata_web.sh, PosReviewTest,
SecurityReviewTest, SnapshotsOnDeviceTest). CI only — nothing on two real
devices, a printer or a second monitor.

- **Live sync (part 1):** every replace-restore pauses sync
  (`LiveSync.pause`/`resume`) and ends it once through; a book file put back
  from an older copy is caught on opening (`LogMarks`, outside the file);
  each change carries its log line and pointers move in the parcel's own
  transaction (`applyFrom`); a change the book cannot take waits in its own
  savepoint (`sync_held`); removals win; photo-path-only updates are no
  change; REPLACE upserts keep the uid; a pairing waits for the computer's
  yes (pair id, given up after 15 min); WiFi frames capped at 16 MB, a thread
  per connection, a 5 s hello; discovery is a challenge (RKS2); the relay is
  off until the owner turns it on (`BookSettings.LIVE_RELAY`); the computer
  honours the kill switch.
- **Counter (parts 2, 4):** merging a customer moves his tickets, returns,
  points, orders and schemes; rows a void took back stay out of the bin;
  FEFO shares batches across a ticket's lines; ticket/return cashbook rows
  change only from their owner (`cashOwner`); a customer with posted tickets
  is not binned or purged, and the bin's purges keep a kept customer's
  entries; a count of stock the book cannot state is not written; profit
  takes returns off as their sale was counted (`ReturnedLine`); inside tax
  comes off after the discount; a cost is never a rate in another unit;
  Indonesian figures read as written ("1.250,50", "50.000"); walk-in tickets
  are in the register; a scale label off the shelf price is a price change;
  audit notes are written inside `postSale`; a ticket is a snapshot
  (`Counter.Ticket`, `clearAfter`).
- **Customer page (part 3, `web/khata`, `CustomerLink`) — built, NOT deployed,
  NOT on any screen yet.** api.php keeps who owns which page beside the web
  root (`RK_KHATA_DATA`, else `../rk-khata-data`), one lock, whole writes,
  global and per-shop caps, one writer per shop (another copy claims),
  tombstones, 180-day expiry; `view.js` speaks the nine languages under a
  strict CSP; the page text is the same on both devices; what a device sent
  is its own note (`Place`, outside the book and backups); while the book
  syncs, the shop pass and links come from the book key. Deploy: README in
  web/khata, then check `/khata/data/` and the store answer 403.
- **Security (parts 5, 6):** a restore keeps this book's owner PIN, recovery
  code and counter keys where the copy has none (`restoreAll(keepAccess)`,
  false only for a live pairing); a device keeps the owner's PIN keys each
  time the PIN is typed right on it (`Access.rememberOwner`) and a book on a
  counter without an owner PIN takes them (`Access.ownerPin` →
  `adoptOwnerPin`) — a counter can no longer lock out its owner; an owner's
  or manager's counter session ends after 5 idle minutes (`touch`,
  `expireIfIdle`); a shop switch signs out (the phone in `closeActive`);
  counter mode on locks at once; PIN waits never pass 15 minutes; CSV
  import, bill lines and bill deletes are gated and audited; the computer's
  device id is Windows' MachineGuid as a hash (`MachineId`,
  `Access.machineId`), never app.properties; the helper's copy carries no
  PIN hashes (`exportTo(secrets = false)`); the phone's bin keeps a bill
  photo another shop's book points at; the computer's copies and backups
  are written on its own disk, then copied out; the outside folder is per
  computer ("Business-1 (SHOP-PC)"); the phone's safety copies are taken
  under a write transaction with the log, then checked (`copyWhole`).
- **After the review (the owner's yes, 22 Oct):** the owner's PIN is 6 to 8
  digits (`PinHash.validOwner`; staff PINs stay 4 to 8) — its hash is in
  every backup, and four digits fall offline in minutes; an older short one
  still opens and is asked to be changed each time it is typed
  (`Access.ownerPinShort`). The relay Worker with the review's fixes is
  deployed (cloud-worker.yml, deploy = true).
  Then: a pairing shows four digits on both screens (`LiveWire.pairCode`,
  from the code's secret and the pair id); the cashbook and the counter's
  tables go out and come back a page at a time (`*PageForBackup`,
  `BackupCodec.Streamed`); a day closed again writes its audit row inside
  `saveDayClose`, with what the first close counted.
- **Left, with the reason:** goods lines edited on both devices at once can
  double (E8: needs line-set versions); a device with the book's key can
  name itself as any device of the book (insider only; the relay's own
  filing of "from" is held to the sealed message since 22 Oct); the kill switch fails open by
  design; a lone Indonesian "1.125" stays one and an eighth.

### The live-sync review (22 Oct 2026, kmp-desktop-15 — the owner: "in tamam recommendations ko fix karo")

Three reviewers read the whole live-sync system (engine, WiFi, three relays,
wake-up); every point was read in the code first. CI only — nothing on two
real devices.

- **Keys.** The book's key at rest is sealed for the device (`KeyVault`,
  expect/actual: Android Keystore AES-GCM; Windows DPAPI through JNA 5.17,
  `KeyAtRest` "w1:" in sync_meta; plain where there is no lock — Linux
  tests). A key sealed elsewhere turns live sync off on opening
  (`OFF_RESTORED`); a plain key from an older build is sealed on the next
  open. Each road seals with its own HKDF-SHA256 subkey and names itself in
  the AAD (`LiveWire.Road`: wifi-request, wifi-reply, relay; "RKL2"); a
  request played back as a reply, or a relay parcel on the WiFi, does not
  open; a device's own words are refused (`echo`). **A build before this
  cannot open this build's rounds — update both devices.** Each relay has its
  own pass (`LiveCloud.token(relay)`: v1 for Cloudflare, v2 with the host's
  name for the rest). The owner's PIN hash and the access keys
  (`BookSettings.ACCESS_KEYS`) no longer travel in sync.
- **Honesty on screen.** The phone's Status has `RelayDown(why)` and backs
  off doubling to 6 × ROUND_MS × 64; the computer's window shows the relay's
  last answer or why it is down (`LiveDesk.relayState`). A bell row
  (`Kind.SYNC`) counts conflicts in money tables (`LiveSync.MONEY_TABLES`,
  `moneyConflicts`) on both platforms; pairing a second phone warns that the
  first is replaced (`live_pair_other_phone`). A relay stop says goodbye
  (`leave`); relay-health.yml opens/closes a `relay-down` issue hourly.
- **Engine.** A Gap's `need` lowers the sender's pointer (`lowerSent`) on
  both roads, so a book put back from an older copy catches up instead of
  resending for ever; resends back off 2 min doubling to 1 h.
- **Capacity.** One `round` call does hello + send + take + ack (all three
  relays; a 404 falls back to the old three); a quiet round writes nothing
  at the relay (Cloudflare counts rows written: 100k/day free). Caps:
  NEW_BOOKS_DAY 300, MAX_BOOKS (CF 20,000 via a "!ledger" DO, Supabase 5,000,
  PHP 2,000); Supabase's health sweep needs `X-RK-Keep` (secret
  `RK_KEEP_SECRET`, both deploys). Supabase stays deployed but is out of the
  default road list (`others`: the hosting only) — three roads with FCM only
  from Cloudflare was more surface than reach; add it back in one line when
  the hosting goes.
- **Not done:** sharding books across relays (Cloudflare stays first for
  FCM); the audit chain across devices; E8 line-set versions.
- **The second pass (23 Oct, both variants against WiFi + the three relays +
  Firebase, two reviewers):** the device's lock **not answering**
  (`KeyLockUnavailable`: Keystore after an OS update, JNA quarantined, DPAPI
  reset) decides nothing — `LiveSync.lockTrouble`, identity waits, the phone
  says `KeyBusy`, the window `live_status_key_busy`; only a key that is **not
  this device's** (AEADBadTag / DPAPI refusal) turns sync off; Windows never
  falls back to a plain key. A pairing after an off is a new book id (the
  relay's old box is never read into it). WiFi `Lost` → Rejoin like the relay
  road; a schema refusal is `UpdateNeeded` / "update both", not "Live"; a
  relay's 503 is never "halted for everyone"; one relay round at a time per
  book (`Mutex`); `tellWake` re-hellos once and the phone backs it off to an
  hour; `leaveAll` before every `disable` (restore, LOST, erase, a deleted
  business) and `PushWake.off` on Stop/erase; the phone drops a round's answer
  once the book was closed under it (`KhataDatabase.isOpen`); the computer
  detaches live sync before `db.close()`, clears NumberMark on LOST, answers
  phones from the cached kill switch, does not lose a pairing's question to a
  click outside; `Kind.SYNC` bell row on both while `OFF_RESTORED`
  (`na_sync_off`). Still open, with the reason: a pairing frame is gathered
  in RAM before the secret is checked (256 MB cap; stream to a file next); no
  conflicts screen on the phone (the computer's window has it); `join()` is
  three transactions; swallowed sync failures are not written to errors.log.

### The live line, Firebase's parcels, several devices (23 Oct 2026, kmp-desktop-15 — the owner: "WebSocket bhi banate hain… teen mobile ek ID")

Why: the build polled the relay (a request every 15 s whether or not anything
changed), so Cloudflare's free 100,000 requests a day carried far fewer shops
than the plan said; and the engine knew only two devices. CI only — nothing on
real devices yet.

- **The live line** (`LiveLines`, Worker `live`): one hibernating WebSocket per
  open app, device and book, to the first relay only. A round is one message
  (`{"id","round"}` → `{"id","status",...}`, the Worker's `roundOf`, the same
  as the HTTP round); Cloudflare bills incoming messages 20 to a request and
  nothing for outgoing ones, pings or a sleeping line. A parcel nudges the
  other open lines (`{"t":"new"}`); runners wait on `LiveLines.waitForNews`
  (a nudge, or this device's own log growing) with a 5-minute round only to be
  sure. No line (404/426: `NoLineHere`, an hour; a drop: 30 s doubling) and the
  round goes over HTTP unchanged. Sockets: `OkLines` (OkHttp 4.12.0, phone,
  opened while on screen) and `JdkLines` (java.net.http, the MSI gains that
  module). test_relay.py speaks a stdlib WebSocket client to the Worker;
  JdkLinesTest runs the JDK's socket against a loopback server.
- **Firebase carries the parcel** (Worker `wakeOthers`): a parcel of at most
  3,400 base64 characters rides in the FCM data message ("rk-parcel": number,
  sender, the sealed body — Google carries ciphertext), ≤60 a minute to a
  device, only to devices without an open line; larger ones still "rk-wake".
  `LiveCloud.takeCarried` writes it in without a relay call and without moving
  the relay cursor (the relay stays the record); a gap asks for a round;
  `onDeletedMessages` runs a round. The privacy policy says so (section 17).
- **Several devices** (`LiveCrew`): an offer carries the sender's other devices
  and how far it had read each (`offerPeers`); the joiner starts there
  (`LiveCrew.join`). The sender holds back its acks toward each of them at the
  copy's line (`holdForCopy`/`ackFor`) until that device names the joiner in
  its own acks/knows (`heard`), so nobody prunes what the joiner needs; joins
  are announced in relay messages and WiFi requests/answers (`joins`,
  `knows`) and taken with `takeJoins`. A phone joiner says its pairing
  (`pair`) through the relay and the sender adds it there
  (`confirmFromRelay`). `LiveRound.confirm` no longer drops the book's other
  devices, only the computer it replaces. The phone runs relay rounds with no
  computer at all, and beside the WiFi round when the book has more than one
  peer (`sideDue`: on news or once a minute); the computer keeps its relay
  rounds while the phone is on its WiFi if the book has other devices.
- **A phone takes a book** (`LiveReceive`, Backup → "Take a shop's book on
  this phone"): it shows a live code (`t=phone`) and serves one pairing frame
  on the WiFi; the confirmation shows the code and what this phone would lose;
  `Snapshots.keepNow` first, then `Backup.restore`, then `LiveCrew.join`. The
  sender turns the relay on for the book before the copy (phones meet only
  through it). The computer still cannot be a sender (no camera to scan).
- Tests: LiveCloudTest (rounds over a line, nudges, carried parcels, three
  devices through a phone joiner), JdkLinesTest, test_relay.py's live line.
- **Not done:** removing a stale device from the phone's screen (the
  computer's window has it); the hosting relay has no live line (rounds only).

### The 23 Oct review report (kmp-desktop-15)

- **Relays (R06-R08, R36-R39, R84; all three relays, test_relay.py `--caps`/`--idle`):**
  a Worker object makes its tables only on a hello (`haveTables`), and an emptied
  book is forgotten by the `!ledger` too (`forget`: ledger DELETE, deleteAlarm, deleteAll);
  the ledger keeps its total in a row and indexes `at`. Per book: BOOK_BYTES 16 MiB
  stored (507 `book-full`), DAY_BYTES 32 MiB a day (429 `day-bytes`); the hosting
  also has MAX_STORE_BYTES 1 GiB over its files; Worker NEW_BOOKS_DAY 100. A round
  whose parcel meets a limit keeps its ack and still answers the page under the
  refusal's status; a whole page carries `through` (the cursor passes own parcels).
  A device unseen for 30 days goes with its parcels (`DEVICE_IDLE_MS`). The hosting
  counts new books by marks in `new/` and sweeps idle books from health (6 h).
  Client (`LiveCloud`): a hello refused 507/429/409 waits an hour (`refused_until`);
  resends ignore peers silent past `STALE_MS` and are one page (the next at once
  while the peer acks); a daily heartbeat; capacity refusals take the page and fall
  over to the next relay.
- **Live-sync engine:** letters — every device's letter is kept (`mark:<device>`,
  `markgiven:<L>`, `LiveSync.knownMarks`), `nextJoinerMark` takes the lowest free one,
  the offer carries `marks` and each peer's `mark`, relay messages carry `mark` and
  `absorb` settles it (R05). After a parcel, a voided ticket with a live return and a
  line returned past its quantity are kept as `sync_conflict` rows (kept "both",
  `counterChecks`) for the bell's money row (R31). Pairing is "RKA2" and the pull answer
  "RKC2": `SealedChunks` (64 KB AES-GCM records, a small head opened first, the book
  streamed to a file) — a stranger can no longer make a device hold a big frame, and
  "RKA1" is refused unread: **update phone and computer together**. The phone's pull
  writes to the cache (`Pulled.Got(file)`, `Pulled.TooBig`, `wifi_take_too_big`) and
  catches OutOfMemoryError (R46). `LiveCrew.join` is one transaction
  (`LiveSync.enableWith`). The computer writes live-sync failures it passed over to
  logs/errors.log (`LiveTrouble`, ten minutes per kind, 20 an hour); the phone has no
  such log (its CrashLog records crashes only), so nothing is written there.
- **Live-sync screens and the runner (R45, R48, R71, R83, the handover's phone Devices screen):**
  Backup → "Devices and conflicts" (`LiveDevicesActivity`, gated BACKUP, owner-only on a helper's phone) lists
  the book's devices with when each was last heard, removes one after a confirmation, and lists/clears
  conflicts (`LiveSync.conflictViews`). Both platforms remove through `LiveForget.device`: LiveCrew's holds,
  waits and announcement for it (`LiveCrew.forget` — else the others' acks stayed held for ever), its `via_`
  road mark, the phone's WiFi target when it was that computer, then `removePeer`; nothing is said to the
  relays (a "leave" for it would delete its unread parcels). `LiveRunner.bookChanged` (from
  `Businesses.switchTo`) stops, resets every status and back-off, and starts again; the news wait ends once
  its book is closed and NumberMark is written only while the round's book is open (`markFrom`/`clearMark`).
  The later relays are read by time (`LiveCloud.othersDue`, `OTHERS_MS` 2 min) and a peer whose parcels came
  by the hosting keeps the HTTP clock (`peerOnLinelessRoad`) on the phone and the computer. Known reason codes
  read in the owner's language (`live_why_*`); an exception is `WHY_ERROR`. Tests: LiveDevicesTest.
- **Several shops and Drive (phone):** a Drive restore, one shop or all, is
  read and weighed first (`planDrive`/`planFor`: download, parse, RestoreCheck
  against that shop's own book via `openOther`, live sync) and says per shop
  whether it replaces, comes in new or could not be read, with figures and the
  tick; the open shop alone goes through the single restore's question.
  Business 1 under another name comes in as a new shop unless replacing it
  loses nothing. The loop runs on AppScope; photos by the Drive shop's number.
  DriveBackup's names, keys and records are by business id; an automatic
  backup stops if the shop changes under it. A switch writes the left shop's
  daily copy first (`Snapshots.beforeLeaving`); afterSale is bound to its
  shop. Own saved backups are per shop (`backups_b<id>`); bell backup notes
  per shop; delete/erase say goodbye to the relays for closed books and take
  bill photos, signatures and reminder notes; a new shop takes the open
  shop's country, sign and calendar (`copyRegion`); the shop sheet asks
  SETTINGS; PIN counts are by staff uid. Not done: a Drive backup of the shop
  being left (the export reads the open shop's profile).
- **Windows app:** every dialog window is `AppDialog` (Shell.kt; same arguments as DialogWindow), which
  carries the app's direction and text size into the window (`KeepAppLook`, also on the customer's
  screen) — a window of its own took Swing's. Business ids are never reused (`highest` in
  businesses.properties, `leftoverMax`), and a delete removes the shop's daily copies, pictures,
  `party_photos_b<id>`, card/poster settings and set-aside books, refuses while Windows holds the book,
  and runs off the window's thread. Customer photos are per business (`Photos.partyDir`). A switch
  writes the closing copies first and is saved only once the new book opened; a book that cannot open
  offers the previous business and logs why (errors.log). A live offer of a book another business keeps
  (`Businesses.book/holderOf`) opens that business instead of joining again. Invoice field switches are
  per business (`_b<id>` keys in app.properties). Phone boxes are LTR (`FluentField(ltr = true)`), printed
  sheets and receipts fall back per character (`PrintFonts.attributed`). CI only.
- **Counter core and Android crash-safety:** the phone posts and holds a
  ticket on `AppScope` and clears the till the moment it is written (a
  rebuilt screen no longer posts it twice); `postSale` refuses a held ticket
  already rung up or dropped (`CounterRefused.HELD_GONE`); refusals carry
  their reason (`CounterRefused`, `SaleMath.Refused`, `ReturnMath.Refused`)
  and both counters word them (`counterFailWord`, `voidRefusalWord`), never
  the English message or backup_failed; voids, returns, counts, adjustments,
  write-offs and transfers check `Access.requireAllowed(p, allowedBy)` in
  the DAO (screens pass the PIN prompt's `by`; Windows `Gates.needBy`); a
  sale of a closed shift is not voided (`VoidRefusal.SHIFT_CLOSED`) and a
  shift's drawer counts its own device's tickets (`Shift.device`,
  `ShiftMath.markOf`); a day close is filed by working day
  (`DayCloseMath.businessDayOf`, before 04:00 = the day before); Insights'
  profit costs walk-in tickets and does not count walk-in refunds as
  expenses; `postReturn` takes rate, unit, product, customer and lines from
  the ticket (`ReturnMath.paidRate`); the bin's purges keep a void's khata
  rows and numbering goes past `BookSettings.ENTRY_NUMBER_HIGH`; a stock
  transfer's new product gets its own uid; a bill line's productId wins over
  its name. `AppScope` has a handler (`AppFailures`: CrashLog + "not saved",
  storage full said as such); AccessUi checks `isDestroyed` too; the
  add-entry form is dismissed with its screen and a bill photo that comes
  back to a rebuilt screen is kept for the next form (the form itself is NOT
  restored yet). Tests: CounterReviewTest (9 new), ProfitTest, DayCloseTest.
- **Languages and units:** units are saved as keys on Windows too
  (`UnitWords.canonical` in the entry, bill and invoice forms; labels shown
  through `UnitWords.label` everywhere a unit is printed) and a book's
  label-units are repaired on every open on both platforms
  (`UnitWords.normalizeStatements`, run by the phone's normalizeStored and
  DesktopDatabase's onOpen). Quantities group like money (`Format.qty/goods`
  through `groupedForReader`); CSV figures read the decimal mark from the
  figure (`CsvImport.amount(raw, groupDots)`); WhatsApp numbers on the phone
  take the shop's country (Reminder no longer passes "92"); notifications use
  the app's language on Android 7-12 (`ui/AppLanguage`). `check_strings.py`
  now fails real line breaks, edge spaces, bare `"`, `%%` in unformatted
  text, native digits, wrong-script letters and a misspelt app name in the
  RTL files (privacy strings exempt), and warns on Roman Urdu glossary
  variants (dukaan, maujood, ek, gahak, wapas…).
- **Line sets (E8, LiveSync rule 7):** an entry's goods, an invoice's items and a draft
  order's lines are one set (`LiveSync.LINE_SETS`): every editor rewrites the whole set with
  new uids, so two devices editing the same parent before a round both kept both sets (the
  goods doubled, the fingerprints agreed). Now, when a parcel changes a parent's lines that
  this device also changed (`lineSetRules`/`decideSet`), the device the parent's own rule
  picks (bin, else higher device id — `setKeeper`) keeps its whole set: the receiver either
  takes theirs (its own lines out, kept in sync_conflict, noted "D") or keeps its own
  (`keepOwnLine`: their lines not written, kept aside, noted "D"/"U" so they follow). No schema
  change. bill_items stay row-by-row (saveBillLine edits in place). Tests: LineSetSyncTest
  (both orders and crossing parcels; entries, invoices, orders; uids kept in place).
- **The computer as a sender (LiveGive, phase 2):** More → Live sync → "Give this book to a phone" shows a
  give code (`rklive:1?…&t=give`, a one-time secret, the computer's addresses and port; `phone`+`give` together
  is refused). The phone (Backup → Take a shop's book → "Scan the computer's code", `LiveReceive.pull`) asks
  with "RKT2": one ≤1 KB `SealedChunks` record under the code's secret, opened before anything is made (a
  stranger gets BAD, nothing buffered); the computer (`LiveDesk.give`, the code spent at once) runs
  `LiveGive.prepare` — the phone sender's steps: enable, `nextJoinerMark`, LIVE_RELAY on before the copy,
  `offerPeers` + `holdForCopy`, the book to `to-phone/`, `setPending(phone = true)` — and streams the offer
  ("RKT2|offer"); the phone answers OK/BAD once it parsed, BAD undoes it (`LiveGive.settle/undo`). Same
  confirmation and take path (`live_receive_offer_pc`); the phone keeps the computer as its WiFi target. The
  computer adds the joiner on its first WiFi round (`LiveRound.answer` → `confirmFromRelay`) or its relay
  "pair"; `confirmFromRelay` now also sets `pair:<joiner>` (WiFi rounds name it); `LiveCloud.round` runs with
  no peers while a phone pairing waits (a sender that synced with nobody never heard its phone's yes). A give
  not answered in 15 min is given up (`LiveGive.expire`, the computer's relay loop). Tests: LiveGiveTest. CI only.
- **Phone, phase 2 (R21, R41, sync notes; CI only):** a switch asks for the left shop's Drive
  backup (`AutoBackup.afterLeaving` from `Businesses.switchTo`; unique job `backup_after_change_b<id>`,
  the id as input, delayed to when its interval is due): `DriveBackup.autoBackupLeftShop` opens that
  shop's own file (`openOther`), exports with its own profile (`Backup.exportToCacheFor`,
  `BusinessProfile.settingsOf`, read-only) and keeps the open shop's rules (auto on, signed in,
  `DriveFeature.ENABLED` — true since the Cloud setup — entries, interval, changed, two-phone guard);
  a shop open again is skipped (its own run covers it), and one `Mutex` runs every automatic backup
  one at a time. Photos are not sent for a closed shop. The add-entry form is kept in
  onSaveInstanceState (`entry_form` Bundle, lines via `ui/EntryFormLines`) and reopened after the
  customer is read (`reopenSavedForm`; an edit through openEditor's checks again); not kept: the
  signature drawn and the two product-offer ticks; a rebuilt screen no longer reopens the intent's
  voice or edit form. Live-sync failures passed over are written to `files/synclog/sync-notes.txt`
  (`SyncLog`, LiveTrouble's sink, 32 KB cap, messages cleaned of quoted text, long numbers and codes)
  and Report a Problem adds the newest 15 under `report_sync_notes_included`, not as a crash.
- **Windows, phase 2 (From phone, relay reasons, labels):** the phone's send to the "From phone" window is
  "RKB2": `SealedChunks` under `WifiSync.chunkKey` (label "RKB2"), an 8-byte head (the book's length) opened
  first within 5 s, the computer's `GO` (or BAD / TOO_BIG: over MAX_BYTES or no disk room), then the book onto
  `from-phone/rk-phone-*.part` and moved in by `saveIncomingFile`; `WifiSync.receive` returns that file.
  "RKS1" is refused unread (update phone and computer together); a pull's question is read only up to 256
  bytes. Reason codes on both platforms go through `LiveWhy` (shared; the phone's `liveWhy` and the Live sync
  window), "day-bytes" and "book-full" included; the kill switch shows `live_status_halted` there. Barcode
  labels draw name and price through `PrintFonts.width/draw` and cut whole code points (`LabelSheet.fitted`).
  Tests: WifiSyncTest, LiveWhyTest, LabelSheetTest. CI only.
- **Phase 2 — units and relay storage (p2-misc):** `UnitWords.STORED_IN` now has the counter's
  line tables (sale_items, sale_return_items, purchase_order_items, stock_adjustments) and
  products.packUnit; the repair (`UnitWords.repairStored`, both platforms) reads first
  (`repairNeededQuery`, nothing written for a book in order) and runs in one transaction under
  sync_mute — each device repairs its own copy, nothing goes to the sync log (else every label
  row went out at once and both devices' repairs met as money-table conflicts). Relays: an
  account-wide cap — the Worker's `!ledger` keeps each book's size (SQLite's `databaseSize`,
  reported every 64 KiB moved and at the alarm, at least 64 KiB a book) and refuses new books and
  parcels 507 "full" past `ACCOUNT_BYTES` (4 GiB; the free plan's 5 GB is 4.66 GiB); Supabase keeps
  `books.bytes` and refuses past `RK_STORE_BYTES` (256 MiB). test_relay.py `--store` holds all three.
- **Phase 3 — pairing, live sync, App Lock (p3-sync; CI only):** a code's hosts must be on the shop's own
  network (`WifiSync.onThisNetwork`: 10/8, 172.16/12, 192.168/16, 169.254/16, 127/8 — one-off, live, phone and
  give codes alike). A phone taking a shop's book restores with `keepAccess = false`. A phone's pairing asks
  before turning the relay on (`live_phone_relay_ask`), and a pairing or give that is not taken puts it back
  (`setPending(relayWasOff)`, `dropPending(givenUp = true)`). fingerprint skips `ACCESS_KEYS` and reads one
  page per transaction. A WiFi round that worked clears the relay back-off; while the relay backs off the
  WiFi is tried within a minute (`relayRetryAt`). A change held a day (`HELD_GIVE_UP_MS`) goes to
  sync_conflict; the phone's live card says held changes and `live_wake_off`. Relays answer `push` (can
  they ring a phone) in health and wake; `tellWake` takes a `push:false` as not told; a carried parcel needs
  the relay switch on and no halt; taking the address away is always allowed. A bad parcel body is passed
  over; a malformed answer is `Refused("bad answer")`. DPAPI: null only for 13 / NTE_BAD_DATA / NTE_BAD_KEY /
  NTE_BAD_KEY_STATE, any other refusal throws. `AppLock.required` is the one App Lock decision; a prompt
  that cannot run tells and lets in instead of `finishAffinity()`. A Windows pairing offer is asked only of
  the business it came to (`Incoming.bookFile`, `live_pair_left_business`); both replace dialogs name the
  two shops when they differ. MONEY_TABLES has day_close, shifts, loyalty and the order tables.
- **Phase 3 — counter speed and gates (p3-perf; CI only):** the shelf is read once per ticket and once
  per Expiry page (`Fefo.lots/lotOf(..., shelf)` from `Counter.onHand`); Cashbook and Invoices (both
  platforms) read a window that grows as the owner scrolls (`ListWindow`, `observeCashPage`,
  `observeInvoicePage` — each invoice's lines summed once), counts and this month's figure keep their own
  reads; the Windows counter reads only its 8 tickets and 6 returns (`observeRecentSales/Returns`); a
  receipt's balance is `liveBalance` and the phone refreshes only stock and that one balance after a
  ticket. **No schema 39:** the cashbook and invoice date indexes were not added (the windowed lists give
  most of it; the day sums still scan the cashbook). Hold is a snapshot (`Counter.holdTicket`, `clearAfter`)
  and one transaction (`holdSale(dropId)`); a line over `SaleMath.MAX_QTY`/`MAX_RATE` or not finite is
  refused. The day report needs REPORTS; stock count/adjust/transfer, purchase orders (`OrdersScreen(onNeed)`)
  and the phone's Products menu ask a manager's PIN instead of refusing; two staff may not share a name
  (`staffNameTaken`, `staff_name_taken`); counter tickets print on the printer used last without asking
  (`Job.direct`, phone `TextReceipt.print(direct)`, changed in the counter's settings); the phone has the
  round-off chip and keeps the payment step open until the ticket is written (`postedTick`). Tests: PerfReviewTest.

- **Phone, phase 3 (p3-droid: R04, R07, R34, R38, R39, R99-R101, R104, R155, R157; CI only):**
  `TextFit.needed` also relaxes fixed heights at the normal size in Urdu, Sindhi, Arabic and
  Farsi on Android 15+ (targetSdk 35+ turns `elegantTextHeight` on, and Android 16 ignores the
  attribute for targetSdk 36 — no theme switch exists); Roman Urdu (`ur-Latn`) stays as designed.
  A snapshot restore folds the copy's own -wal into a temp file first (`Snapshots.foldedCopy`)
  and only then deletes the live log; the daily sweep takes `.tmp-wal`/`.tmp-shm` too. Picture
  reattach writes a plan (`reattach.plan` → `reattach.staged`) before renaming and finishes a
  killed run at app start (`ImageReattach.recover`); a `.moving` with no plan is set aside, never
  guessed. Cache backups (`RoshanKhata_Backup*.txt`, `left-…`) older than an hour are swept on each
  export (`Backup.sweepCache`; other files in cache/backups untouched). Headerless screens on
  Android 15+ pick status-bar icons from the root's colour (`ScreenInsets.isLight`). Cheque status
  uses the night-aware `*_text` colours; day close keeps its dialog open on a refused save and
  takes the note's focus. Tests: TextFitTest, ImageReattachTest, SnapshotsOnDeviceTest (restore
  with a -wal).
- **Phase 3 — Windows and release gates (p3-win; CI only):** the MSI's runtime has `jdk.crypto.ec`
  (R06: on JDK 17 jlink adds SunEC only when named; without it every HTTPS/WSS call — relays, kill
  switch, update check, the live line — died in the TLS handshake). desktop.yml's "Packaged runtime
  check" runs `RuntimeSelfCheck` with the app image's own `runtime/bin/java` (modules, SunEC, ECDHE
  suites, Urdu month names, commons-logging, SQLite's native library, one HTTPS request) and fails
  on any FAIL line (R36) — **a new module the code needs goes into `modules(...)` and that check**.
  "Back up now" is owner-only `BACKUP` like the phone (R33); CSV exports stay on EXPORT. A book from
  a phone (`from-phone/`) is deleted once its question is answered or unreadable, only the newest
  is kept, and leftovers go on opening (`PhoneSync.forgetIncoming/clearIncoming`, R41). Every CSV
  cell goes through `CsvCell` (shared: quoted, a leading `= + - @` tab/CR text gets `'`, plain
  figures and ProductCsv's `="<digits>"` untouched; `CsvImport.cells` takes the mark off) (R153).
  Window shortcuts do nothing while one of Book's AlertDialogs is open (`KeyActions.busy`, R156) —
  a new AlertDialog in Book goes into `questionOpen`. aab.yml runs the strings job's checks and
  build.yml's tests before the keystore, and refuses a versionCode not above the one in the
  release-aab notes (`versionCode: N`; input `same_version` for a bundle never uploaded) (R37,
  R102); strings.yml also fires on `shared/src/**` (R103); `*.whl` is ignored, the olefile wheel
  is gone (R154). Tests: CsvCellTest, PhoneSyncIncomingTest.

### Khata Report redesign (24 Oct 2026, phone — the owner: "local si, generic si")

- `LedgerReportActivity` after the owner's chosen mockup: period chips on the green band (Today, This
  week, This month, All, Custom — Custom asks the first day then the last; week/month run open-ended),
  opening on This month; a summary card hung 48dp into the band (a `Space` marker — ConstraintLayout
  ignores negative margins) with the window pill, entry/party counts, a gave/got share bar and the two
  totals; entries grouped by day (heading with Today/Yesterday and the day's count, rows with an
  initial, time · note, amount and an I gave/I got tag); Share as the one primary button, Preview and
  Download as icon buttons with tooltips. **No all-customers net and no per-day net** — removed before
  because it belongs to nobody's account and disagreed with the PDF. No new strings (all reused).
  Window survives rotation. CI only.

### The Windows audit, part 1 (25 Oct 2026, kmp-desktop-15 — the owner: "implement one by one")

The 216-point audit of every Windows screen (Claude Doc "Roshan Khata Windows — Deep Analysis aur Fix
Plan", mockups on the Design canvas). Part 1 is the money and safety fixes, one commit each, MSI 1.17.x
(CI stamps the run number: 1.17.216 was the last); part 2 (the phone's look) follows; parts 3–4 (merged
pages, page by page) wait. CI only.

- Entry form: a ticked "paid now" writes its cash "I got" with no goods line (`entryRateType`); an edit
  keeps the goods lines the form does not show (`editedLine`, `otherItems`). Invoice discount as % or
  money (`invoiceDiscount`). Z report and sales report: a loss carries its minus.
- Home's cash card is the drawer by Close the day's rule (`drawerByTheBooks`: last count + cash in −
  cash out since), never the cashbook's all-method net.
- Every balance says its side (`balanceSideWord`, shared): customer page, receipt, statement dialog,
  CSV import (two figures), delete forever (the binned balance first), deleting a business (its sign).
- The restore question scrolls. The week-old backup reminder counts only "Back up now" files
  (`AppPrefs.lastSavedBackup`, per business) and copies in the outside folder (`notif_backup_body_pc`).
  The counter's open ticket belongs to the window (`CounterDraft` in Book), not the page.
- Cheques (both platforms): `settleCheque`, one transaction — bounced/cancelled only from pending, back
  to pending only from bounced/cancelled with no ledger entry; clearing is `clearCheque` alone.
- Business card (both): a blank box never overwrites the shop's name; only SETTINGS renames it.
- Stock adjust says a failure; a bill or invoice line typed but not added stops Save
  (`line_editor_busy`); Khata Report's export asks EXPORT and is audited; Schemes' edit, claim and
  delete ask EDIT_BOOK; the default scale prefix "21" is stored as nothing and is no scale in use.
- Zakat (both, nine languages): the price label names metal and unit (`*_price_hint_tola`);
  `nisab_help` lost its per-gram sentence and shows only for silver.
- The High list (same day): a receipt's "Balance after" is the balance that entry left, in the
  customer's words (`balanceAfterEntry`, `ReceiptBalance`, both platforms); the sales report's net is a
  dash until every item sold has a cost (`grossOrNull`/`netOrNull`); the counter keeps its total and
  buttons in sight on a laptop and finds any ticket of 60 days (`ticketsMatching`); the eye's choice is
  kept (`AppPrefs.balancesHidden`, hidden by default); the Live sync window tells live, quiet, stale
  and never-heard devices apart (`peerState`); daily copies say which were kept before a restore or
  merge (`DailyCopies.kindOf`); Business Profile keeps a Jalali calendar (`calendarWord`); printed
  tables size their figure columns (`TablePrint.columnEnds`) and the dues PDF has its totals; posters'
  closed/hours/Ramazan times are the owner's (`posterDays`); the "Made with" mark follows
  `Branding.ON_POSTERS_AND_CARDS`; an entry's search finds its goods (`entryMatches`).

### The Windows audit, part 2: the phone's look (Marhala 2, 25 Oct 2026, MSI 1.18.x)

The owner's chosen mockup (Design canvas "Roshan Khata Windows — Naya Design": Home, Khata, the entry
dialog) in place of 1.10.0's Fluent face. CI only; ScreenProofTest draws it at the owner's two real
windows (1093 x 535 and 1043 x 590 dp), day and night, English and Urdu.

- **Colours and corners** (`Look`, `LookPalette`): the phone's warm page and white cards, the deep
  green #1B5E3A as accent and chosen fill, a gold #F3C552 edge on chosen and primary controls
  (`Look.goldEdge`), 8/12 dp corners. LookContrastTest measures the green card's words and pills and
  the rail's group names too.
- **One top row** (`PageHead`/`LocalPageHead`, `AppHeader`): a page's `PageHeader`/`PaneTitle` writes
  its title, line and buttons there; the window draws them beside the backup chip (`BackupChip`: a
  cloud, "Backed up" over a short when, or the age in amber over Back up now), the phone, the bell, ⋮
  and the one Add party. The page's buttons take at most 42% of the row (`widthIn`, never an unfilled
  weight — lesson 53). More (⋮) holds only what the rail does not (Data, Business, Display,
  Security, Help).
- **The rail** (`SectionRail`, `Group`, `Section`): the shop's card on top (Business Profile or
  Businesses), Home, EVERY DAY, SALES & STOCK, then Reports, Tools and More folded behind a row with
  their count (`GroupRow`; a group opens when one of its pages is chosen from anywhere). Every place
  wears its own picture: the phone's two-tone tile, else one of its one-colour glyphs in the tile's
  hue (`Section.ink`, `PictureBadge`); fifteen more phone drawables are copied at build time;
  TileIconsTest refuses a picture worn twice.
- **Home** (`HomePane`): the day and "Your shop today"; the deep green Net balance card (`HeroCard`:
  net with its sign, the eye, I have to get / give pills, and the drawer, today's entries and today's
  promises — `HomeFigures.promisedToday` from `observePromises`); Recent dealings (the last eight
  entries, `recentEntries`, `whenWords`); Notifications with each page's picture (`LookRow` draws
  `TileBadge`, no one-colour blobs); six quick actions (You gave · F2 / You got · F3 / Statement ask
  whose first — `HomePick`; Add bill opens Supplier bills with its form — `BillsPane(startAdding)`).
- **Type** (`DeskTheme`/`deskTypography`): Material's sizes without its fixed line heights and
  tracking; every window and the proofs use it (lesson 55).
- **Dialogs** (`AppDialog`): a card inside the window over a dimmed page (Compose's in-window
  `Dialog`, `DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false)`), one
  title and one ✕: a body with its own head says `OwnDialogHead()` (DialogFrame, the entry form);
  others get the dialog's title; forms leave their own title out `inDialog()`. `closable = false` for
  a question that must be answered. Window shortcuts wait while any is open (`OpenDialogs`, lesson 54).
  `KeepAppLook` stays for the customer's second-screen window only.
- Strings (nine languages): rail_sales_stock, rail_reports, header_backed_up, home_shop_today,
  home_recent, home_todays_entries, home_gave_got_count, home_promised_today.

### The Windows audit, part 3: pages that do one job, one rule each (Marhala 3, 25 Oct 2026, MSI 1.19.x)

CI only; the proofs draw the merged pages (screen-laptop-expiry-en, -register-ur, -sales-en).

- **Merged pages** (`PageTabs`, `PageTabRow`, Panes.kt): Supplier bills · Purchase rates · Company
  schemes; Follow-up · Dues by age; Products & prices (Products · Price list); Stock & expiry (Stock on
  hand · Expiry · Stock register); Sales report · Sale Insights; Khata Report · Register; Staff · Who
  did what. The first of each list is the page the rail names and opens; the others leave the rail and
  show as pills above the page (34 places, 25 rows). A tab is still its own `Section`, so the bell, Home
  and the gates reach it and the rail marks its page (`PageTabs.hostOf`). Purchase orders keep their own
  row, as the owner's mockup draws the rail (the Doc's table had them under Products). Low stock opens
  Stock on hand. PageTabsTest.
- **"What was sold", one rule** (`KhataSales`, `KhataDao.khataSaleRowsBetween`): the sales report counts
  the khata's sales too — every customer "I gave" Sale Insights counts (not Qarz-e-Hasna, not a refund,
  not a supplier's) that no done ticket stands for — so its revenue equals `salesTotalBetween`. A sale's
  amount is spread over its goods by value (under the value a discount, over it a line of "No item",
  `srep_no_goods`); a lone unpriced line takes it all; who wrote it is the cashier view's name; a line's
  cost is its product's (`Cost.perUnit`). SalesRuleTest.
- **"What is left of a batch", one rule** (`Fefo.lotsOf`; `allLots`, `register`, `expiring`,
  `observeExpiringCount`, `options`, `leftInBillUnit`): the counter, Expiry and its write-off, the
  stock register (both platforms, and the phone's PDF), the bell, Home's chip, the bills banner, the
  khata's batch picker and the return to a supplier all read Fefo's figure — the bill line less what
  was sold from it, came back or was written off, packs in the product's own unit, never more than the
  shelf (an untagged sale comes off the batch that expires first). Gone from the DAO, so nothing can
  read them: `batchOptionsForProduct`, `observeExpiringBatches`, `observeExpiringCount` (each took off
  only tagged khata sales, or those and walk-ins, in the bill's own unit); `allBatchesOnce` is
  `batchRowsOnce` and subtracts nothing. Pages re-read on `observeBatchMoves` (a tick over every table
  that moves stock). A write-off is written in the unit the lot is counted in. The phone's register
  note (`pdf_insp_how_*`, nine languages) says how the figure is made instead of "not more than".
  BatchRuleTest.

### The Windows audit, part 4: every page in the new design (Marhala 4, 25 Oct 2026, MSI 1.20.x)

Page by page in the Doc's order (Khata → Counter → Cashbook/Cheques → Bills/Products/Stock → Invoices →
Reports/Zakat/Calculator → Profile/Card/Poster → Staff/Daily copies/Who did what → Live sync/From phone/
Businesses/Settings), each part with its proof pictures. CI only.

- **Part 1, Khata** (`KhataList.kt`, `KhataCustomer.kt`, `ReminderDialog.kt`; the shared `PartyLedgerScreen`
  page is gone, its file keeps only `balanceSideWord`/`balanceColour`): the list at the mockup's width beside
  the account (38% of the page, 300–400 dp). All · Customers · Suppliers with counts (`PartyTabs`); the two
  totals are also the side filter (`KhataTotals`, the phone's tap); the search with Filter (side, days) and
  Order menus (`KhataFindTools`); the phone's summary line (order, who needs a reminder, settled) with every
  statement, Excel (now a customer/supplier column, `customersCsv(typeOf)`), import and choose several
  (`KhataInfoRow`); choosing several is its own bar, Delete red and Cancel quiet (`KhataSelectBar`), and says
  "moved to the bin"; parties as cards, the initials' colour the party's id's (`Look.avatar`, six pairs, all
  ≥ 4.5:1 in LookContrastTest). The account (`CustomerPane`): face, name, phone · type, the balance in its
  side's words; the promised day and season record as chips; I gave · F2, I got · F3, WhatsApp, statement,
  edit, ⋮ delete; the entries' own search, days and order; the ledger in columns — what (goods, else how it
  was paid, else the note), I gave, I got, the balance after each (summed as decimals; what the shop owes
  carries its minus inside the left-to-right run) — under day headings. Nobody chosen: `NoPartyChosen`.
- **The phone's customer page, the rest (part 1b):** the line under the name says s/o and the village
  (`customerFacts`); a click on the balance copies the phone's ready line (`copy_balance_*`) and the side's
  words say "Copied" a moment; the promised day's chip (and ⋮ → Promised day in agri shops, the phone's menu)
  opens `DueDialog`; ⋮ → Customer QR shows the card (`CustomerQrDialog`: a missing code is made and saved
  before it is drawn; saved as a picture it is the code alone, `customer_qr_save_picture`); ⋮ → Select entries
  to delete ticks several (`EntryPick`, kept by the book) and bins them with `softDeleteOwnEntries` — what a
  bill, plan, cheque, ticket or return wrote stays, and is counted. Proof: screen-laptop-khata-pick-ur.
- **Part 2, the counter on the laptop** (`CounterSalePane`, proof screen-laptop-counter-short-en at the owner's
  1093 x 535): the settings are an icon in the head beside Hold and Clear; the row of counter tools shows only
  when one of them does; Ticket / Items sit beside the item box. The total is said once, in the foot, always in
  sight; the buttons are one row — Complete sale with its F12 on it (`FluentButton(trailing)`) and Complete &
  print beside it (the printer alone on a laptop, `PrintAndComplete`, its words as the hover tip). The ticket's
  discount shows in money under its box (a typed "10%" said nothing); a walk-in's unpaid rest is "Still to
  collect" (`pos_still_due`), never "To account"; dropping a held ticket asks first (`pos_drop_held_confirm`).
- **Part 3, Cashbook and Cheques:** the cashbook's head keeps only Close the day (and the day report with the
  big-shop tools on, as on the counter); Money in / Money out are the phone's two coloured buttons above the
  list (`WayButton`, now shared in the module); its figures say Money in, Money out, Net and Should be in drawer
  — `drawerByTheBooks`, Home's and the day close's own figure, so no third "cash" disagrees. Close the day is the
  app's dialog and waits for its save (the save ran in the dialog's scope and was cancelled with it), saying a
  failure. Cheques: each tab's empty words are its own (`cheque_none_cleared`, `cheque_none_bounced`); the form
  says the cheque rule whole in its body; the actions, Clear and Bounce are the app's dialogs; faces take the
  party's colours (`Avatar(id)`). New shared dialogs: `AskDialog` (a question, its answer red when it removes)
  and `TellDialog` (one OK). Proofs: screen-laptop-cashbook-short-ur, the pages' own rail marks.
- **Part 4a, Bills, Products, Stock and Orders:** Bills show the phone's three figures (bills, what is owed to
  the suppliers — each one's live balance once — and the batches expiring, which opens Expiry); a supplier
  name typed new offers the closest one in the book (`BillScan.similarKnown`, "Use X"), as the phone asks.
  **Expiring is one window, 60 days (`ExpiryWindow`), everywhere** — the bell and Home said 30 (`na_expiring`
  now says 60 in nine languages). Products: an empty book says how products come (`no_products_pc`; the
  phone's words pointed "below" at nothing), a search with no match says so (`no_matching_products`); the
  product editor is in the app's frame and refuses a price, count or rate it cannot read (it saved "no price"
  in silence). Stock on hand and Purchase orders have their own subtitles; the stock table says "Cost price".
  Orders: marked sent only when WhatsApp opened; with no number the order is copied, said
  (`po_copied_no_number`) and left for Mark sent; goods received take each batch's expiry. Proofs:
  screen-laptop-bills-en, screen-laptop-products-ur. Not done: the phone's receive form has no expiry yet.
- **Part 4b, Expiry, the register and labels:** Expiry's batch trace sits above the list (a card in a card
  before) and the page's own empty state shows when nothing expires; the trace says what came and what is left
  (`trace_came`, Fefo's figure), never one bare number. Every lot can be sent back to its supplier
  (`BatchReturnDialog`, the phone's: goods given on the supplier's khata, tagged to the batch, up to what is
  left in the bill's unit) or written off, as the phone offers it; Bills' lines can be sent back too. The stock
  register is in the page frame with figure cards, re-reads when stock moves, and lists expired first, then
  what expires in the window, then the rest by name (the PDF keeps the order). Barcode labels: each bar is one
  exact rectangle over a run of modules (`LabelSheet.barRuns`, drawn unsmoothed) — columns cut to whole points
  printed bars of one width one and two points wide; the price is placed first and the name takes the room
  left. The phone's full inspector PDF came to the computer after part 10.
- **Part 5, Invoices (and the group's Plans):** the list is narrow (36%, 280–380 dp) and the open invoice keeps
  its head (face, name, number · date · due, the total, received and still due) and its actions in one block —
  PDF, then WhatsApp, Edit and Delete as icons, the design stepper in the same row (`DesignStepper(modifier)`) —
  with every page of its design under them in the height left (`InvoicePages` over `Sheets`, the sheet Print
  sends: a design, else the plain layout; each page drawn at the pane's own width, 1.5–3 px a point, when it
  scrolls into sight). The counts are said once (the pills), the head's Add invoice is the one way in, delete
  is the app's titled question, faces wear the khata's colours when one party has that name. **WhatsApp on the
  computer** (`sendOnWhatsApp`, the phone's sendPdfToCustomer as far as Windows goes): the PDF is saved
  (`PdfFiles`) and shown chosen in Explorer (`showInFolder`: `explorer /select,` and the path as two arguments —
  one argument is quoted whole by Java, a form Explorer does not take), the chat opened by the number alone
  (wa.me, no name or amount through the browser), and the owner told to drag the file in or attach it with +
  (`invoice_whatsapp_pc`; WhatsApp's own help names drag and drop — pasting a file is not claimed). The form is
  in the app's frame (Save, Cancel and the total in its foot) with the design and its live picture beside it
  when the dialog is 860 dp or wider. **Product suggestions, one rule on both** (`SmartSuggest` moved to :shared
  with `Shelf`, `asSuggestions`, `withStarters(starters, label)`; the phone keeps the dropdown as the extension
  `SmartSuggest.attach` and `withStarters(context)` in ui/SmartSuggestAndroid.kt): the invoice's and the bill's
  line boxes are `SuggestBox` over `rememberProductShelf(dao)` — the best six, company · unit, a pick fills the
  name and the product's unit when none is typed (never a price: cash or udhaar is the owner's to choose). Esc
  closes the list before the dialog (`EscFirst`, consulted by `escCloses`): the list's popup never takes the
  keys. Plans: Mark complete asks the owner's rule and then the owner, in figures (paid, left); its actions,
  the payment and the new plan are in the app's frame, the party picked with `PartyPicker` (whose chosen chip
  now says the balance's side). Bills', Products' and Who-bought dialogs are the app's too. Proofs:
  screen-laptop-invoices-short-en, screen-laptop-invoices-ur, dialog-laptop-invoice-en; ProductShelfTest.
- **Part 6a, the entry form (the Khata step's rows the first pass left: the phone's dialog_add_entry):** the
  goods are a list on every account (`GoodsList`, EntryGoods.kt): an item added from the boxes, a row clicked
  back into them to correct and put back in its place (Cancel puts it back unchanged; its spray advice, product
  and batch ride with it — `boxesLine`), ✕ removes; the whole list is saved (`EntryDraft.items`, Main writes it
  whole — the phone's other lines were only shown). The name box suggests the shop's products (`SuggestBox`);
  a customer's sale fills the Rate box from the product's price for Credit or Cash (`offeredRate`, RateOffer —
  never over a rate the owner typed; a switch re-prices only the product's rates) and says when that price is
  not set or is per another unit, with this customer's last price for the chip (`lastSaleRate`); a customer's
  return takes the price he was last charged, per the same unit; a return of more than he holds is asked
  first (`netGoodsWithParty`). The amount follows the items' total until the owner writes his own
  (`followedAmount`, the phone's two flags), the difference said (`lines_amount_less/more`) and the total
  offered back. "Last time's items" on a new sale (today's prices, no batches). The time of day beside the date
  (`TimeOfDayDialog`, the shop's clock, never ahead of now). A loan (Qarz-e-Hasna) cannot carry goods. The bill's
  photo is chosen on the form and copied in only when the entry is written (`EntryDraft.billPhoto`,
  `photoPathOf`). The customer's signature (`SignatureDialog`: mouse or touch, `EntrySignatures` — filed by
  entry number per business, `entry_signatures[_b<id>]/sig_<id>.png`, deleted with its business; kept on this
  computer only, said by `sig_hint_pc`). "When will he pay?" is the app's dialog. Tests: EntryLineEditTest
  (rewritten for the list), BusinessesTest; proof dialog-laptop-entry-en.
- **Part 6b, the entry as its receipt (the Doc's "Entry detail"):** a click on an entry shows its receipt
  (`EntryReceiptDialog`/`EntryReceiptCard`, the phone's EntryDetailActivity — it opened the editor at once): way
  and amount on the khata's colour, the party, number and time; the goods as the receipt says them
  (`ReceiptGoods`, moved to :shared from the phone's GoodsText, which now calls it — one text on both), the note,
  how it was paid, the balance it left (ReceiptBalance); an agri sale's season with Change (`setEntrySeason`) and
  the dealer's spray advice per item (`AdviceDialog`, `setLineAdvice`; `TradeKit.sprayAdvice`); the bill's photo
  (opens large) and the signature, taken or changed here. Edit, Delete (an entry another record wrote says
  where to change it), Print (the thermal receipt, `printReceipt`, shared with the editor), and Invoice: the one
  made from this sale opens on its page, else a new one starts from the sale (`InvoiceForm(start, startLines)`,
  EntryInvoice, `sourceEntryId`). The entry flow's questions (twin/limit, linked, delete, a cash sale's other
  half) are the app's dialogs; `PickDialog` is a short list in the app's frame. Tests: ReceiptGoodsTest (the
  phone's GoodsTextTest's lines, on the computer); proof dialog-laptop-receipt-en.
- **Part 7a, the Khata Report and the register (the phone's report screens and documents):** the Khata Report
  is the phone's 24 Oct design — chips (Today, This week, This month, All, Custom: the first day, then the last,
  `TwoDayPicker`; week and month run to now), opening on this month; a summary card (the window as a pill that
  picks days, entries · customers · suppliers, a gave/got share bar, the two totals); the entries newest first
  under day headings (Today · / Yesterday ·, the day's count), each with its face, time · number · note, the
  amount and an I gave / I got tag. Still no all-parties net, for the window or a day. `ReportWindow` (with
  `window()`), `dayAfter`/`dayBefore` (calendar days, never 24 h) and `TwoDayPicker` are shared with the register.
  The register is in the page frame: chips without "all" (the phone's rule), two figure cards, each line with
  what it was (item, quantity, batch, company, number; a purchase's rate, expiry and bill) under its section's
  head, totals under each; it now needs REPORTS like the Khata Report (`Section.need`; the phone's register,
  opened from Products, has no gate). **The phone's documents on paper** (`PhoneSheet`: a Printable that lays its
  pages out once with a `Pen` — measured on a scrap picture, the phone's sizes, colours and page breaks — and
  replays each page; mirrored for RTL): `ReportPrint` is the phone's LedgerReport (band with the period and when
  it was made, the not-a-backup note, the summary, 20/30 pt rows in two money columns, the foot) and
  `RegisterPrint` the phone's RegisterReport (the shop's address and tax number on the band by the phone's rule,
  `identityLine`; the two notes wrapped; summary; two sections with continued heads; signature lines; "Generated
  … · Page n" at every foot — the phone's only on the last). The download banner stays the phone's; no printed document has a watermark since 10 Nov 2026 (the owner: it covered the page; the foot's strip and page line name the app).
  Every other printed table (`TablePrint`: price list, orders, sales report, stock register, dues by age) and the
  customer statement and plain invoice are in the phone's green and gold now (they were navy), and the tables say
  when they were made at every foot (`madeLine`) and hold 29 rows a page, so a totals line never lands at the
  paper's edge. Tests: ReportPrintTest (the phone's page breaks), RegisterPrintTest; proofs
  screen-laptop-report-en-dark, -report-short-ur, -salesregister-en and the statement-proof pictures.
- **Part 7b, the other report and tool pages:** Sale Insights is in the page frame with the rest of the phone's
  screen: today's three figures, this month against last, the profit card (`Profit.thisMonth`/`lastMonth`: the
  figure with its minus, after expenses, last month's, the share of sales it stands on, a dash and what it needs
  when nothing is known), twelve months as bars that carry shape only with the chosen month's figure under them
  (the best first; a click chooses — the bars' English "L"/"k" are gone), top products, top profit and top
  customers ranked with bars, the profit note. **Top products count the counter's walk-ins** (`topProductsBetween`,
  shared, so the phone too; a customer's ticket is his khata entry's goods, counted once; SalesRuleTest). Cash flow
  and Follow-up are in the frame (cash flow's first short week on a red card, none on green; Follow-up's due/late
  line in red, not green). **Reminded today, on the computer:** `ReminderStore.openedToday` (the ladder's last
  opening is today) moves a customer to the foot and out of "to remind today", as the phone's ReminderLog does
  (ReminderStoreTest). The sales report's and the dues page's Excel ask a manager's PIN when refused
  (`Gates.need(EXPORT)`, it said "access denied"), are written in who did what, and say where the file went in a
  dialog (the note used to replace the page's line for good); the dues page says its total and each card wears its
  bar's colour (`FigureCard(swatch)`). Zakat follows the phone's order — the disclaimer above everything, the nisab,
  cash and stock, the ledger — with the phone's dark result card beside the questions on a wide window; the
  doubtful-debts label toggles its box. The calculator keeps its sum and the last three sums while the app is open
  (`CalcMemory`), and "Add to a khata" asks whose and which way, then opens that customer's entry filled in
  (`EntryEditor(startAmount)`; nothing above zero goes nowhere, `calc_khata_positive`). Proofs: screen-laptop-
  insights-en, -cashflow-ur, -followup-en, -aging-en, -zakat-en, -calculator-short-ur.
- **Part 8, Business Profile, card and poster:** the profile is in the phone's four parts with their own help —
  Identity (names, phone, email with the phone's "a shop email is better than your personal one", address, the
  logo, country, currency, calendar), Getting paid (bank, wallet, the payment QR), Invoice & statement (tax number,
  terms), Stamp & signature (it said "Business Profile" twice and titled cards "Bank name" and "Shop logo"). What is
  typed and not saved waits while the app is open (`ProfileDraft`, per business's settings): coming back finds it,
  said as "Unsaved changes" with Discard beside Save (the phone asks before leaving; the computer's pages are
  left by the rail, so the draft waits instead). A picture is deleted only after the owner is told no backup holds
  it (`pic_delete_body_pc`, nine languages). The card and the poster keep what was typed when the page is left
  (`DisposableEffect` + `rememberUpdatedState`: they saved only on a language or design click, a picture or a
  print); the card says the computer's words (`biz_card_note_pc`, `biz_card_save_picture`); the poster's Save sits
  above a preview that fits the height left (it was under a 711 dp picture); tick labels tick their boxes. A new
  business takes the open one's country, currency sign and calendar (`FileShopSettings.copyRegionFrom`, the phone's
  copyRegion; ShopRegionTest). The PDF preview scrolls sideways when zoomed past the window (it cut the page).
  Not changed, the owner's to decide: the poster ticks email by default and the card starts from the profile's
  email (the phone does both) — with a personal email in the profile it reaches posters and cards.
- **Part 9, Staff, who did what and daily copies:** Staff is in the page frame — the owner's PIN, counter mode and
  Add in the head (the counter-mode help is said once, in its window), the month's steps with chevrons that turn
  with the language (`MonthStep`; "‹ Prev" pointed the wrong way in Urdu), each person a card with their face and
  role, and the app's dialogs (add/edit, advance/salary, the day's mark, remove). A day is marked only within the
  open month (`DayPicker(earliest, latest)`: one picked outside it was written where the page never shows it). Who
  did what shows the phone's rows — the action, "by" whom and the detail in words through the shared `auditDetail`
  (now public; the computer showed "staff:12", "damage -3.00"); its check line is plain words on both platforms
  (`audit_seal_ok`/`_broken`: "N rows checked: none was changed or removed outside the app"; "seal" was jargon).
  Daily copies are in the frame and also list the chosen folder's own copies, restorable the same way
  (`snapshots_here_pc`, `auto_folder_copies`): a copy kept on the USB stick or in Drive could not be gone back to
  from here; the restore question and the notices are the app's dialogs. The PIN window names what it guards
  (`whatWord`: stock, void, return, discount, price, credit limit — all read "changing what is already written"); an
  owner-only page says the owner (`access_page_owner_only`). Products' Excel, labels and CSV import ask a manager's
  PIN instead of "access denied", the export is written in who did what, and an import is logged as an import (it
  read "Price changed"). Proofs: screen-laptop-staff-ur, -audit-en, -daily-en. Not changed: App Lock's PIN stays 4–8
  digits while the owner's counter PIN is 6–8 (the owner's to decide; App Lock's hash never leaves this computer).
- **Part 10, Live sync, From phone, Businesses, Help — and the last Material dialogs:** the Live sync window is in
  the app's frame: once the book syncs, where it stands comes first (the devices with when each was heard, the relay,
  held changes, conflicts) and the code to join or give after; Stop asks first (`live_stop_confirm`) and removing a
  device is the app's question; a conflict's fields and values read in the owner's words on both platforms
  (`ConflictWords`, shared: an amount as money, a day as a date, I gave / I got — it showed "timestamp 1761212345678").
  From phone and Report a problem are in the frame (the report shows everything it sends, the whole error, and says
  what Copy or Open mail did beside the buttons; a kind's words choose it too). Help is a page frame: Ctrl+F among the
  shortcuts, Report a problem as the one window (the page's second, weaker form is gone), the support address written
  out, the version. Businesses: each business a card (face, name, This one, the live badge, Open, rename, delete), the
  add box labelled and Enter adds; rename and delete are the app's dialogs, delete in the computer's words
  (`business_delete_confirm_body_pc`); a business with no name reads as the app's name in the owner's language.
  **No Material AlertDialog is left on Windows:** every notice and question is `TellDialog`/`AskDialog`, titled
  (several had no title); the restore question is `AppDialog` + `DialogFrame` (its own scroll with the bar, Merge at
  the start, Cancel, ✕ and Esc one answer, nothing answered while the restore runs); the shop's name, the statement's
  window (two date boxes, the phone's figures on a card, the last day by the calendar — `dayAfter`), the import
  preview, a photo, the merge, the printer choice (the one used last marked) are in the frame. Schemes, Seasons and
  Duplicates are page frames: Schemes has Add in the head and its form in the frame, the supplier chosen from a list
  (`ChoiceBox`, the date box's shape, + `PickDialog`; the whole list stood open in the form), a claim read as the
  phone reads it (the sum's size, 0 allowed), and its writes say a failure; a season's owing list opens the customer,
  as the phone's does; a merge moves the merged-away customer's face to the one kept (`Photos.moveOnMerge`, the
  phone's transferOnMerge). The bin deletes the pictures a purge leaves with no row pointing at them
  (`Photos.purgingOrphans`, the phone's BillPhoto rule, `partyPhotoPaths`): never one another business's book points
  at, nothing when another book cannot be read, and only files in the app's bills and faces folders (`Photos.ours`) —
  a path that came in a backup may point anywhere. About says this computer and its chosen folder
  (`about_privacy_body_pc`, AboutScreen's `privacyBody`), not this phone and Drive. Language, text size and theme
  are one pick list each with the one in use marked (`PickDialog`; `textSizes` draws each size in its own size). Enter
  runs a one-line FluentField's Done exactly once (`enterRunsDone`, the key taken before the box sees it): whether
  Compose's own Enter reaches onDone depends on the IME action a box names, and the PIN boxes named none.
- **After part 10 (the owner's answers, 25 Oct):** App Lock's PIN is 6 to 8 digits like the owner's counter PIN
  (`PinHash.validOwner`, `lock_pin_new_long`; a shorter one set before still opens — AppLockTest); the poster's
  email tick and the card's email stay as the phone has them. The phone's "goods received" form has the batch's
  expiry per line (`OrdersScreen(pickDay)`: the phone passes BrandDatePickerDialog; the shared editor hides the
  box without it) — a lot that came in through an order never reached Expiry (CounterReviewTest). **The phone's
  inspector document on the computer:** `scripts/gen_desktop_inspector.py` copies InspectorReport.kt to
  `desktop/.../invoice/` as the invoices are copied (Context.kt gained `Digits.string` and `BusinessProfile.taxLine`,
  PdfRtl `isRtl`; the strings job checks it with --check); the stock register's PDF button opens it in the app's
  preview (`StockPane(designs)`, `DocumentPrint`). InspectorReportTest draws it (proofs inspector-en, -ur).
  The register's short table stays for a page with no designs. Tests: ConflictWordsTest (shared), BinPhotosTest; proofs screen-laptop-help-en,
  -schemes-ur, -seasons-en, -duplicates-en.
- **Reminders, one rule on both:** `ReminderLadder` and `ReminderText` live in :shared (the phone keeps its
  ladder in preferences, `ReminderLadderAndroid`; the computer in `reminders_b<id>.properties` beside the
  books, `ReminderStore`, deleted with its business). The computer's Khata and Follow-up open a preview
  (`ReminderDialog`): the ladder's next step (Gentle / Plain / Serious, the owner may pick another), the words
  editable, the date the phone quotes (`reminderDateForParty`: a plan's next due day, else the harvest
  promise); a settled account is told "nothing outstanding"; no number, or no WhatsApp on the computer, is
  said (the button did nothing before). Only a reminder to someone who owes climbs a step.
- The audit's smaller points: the head counts customers and suppliers apart (`khataCountLine`); an empty book
  and a search with no match say so; the entry warning is titled for what it is (`confirmTitle`: twin entry or
  credit limit); an entry's day cannot be in the future (`DayPicker(latest)`, the editor clamps it).
  TileIconsTest now reads every glyph copied from the phone, not only the rail's pictures.
- Strings: khata_pick_party, khata_choose_several, customer_qr_save_picture, pos_still_due,
  pos_drop_held_confirm, cheque_none_cleared, cheque_none_bounced, no_products_pc, no_matching_products,
  inventory_subtitle, po_subtitle, po_copied_no_number, trace_came, invoice_whatsapp_pc, sig_hint_pc (nine languages). Tests: ReminderTextTest (shared),
  ReminderStoreTest, BookExportTest (the type column), LookContrastTest, TileIconsTest; proofs
  screen-laptop-khata-ur, screen-laptop-khata-en-dark, screen-laptop-side-khata-en.

### Marhala 5: the payment record, the cleanup, the documents (28–29 Oct 2026, kmp-desktop-16)

After the top-POS comparison (Doc "Roshan Khata — Top POS Systems se Muqabla", the owner: "jo jo
behtar hai implement karo"; agriculture not the focus). CI only — nothing on a real device.

- **Schema 39, backup 16 — the payment reference** (`paymentRef` on transactions and cashbook): a
  Reference box beside any way of paying but cash on both platforms' entry and cashbook forms
  (`PaymentRef`), said on the entry receipt, thermal receipt and statement (`PaymentMethod.said`);
  `PaymentMethod.WALLET` (country-neutral) with one label table (`wordKey`/`label`); a reminder quotes
  the sale it chases (`reminder_ref`, `newestGaveNumber`) and the computer appends how to pay too
  (`ReminderText.paymentBlock`, `ShopSettings` bank/wallet getters); Follow-up says "Reminded <day>,
  nothing received since" (`PaymentRequest.waitingSince`). Strings: payment_method_wallet,
  reminder_ref, followup_waiting.
- **The cleanup** (a 15,913-declaration scan): BusinessReport.kt, the shared EntryForm.kt, 19 unread DAO
  queries, 3 unused writes, RKA1 `sendOffer`, per-gram nisab helpers, 1.10.0 StatCard/MonoTile/GlyphChip/
  TotalCard and 108 strings went; `BLOCK_NEGATIVE_STOCK` became a real counter switch
  (`Counter.ShortStock`, `pos_short_stock`); six duplicates became one shared rule each (DayMath,
  DateWindow, WhenWords, `DayCloseMath.drawerByTheBooks`, `Format.moneyLtr`, the phone's balance side
  word), each with a test holding both platforms' old results equal. Kept on purpose: CustomerLink.setLook
  (the customer page), ImageAutoCrop (the phone's crop start), the gfx stand-in's surface.
- **Schema 40, backup 17 — documents** (`Documents.kt`, `NoteDocument.kt`): the invoice IS the
  document. `invoices.kind` (QUOTATION Q-, PROFORMA PI-, SALES_ORDER SO-, CHALLAN DC-, INVOICE INV-; each
  its own series, the INV- rule unchanged), `status` (OPEN/ACCEPTED/CONVERTED/CANCELLED, changed only in
  the DAO from the state that allows it), `sourceDocId` (indexed; merge re-points it, sync carries it as a
  uid). `convertDocument` copies the row and its lines into the next step (Q→SO→DC→INV, PI→INV), marks the
  source CONVERTED and immutable, audits (`DOC_CONVERTED/ACCEPTED/CANCELLED`). Credit and debit notes print
  from a return / a supplier return with no row of their own (print-only kinds). Every design heads itself
  by kind (`Labels.heading`); a challan prints no prices (`drawItemsTable(showPrices)`, the totals guard).
  `updateInvoiceWithItems` keeps the row's uid/kind/status (the phone's editor renamed the uid on every
  edit — lesson 35). **Screens:** the Invoices page is "Documents" on both (kind pills, status tags, Add
  asks the kind, a challan form hides money, "From Q-…" opens the source, Accept / Convert to … / Cancel
  by `DocActions`, converted/cancelled rows locked with `doc_locked`); Credit note on a return (counter)
  and Debit note on a supplier's goods entry (receipt). Strings: doc_kind_* (6), doc_status_* (4),
  doc_convert_to, doc_converted_from, doc_locked, documents_title, doc_add, doc_pick_kind, doc_accept,
  doc_cancel_confirm, audit_doc_* (3). Tests: Schema40Test, DocumentsTest, BackupCodecDesktopTest,
  InvoiceDesignsTest (quotation/challan proofs), ScreenProofTest (screen-laptop-documents-en/-ur).
- Not built, by decision (the Doc's "what not to build"): FBR/PRA integration, payment gateways,
  WhatsApp Cloud API, restaurant/salon modules, double-entry accounting, recurring invoices.

### The 30 Oct 2026 review (kmp-desktop-16 — the owner: "har angle se review karo, fix karo")

Five reviewers (data, speed, coupling, security, features) and two layout audits (143 XML layouts,
the phone's Compose screens); every point read in the code first. CI only — nothing on a device.

- **Layouts (lesson 58):** the cashbook's drawer line and the counter's total (the owner's phone);
  every shared Compose screen the phone shows at 360 dp (payment/refund chips scroll, three-across
  fields split, the sales report as cards on the phone); 13 XML layouts at 130–150% and in long
  languages (EntryChip and FilterSegment two lines, selection bars without caps). Windows'
  Documents head and tag; printed quotations/challans say DETAILS / No. (`pdf_label_doc_no`).
- **Documents:** a phone challan edit kept its lines' rates (it wrote 0 — critical);
  `updateInvoiceWithItems` gives every line a new uid and refuses a binned document; an advance
  reaches the invoice through the challan (`receivedUpChain`); a void cancels its ticket's invoice;
  a cancelled invoice no longer blocks a new one; delete only from OPEN/ACCEPTED in the DAO
  (`deleteDocument`: reopens the source, `DOC_DELETED`); merge marks the source converted.
- **Schema 41** (`Schema41`, indexes only): transactions (isDeleted, timestamp) and (entryNumber),
  cashbook (isDeleted, timestamp), invoices (isDeleted, kind, invoiceDate). Phone Home/Khata stop
  reading in the back stack; the expiring count is debounced.
- **Security:** the phone deletes only files in `files/bills` (`BillPhoto.delete`); Windows never
  reads a network photo path (`Photos.isNetworkPath`); the PIN strength comment corrected; real
  numbers, an email and the owner's supplier balances replaced with dummies in tests (git history
  keeps them).
- **One rule:** `PartyTotals` (get/give/net) for five hand-written copies.
- **Add product on the phone** (the owner, the same day: the counter found nothing in a new book, and a
  product could be made only by naming it on a bill or an entry): Products has a floating Add product
  (`fabAddProduct`, hidden on a helper's read-only phone) that opens `ProductDetailsDialog` on a blank
  product, the search box's words as its name. `KhataDao.addProduct` checks the name and barcode and
  writes in one transaction (`ProductAdd`: Added / NameTaken / BarcodeTaken); a deleted product of the
  name comes back keeping its id and uid. The form stays open over a missing or taken name. `no_products`
  names the button (nine languages). Windows still has no Add product (its Products page says so).
  Tests: ProductAddTest. CI only.
- **The phone's counter, from the owner's photos (same day):** the customer list scrolls in its own
  box (it stood 260 dp with no scroll, the names below unreachable), recent customers first, 50 shown,
  a search for the rest, a settled account shows no "Rs 0"; the chosen way of paying wears the chips'
  own fill (it wore "I gave"'s red); a line's tax reads "Tax %: 33" (it read "Tax % 33%"); Round off
  is a switch with what it moved (a chip reading "0"). CI only.
- **The phone's price list (same day, the owner's review):** Preview shows the pictures before they go
  (`makeFiles` draws them once; Share in the preview sends the very files shown; pages read back at
  ≥70% of the screen's width, RGB_565); each row says which price is which (`rate_type_cash/credit`, one
  figure when both are the same); the no-price note lists those products (`RateList.unpriced`, the
  count's own rule) and opens one in the product form, names only on a read-only phone; a search box
  from six products (name or company; Select all / Clear all act on what it shows; the picture is not
  narrowed); Preview and Share share the bar by weight, no capitals. Strings: rate_list_unpriced
  (rewritten), rate_list_unpriced_title. RateListTest. CI only.
- **Money forms full screen (same day, the owner's photos of Edit entry and Add bill):** a small card
  floated over the page and its pad scrolled with the form, the last row (0, 00, ., =) cut off below.
  `CalcPad.dock(dialog, content, pad)` after show(): the form and the pad go into one column in the
  form's place (the add-entry layout's own shape; AlertDialogLayout's panels are never touched — it
  gives up its own measuring when a fourth panel is added), the window fills the screen
  (`CalcPad.fullScreen`, page_bg, adjustResize). Edit entry, Add/Edit bill, Money in/out, Close the
  day, Cheque, Plan, Scheme claim, Staff pay and edit; a plan's instalment (the add-entry layout, its
  pad already docked) only `fullScreen`. Not changed: the invoice's options (a bottom sheet) and Zakat
  (a screen of its own). CI only.
- **Left for the owner's decision, with the reason:** a binned khata sale's invoice (binning is
  undone from the bin, cancelling is not); the owner PIN hash in plain backups (needed to restore
  on a new phone, lesson 40) and 120,000 rounds; BLOCK_NEGATIVE_STOCK on khata sales (a change in
  what the switch means); sync_log for a device silent 30 days; two devices converting one document
  between rounds (needs a conflict rule); moving the six phone-only screens out of :shared and
  RecycleBinScreen into :desktop (lesson 58; mechanical, best with a compile at hand).

### Every shop, every country (31 Oct 2026, kmp-desktop-16 — the owner: "agriculture specific nahi honi chahiye")

Two read-only audits (trade bias; the nine languages' countries), then the fixes. CI only.

- **No silent agri shop:** a book with no stored trade is asked for one on Home, after App Lock, before the tour
  (`MainActivity.askTradeIfMissing`; the first-run steps open Home as unlocked, so it is not asked on the way in);
  a helper's phone is not asked. `Trade.DEFAULT` (AGRI) is now reached only by old books' reads. The picker's
  order is `Trade.PICKER` (General, Kiryana, Wholesale first; agri ninth; Other last) — Windows' `Trades.KEYS`
  the same; the enum's order is unchanged.
- **Words every trade sees are neutral:** the counter's and orders' typed line take the trade's item hint
  (`CounterSaleScreen(itemHint)`, `OrdersScreen(itemHint)`, Windows `LocalTrade.itemHint()`); `item_name_hint`
  is "Item name" and the orders button "Add item"; the add-entry units list the trade's first
  (`TradeVocab.unitChoices`); cash flow says "Promised payment" (`cf_kind_promised`) unless the shop has seasons;
  Windows' product type label, plans' empty text, scheme hint and a pharmacy's inspection words follow the
  phone's rules. Invoice note, poster, pack help, bills and batch help have no spray, seed, bori or inspector.
- **Privacy:** the owner's shop name and town were the examples in nine languages (`business_name_hint`,
  `shop_name_hint`, `biz_card_ex_*`, `business_address_hint`): now "Al-Noor Traders", "Main Bazar". Test data
  still names them (not shown to users).
- **Countries:** fifteen added (Iraq, Jordan, Lebanon, Syria, Palestine, Yemen, Morocco, Algeria, Tunisia,
  Libya, Sudan, Mauritania, Nepal, Fiji, Tajikistan) with their currencies in `Currency.CHOICES` (JOD/TND/LYD 3
  decimals; IQD/LBP/SYP/YER none, as IRR) and the week from Wikipedia's "Workweek and weekend"; a blank
  `taxIdName` prints the language's "Tax No.". The profile's IBAN/mobile checks follow the country, not the
  "Rs" sign (lesson 29); their messages carry no Pakistani example; the QR and wallet texts name no
  JazzCash/EasyPaisa (the wallet box's help names the country's own, and follows a new choice). Afghanistan's
  solar months are Hamal…Hut (`ShopCalendar.monthNames(country)`, Wikipedia's Dari column).
- **The registers are every shop's** (the owner, the same day): the stock register and the sales &
  purchase register are on Products (phone) and in the rail (Windows) for all 25 trades. `RegisterStyle`
  (shared: AGRI, MEDICAL, PLAIN, from the trade key) decides only their words: AGRI and MEDICAL print
  "Stock & Compliance Register" with the label columns (MEDICAL's "Generic name"), the label checklist
  and the dealer's and inspector's signatures; PLAIN prints "Stock Register" with no label columns or
  checklist, signed by the owner and "Checked by". The app's own name for the page is "Stock register"
  everywhere (`inspector_title`). `InspectorReport.build/gather(style)` (the desktop copy too —
  gen_desktop_inspector.py imports RegisterStyle), `RegisterPrint(style)`, the phone's RegisterReport reads
  the trade itself. The product form's label fields stay agri/medical only (`TradeFeatures.inspectorReports`).
- **Not done, by decision or size:** lakh grouping (1,00,000) for India/Bangladesh (changes every figure);
  a calling-code box for OTHER (a profile field on both platforms and in the backup); a Tajik (Cyrillic)
  language; "IBAN" stays as printed (the international term); Nepal's Bikram Sambat calendar.

### The 31 Oct 2026 review: every shop, night and large text (kmp-desktop-16)

Five audits (trade words in 9 languages, trade switches, each trade's needs, dark mode, text size); every point
read in the code first. CI only — nothing on a device. Trade words: 25 trades x 4 lists x 9 languages, no gap.

- **Trades:** Windows' customer page showed Rabi/Kharif chips for every trade and country (SeasonBook dates an
  untagged entry itself) — now only with `LocalTrade.seasons`; the phone asked for label details after every
  bill, a question non-agri forms could never answer — only `TradeFeatures.inspectorReports`; Home's sixth daily
  tile is Expiry only where goods go off (`TradeFeatures.expiryDaily`), else Products (Expiry moves to Business,
  nothing hidden; the tour follows); Windows' promise tip and failure title, the scheme hint (seasons, not AGRI),
  the batch help and the products coach say no harvest/inspector/compliance to every shop; the stock register's
  no-expiry card and line warn only for AGRI/MEDICAL; maund and seer are offered only in PK/IN/BD/NP (keys kept);
  a restore's unknown trade key stays unset so Home asks (it became AGRI).
- **Large text:** the Khata totals and the Khata Report totals autosize on one line (`app:autoSizeTextType`,
  match_parent); Home's net balance shrinks to the card (`ui/FitOneLine`) — at 130-150% they broke after "Rs" and
  showed only that; Add Entry's amount row is at least 68 dp, not exactly; the erase-all, spray advice and price
  list controls call `TextFit.relax`.
- **Night:** brand_green (dark both ways) is a fill only; marks, outlines, chart bars and progress use
  brand_green_text / brandGreenText — the Khata filter's segments (1.69:1), the sales chart and 0-30 bucket
  (2.08:1), outline buttons and the editor box's focus edge, step dots and lines, plan progress; dialog buttons'
  words take brand_green_text (`DialogButton`'s textColor, `color/dialog_button_text`; 3.2:1 before — not colorPrimary,
  which fills buttons with white words: check_dark_colours.py refused it); Windows' `FillButton`
  writes dark ink on a light fill (`luminance() > 0.18`; Save on "I got" was white on light green, 1.82:1).
- **Not done:** the entry receipt shared or printed at night is the dark card (render() fills the activity's own
  views; a light copy needs it to bind into a given root); the per-trade features (service items, job cards,
  serials, price tiers — /topics/per-trade-needs-research in the owner's memory); a CI proof of every screen at
  360 dp, 150%/85% text and night.

### Automations (31 Oct 2026, kmp-desktop-16 — the owner: "automation rakh ke behtar tareeqe se manage karein")

Six (the sixth, cheques, added 14 Nov 2026), in :shared (`Automations`), said at the owner's hours on both platforms; they TELL and open the place to act —
none sends a message or writes a row on its own (a background write on two synced devices makes every draft twice;
WhatsApp sending needs the paid Cloud API, decided against). CI only — nothing on a real device.

- **Morning collection** (9:00): Follow-up's own rule (`FollowUpRank.remindToday`, with a phone, less those reminded
  today) as a count and total; the tap opens Follow-up and starts its one-by-one queue (`EXTRA_START_QUEUE`).
- **Cheque reminders** (9:00, 14 Nov 2026): the pending cheques due today or earlier, counted apart by direction
  (to take to the bank / to pay, each with its sum) with how many are past their day and up to three names
  (`ChequesDue`, shared: `endOfToday`, `isDue`, `isLate`, `summarise`). The tap opens Cheques
  (`ChequesActivity.EXTRA_FROM_NOTICE`, which also keeps the first-open sheet from covering it; Windows opens the
  Cheques page). It writes no row: clearing or bouncing a cheque stays the owner's tap. **One rule for the bell, the
  daily count and the notice** — `LedgerAlerts` reads `ChequesDue` too, so the three can never disagree on what is due
  (the end of today is found through the calendar, not "+24 h": a day when the clocks move is 23 or 25 hours).
- **Low stock orders** (10:00): `Automations.reorder` — `Valuation.low`, less what an order not yet received carries;
  quantity = max(30 days' sales of that name and unit, twice the low level) less the shelf, at least 1; supplier from
  the newest bill that carried it. "Order the low stock" on both platforms uses it and `firstOrder` (one supplier per
  draft; the rest stay low for the next tap). The tap opens a ready draft (`OrdersScreen(startLow)`, `OrdersPane`).
- **Expiry action** (10:00): the soonest batch by name, what is left and its day (`Fefo.expiring`); opens Expiry.
- **Monthly report** (the 1st, 9:00): last month's gave/got (`lastMonth`, inclusive end); opens the Khata Report on
  that window (`LedgerReportActivity.EXTRA_FROM/TO`, `ReportPane(startWindow)`).
- **Closing summary** (21:00): today's sales, payments and the drawer by the books; opens Close the day
  (`CashbookActivity.EXTRA_CLOSE_DAY`; Windows opens the Cashbook).
- `Automations.due`: on, the hour reached, once a day (the month's once a month) — late, never twice; `noticesDue`
  marks a quiet one said too. Settings per device: the phone's `AndroidAutomationSettings` (prefs "automations",
  More → Automations, `AutomationsDialog`), Windows' `DesktopAutomationSettings` (app.properties, More → Automations).
- Phone: `AutomationWorker`, hourly periodic work, its own channel; a helper's read-only phone says nothing; the tap
  goes through the gate (`MainActivity.EXTRA_OPEN_ARGS` carries the screen's extras through Gate and Lock). Windows:
  Book's loop every 5 minutes while the book is open, as tray notifications; a click on the tray brings the window
  forward on the page (`Reminders.show(open)`). Only the open business's book.
- **No notice twice (14 Nov 2026):** what an automation says in detail the daily sweeps leave out — the phone's
  `ReminderWorker` and Windows' `Reminders.daily` — through one mapping, `Automations.coveredBy(LedgerAlerts.Kind)`
  (CHEQUE → cheques, EXPIRING → expiry) and `leftToAutomations(alerts, settings)`; the sweep keeps its own notice
  when the automation is switched off. A notice an older build already left on the phone is cancelled
  (`cancelIfNone`). Only the open book is covered by automations; the "every other shop" notices are unchanged.
  Notification ids are `6001 + ordinal` at run time only (a said-mark and a switch are stored by `Kind.key`, so
  adding a kind moves no stored data).
- Strings (nine languages): auto_title, auto_help, auto_*_name/_title, auto_collect_body, auto_reorder_body,
  auto_expiry_more (plurals), auto_dayend_body/_uncounted, auto_month_body, auto_expiry_body, auto_at_time,
  auto_pick_hour; auto_cheques_name/_title/_desc and plurals auto_cheques_in_body/_out_body/_late (**Sindhi and
  Bengali wording is for a native read**). Tests: AutomationsClockTest (shared), AutomationsBookTest (desktop),
  ChequesDueTest (shared; run here with Gradle's own compiler — lesson 93).

### First-open sheets and the saved card (1 Nov 2026, kmp-desktop-16 — the owner: "professionally check karo, implement karo")

Phone only. CI only — nothing on a real device.

- **The saved card** (`ui/SavedCard`, `view_saved_card.xml`, the owner's mockup "A"): after an entry is saved on a
  customer's screen, one card above I gave / I got — the gold-ringed tick drawing itself (`avd_save_check`; a plain
  tick with animations off), "Saved", the line "I Gave · Rs 600 · RK-000006", Undo and, for a customer with a number
  and the share setting on, Send on WhatsApp. It replaces the green disc in the middle of the screen
  (`Motion.savedTick` and `view_save_tick.xml` are gone) and the separate "send this?" bar (`offerEntryShare`).
  Undo bins the entry (the delete path: `softDeleteEntry` + ENTRY_DELETED, AccessUi's PIN where deleting asks one) and
  puts the promised day back; the bin's own Undo bar follows. A paid-now sale's card keeps its old Undo (only the cash
  "I got"). The entry wears "New" (`bg_entry_new`, `tvNewTag`, `EntryAdapter.markNew`) for 4.5 s and is scrolled to.
  Entry edit's signature and Staff's payment say "Saved" on the same card, without actions. Above 120% text the
  actions go under the words (`TextFit.stackWhenLarge`). No balance "+Rs" chip: on a supplier the balance falls when
  "I gave" is written, and a "+" beside it read wrong.
- **First-open sheets** (`ui/FeatureIntro`, `sheet_feature_intro.xml`, `item_intro_step.xml`): three numbered pictures
  (the app's own tile drawings; two-tone tiles untinted, glyphs in brand_green_text), the feature's name, one line on
  what it does for the shop, Got it. Eleven: Counter sale, Documents, Cashbook, Cheques, Customer QR (before the card
  opens), Staff, Plans, Follow-up, Backup, Purchase orders, Expiry. Once per feature per phone (prefs
  "feature_intro"); a rotation while open shows it again; not when a notification opened the screen to act
  (EXTRA_CLOSE_DAY, EXTRA_START_QUEUE, EXTRA_START_LOW, and since 14 Nov EXTRA_FROM_NOTICE on Cheques). Help → Feature guides lists them (ChoiceSheet). Left out on
  purpose: screens that explain themselves or have the Home tour (Khata, Products, Calculator, Zakat, Price list,
  cards, posters, reports, bin, Automations whose dialog has its own help). **A test that photographs screens calls
  `FeatureIntro.markAllSeen`** (ScreenProofPhoneTest, StoreScreenshotsTest); EveryScreenOpensTest keeps them on, so
  every sheet is opened and rotated there. Proofs: 29-intro-cheques, 30-saved-card.

### The customer statement, redesigned (2 Nov 2026, kmp-desktop-16 — the owner's review: "professional karke implement karo")

Phone only (`data/PdfExport.buildStatement`); Windows' StatementPrint is its own code and unchanged. CI only.

- The band: the shop's name, its address and phone (`BusinessProfile`), a gold rule; on the far side "ACCOUNT
  STATEMENT" and "Made on <day>" (the corner had repeated the period). "Statement for": the customer, phone and the
  photo when that setting is on; the period and entry count (and page n of m) on the right — said once.
- Four boxes: Opening balance, Total taken, Total paid, Still to pay (green, the figure the customer looks for;
  You will receive / Settled when it runs the other way). The columns are "Taken" / "Paid" for a customer — the
  rows are dealings, not what is owed, and "You Owe (-)" / "You Paid (+)" read against an unsigned balance; a
  supplier's stay "Paid to you" / "You supplied". Heads on a green bar, every other row washed, a dash in the empty
  column. `pdf_stmt_you_owe`/`_you_paid` stay: Windows and ReceiptBalance use them.
- Under what is owed: "Please pay by <day>" when a promised day (`payBy`, Party.harvestPromise) is today or later;
  a How to pay box (bank, IBAN, wallet from the profile, the newest sale's number to quote) on a customer's
  statement that owes; "call us on <shop phone>" if anything does not match. The QR and signature stay as they were,
  and the foot line with the DOWNLOAD link stays (the app's publicity, the owner).
- Strings (nine languages): pdf_stmt_doc_title, _made_on, _for, _period_label, _taken, _paid, _total_taken,
  _total_paid, _still_to_pay, _settled_short, _pay_by, _how_to_pay, _bank, _wallet, _mention_ref, _query.
  Proof: 31-statement (ScreenProofPhoneTest, drawn with the app's context, so in English in every look).
- **The second pass, the same day (the owner's photo of a real statement beside the mockup):** How to pay, the shop's
  address/phone and the call-us line print only when the Business Profile holds them, and his was empty — so the
  sheet still never prints a placeholder, but the ready dialog says what is missing (`PdfExport.gapsOf`,
  `PdfShare.presentStatement`: the way to pay only on a customer's statement that owes; nothing on a helper's
  phone) and "Add details" takes Close's place, opening the profile at the payment or phone box. The bar says
  "Amount you still have to pay" on a customer's statement (`pdf_stmt_amount_still_to_pay`), the first column
  "Date & details" (`pdf_stmt_date_details`), the father's name and village sit under the customer's name
  (`PdfExport.identityOf`, the customer page's own line), and every page says "<shop> · Page n of m" above the
  foot (`endPage`; the count line no longer carries it). "Total taken" stays (the mockup's "Goods taken" is wrong
  for cash lent). The closing bar, QR and signature break a page earlier (190/210/180 from the foot): on a full
  page the call-us line, the QR and the signature's name ran into the foot. The proof fills a made-up profile
  for the drawing and puts it back; its first picture showed the IBAN cut to "PK00TEST000…", so the IBAN has its own
  line, account and wallet numbers shrink instead of being cut, and the How to pay box grows to its lines. Strings: pdf_stmt_amount_still_to_pay, _date_details, _gap_title, _gap_pay,
  _gap_phone, _gap_address, _gap_fix.

### Products & stock: the list gets the screen (2 Nov 2026, kmp-desktop-16 — the owner's photos at 150% text)

Phone only. The two register cards, the tie button and Add product stood fixed under the list, leaving room
for one product with the button over it. Now (`activity_products.xml`) the band with the search stays, and the
figures, the registers (one card, two rows: `btnInspectorReport`, `btnRegisterReport` are the rows) and the note
with its tie button inside it (`btnLinkGoods`, a text button under "use the button below") sit in an
AppBarLayout over the list (`scroll|enterAlways`): scrolled away as the list goes up, back as it comes down.
Add product is in the CoordinatorLayout's corner and shrinks to its "+" while the list scrolls down
(`ProductsActivity`, `shrink()`/`extend()`); the list keeps 88 dp under its last row. Nothing removed, no
strings. CI only. The first push left the band at `0dp` wide and the screen blank (lesson 63).

### Close the day: the first count and the figures as a table (2 Nov 2026, kmp-desktop-16 — the owner's screenshot from the 21:00 automation)

- **The rule (both platforms, Home/Cashbook on Windows and the automation too):** a drawer never counted ran from
  the book's first entry (`from = 0`), so the first close added every cash receipt ever written ("Khata cash
  received Rs 1,652") against a blank "at the last count" box. Now `DayCloseMath.drawerByTheBooks` starts a
  never-counted drawer at today's working day (`firstCountFrom`: the start of `businessDayOf(now)`, minus 1 ms for
  the DAO's `from < t`), and `DrawerFigures.from` says where it started. DrawerByTheBooksTest holds it (three-day-old
  cash left out). After the first count nothing changes: the stretch runs from the last count's moment.
- **The phone's dialog** (`dialog_day_close.xml`, `CashbookActivity.showDayClose`): a line on top says the stretch
  ("Since the last count, <day and time>" / "First count: today's cash, from the start of the day"); the first box
  reads "Cash in the drawer when the day started" when there was no count; the five sums are rows
  (`breakdownRows`: each line of `dayclose_breakdown` split at its own %n$s, words at the start, the figure at the
  end, the total bold under a rule — any language's order reads right); the difference shows only once a count is
  typed, green when it matches, red short, amber over; the pad starts in "Cash counted now" when the opening is the
  last count's figure. Windows' dialog has the same top line and first-box words. Strings (nine languages):
  dayclose_opening_first, dayclose_since_last, dayclose_since_first. CI only.

### The Payment Radar (2 Nov 2026, kmp-desktop-16 — the owner: "a blockbuster, not a generic automation; worldwide, every business")

How each customer usually pays, worked out on the device from the shop's own khata — no server, no AI model, no
network, no cost — said with its reasons. Both platforms; CI only.

- **The rule** (`PaymentRadar`, shared; PaymentRadarTest): each "I gave" is a lot, each "I got" pays the oldest
  lots first (FIFO, money paid ahead taken by the next credit); a lot cleared within the hour is a paid-now sale,
  not credit. A customer's pace is the median days of his last 12 repaid lots (from 3), judged against **this
  shop's own** median over every customer (`shopTypicalDays`, from 8 lots; else 30 days; never under 7) — a
  grocer's week and a wholesaler's two months both read right. Light: GREEN at or under 1.5× the norm, AMBER
  over 1.5×, RED over 2.5×; an amount unpaid over max(2× norm, 30 days) is at least AMBER, over max(4×, 90) RED;
  a promised day passed with money owed at least AMBER; NONE (nothing shown) with too little history. The next
  payment: a day of the month he keeps to (three of four of his last six payments within two days of one day,
  over three months; the month's end and start are one habit), else his usual gap from his last payment.
  `KhataDao.radarRows` (read only, four columns) feeds the shop's norm, cached ten minutes per book.
- **Completed the same night (the owner: "jo reh gaya complete karo"):**
  - *One rhythm with Follow-up:* the gap-based next payment and "behind" are `PaymentHabit`'s own (a customer
    Follow-up calls late is at least AMBER); rows are `LedgerPoint` (the old `RadarRow` is gone).
  - *Promise history, no schema change:* every new promised day goes through `KhataDao.promiseDay` (phone's
    saveHarvestPromise, Windows' DueDialog and entry save, the counter's ticket) and is also an audit row
    (`AuditAction.PROMISE_SET`, refId the party, detail the day's millis; "Promised day set" in who did what);
    `promiseLog` reads them, `PromiseLog.of` turns them into promises; kept = money in by two days after the day,
    a promise replaced before its day passed is "moved", not broken. Two broken and more broken than kept is
    AMBER, three broken and none kept RED. Per device, as the audit log is.
  - *The morning list:* `PaymentRadar.likelyNow` (owing, inside his usual paying days) — `FollowUpRank.order`
    puts them after promises come due and `remindToday` includes them; Follow-up rows say "Usually pays around
    now" (both platforms); the 09:00 notice adds "Usually pay around now: N" (`Automations.collect(radar)`,
    `noticesDue(radar)` from each device's switch).
  - *Which tone works:* `ReminderLadder.State.worked` (a fifth stored field; four-field states read as before):
    a payment after a reminder, within the chase's 60 days, teaches that step; a new chase starts at it, and the
    Radar's reasons say "Reminder that worked last: Plain". ReminderLadderTest and ReminderStoreTest follow.
- **Phone** (`ui/RadarUi`): a chip under the customer's name (`tvRadar`: the dot in the ledger's got/gold/gave
  text colours on the season chip's gold, and "Likely 8 Nov – 12 Nov", else the feature's name), never the
  judgement on the face — the customer may be looking across the counter; a tap opens the reasons and Turn off.
  On a new "I gave" the form's band shows the dot and the name only (`tvEntryRadar`). More → Payment Radar is the
  switch (prefs "payment_radar", on by default, per phone). A helper's read-only phone shows none of it. The
  first chip opens its FeatureIntro sheet (`Topic.RADAR`).
- **Windows** (`Radar.kt`): `RadarChip` in the account's chip row, `RadarDialog` with the reasons and Turn off,
  More → Payment Radar (`RadarSettingsDialog`, app.properties `radar_on`, `RadarDesk.attach`).
- Strings (nine languages): radar_title, _on_time, _late, _very_late, _new, _typical, _shop_typical, _oldest,
  _pay_day, _next, _next_short, _promise_passed, _private, _switch_help, _turn_on, _turn_off, intro_radar_body,
  _s1-_s3; plurals radar_days.

### The 3 Nov 2026 audit (kmp-desktop-16 — the owner: "data safety sab se pehle, facts aur figures pehle")

Eight reviewers (data, money, alignment, notifications, stability, release, tests, screens) and the owner's brief;
every point read in the code first; the report is the Claude Doc "Roshan Khata — Poora Audit (Nov 2026)". 3
critical, 48 medium, 52 low. CI only — nothing on a real device; docs/LESSONS.md carries what it taught.

- **Critical (27688b8):** a backup taken after one half of a cash sale was purged could not be restored (the other
  half pointed at nothing): the parser drops dangling `pairedEntryId`s and every purge clears them
  (`clearDanglingPairs`). A paid-now sale of unpriced goods wrote no payment (`RateType.forEntry`, one rule on both,
  `insertEntryWithItemsPaidNow` in one transaction). App Lock shut out every PIN-only Android 7-10 phone
  (`noHistory` lost the device-credential answer; the lock re-asks on return, turning it on needs one success).
- **Medium (6a26212, 459511e):** money compared through `Money` with an epsilon per currency (`LineMath.scale()` =
  `Currency.decimals()`), no E-notation, the statement's period-end balance, an invoice's balance due with its minus;
  writes made one transaction or audited (`restorePartyWithEntries`, `insertCashEntryAudited`, `deleteEntryAudited`);
  returns by `ReturnMath.totalFor`; the drawer counts bills and staff paid in cash (`DrawerFigures.otherOut`, the
  breakdown's 6th line); notices private on the lock screen, timed out, per shop, a notifications-off warning; the
  Radar nets a cash sale's halves and leaves Qarz-e-Hasna out; CSV import reads any currency sign and Dr/Cr and
  counts unreadable balances; the add-entry pad is 40% of the screen (`CalcPad.fitHeight`, 278-330 dp) with a fade
  at the form's foot; decimal boxes take the language's mark and every keyboard's digits (`DecimalBoxes`, run by
  `TextFit.relax` and `FormBox`; `Digits.parse` reads Indonesian "2,5" and "4.000" as the pad does); an edit of one
  half of a cash sale asks about the other (`pairToFollow`, `setPairAmount`) and the bin brings a binned other half
  back with it (`restoreEntryWithPair`, `binnedPairOf`, said first on the phone).
- **Low:** daily-copy restore renames without a gap; the newest day close is never a future one; a bill's entry on
  the bill's day; merges audited (`PARTY_MERGED`); the bell's cash-flow gap counts promises; workers `UPDATE`; a
  deleted bill's own entry is out of the bin (`observeDeletedEntries`, `restoreEntry`); the counter receipt keeps the
  round-off's minus and the balance's side (`ReceiptBalance.text`); the Radar only for REPORTS (owner, manager);
  names sort past a leading bracket or emoji (`NameOrder.key`); Windows' bell counts and lists the late payers as Home
  does; crash records and errors.log clean every message (`LogText`, shared; the phone's `SyncLog.clean` calls it);
  the stock register's date and quantity wrap; `scripts/check_16kb.py` in build.yml.
- **Left, with the reason (the report has each):** M02 Drive auto-backup stays opt-in (offered on connecting;
  `allowBackup=false` on purpose); M39 proof looks on Android 15, 200% text and Windows dark dialogs; M47 the Downloads
  backup's PIN hashes (the owner's decision: a password backup); M48 Play's Data safety form must declare what ML Kit
  sends (the owner, in Play Console) and the listing's "never sent anywhere" line; L36 the checkbox/switch colour
  (3.18:1, a theme-wide look change); L38 Home's pill and slide at 150%; L15 status-guarded writes for invoice design,
  party dialog, order status and cheque; L16 the stock transfer's two books; L20 FCM priority (a Worker deploy);
  L21, L35, L39, L41, L43, L44, L46-L49, L52 as the report says.

### The speed work (3 Nov 2026, kmp-desktop-16 — the owner: "data bohat zyada ho jaye to quick response, koi data loss na ho")

Measured first, then fixed only what the numbers showed; no stored data and no backup format changed. CI only —
not on a real phone or the owner's laptop.

- **The measurement (both platforms, one list):** `BigBookSeed` (shared; the phone's `BigBook` calls it) writes a
  wholesaler's book — 10,000 customers × 30 lines (one of 5,000), 300 products, goods on a third of the sales, two
  bills per supplier with batches, 20,000 cashbook rows, 20,000 walk-in tickets — **by the clock, as a shop writes
  it**, each customer's run ending by now; every seeded row found again by its mark, so `clear` takes it all out;
  refused for a book that syncs. `BigBookProbe` (shared) times every heavy read the screens make (Khata, customer,
  Home, bell, Follow-up, Radar, reports, stock and its six sums, counter, the reads after a save). Windows:
  `BigBookDesktopPerfTest` in a temporary folder, then the whole book backed up, restored into a second book and
  compared row by row (`LiveSync.fingerprint`); numbers to build/perf, one annotation in desktop.yml; test heap 1 GB
  (a 4 GB laptop's). Phone: `BigBookPerfTest.everyHeavyReadIsTimed` and `aSavedEntryReachesTheCustomerScreen`.
- **Schema 42** (`Schema42`, both migrations, Schema42Test, `SchemaRewind.undo42`): transactions (partyId,
  isDeleted, timestamp, isGiven, amount, pairedEntryId, isQarzeHasna) replaces (partyId, isDeleted, timestamp):
  every per-party sum is read off the index. Live sync needs both devices at 42.
- **Big answers a slice at a time** (`LedgerLines`: `ledgerPointsOf`, `liveCustomerIds`, `agingMovesOf`, 400
  ids a read; `KhataSales.rowsBetween`, a fortnight a read): Android hands an answer over 2 MB at a time and runs the
  query again from its first row for each 2 MB — 275,000 owing lines took 10.8 s on the emulator against 0.67 s on
  the computer. `observeOwingLedgerPoints`, `radarRows` and `agingMoves` are gone; LedgerLinesTest holds each slice
  read to the old single query as written.
- The day's safety copy starts 4 s after the Khata list's first rows (`KhataActivity.startDailyCopy`, AppScope): it holds
  the book's one write connection while the file is copied, and Room's first read of the list waited for it (first row
  3.8 s instead of 1.9 s on the emulator's big book, the day's first open).
  The search keys (`NameSearch.Key`, one per name) are folded after the first rows are drawn, not before.
- Stock's khata sums read the goods lines first (CROSS JOIN, `+ei.productId`); Windows Follow-up works out habits
  and order on Dispatchers.Default (the phone already did).
- **Windows runner, before → after:** every party's balance 834 → 197 ms; owing lines 666 → 82; bell 1,214 → 517;
  Dues by age 1,074 → 411; stock 289 → 186; the reads after a save 2,989 → 928; restore heap 327 → 215 MB; the
  restored big book the same row by row. (The "before" seed had 70,000 lines at this moment, so day and month
  windows are not compared.)
- **Phone (CI emulator), before:** owing lines 10.8 s, Radar pace 4.8 s, Dues by age 7.3 s, a year's sales report
  8.8 s, the reads after a save 13.8 s, the Khata list's first row 2.3 s (its 2 s budget failed). After: the
  on-device run's "Big book timings" annotation.
- **Left, with the reason:** reading a 197 MB backup holds it in memory — 141 of the emulator's 192 MB before the
  fixes; a streamed restore is the real fix (it touches the restore core, a task of its own); the Khata Report's
  "All" lists every entry of the book; the bell is worked out again on every page switch on Windows (background).
- The purchase order form (the owner's photo, same day): the supplier list has its heading and scrolls, and Save
  says why it waits (`po_pick_supplier`, `po_no_suppliers`), phone and Windows.

### The animations (3 Nov 2026, kmp-desktop-16 — the owner: "professional animation, mockup pehle", then "implement all animations carefully")

Nine moments, from the owner's approved mockups (the animations design canvas), on the phone and,
where the moment exists, on Windows. Rules kept everywhere: each is feedback for something that really happened
(a tick never comes before its work; dots move only when changes moved); Material's own curves and lengths
(`MotionKit` on both: emphasized decelerate 0.05,0.7,0.1,1; standard 0.2,0,0,1; 50–600 ms); nothing bounces; with the
phone's animations off (`Motion.enabled`) the end state is drawn at once; figures never count up. CI only — nothing
was seen on a real phone or the laptop.

- **Follow-up's Message** (`SendPill`, `Motion.paperPlane`, `PlaneFlight` in MotionShapes, the faceted
  `ic_paper_plane_gold`): the plane crouches, is thrown out of the pill and fades (110/280/150 ms); the pill reads
  "Opened today" with a drawn check (`avd_pill_check`) only once WhatsApp or WhatsApp Business opened
  (`Reminder.sendViaWhatsApp`'s `opened` callback; never a browser — see the review below); the row glides to the foot after the
  owner comes back (`moveDuration` 320, payload `MARKS`), not under the flying plane; `Motion.settleFlights` in
  BaseActivity.onResume ends a flight left behind.
- **Counter sale saved** (`SaleSavedSheet`, `sheet_sale_saved`; Windows `SavedSaleNote` with `DrawnCheck`): the gold
  ringed tick draws itself, the number and receipt rise, the change to hand back arrives last on its gold chip.
- **Back up now** (`BackupButtonMotion`, `ProgressRing`; Windows `BackupChip(progress, done)`, `BackupRing`): the
  ring fills with the real share written (`BackupCodec.exportTo(progress)` over `KhataDao.backupStreamedRows`),
  "Creating backup… 42%", then a disc and check; taps are not taken meanwhile (not disabled, lesson 10).
- **Restore** (`ui/RestoreSteps`, `StepMark`, `dialog_restore_steps`; Windows `RestoreRun`/`RestoreStepsDialog`):
  the steps in their real order — backup checked (before the question), this book kept in Daily copies, replaced,
  and photos (Drive) or live sync joined (a phone taking a shop's book, `LiveReceive.take(step)`; a Windows pairing)
  — each ticked when its call returns; a failure crosses its own step and says what it means (`restore_not_done`;
  `restore_join_failed` when the book was replaced but the join failed); the end says the bin and photo notes and
  "Open the book" (goHome). The several-shops Drive restore ticks one row per shop. `BackupCodec.ParsedBackup`
  carries `exportedAt` ("Backup of …"). `drive_restored_these` went (the ticks say it).
- **Cheques** (`ChequeAdapter.hold/stamp/releaseNow`, item_cheque's `chequeStamp`; Windows `ChequesPane.stamped`,
  `ChequeStamp`): the write happens at once; the list is held while CLEARED / BOUNCED / CANCELLED lands on the row
  (180 ms from 1.5×, an echo of its edge, the status word turns), then the row moves on (phone: DiffUtil with stable
  ids glides it below the pending ones; Windows: `animateItem` fades it out of its tab). Nothing written (another
  device settled it): released at once, no stamp.
- **Close the day** (`ResultMark`, `dayCloseResult`; Windows `DrawerResult`): matches / short / more than the books
  on its own wash with a drawn check, minus or plus — redrawn only when the answer changes kind, not per digit.
- **Documents** (`data/DocChain` shared + DocChainTest; phone `DocConvertedSheet`, `DocChainMarks`; Windows
  `DocChainStrip` on the open document): the real chain by `sourceDocId` (a sales order written fresh starts at
  itself), then the steps still to come; a convert plays the line, the old step's check and the new step's arrival.
  On the phone the sheet's Preview opens the PDF the convert used to open at once.
- **Live sync** (`LiveRunner.carried` / `LiveDesk.traffic` — `LiveCloud.Result.Done.carried`/`wrote`, the WiFi
  parcel's own `c` count; phone `LiveTrafficView` on the Backup card, Windows `LiveRoads` in the window): two roads,
  the one in use green; three gold dots only when a round carried changes, out or in; no road answering — dashes,
  a red cross on the cloud and "N changes waiting to go" (`live_changes_waiting`, `LiveSync.State.waiting`).
- **Statement PDF** (`PdfMaking`, `PageStack`, `dialog_pdf_making`; `PdfExport.buildStatement(onPage)`): nothing for
  a statement made within 0.4 s; else "Preparing statement…" with a page joining the stack as each is really
  finished ("Page 2 of 5"), a check, then the usual ready dialog. Windows' statements already preview page by page.
- Strings (nine languages): restore_backup_of, restore_step_checked/_kept/_kept_why/_replaced/_photos/_joined,
  restore_keep_open, restore_open_book, restore_not_done, restore_join_failed; plural live_changes_waiting.
- **The review (the same day, two reviewers, every point read in the code first; 0 critical, 3 medium, 13 low and 2
  smaller; no data path writes differently):** a restore that replaced the book and then failed to join live sync says
  "Restored" (both platforms; Windows reads the new book — shop name, pages); the phone's "taken" flow likewise when
  only the rounds' restart failed. A reminder counts only when WhatsApp itself opened: wa.me with
  `FLAG_ACTIVITY_REQUIRE_NON_BROWSER` on Android 11+, the one WhatsApp by package before it, then `whatsapp://send`
  (a browser took the link on a phone without WhatsApp and it counted); with both WhatsApps a chooser the owner
  closes still counts (Android does not tell). The four new dialogs go with their screen and let it go when closed
  (`ui/DialogLife`; a counter kept one sale sheet per sale). Also: Windows' convert chain plays when the new document
  arrives and only once (`justMade` cleared by the owner's click, then after 600 ms), a converted document's chain
  shows the step made from it (`KhataDao.newestMadeFrom`) and a cancelled one no step after it, the counter's change
  note survives an item scanned while the sale was written, one backup at a time from every button, the WiFi "in"
  dots only when rows were written (`LiveSync.changes`), every relay's counts summed, an `Error` mid-restore still
  ends the steps; on the phone: "Opened today" keeps only today's, the live card reads once per newest status and
  shows "changes waiting" when no road carries (as Windows), the restore heading stays above the scrolling steps,
  dismiss at once on the screen's end, the wash change stops before a first show, the chain's numbers fit on
  Android 7-8 (AppCompatTextView), the statement's pages mirror in RTL. The proofs call the screens' own builders
  (`RestoreSteps.counts`, `DocConvertedSheet.line`, `restoreCounts`). DocChainTest +2.

### The competitor study, built (3–4 Nov 2026, kmp-desktop-16 — the owner: "jo jo cheezein aapko sahi lagti hain professionally unko implement kar do")

The study of other ledger and counter apps (the Claude Doc "Roshan Khata — Competitors se kya seekhein", rev 14), every
point read in the code first: what the app already had was not built again (a customer's lifetime figure is ⋮ → Report
on "All"; sales by way of paying is the sales report's own view). CI only — nothing on a real device.

- **Price check** (`ProductFind`, shared): a product by name, second name, its barcode whole or 4+ of its digits, or its
  note — the product's note is now its place on the shelf (`product_note_label`, both platforms). The phone's Products
  scans (`btnProductScan`) and shows a price sheet (`PriceCheckSheet`: cash and credit price, stock, place, Who bought,
  Edit); a code no product has offers Add product with it.
- **Return slip** (`ReturnReceiptText`, shared): a return prints on the receipt printer on both platforms, a cash refund
  opening the drawer. The Windows sale receipt's round-off keeps its minus and its balance its side (they did not).
- **WhatsApp after a convert** (phone): the converted document's sheet has Send (`DocConvertedSheet(onSend)`).
- **The phone's sales report to Excel** (EXPORT, audited; `SalesReportScreen(onRows)`).
- **Day book** (`DayBook`, shared `DayBookScreen`, phone `DayBookActivity` in place of the Z dialog; Windows' day report
  lists the same rows and prints them): the day report's figures over every money movement of the day in time order —
  khata entries, cashbook rows, bills paid in cash on delivery, staff paid (`staffPaymentsBetween`) — any day stepped back to.
- **Void and correct** (`CounterDraft.reRing`): a voided ticket's lines come back on an empty counter as a new ticket (no
  held id, no payments); never onto a ticket being rung up.
- **Customers who stopped coming** (`Lapsed`, `KhataDao.buyingHabits`): 3+ buying days, gone past twice the usual gap
  and at least 30 days, not over two years; biggest buyers first; Sale Insights on both (phone `LapsedActivity`).
- **Exchange** (`CounterDraft.startExchange`): after a return, the empty counter for the same customer; a cash refund
  stays as the new ticket's first cash payment, its reference the return's number. Two documents still.
- **WhatsApp order paste** (`OrderPaste`): a copied order message opens a new sales order, a line per item (the shop's
  product and price where the words name one, the customer's words where none does; digits in any script, count words,
  the app's unit words; greetings left out). Nothing is saved until Save.
- **Schema 43, backup 18** (`Schema43`): `parties.note` — the owner's private note (`PartyNote`: 500 characters, kept whole
  by a restore, joined on a merge; never on a statement, a reminder, a receipt or the customer's card; the customer's page
  shows only a chip, its words on a tap, as the Radar's) — and `cashbook.photoPath`, `cheques.photoPath`: a receipt's and
  a cheque's picture by a bill photo's rules (the bills folder; `SyncSchema` local, so a picture set writes nothing to
  the sync's log; the Drive image archive packs and re-points them; a picture goes once no row of any shop points at it,
  `BillPhoto`/`Photos.purgingOrphans`; a helper's copy carries no cheque picture — the payer's account and signature).
  A new money row's or cheque's form takes the picture (phone `BillScanFlow`: scanner, camera, gallery; Windows
  `FormPhoto`, copied in only when the row is written); a written row changes it from its menu (EDIT_BOOK). Live sync
  needs both devices at 43.
- **Store listing** (store/listing): the privacy line in seven languages; English and Urdu rewritten for the next upload
  (Data safety must declare ML Kit and FCM's "Device or other IDs").
- Not built: Pashto (no checker to verify the words).
- Strings (nine languages): product_note_*, pos_void_correct/_corrected/_till_busy, lapsed_*, pos_exchange_*,
  order_paste_*, party_note_label/_help, attach_photo, photo_attached, view_photo, cheque_photo, cash_photo,
  photo_missing. Tests: ProductFindTest, ReturnReceiptTextTest, DayBookTest, VoidCorrectTest, LapsedTest,
  OrderPasteTest, PartyNoteTest, NoteAndPhotosTest, Schema43Test, BinPhotosTest; proofs 36-price-check, 37-day-book,
  38-lapsed (03-customer, 11-cashbook and 12-cheques now show the note's chip and the cameras).

### Finding the invoice (4 Nov 2026, kmp-desktop-16 — the owner: "invoice banane wala koi option nazar nahi aa raha")

Phone only; Windows unchanged. The owner, looking at his own Home, could not
find where to make an invoice: the 29 Oct merge had put it under a tile named
"Documents", and Counter sale wore the same `ic_tile_invoice`, so the two read
as one feature. The tile is now labelled `coach_title_invoice` ("Invoice",
already in all nine languages); Counter sale has its own `ic_tile_counter`
(a cash register, fi_green, in FeatureIntro's TWO_TONE set). On the Documents
screen the big button (`fabAddInvoice`, `add_invoice`) opens an invoice
straight away; a smaller outlined one stacked above it (`fabOtherDocs`,
`doc_add_other`) asks for the other four and keeps "Paste order". Stacked, not
side by side (lesson 58). `fabOtherDocs` is in ViewerMode's WRITE_BUTTONS:
**a new button that writes goes into that list the same commit**, or a
helper's read-only copy is offered a way to make documents.

### The owner's phone round, the seal, payment voice, heir access (4–5 Nov 2026, kmp-desktop-16)

Phone only for the three features (logic in :shared, no Windows UI yet). CI green at 5faccf3 (484 on-device tests);
nothing tried on a real phone, a real TSA, a real wallet notification or the deployed relays.

- **Nine fixes from the owner's photos:** Add Bill keeps what was typed (Back/Cancel/outside ask first;
  `guardTyped`) — the same flaw is still in Cashbook, Close the day, Plans, Cheques, Staff, Schemes and Edit
  entry; a supplier bill says how it was paid (On credit default / Cash / Bank-wallet chips; only cash bills count
  in the drawer; the list says "Paid · Cash" or "You owe Rs X"; old cash bills offer "put on credit"); Close the
  day and the Z report keep the drawer's minus; the promised day shows only while the customer owes; the Saved
  card pads the list; the receipt names shop and customer ("<Shop> gave <Customer>", "Credit slip", the balance by
  name, `ReceiptBalance`); RowToScreen.settle re-lays the list; Backup's intro comes before any Google prompt; the
  goods help says "Optional". The Khata list's default order is most recent activity (a customer whose entries
  are all deleted drops among the rest by name — by design).
- **Kitab ki Muhar (schema 44, backup 19, `BookSeals`, `SealMath`, `Rfc3161`):** `book_seals`, no uid, not
  synced, carried by backups (helper copy too). Once a day from KhataActivity.startDailyCopy, when the book's
  switch is on: leaves = SHA-256 of each new entry's canonical text (unit via `UnitWords.canonical`, amount
  %.3f), chained digest with the AuditChain head, stamped by FreeTSA, Sectigo and DigiCert (RFC 3161, DER by
  hand, no BouncyCastle; cleartext allowed only for the two http TSAs in network_security_config.xml; LiveControl
  `{"seal":false}` stops requests). The app checks a token's form, imprint and nonce and, since 7 Nov, its signature
  by the token's own certificate (no CA chain: see the security round below) — the proof file (entry detail → Seal
  proof) carries the openssl steps. **The leaf format is frozen once shipped**: a
  change means a new leaf version prefix ("e2|").
- **Paisa aaya ki awaaz (`PaymentNotice`, `PaymentListenerService`, `PaymentVoice`):** a NotificationListenerService
  (exported=false, as the class doc's own example) reads only the wallet/bank apps the owner ticks; other apps give
  only their name; the default SMS app, Messages and dialers are never read (Play's SMS/Call Log rule); OTP/PIN
  texts and outgoing words are ignored. Speaks with an Urdu voice when the phone has one, else a chime; "Add to
  khata" opens the existing I-got form prefilled (amount, wallet method, TID), through Gate with a one-time ticket per
  notice (a fixed per-phone key until 7 Nov — see the security round) so no other app can prefill; the owner presses Save. Off on a helper's phone. The patterns in `PaymentNotice.Words`
  are invented — check them against the owner's real JazzCash/Easypaisa screenshots.
- **Waris ki Chaabi (`Waris`, `WarisCrypto`, `WarisActivity`, `WarisWorker`; relays `/v1/w/{vault}/…` on all three,
  test_relay.py `waris()` 61 checks):** the owner names up to 5 heirs (two QRs; the heir's P-256 key seals W, the
  snapshot key); a weekly gzip+AES-GCM copy exported with `secrets = false` waits on the relays in ≤512 KiB chunks
  (≤8 MiB); the heir can only ask; the owner is warned on Home and by notification and can refuse; after the wait
  (default 30 days) the relay releases the box and the heir enters the book read-only through ViewerMode's file
  path. A refusal is re-sent on every status run to any relay that missed it. Waris keys are in
  `BookSettings.ACCESS_KEYS` (never synced) and out of every secrets=false copy; since 7 Nov W is in no export at
  all and a restore follows `Waris.restored` (the security round below). Relays keep Waris data out of live sync's cleanup; a vault idle 1095 days is removed.
  **Not deployed:** the hosting needs relays.yml's relay-upload.zip by hand; Supabase and the Worker need their
  deploy workflows. The Waris card image holds the heir's private key.
- Privacy policy sections 20–22 (both languages); "Notification access" in permissions; the short version no
  longer says there is no server. Data safety: nothing new collected (E2E-encrypted relay copies and on-device
  notification reading are exempt by Play's own definitions, checked 4 Nov 2026).

### The setup, redrawn (5 Nov 2026, kmp-desktop-16 — the owner's report and his approved mockups)

Phone only (Windows keeps its own name and trade questions; the trade icons are shared). CI only.

- **The bug:** a first run left after the shop type (Back on the country sheet, or the app closed) opened Home
  and the walkthrough next time and never asked the name or the country: "language chosen" (written at step 1)
  was all GateActivity read, Back did nothing on steps 2–3, the country sheet's cancel kept the phone's guess
  and went on, and an unsaved country reads as Pakistan. **`SetupProgress`** (data): done only by step 3's
  "Start my khata" or "Maybe later" (`markDone`); the gate opens the first unfinished step (`next`: language,
  shop type, details); `markStarted` is written (commit) just before the first language, so an install that
  chose its language before 5 Nov ("started" absent) counts as done and is never sent back. Tests that open
  Home set the "setup" prefs' `done` (or only "language/chosen", the old-install path) and save the shop's
  country — **the emulator's SIM says US**, and Home asks an unsaved country once (below).
- **Back walks back:** step 2 → the language (the one in use marked), step 3 → the shop type (the trade
  marked; what is typed is saved first), step 1 → leaves the app. ShopType and the details page no longer skip
  themselves when a trade or name exists. `TradePicker.bindActivity(current, onBack)`; a back arrow in the
  header (`btnTradeBack`, `btnShopNameBack`).
- **Step 3, the shop's details** (`ShopNameActivity`, `activity_shop_name.xml`): name, country, phone under a
  preview of the invoice's band (`bg_setup_preview_band`). The country is a box (the phone's own flag emoji,
  name, "+92 · Rs" via `CountryPicker.codeLine`, "Found from your phone" only when the shown country IS the
  phone's region, else "Tap to change"). The phone box carries the calling code (LTR): kept as
  "+92 300 1234567" (a national 0 dropped; + or 00 kept as typed; digits to 0-9). While the setup runs the
  currency sign and calendar follow the country shown; opened after the setup they change only from defaults.
- **`CountryPicker`** (ui, `dialog_country_picker.xml`): a full page — Back, a search (the name in the app's
  language or English, the code letters, the calling code), "From your phone" (`DeviceRegion.of`) first, then
  `ShopCountry.choices`, Other last; each row is the chooser's card (`item_choice_row`) with the flag as the
  glyph. Closing it changes nothing. Business Profile's country uses it (and shows the flag).
  **`DeviceRegion`**: `of` (SIM, network, the phone's languages, the app's) for a new shop's guess;
  `ofTelephony` (SIM, network only) for asking an older book — a phone's language region is weak (many
  Pakistani phones say en-US); `flag` (regional-indicator emoji, a globe for Other).
- **Older books** (`MainActivity.askCountryOnce`, after the trade question, before the tour): no saved country
  and the SIM/network names another known country → the country page once (`SetupProgress.countryAsked`),
  Pakistan ticked as what the book has used; names Pakistan → Pakistan saved silently; no SIM → nothing.
- **The language page** (`activity_language.xml`, `item_language_row.xml`): a compact brand band (splash_logo,
  app_name, `brand_tagline` "Har Hisaab Roshan", not translated), "Step 1 of 3", then the nine as a list — the
  own name in its own script (Arabic-script four in Naskh at 19 sp via textLocale "ar", Devanagari/Bengali
  17.5 sp, Latin 17 sp), the name in the app's language under it (`lang_gloss_*`, hidden for the same
  language), "Phone's language" (`lang_phone_language`) on the system language's row, which is marked to begin
  with (else English), a radio (`bg_lang_radio`). "Bahasa Indonesia". Back during the setup leaves at once
  (it used to clear the mark first). Night-aware. Gone: the splash painting (`splash_art.webp`, `SplashArt`),
  the 3 x 3 grid's drawables and `lang_*` colours.
- Strings (nine languages): lang_phone_language, lang_gloss_en/_ur_latn/_ur/_sd/_fa/_ar/_hi/_bn/_id,
  shop_details_title, shop_preview_label, country_found_phone, country_tap_change, setup_start,
  country_search_hint, country_section_phone, country_section_all, country_search_none.
- Tests: SetupProgressTest (unit), DeviceSmokeTest (the phone's language marked, nothing saved before
  Continue; the language alone does not finish the setup), screen proof 39–42 (the three steps, the country
  page).
- **The 25 shop-type icons** (`ic_trade_*`, phone picker and Windows' TradeKit alike) are one two-tone family:
  every path white, the main shape at full alpha and the second tone at `fillAlpha="0.4"` exactly, a light part
  inside a dark one cut out of the dark path (an alpha layer over a full one composites dark). Both platforms
  tint the whole drawable with SrcIn, which keeps alpha, so the two tones survive with no code change (lesson 56
  is about two COLOURS; two alphas are safe). Symbols: general storefront, kiryana basket, wholesale cartons,
  medical capsule, mobile phone, clothing T-shirt, electronics bulb, hardware hammer, agri sprout, dairy milk
  bottle, bakery cake, meat cut, produce apple, restaurant plate with fork and knife, cosmetics lipstick,
  footwear shoe, stationery notebook and pencil, tailor spool and needle (it was a shirt, the same as clothing),
  salon scissors over a comb, auto car, furniture sofa, building bricks, solar panel and sun, fuel pump, other
  2 x 2 squares. By night the light tone is the dimmer one (alpha over a dark chip). The picker's chip is 40 dp
  with a 24 dp icon (`item_trade_card`).

### Forms keep what was typed (5 Nov 2026, kmp-desktop-16 — the owner: "is dauran koi aur kami nazar aaye to usko bhi fulfill kar lena")

Phone only. CI only. The supplier bill's guard (4 Nov) on every money form that had the same flaw.

- **`ui/FormGuard`:** `guard(activity, dialog, typed, onDiscard, title, message)` (after show(); returns the
  `leave` function for a form left by a button of its own): a tap beside the form no longer closes it; Back (a
  callback on the dialog's own dispatcher) and its Cancel close an untouched form at once and ask "Discard what
  you typed?" (Keep editing / Discard; `form_discard_title`/`_msg`) when anything differs from how the form
  opened — an edit's own row, a new form's blanks and prefills. `onSave(dialog) { true/false }`: Save wired
  after show(), as Close the day's was — a save the form's own checks refuse keeps the dialog open with the same
  message and the focus on the box at fault; one let through closes it and takes no second tap (a flag, lesson 10).
- **Where:** the supplier bill (its own titles), Cashbook money in/out (new only — the phone has no edit form for
  a row; a waiting receipt picture is dropped on Discard), Close the day, Plans (a new plan; a payment — an
  overpay's question no longer loses the typed payment), Cheques (add/edit; its picture), Staff (a person; an
  advance/salary), Schemes (a scheme; a claim), Edit entry (`EntryDetailActivity`) and its spray advice, and the
  add-entry form (`PartyDetailActivity`: Back on the first step and the header arrow; judged on the form's own
  snapshot against the one taken as it opened, `F_BASELINE`, kept across a rebuild; Back with the details open
  still closes the details first).
- **Staff:** an advance/salary writes on AppScope (Back right after Save cannot cancel it); a person's name check
  and write run together off the main thread, and a failure is said ("not saved") with the form kept, instead of
  crashing.
- **Not done:** an accepted save closes the form and writes behind it, as Close the day does — a write that then
  fails says "not saved" (AppFailures) but the form is gone; the "set owner PIN" question can show twice on a
  fast double tap (needs a cancel callback in `AccessUi.requireOwnerPin`).

### Typing stays in the middle (6 Nov 2026, kmp-desktop-16 — the owner's photo of the invoice's options sheet)

Phone only. CI only until the keyboard check's pictures are looked at.

- **The bug:** tapping the Note in the invoice's "Discount, tax & payment" sheet stood the sheet a keyboard's
  height above the keyboard on Android 15+: the title at the top, Apply right under it, every field squeezed out
  between them, an empty band over the keyboard. Bottom sheets were lifted twice — `KeyboardFollow.dialog` padded
  the window's content by the keyboard and handed the insets on whole, and Material's sheet container
  (fitsSystemWindows; its theme is adjustResize) took the keyboard again. Below Android 15 the window's own frame
  took it first and nothing doubled. The keyboard run of 19 Oct had measured it (API 35: the field 867 px above
  the keyboard) and passed it, because it only asked "above the keyboard?".
- **Room, once** (`KeyboardFollow.install`): a full-screen dialog or sheet takes the covered part as its content's
  bottom padding and hands its children insets without the keyboard and without the navigation bar's foot
  (`withoutKeyboard`); a floating dialog is moved clear by the phone (every MaterialAlertDialog is adjustResize
  now, `ThemeOverlay.RoshanKhata.Dialog` — a dialog with no scroll was slid up only as far as its box, OK and
  Cancel under the keyboard). Screens keep ScreenInsets.
- **The middle** (`reveal`, `centre`, `shift`): the focused box goes to the middle of what its scroll shows —
  above the keyboard or the app's pad, below the title, inside a pinned footer — not only to the keyboard's edge;
  a box near a form's start stays (the scroll cannot go above it); a note taller than half the space puts the line
  being typed on there. Measured from the layout (`offsetDescendantRectToMyCoords`), so a sheet still sliding with
  the keyboard is measured where it stops. A smooth scroll; nothing moves for a box in sight within 24 dp of the
  middle. The calculator pad calls `centre` when it takes a box (CalcPad.showPad, again once the keyboard has gone).
  Compose fields (counter, orders, shift, the stock-count and return dialogs) bring themselves into view (Compose's
  own rule, not centred).
- **Every box by itself** (`watchAll`, `watch`): TextFit.relax (every layout made in code, lesson 59) and
  FormBox.style (every box made in code) hand their boxes to KeyboardFollow; once a box is in a window, that window
  gets the room and the middle unless its own code already looks after it (`tag_keyboard_window`, set by
  `keepFocusedVisible`: ScreenInsets, the shop-name page, TradePicker, CountryPicker). The stock adjustment, the
  counter's forms, the heir dialog and the add-entry form had none before. The 32 explicit `KeyboardFollow.dialog`
  calls stay (they set adjustResize on the window too).
- **The first keyboard run (8542391c) found three more:** a screen whose root IS its ScrollView (the business
  card) was measured a page off — `offsetDescendantRectToMyCoords` answers in the root's content, so `frameIn` now
  takes the root's own scroll off (fields scrolled to -1255 px); below Android 15 the window's own frame took part of
  the keyboard and handed the rest on spent, so a sheet stood a navigation bar under the keyboard, Apply hidden — the
  covered part is now settled again after each layout against the window's own keyboard; and the pad's box was left at
  the form's top because a scroll growing as the keyboard leaves stops a smooth scroll under way (`onSizeChanged`) —
  the pad centres with a plain scroll, on every layout while it settles.
- Tests: KeyboardFollowShiftTest (unit); KeyboardDialogsOnDeviceTest now fails a band under a sheet, a field above
  the window, and a field off the middle of a long form, with "by itself" cases; KeyboardInvoiceSheetOnDeviceTest
  opens the real sheet (the note with the keyboard, the amount received with the pad). keyboard.yml runs on kmp-*
  pushes too (API 30 and 35); its pictures go to the `keyboard-proof` release.

### Screens from the owner's photos (6 Nov 2026, kmp-desktop-16 — "jab tak test chal raha hai, in ko dekho")

Phone only. CI only.

- **Duplicate customers** (`item_duplicate_group`, `DuplicateGroupAdapter`): a card per group — the reason and a count
  (`duplicate_count`), a warning where the numbers say something (`DuplicateDetector.caution`: two numbers one digit
  apart, "perhaps a typing mistake"; a name-only group whose numbers all differ, "may be different people"), each
  record on two lines (name; number · balance, Settled at zero), "Not a duplicate" and "Review & merge" as buttons
  sharing the row. Every number in one shape (`DuplicateDetector.displayPhone`: the shop's calling code, ten digits as
  3 + 7; another country's number as typed). Tests in DuplicateDetectorTest.
- **Automations:** a row each — name, a line on what it does (`auto_*_desc`), the hour as a small outlined chip, the
  switch at the end; hairlines between (`bg_row_divider_top`).
- **Payment Radar** (More): where it stands first (`radar_state_on/off`), then what it does, once (the help and
  `radar_private` both said the customer never sees it); Turn off in the gave red.
- **Payment voice:** the switch under the notification access it needs, greyed and saying so until it is given
  (`paisa_switch_needs_access`); an app not on the phone reads muted.
- **Every tick, radio and switch is the app's green** (`colorControlActivated` and `android:colorControlActivated` =
  brand_green_text in Theme.RoshanKhata): they took colorSecondary's gold (3.18:1, the audit's L36) and the phone's own
  Switch was grey. Text size's "Aa" tiles are the follow-up green, not the invoice pink.
- **Add buttons:** the extended Add buttons of Bills, Cashbook, Cheques, Plans, Documents and Products are brand_green
  in sentence case (were near-black, capitals). **Which document?** is a ChoiceSheet: a card per kind with a line on
  what it is for (`doc_desc_*`), one tap opens it, "Paste a WhatsApp order" the last card.
- **Supplier bill:** a paid-now bill has no due day — the box goes while a paid-now chip is chosen and nothing is saved
  for it (`dueToSave`); On credit brings it back with the day picked; a paid bill's edit hides it.
- **Invoice on WhatsApp:** the file goes with a caption in the shop's voice and the app's language — shop and document,
  total (not for a challan), due day, thanks (`InvoicesActivity.captionFor`, `invoice_caption_total`); no advertisement
  for the app (the sheet carries its "Made with"). WhatsApp shows EXTRA_TEXT as the caption on most phones, not all.
- Strings (nine languages): duplicate_caution_one_digit/_numbers, auto_*_desc (5), radar_state_on/_off,
  paisa_switch_needs_access, invoice_caption_total, doc_desc_* (5); plural duplicate_count.

### The customer's khata link and Mera Khata (7 Nov 2026, kmp-desktop-16 — the owner: "zyada log apna balance dekh sakein", credits not spent by a few)

Phone only (Windows has no button yet; a syncing book shares links through the book key). CI only — the hosting part
is the owner's upload (web/khata/README.md), nothing tried on a real phone.

- **The shop's side:** the customer page's ⋮ → "Send khata link" (`action_khata_link`, EXPORT, never on a helper's phone)
  says what goes, then `CustomerLinkSync.share` (CustomerLink.share: the page on the server first) and WhatsApp with
  `clink_message`; a link sent can be sent again or stopped (`CustomerLink.remove` + `flushNow`). Another copy of the
  book asks before claiming (`clink_other_copy`).
- **What the customer sees: the total balance** (`CustomerLink.Mode.of` now defaults to BALANCE; LAST3 stays a book
  setting with no screen yet). Name, shop, side, amount, the day the shop last wrote.
- **Load (the owner's rule):** pages are plain files on the hosting (`CustomerLink.HOME` = https://khata.ehtisham.shop/),
  never live sync's relays or any paid service; the phone sends only changed pages, at most one send waiting
  (`CustomerLinkSync.soon`, 10 minutes after the app leaves the screen, KEEP), nothing at all on a phone that never sent a
  link (`clink_used`); the customer's app asks a page only when Mera Khata opens and the last look is 10 minutes old,
  Refresh once a minute, with the last ETag (`CustomerPage`, 304 when unchanged). api.php's caps hold every shop.
- **The customer's side:** `MeraKhataActivity` (exported; App Link on khata.ehtisham.shop with `autoVerify`, and
  roshankhata://khata?l=… from the web page's "Open in the app" button, which names the app's package and falls back to
  the Play Store), the list kept in prefs "mera_khata" (`MeraKhataStore`, at most 50, a link kept only once its page
  opened — at most 5 wait —, never in a book or backup); More → Mera Khata once there is one; a phone whose setup is not
  done opens on it from the front door (`GateActivity.EXTRA_SETUP` starts the setup from its "Start my own khata" card).
  In BaseActivity's BEFORE_THE_BOOK (no counter sign-in; never the book); since 7 Nov a task of its own
  (`taskAffinity=""`), and it asks App Lock itself when the owner has it on and it is due (`AppLock.Away`).
- **web/khata:** api.php keeps its store beside public_html even from a subdomain's root (it would have been
  public_html/rk-khata-data, served); `.well-known/assetlinks.json` names the Play build's three keys (in use, previous, upload)
  and the test build's, and is live with the page (7 Nov 2026: khata.ehtisham.shop uploaded, the hosting relay
  replaced and checked by relays.yml); `scripts/pack_khata_web.sh` makes the upload zip.
- Tests: CustomerPageTest (shared), MeraKhataStoreTest, EveryScreenOpensTest opens Mera Khata; scripts/test_khata_web.sh.
- Strings (nine languages): clink_* (14; 20 after the security round), mera_khata_* (23; 24).

### The 7 Nov 2026 security round (kmp-desktop-16 — the owner sent "5 Security Checks Before You Launch Your App": "implement with professional skill")

The PDF's five checks (secrets, personal data, launch checklist, login/payment logic, the attacker's view) on this app;
its web-app items (Stripe, JWT, password reset, NEXT_PUBLIC_) do not apply — no accounts, no gateway. CI only: nothing
on a device, a real wallet notice, a real TSA or the deployed relays.

- **History scan** (a full mirror: 1,267 commits, 52 refs, 10,564 file versions): no key, token, password or key file
  in any commit (17 patterns of Gitleaks' kind and Yelp's detect-secrets 1.5.0 — 323 hits, every one a test vector,
  an alphabet or CI's local Postgres). Gitleaks itself could not be fetched here (GitHub releases and the Go proxy are
  closed to the session). Personal data: the 6 Nov Duplicate work had written five customers' numbers and a customer's
  name from the owner's photo into DuplicateDetector's comments. **History rewritten 8 Nov 2026 (the owner's yes):** a
  second scan of all 1,276 commits found those five numbers only on kmp-desktop-16, but real customers' names from his
  book (with his village and nicknames) in the search and voice tests since 25 Jul, on all 41 branches, main and the
  release tags. `git filter-repo --replace-text` (blobs and messages; each real word swapped for an invented one of the
  same length, the list kept outside the repository) left none anywhere; every branch was force-pushed
  one at a time (all at once was refused 403) and the tags moved by a one-time workflow the owner ran (this session may
  not push tags). Every commit id changed: an id quoted in this file from before 8 Nov names the old history. A backup
  bundle of the old history was kept outside the repository. Old commits stay reachable by id on GitHub until GitHub
  Support purges them (the owner's request). This clone commits as Claude <noreply>, never the owner's address.
- **Four reviewers** on what was built after the 3 Nov audit (customer link, Waris, payment voice, seal): 2 critical,
  21 medium, 20 low; every point read in the code first; fixed by five fixers in worktrees, merged by cherry-pick.
- **Relays** (5501b0da, all three alike, test_relay.py `--wlimits`): Waris vaults have their own bytes — hosting 256 MiB
  (`RK_RELAY_WARIS_BYTES`; the books' total moved to `.size-books`), Worker 512 MiB (`wbytes` in the !ledger), Supabase
  128 MiB (`RK_WARIS_BYTES`) — so a vault can never make a live-sync parcel 507 (anyone may make a vault: it stopped
  live sync for every shop); 507 "waris-full"; new vaults 20/100/50 a day (429 "waris-day"; a re-setup is never counted);
  a vault with no heir and no snapshot 14 DAYs after its setup is swept; the Worker refuses an heir body over 16 KiB
  before reading it. No per-IP limits (carrier NAT).
- **Waris** (1cc615ff, a6accbf3): the owner's protective calls (status, refuse, allow, turn off) never wait for the
  kill switch; gone heirs are deleted before any heir is put; a hid a relay holds that this book does not name is
  deleted there and kept for good in `waris_removed` (≤1000; turned-off vaults too); an allow this phone did not give
  is refused again; **W (`waris_key`) is in no export at all** — a book with a vault but no W makes a new one
  (keyVersion+1, `waris_snap_kv`), and every W made before was replaced once (`waris_key_safe`); a restore keeps this
  book's vault and joins the removed lists (`Waris.restored`), a pairing takes none; the background run is twice a day
  for every shop (closed ones through `openOther`, only Waris keys written back, a copy pinned to its shop —
  `Waris.BookMoved`); a refusal some relay missed is asked again at once (`waris_refuse_left`, expedited work) and Home
  says so; Android 13's notification permission is asked when Waris is turned on; the card's words say whoever holds a
  photo of it can ask (nine languages) and its picture is deleted after the share; 403 is kept (`waris_relay_no`), 429
  is `Why.BUSY`; "open to them now" once the day passed. The owner secret stays in full backups by design (the owner
  keeps Waris on a new phone): if such a backup is lost, turn Waris off and on and link the heirs again.
- **Customer link** (607f5e1d): api.php — new pages a day per shop (50 in its first 30 days, 500 after), a fifth of
  MAX_FILES kept for older shops, new shops 10 a day per address (a keyed hash, IPv6 by /64) and 60 an hour, no shop
  record without a page, a page-less shop gone after 7 days, **ids never freed** (`u/`), HSTS for this host only; pages
  sealed under `"rk-clink-v2|" + id` with a counter that only grows (`q`), padded to 512/1024/2048 — readers keep the
  highest and say an older one came (`mera_khata_older`; view.js with localStorage); v1 still opens; "Open in the app"
  names the package; no key in `?l=` on https. App Lock: `AppLock.Away` (elapsedRealtime; only the book's screens
  count; due until answered; a fresh process starts due — `AppLockAwayTest`). Stopping a link says the real result;
  another copy holding the shop offers "Send from this phone"; send and stop are audited (EXPORT); page days outside
  2000–2100 are none. **web/khata must be uploaded before the new build reaches a phone**: the old view.js cannot
  open a v2 page.
- **Payment voice** (ded336db): a reject list (English, Roman Urdu, Urdu — request, failed, refund, loan, offer,
  cashback, bill, easyload, ملے گا…) before the money-in words; Urdu words whole; the sender's number only after
  from/se; chat, email, social, call and ongoing notices never read nor listed; each app's package shown; a known wallet
  ticked by itself only when Play installed it; **a one-time ticket per notice** (`paisa_tickets`: once, 24 h, the
  feature on, its own shop; taken off a launch from Recents) instead of the fixed door key; the notice cancelled when
  opened; a payment reference already in the book says so (`entryWithPaymentRef`, `cashWithPaymentRef`); a masked number
  needs 6 of the 7 digits after 03xx; a sender name that disagrees gives a choice; text cut at 1,000 characters, parsed
  off the main thread, 3 announcements a minute; only a chime while the phone is locked or App Lock is on, no customer's
  name in the notice then; an offline voice or the chime; a binned or other party opens the Khata list. **The patterns
  are still invented** — check them against real JazzCash/Easypaisa/bank notices.
- **Seal** (e21806cd, 0db534d1): `Rfc3161.verify` — one SignerInfo, contentType TSTInfo, its messageDigest, the RSA or
  ECDSA signature by the token's own certificate, its critical timeStamping EKU, valid at genTime, genTime within 24 h
  of the request; a token that fails is not kept and that witness is asked again. No CA chain (the TSAs' CA
  certificates are not in the repository): the screens say "answers received" (●), never verified. A proof works the
  digest out again from header and leaves (`Proof.Broken`), takes times from the tokens and follows prevDigest. Leaf
  **e2** (header `rk-seal-v2`): goods lines, payment method, loan and bin flags, every field length-prefixed, figures
  by BigDecimal; the product uid left out on purpose (the tie button and live sync change it); e1 seals still check.
  At most 5,000 leaves a seal (a catch-up chains several); seals go 8 to a page in a backup; each witness has a 45 s
  whole deadline, the three side by side, a lock per book; tokens written `WHERE id AND digest`; User-Agent
  "RoshanKhata"; both privacy policies say what the time services and GitHub see. The switch (`BOOK_SEAL`) is in
  ACCESS_KEYS — never synced — and audited (`seal_on`/`seal_off`, worded in Who did what).
- **Left, with the reason:** full TSA chain validation (needs the TSAs' CA
  certificates, fetched and checked by hand); a push from the relay to the owner on an heir's ask; a passphrase on the
  Waris card (decided against: an elderly heir would lose the book); `LiveControl.fetch`'s per-read timeouts and default
  User-Agent; deploys — the hosting relay's and web/khata's uploads are the owner's, the Worker and Supabase by their
  workflows.

### 8 Nov 2026 review fixes (kmp-desktop-16, the critical round C1-C3; CI only, nothing deployed)

- **C1, a stranger filling the relays' shared byte budget.** All three relays alike (lesson 43): a book no second
  device has joined may hold only 256 KiB (`YOUNG_BOOK_BYTES`), is swept 3 days after it was made
  (`YOUNG_DAYS`), and — like every NEW book — is refused (the existing words "full" / "book-full", so no client
  changes) once the store holds half its cap; books of two or more devices keep the 16 MiB and the other half of the
  store. So junk books can no longer take the room active shops need (lesson 81: each tier its own budget, what is
  new capped, what is never used swept). Cloudflare's ledger answers `young` beside `full` (header `x-rk-acct`:
  full / young / room); the hosting's forced sweep runs at most once a minute (it opens every book now). Residual,
  said plainly: a caller who says hello with two device ids counts as "joined", so a patient attacker is still held
  only by the per-day new-book caps (CF 100, hosting 300, Supabase 300) and the 30-day idle sweep — the cost to
  him is higher and the first half of the store is no longer his to spend. Honest effect: while junk holds half
  the store a NEW shop cannot start relay sync (WiFi pairing still works). Waris vaults (R01-F2) are not changed
  here. Test: scripts/test_relay.py `young()` in the plain run; the sweeps are not exercised by a test.
  **Update 21 Dec 2026 (review M1, BC-1579, D104):** the "two device ids" residual is closed for books made from
  then on: a book grows only when two devices each had a parcel taken in or one acknowledged the other's parcel
  (books made before keep the old rule; a young book of two devices holding nothing takes one parcel, so two big
  first pages never refuse each other). A script that plays both devices still grows its books (BC-1580, the
  owner's choice: no relay has an IP notion).
- **C2, a supplier's "I got" counted as cash.** Both entry forms pre-ticked Cash for every new "I got", so goods taken
  on credit from a supplier were drawer cash ("40,000 short"). A supplier's "I got" now has no method (the section is
  hidden, the phone also nulls it at save, Windows likewise), and `khataCashBetween` counts money IN only for
  customers (`partyId IN customers`), so old rows marked Cash by that default read right with no change to any row.
  Not done: a supplier's genuine cash refund can no longer be marked Cash (it was never separable from the default);
  R04-F2 (a khata "I gave" can never be cash) is another finding. Test: DrawerByTheBooksTest.
- **C3, a corrupt book deleted by Android.** Room is built with `BookRecovery.SafeFactory`, whose callback keeps the
  file as `khata.db.corrupt-<time>` (newest 3) instead of the framework's delete, lets go of the open instance, and
  leaves a note; the next `KhataDatabase.get` rebuilds the book from the newest daily copy that folds whole
  (`Snapshots.rebuildMissingBook`), or opens an empty one, and Home says so once (`book_recovered_*`, the Daily copies
  door). Until the owner has read it the automatic Drive backup is held (`BookRecovery.holdsBackup`), and an automatic
  backup is also refused when the entry count fell below half of the last upload's (`DriveBackup.shrunkTooFar`; the
  owner's Back up now is never refused and resets it). The daily copies keep 30 instead of 7 while the book holds under
  half its best count, so the last good copy is not rotated out. Screens already open keep their old handle until the
  app restarts (the framework gives no safe moment to close it). Not tried on a device: BookCorruptionOnDeviceTest.
  One new string, `book_recovered_none_phone`, in all nine languages.

**Marhala 2, money and counter (M41-M54, M62-M68, M69 in part, L104-L107, L110, L114-L115, L118; CI only):**
- Money: a cheque both books have, still pending here and settled in the merged copy, takes its status and its
  clearing entry (`BookMerge`, M41); a counter payment's reference is also the payment's `paymentRef`, so the payment
  voice's duplicate check finds it (M42); the ticket's number leads its khata entry's note (L115); Undo of a paid-now
  cash receipt asks `AccessUi.may` and is written in Who did what (M43); a hand-written entry carries `createdBy` and an
  `ENTRY_ADDED` row on both platforms (`audit_entry_added`, nine languages, M44); the Zakat price warning speaks only in
  rupee-like money (M46); `SaleMath.MAX_RATE` is 1,000,000,000 (M47); the day report's "Sales total" is
  `salesTotalBetween`, the figure the 21:00 notice and Insights use (`ZReport.counterSales` keeps the counter's own for
  profit, M48); Insights' cost rule starts with the product's own cost price like the sales report (M49, staff pay was
  already in both); a khata "I gave" past the credit limit asks a manager's PIN like the counter (M50); Follow-up's
  rhythm leaves loans out as the Radar does (`PaymentRadar.settled`, M51); a reminder sent from the customer page is
  logged once WhatsApp opened (M52); the sales report's week is `PartyWhen.THIS_WEEK` (M53); By item is per item and unit
  where an item sold in several (M54).
- Counter: "Void and correct" subtracts the points' money from the carried discount (`reRing(pointsSpent)`,
  `pointsSpentOn`, M62) and drops the old batches (L107); a return gives back each line's own tax (`paidRate`, M63);
  untagged stock covers a sale beside an expired batch (`Fefo.allocate(untagged)`, M64); resuming a held ticket parks the
  current one first (both platforms, M65); Back on a ticket being rung up asks (phone, M66); Complete says why it is grey
  and no change is shown for a wallet overpay (M67, L118); Recent sales lists 100 and reprints a receipt (M68, M69 in
  part: no search, no returns list); points follow the ticket (`pointsSpent`, L104); a pack on credit keeps the credit
  share (`Units.rateFor`, L105); the Windows post lives on `AppScope` (L110); an unknown 6+ digit code is said, not rung
  up (L114). Tests: Review8NovMoneyCounterTest, FefoPackTaxTest, ZakatTest.
- Not done, with the reason: M40 (a chip for the way an "I gave" was paid is a form redesign on both platforms); M45
  (whether a binned customer's goods stay out of the shelf is the owner's rule, and every stock query reads
  `isDeleted`); M70 (needs the held ticket's uid on the sale and a sync rule); L106, L108, L109, L111-L113, L116, L117,
  L119 (device-only drawing, a drawer query by user, or the owner's call).

**Marhala 4, security and hosting (M25-M32 in part, M59, L45-L58; CI only, nothing deployed):**

- **Actions pinned (M29, first half):** every `uses:` in `.github/workflows` is a full commit SHA with the tag in a
  comment (resolved with `git ls-remote`, annotated tags by their `^{}` commit). A new action is pinned the same way.
  Not done: publishing the release from a separate secret-free job.
- **M59:** `network_security_config.xml` has a base-config: the system's roots plus ISRG Root X1
  (`res/raw/isrg_root_x1.pem`, SHA-256 checked against Let's Encrypt's published 96:BC:EC:06...), because Android 7.0
  (minSdk 24) lacks it and every Let's Encrypt host failed there. A public root, not a pin.
- **M30 / M31 (Windows):** the "From phone" window's pull answer is the book **without secrets** (`secrets = false`: no PIN
  hashes, server passes or Waris keys), since the first device to scan its QR gets it. The give code no longer sends at the
  first scan: the window shows who asks (name, address) and sends only on **Allow** (`Giving.Asking`, 60 s, no answer =
  no); a refusal keeps the code for the phone it was meant for. Strings live_give_ask/_allow/_refuse.
- **M28 / L46 (hosting relay):** a book's SQLite is `auto_vacuum = INCREMENTAL` (an older file over 256 KiB is
  vacuumed once on opening) and `prune_taken` frees pages (`incremental_vacuum(1000000)`: the bare pragma frees one
  page through PDO), so acked parcels give their room back to the store's byte limit. New books pass the caps one at a
  time behind a lock file (`.new-book.lock`). The Worker's Durable Object cannot be vacuumed here: not done.
- **L50:** Erase all and Send to computer ask the owner's PIN first (`AccessUi.ownerFirst`; none set: straight on).
- **L55 / L56 / L58:** a backup file too big for the phone's memory says `wifi_take_too_big` instead of crashing; a helper
  copy's pictures are capped (15 MiB each, 400 MiB together, `BackupImages.copyCapped`); a CSV balance that is not finite
  or over 1e12 is an unreadable cell (`CsvImport.MAX_BALANCE`). L47/L48: `scripts/check_khata_headers.sh` checks the
  live host's headers after an upload (run by the owner).
- **For the owner / left, with the reason:** M23 and M24 (Waris: a 2-of-3 split of the heir box and per-relay passes need a
  protocol version on all three relays, and heirs' pass hashes cannot be re-derived per relay from what is kept); M25 (a
  /24 count would hurt carrier users; Tor lists are data the owner chooses); M26 (a Cloudflare custom domain with a rate
  rule is the owner's account work); M27 (the page counter must live in the synced book); M32 (the Waris owner secret and
  customer-link keys stay in full backups by the owner's earlier decision; a passphrase backup is a product choice);
  L44 (an offline signing key for live.json); L49 (loopback is allowed because the tests use it); L51, L52, L53, L57,
  L59 (low confidence and a lock-out risk, lesson 66), L60, L61, L62; L54 (figures in the 21:00 notice are the feature).

### 8 Nov 2026 review fixes, marhala 6A: printed documents (M15-M19, M55-M58, M71-M79, L24-L31, L120-L131; CI only)

- **One wrap/fit helper** in `InvoiceTemplateKit` (copied to Windows): `wrapLines(text, paint, maxW, maxLines)` and
  `drawFit(...)` (shrinks to 65%, then ellipsis). Used by the A4 header (shop name leaves room for the heading, L123),
  the items table, bank rows (a long value goes on a second line, L125), terms and amount in words (wrapped, M76), the
  statement's detail line (up to 3 lines, L124), the register's two notes (M16) and the thermal roll (name, address,
  item names, terms; its page height is estimated with the same helper, L121/L122). Phone numbers in sentences are
  `Format.ltr` (M74); a payment QR is fitted, never stretched (L129); a credit note carries no bank box or QR (L120).
- **Money lines:** a round-off down is a minus line on the A4 invoice, the editor's sum and the roll (M71); a percent
  discount is held to 0..subtotal (L131); `NumberWords.amountInWords` rounds to the currency's decimals first (M72);
  the statement's opening and running balance carry their minus (M73, phone and Windows); a challan roll prints no
  discount, tax or charge (M78). A shop with no name prints no seller name, not "Roshan Khata" (M75).
- **Windows supplier statement** says "Paid to you / You supplied" like the phone (`StatementPrint(isCustomer)`, M79).
- **Cards/posters:** the tagline pill leaves its room to the title (`pillW`, M15); Seal takes three lines (M19); Swiss'
  contact column is 520 px (L26); address/email now draw on Fitr, Ramazan, Jumma and Azadi posters (M18; Eid ul-Adha has
  no free line); the card takes the profile's phone/address when it holds none (L127).
- **Register/inspector:** batch, bill, Reg# and quantities shrink to their cell, the status chip shrinks, the label
  checklist lists every product (L27-L29, L31; `pdf_insp_and_more` is now unused).
- **Words:** no "Mr." in Arabic/Bengali/Farsi reminders (M55); Hindi/Bengali `pos_change` no longer reads "Return" (M56);
  `due_date_set` says due in Urdu, Roman Urdu, Hindi, Bengali (L130); the owner PIN dialogs say 6 to 8 (L25); daily-copy
  names use ASCII digits (M58); plan lines isolate money (M57, PlanAdapter); two-line buttons on Duplicates and Sale
  saved (L24); the shared receipt text heads itself with address, phone and tax number (L126).
- **Not done, for the owner:** L30 (card text 5-7 pt needs a visual redesign of all 24 cards), L128 (a Print-ready PDF
  button is a new feature), M17 (already shrinks to fit, floor 24 pt).

### The shared module (KMP)

```
shared/src/
  jvmSharedMain/   Kotlin that may use the JDK; Android and the computer share it
    data/          KhataDatabase (Room, @ConstructedBy), KhataDao, entities,
                   BackupCodec (the backup format), ShopSettings, Format...
                   One rule on both since 29 Oct 2026: DayMath (dayNumber/startOfDay —
                   13 copies before), DateWindow (PartyWhen/ReportWindow, the phone's
                   DateRangeFilter reads them), WhenWords (Today/Yesterday/day),
                   DayCloseMath.drawerByTheBooks + DrawerFigures (the phone's Close
                   the day and the computer's Home/Cashbook), Format.moneyLtr,
                   PaymentRef/PaymentRequest, PaymentMethod.label/said
    screens/       Shared Compose screens: About, RoshanTheme (PartyLedgerScreen.kt
                   keeps only the balance's side word and colour since Marhala 4;
                   EntryForm.kt, a shared entry form nothing showed, was removed
                   29 Oct 2026 — each platform has its own entry dialog)
    words/         Words: the app's strings for shared screens (W / WP / WA names)
  androidMain/     The phone's side of each door (android.icu, JsonReader, BidiFormatter)
  desktopMain/     The computer's side (java.time Hijri, Gson, BidiPort, FileShopSettings,
                   DesktopDatabase, XmlWords from the copied strings.xml)
  desktopTest/     Run with `gradle :shared:desktopTest`
```

Rules learned moving code there:
- Android-only calls stay in `app` as **extensions with the same call shape**
  (`ShopCalendar.refresh(context)`, `Digits.quantity(res, ...)`,
  `UnitWords.choices(context)`): callers outside the `data` package import them.
- Across modules there are no smart casts on public `var`s and `internal` is
  not visible: copy to a local `val`, make test-used members public.
- A platform difference is a **door**: an `expect` in jvmSharedMain, one
  `actual` per platform, and a test holding the computer's side to the phone's
  (BidiPortTest, XmlWordsVsAndroidTest, HijriDesktopTest).
- Shared screens name words as `W.x`; the phone reads them through its own
  resources (generated `WordIds`, which also keeps them through shrinking),
  the computer from the same strings.xml (XmlWords). Compose resources are
  not used: Roman Urdu's script folder needs Compose 1.12, which needs
  compileSdk 37 and AGP 9.
- Compose Multiplatform is **1.11.1**; 1.12 waits for the AGP 9 move.
- `.gitattributes` keeps binaries binary: the Windows runner otherwise
  rewrote a PDF fixture's line endings.

### Key files

```
app/src/main/java/com/innovation313/roshankhata/
  MainActivity.kt           Home — the coloured tiles, walkthrough
  KhataActivity.kt          Ledger list — search, voice entry, filters
  PartyDetailActivity.kt    One customer — two-step full-screen entry dialog
  EntryDetailActivity.kt    Receipt + edit
  BusinessCardActivity.kt   Card picker
  BusinessSettingsActivity  QR, signature, photo-on-statement switch
  RecycleBinActivity.kt     Bin + bulk delete
  BaseActivity.kt           Every screen extends this (not AppCompatActivity): text size
  data/TextSize.kt          Owner's text size (Home ⋮) x phone scale, 85%-150% bounds
  ui/TextFit.kt             Fixed-height buttons may grow ONLY when text > 100%, or in
                            ur/sd/ar/fa on Android 15+ (the elegant font, R04);
                            call TextFit.relax(view) after inflating any dialog/row in code
  data/
    VoiceEntry.kt           Spoken sentence -> party, amount, direction
    BusinessProfile.kt      QR, signature, photo-on-statement setting
    PdfExport.kt            Statement PDF — signature, optional photo
    DriveFeature.kt         ENABLED = true since the Cloud setup — the one line to switch Drive off
    KhataDatabaseAndroid.kt get(context): migrations, the phone's file (DB itself in :shared)
  ui/
    CardTemplates.kt        12 business card designs
    NameSearch.kt           One search rule for every screen
    Calc.kt                 evalPad, resolvePercent, trim
    DateRangeFilter.kt      Shared date filter
    DateTimeField.kt        Shared date + time picker

app/src/test/java/.../data/VoiceEntryTest.kt   What the microphone may conclude
```

VoiceEntry, DriveFeature, Calc, NameSearch and SmartSuggest's ranking now live in `:shared`
(`shared/src/jvmSharedMain/...`, same packages); their tests are in
`shared/src/jvmSharedTest` (SmartSuggestTest stays in the app's tests, which run it against the shared code).

---

## Verifying a change

CI runs `testDebugUnitTest` before it packages anything. A build that
compiles is not a build that works.

```bash
# Unit tests
gradle testDebugUnitTest

# Every locale has every key, and no duplicates
python3 -c "
import re
base = set(re.findall(r'name=\"([^\"]+)\"', open('app/src/main/res/values/strings.xml').read()))
for loc in ['ar','sd','fa','ur','b+ur+Latn']:
    o = set(re.findall(r'name=\"([^\"]+)\"', open(f'app/src/main/res/values-{loc}/strings.xml').read()))
    print(loc, len(o), 'complete' if o==base else 'DIFF')"

# Every XML parses, every constrained id exists
python3 -c "
import re, glob, xml.etree.ElementTree as ET
for f in glob.glob('app/src/main/res/**/*.xml', recursive=True):
    ET.parse(f)
    src = open(f).read()
    d = set(re.findall(r'android:id=\"@\+id/(\w+)\"', src))
    u = set(re.findall(r'app:layout_constraint\w+=\"@id/(\w+)\"', src))
    if u - d: print('DANGLING', f, u - d)"
```

When a build does fail, read the **check-run annotations through the GitHub
API** rather than guessing. Log blobs are often unavailable; annotations come
back reliably. The workflow emits one per error line for exactly this reason.

A build takes roughly four minutes.

---

## Conventions, learned the hard way

Each of these cost a build or a bug.

1. **Verify before asserting.** A claim that ML Kit read handwritten Urdu at
   "20-30%" was invented; it does not support Arabic script at all. The owner
   made decisions on that number. Search first, then answer.
2. **On-device Urdu OCR is not possible today.** ML Kit covers Latin, Chinese,
   Devanagari, Japanese and Korean only. Do not re-attempt.
3. `inflate(layout, null)` discards every `layout_*` attribute — set height
   and margin in code.
4. `selectedItemId` fires its listener — set it before attaching one.
5. `MaterialButton` ignores `android:background` — use `backgroundTint`.
6. The table is `transactions`, not `entries`.
7. **Check for an existing string key before adding one.** Duplicates break
   the resource merger, and prefixes collide: `tpl_classic` matched
   `biz_tpl_classic` and silently skipped a whole write.
8. `Calc.eval()` rejects `%` and parentheses — handle it in the caller.
9. **Validate every anchor before writing any of them.** A script that applied
   two of three edits and exited left a layout the next script corrupted.
10. A disabled Material button fades its own colours — a faded label on a
    near-black fill is invisible.
11. **Removing a view breaks whatever was constrained to it.** Check
    `layout_constraint*="@id/..."` after any deletion.
12. Quotes in a commit message break the shell. Use `git commit -F file`.
13. **Colour is not decoration.** Text on the dark section headers needs its
    own `*_on_dark` variant; the ledger's plain red and green measure barely
    above 1:1 there. Anything carrying a figure must clear 4.5:1.

14. **3D posters (Filament): the CI emulator must use `-gpu swangle_indirect`.**
    The old `swiftshader_indirect` translator renders every material white,
    aborts on FXAA, and shadow maps kill the emulator (the run then hangs).
15. **A Filament read-back finishes only on `Renderer` frames.** `readPixels`
    waits on a fence that only `driver.tick()` (beginFrame/endFrame) checks;
    `Engine.flush()` then delivers the callback. `HeroStage.still` pumps both.
    Its rows come back top first — do not flip them.
16. **Look at the pictures, not only the numbers.** Upside-down 3D heroes and
    a reversed phone number passed every assertion; the "Poster proof"
    workflow puts the CI pictures on the `poster-proof` pre-release.
17. **R8 and the shrinker break at run time, not at build time.** Anything
    found by NAME must be kept: `getIdentifier` resources go in
    `res/raw/keep.xml`, classes compared by name in `proguard-rules.pro`.
    Enum names stored in preferences are safe (R8 keeps `name()`), but check
    any new reflection before shipping.
18. **A scrolling body never goes inside a scrolling frame.** Windows'
    `DialogFrame` scrolls its body; a shared form with its own
    `verticalScroll` (ReturnForm) throws there, and a weighted `LazyColumn`
    (StockCountForm) gets no height. Pass `DialogFrame(scroll = false)`;
    ScreenProofTest draws the shared forms in the frame.
19. **A property's setter and a `setX` function clash on the JVM.** `var
    counterMode` with a private setter generates `setCounterMode(Z)V`; a
    `fun setCounterMode` beside it failed both builds. Name the function
    otherwise (`switchCounterMode`).
20. **A pushed schema version is frozen.** Anyone may have installed the test
    build; changing what version N creates crashes their identity hash. Add
    version N+1 instead (37 for billItemId).
21. **Defaults that name "who" must be the signed-in user.** `Counter.post`
    had `createdBy = null`, so every ticket read as the owner's; reports and
    shifts silently lied. Default to `Access.userName`, and test it.
22. **No safety copy, no replace.** A restore or merge runs only after the
    book is on disk as a copy (`DailyCopies.makeToday` returns the file or
    null; the phone's `Snapshots.keepNow` returns Boolean). A copy is named so
    it can never overwrite the copy being restored.
23. **Only damage is damage.** `BookHealth.classify`: SQLite codes 11/26 (or
    "malformed"/"not a database") replace a book; a locked, busy or missing
    library leaves it untouched (`CannotOpen`).
24. **Wrong-PIN counts are per account** (`Access.account`, `tryPin(account=)`).
    One shared count let a cashier's own right PIN clear the misses made
    guessing the owner's.
25. **Money boxes are calc boxes.** Shared screens use `CalcField`
    (screens/CalcBox.kt); Windows passes `calc = CalcKind.X` to FluentField /
    Outlined. A percent box is read with `Calc.evalPercent`, a discount with
    `Calc.evalDiscount`; a lone "10%" is never settled into 0.1.
26. **Counter mode is the book's word too** (`counter_used`,
    `owner_devices`, `Access.applyBook` on the computer): app.properties is a
    file anyone at the till can edit.
27. **Nine languages means nine.** A picker of languages is `CardLanguage`
    (shared: code, own-script name, RTL, Nastaliq only for Urdu), never an
    English/Urdu toggle — cards, posters and both platforms use it. Printed
    sheets on Windows use `PrintFonts.family` and mirror for RTL; new
    number/scale words go in for every language (VoiceEntry, NumberWords,
    DateWords' weekdays). A word not verified from a source is not shipped:
    Sindhi's 0-99 came from the Sindhi Language Authority's grammar.
28. **Digits: screens 0-9, printed sheets by choice.** Storage, typing, CSV,
    codes and screens stay 0-9 (`Digits`). Arabic/Sindhi/Farsi/Bengali sheets
    may print their own digits (`Digits.nativeOnPrint`, off by default),
    applied only at the one text call each sheet uses (`Digits.forPrint` in
    PdfRtl.drawText, the print helpers, receipts) so a sheet never mixes
    two digit sets. Indonesian money is `Rp 1.250,50` (`Format.money`).
29. **The shop has a country, never inferred from its language**
    (`ShopCountry`, kept with the profile and in backups; Pakistan for old
    books; asked once with the shop's name). Anything that differs by
    region reads it: WhatsApp calling code, currency and decimals, tax ID
    name, week start and weekly off, calendar, 24-hour clock, wallet
    hints, Rabi/Kharif, 14 August. Never key a region rule on `Currency ==
    "Rs"` again.
30. **Names sort in the reader's alphabet** (`NameOrder`), never by
    `lowercase()`: the JDK's Collator has no Urdu/Sindhi/Persian
    tailoring on Windows, so the order is the app's own. Counts are
    `<plurals>`; direction icons on Windows go through `Glyph`
    (flipped in RTL; `MonoTile` is gone); names and figures in a sentence are
    `Format.isolate`/`Format.ltr`.
31. **A row with a random uid never equals its copy.** Tests that compare
    entities read back from a backup or another book compare
    `copy(uid = null)` (BackupCodecDesktopTest failed on schema 38).
32. **The on-device migration test runs the newest Schema's lines too.**
    `StaffMigrationOnDeviceTest` compares migrated tables with Room's own;
    any new column or index on those tables goes into its list of
    statements, or the on-device run fails (55e79c5).
33. **On Android a statement starting "ROLLBACK" ends Android's own
    transaction.** A savepoint is rolled back with `";ROLLBACK TO x"`
    (LiveSync.tryOne), never `"ROLLBACK TO x"`.
34. **A replace-restore of a syncing book pauses live sync first** and ends it
    once through (resumes it if the restore failed): with the triggers live,
    the restore reached the other device as deletions.
35. **`INSERT OR REPLACE` gives a row a new uid.** Saving a row again keeps
    its uid (upsert by key), or the other device gets a duplicate.
36. **Any change to a DAO write's signature re-runs `scripts/gen_viewer_dao.py`**,
    a new parameter included, or ViewerDaoTest fails.
37. **A getter that builds a new object is never `===` to itself.** A test
    that compared one (LiveSyncReviewTest) passed only by chance.
38. **No `: . ; [ ] / < > \` in a backtick test name.** The JVM refuses them
    in a method name and the build fails at compile time.
39. **What a device sent is its own note, outside the book** (CustomerLink's
    `Place`): kept in the book, a restore or a second device believed pages
    were sent that never were.
40. **A counter never stays without the owner's PIN.** A book opened on a
    counter without one takes the PIN keys the device kept when the owner's
    PIN was last typed right there (`Access.ownerPin`); a restore keeps the
    access keys a copy says nothing of.
41. **Nothing that decides who someone is comes from a file anyone can edit.**
    The computer's device id is its MachineGuid (hashed); counter mode is
    the book's word too (lesson 26).
42. **A backup is written on the computer's own disk, then copied out.**
    Exported straight to a USB stick or Drive folder, it held the book's
    transaction for as long as the stick took, and the counter waited.
43. **One conversation, many relays.** A relay is added only when it passes
    `scripts/test_relay.py` like the others; a change to the protocol goes to
    all three in the same commit.
44. **Research before deciding, then decide once** (the owner, 22 Oct): "PHP
    only on Hostinger" was said from memory and was wrong (Business has
    Node.js, on demand); Upstash was planned before anyone checked that a phone
    cannot hold its key. Search first, give one decision, and say what changed
    if a verified fact changes it.
45. **Tell before doing** (the owner, 22 Oct): every build, push, deploy or
    new file is said first, in one line, then done. A tool call made in
    silence was refused.
46. **A key is a key for one use.** The book's key is the root only; each road
    gets an HKDF subkey and an AAD naming the road (`LiveWire.Road`), and the
    key never sits in plain in a file that is copied whole (`KeyAtRest`).
47. **A relay that counts writes is spent by quiet rounds.** A round with
    nothing to say must write nothing (no `seen` on every take): Cloudflare's
    free DO counts rows written, 100k a day, and 20 devices polling every 4 s
    would have spent it by noon.
48. **A lock that does not answer is not a lock that refuses.** `KeyVault`
    returns null only for "not this device's key" and throws
    `KeyLockUnavailable` for everything else; a null un-pairs, a throw waits.
    `runCatching { … }.getOrNull()` around a security primitive turned a
    Keystore hiccup into a wiped pairing and, on Windows, a plain key.
49. **A round's answer is for the book that asked.** The phone checks
    `KhataDatabase.isOpen(db)` before writing a round in; Room reopens a
    closed database on the next write, so a stale handle would have reopened
    the old file beside the restored one.
50. **A box's label follows every choice that changes its meaning.** The
    Zakat price box said "per gram" under a "Per tola" toggle; a gram's price
    read as a tola's put the nisab 11.66 times too low.
51. **A copy on the same disk is not a backup.** The computer's daily copies
    (written on opening, every hour, after sales) counted as backups, so the
    week-old reminder could never come.
52. **A status changes only from the state that allows it, in the DAO.** A
    screen that wrote a status over whatever the row held let a stale dialog
    mark a cheque the other device had cleared as bounced; reopened and
    cleared again, it posted the payment twice.
53. **A weight that does not fill still takes its share.** In a Row,
    `weight(1f, fill = false)` reserves its part of the space even for an
    empty child: Home's day was cut to "Sunday, 25 Oct…" beside no buttons
    at all. A part that should take only what it needs gets `widthIn(max)`.
54. **A dialog drawn in the window passes its keys through the window
    first.** The window's `onPreviewKeyEvent` runs before the scene, so F2
    typed in an in-window dialog opened a second form; `KeyActions` waits
    while `OpenDialogs.count > 0`.
55. **Material's bodyLarge line height is every Text's.** A Text that sets
    only `fontSize` keeps bodyLarge's 24 sp line: 13 sp rows stood 24 sp
    tall. Set the type scale once (`DeskTheme`), not text by text.
56. **A two-tone tile painted in one colour is a blob.** The phone's
    `ic_tile_*` draw themselves (two tones); only its one-colour glyphs
    (`ic_feature_*`, `ic_qr_scan`…) are tinted (`PictureBadge`, `Section.ink`).
57. **A `= runBlocking { … }` test must end on Unit.** JUnit refuses a test
    method that returns a value ("should be void"); a last line like
    `Counter.post(...)` (a Long) failed the whole class at initialisation
    (CounterReviewTest, 29 Oct 2026). End with an assertion.
58. **A row of buttons leaves nothing for the words beside it — and the phone is
    360 dp.** In a horizontal LinearLayout a `0dp`/weight-1 TextView gets only what
    two wrap_content buttons leave; in a Compose `Row` unweighted children are measured
    first and a `weight(1f)` Column gets the rest. On the owner's phone (30 Oct 2026)
    the cashbook's "Drawer not counted yet" ran down the screen a letter a line and the
    counter's total read "Tot / al / R". Words go on their own line above the buttons,
    and buttons sharing a row share it by weight with `maxLines = 1` + ellipsis. **The
    owner's rule:** what is Windows' stays Windows', what is the phone's stays the
    phone's, and only what fits both is shared — a shared screen is checked at the
    phone's width (and at 150% text, in Urdu) before it is shared, not only on the
    laptop's proof pictures. An action's own word is never cut with "…": where two weighted buttons
    cannot hold it at 150%, the button takes a second line (`maxLines=2`, 8 dp side padding; BC-288,
    the seal offer's "Chalu ka…" in the 25 Nov 2026 Roman Urdu proof).

59. **A hint is one line; a question longer than its box goes above it.** A one-line box cuts its
    hint at the edge, and which hints overrun depends on the trade (TradeVocab's examples), the
    language (Bengali, Indonesian longest), the text size and the phone (30 Oct 2026, the owner's
    photo of the product form). Long questions are labels above the box (`FormFieldLabel`,
    dialog_edit_product); narrow unit boxes say "Unit" (`unit_short`) and list the trade's units
    first on a tap (`TradeVocab.unitChoices`); a TextInputLayout's examples are its helper text.
    Under all of it `HintFit` (run by `TextFit.relax`, so every screen and every dialog that calls
    it) wraps any EditText hint that still does not fit, keeping the keyboard's Next/Done. Every
    layout inflated in code calls `TextFit.relax(view)`. **No `Widget.Material3` style in this
    MaterialComponents theme**: it finds none of its colours (a magenta edge, tiny text).
    **Every form box is boxed** (the owner, 30 Oct 2026: the bill's boxes looked professional, the
    product form's bare lines did not): a layout's box has `style="@style/EditorField"` (70 were bare in
    16 layouts), a box built in code goes through `FormBox.style` (which also runs HintFit) and a dialog
    body built in code is `FormBox.column` (side margins, 8 dp between boxes). A box in a
    TextInputLayout keeps that layout's own outline.

60. **A colour that stays dark at night is a fill, never a mark.** brand_green (#1B5E3A both ways) under white
    words is right; as text, an outline, a chart bar or a progress line on a night card it vanished (1.7-2.4:1).
    Marks take the night-aware `*_text` colour (brand_green_text, green_got_text; Compose `brandGreenText`), and a
    button's words take the colour its fill can carry, never a fixed white.

61. **A TextView's "start" is its text's, not the screen's.** Android aligns a TextView with no gravity by its
    paragraph's own direction: an English name in an Urdu row sits at the LEFT, against the amount ("Rs 4,000Test
    Supplier", the 31 Oct screen proofs — bills, expiry, documents). Every full-width or weighted TextView in the
    layouts carries `android:textAlignment="viewStart"` (227 added), except where gravity or a style sets its own;
    a new one needs it too. And a name beside a figure on a 360 dp phone at 120-150% text gets a few letters' width:
    the row calls `TextFit.stackWhenLarge(nameColumn, figureColumn)` (Khata list, Khata Report), which puts the
    figure under the name above `TextFit.STACK_SCALE`. `screen-proof.yml` takes 28 phone screens in four looks
    (English 150% day, Urdu 150% night, Bengali night, Indonesian 85%) to the `screen-proof` release — look at them.

62. **A shared-element row is hidden until its return ends — in a RecyclerView that row is recycled.** The Khata
    row that grows into the ledger (`RowToScreen`) is made invisible by the framework and shown again only when the
    fold-back finishes; a return cut short (the list changed under it) left it hidden, and the list gave the hidden
    row to another customer: a blank card-sized gap (the owner's photo, 1 Nov 2026). Every bind makes a row plain
    (`RowToScreen.plain`: visible, opaque, no transition name) and the list settles its rows after resuming
    (`RowToScreen.settle`). A party never written to reads "No entries", not "Settled" (`party_no_entries`).

63. **A `0dp` width means "let the constraints decide" only inside a ConstraintLayout.** Moving the Products
    band out of one into a LinearLayout (2 Nov 2026) kept its `layout_width="0dp"`: the band measured at no
    width, its words broke a letter a line, it grew taller than the screen and the list under it got nothing
    — the screen proof was blank in all four looks while every test passed (the screen opened, nothing
    crashed). When a view changes parent, every `0dp` and every `layout_constraint*` on it is re-read; and the
    proof pictures are looked at after any layout change (lesson 16), not only the checks.

64. **`$` in a Kotlin string is a template, in a regex too.** `Regex("%(\\d)\\$s")` read `$s` as a variable
    and the build failed ("Unresolved reference 's'", 266487c); a literal dollar in an ordinary string is `\$`
    (`"%(\\d)\\\$s"`). Python checks cannot catch it — no local Gradle — so a new regex with `$` is read twice
    before the push.

65. **Two rows that must agree are one thing.** A cash sale and the payment taken with it point at each other: they
    are written in one transaction, deleted and restored together, an edit of one asks about the other, and a purge
    clears the link. A backup made after one half was purged could not be restored (27688b8).

66. **`noHistory` and a result never meet.** Android 7-10 asks the phone's PIN on a screen of its own and returns
    its answer to the screen that asked; a `noHistory` lock screen was already gone, and the owner was locked out.
    The lock is tested on the oldest supported Android with a PIN-only phone.

67. **`inputType="numberDecimal"` filters by its own rule, not the language's.** Without `imeHintLocales` it passes
    0-9 and "." only: an Indonesian "2,5" became 25 in silence. Decimal boxes go through `DecimalBoxes` (run by
    `TextFit.relax`); a typed number is read by `Digits.parse`, never `toDouble`.

68. **A failing test hides everything after it.** Gradle stopped at `:shared:desktopTest` (CsvImportTest asserted the
    behaviour the same audit changed), so the app's tests never ran on 6a26212. A behaviour change and its test change
    go in one commit, and a green build is read only on the run that followed the fix.

69. **Measure against a book written the way a shop writes it.** The big book wrote each customer's lines side by
    side, and every read by customer looked twice as fast as on a real book, whose lines lie by the clock among
    everyone else's; lines drawn past today were clamped to now, and 70,000 of them sat "today". Seed by the clock,
    every run ending by now, and look at the day and month counts before believing a figure.

70. **On Android a big answer is read many times over.** A cursor's answer comes 2 MB at a time and the query runs
    again from its first row for each 2 MB: 275,000 rows took 10.8 s on the emulator and 0.67 s on the computer.
    Read big answers a slice at a time (`LedgerLines`, at most 400 ids — SQLite before 3.32 takes 999 values) or a
    window of time at a time, and measure on the phone, not only the computer.

71. **A suspend call only goes inside an inline lambda.** `joinToString { count(it) }` failed both builds
    ("Suspension functions can only be called within coroutine body"); `map { }` is inline.

72. **No heavy work inside a Compose page's drawing.** `remember(points) { PaymentHabit.forAll(points) }` ran on the
    window's thread; work it out in `produceState`/`LaunchedEffect` on Dispatchers.Default, as the phone's screens do.

73. **A DAO name is looked for before it is added.** `staffPaidBetween(from, to)` already summed the staff's pay for
    profit; a second one returning the day's rows failed both builds ("Conflicting overloads", 5a20ebf). As string keys
    (lesson 7): grep the interface for the name first.

74. **A local name hides the screen's own.** In `startReturn` a local `draft` is the ReturnDraft; the exchange's check
    `draft.isEmpty` meant the counter's ticket and failed the build (af5dd4d). Inside a scope with its own, say the
    screen's: `this@CounterSaleActivity.draft`.

75. **A `by` delegate needs its operators imported.** `var failed by androidx.compose.runtime.remember { … }` with the
    names written out in full still needs `import androidx.compose.runtime.getValue` and `setValue`; Photos.kt had
    none and :desktop failed ("has no method 'setValue'", 2d437cd). A file that starts using `by remember` gets the
    two imports first.

76. **A parameter made required is given at every caller, the tests' too.** `CashbookPane(dao, home)` and
    `ChequesPane(…, home)` were updated in Main.kt only; ScreenProofTest still called `CashbookPane(dao)` and
    :desktop:compileTestKotlin failed (ebccb87). grep `src/test` and `src/androidTest` as well as `src/main`.

77. **‹ › ( ) [ ] < > are mirrored by the text itself in a right-to-left page.** They are Unicode Bidi_Mirrored: in an
    Urdu line Android and Skia both draw "‹" as "›". The day book swapped them for RTL as well, so they were turned
    twice and both pointed inwards (the 2d437cd proof). A text arrow is written once, as for LTR; an icon arrow is
    what is flipped by hand (`Glyph`, `check_icon_direction.py`).

78. **A flow's "done" is written at its end, never at its start.** The language picker wrote "chosen" at step 1
    and the front door read it as the whole setup: a first run left at step 2 or 3 opened Home for good, its name
    and country never asked, and the unsaved country read as Pakistan (5 Nov 2026). Write "done" on the last
    step, route to the first unfinished one, and give an older install a way to count as done (`SetupProgress`:
    a "started" marker it never wrote).

79. **Whatever takes the keyboard as padding takes it out of what it hands on.** `KeyboardFollow.dialog` padded a
    sheet's content by the keyboard and passed the insets down whole; Material's sheet container (fitsSystemWindows)
    padded by them again, and on Android 15 the invoice sheet stood a keyboard's height above the keyboard, its form
    squeezed to nothing (6 Nov 2026). Hand children `withoutKeyboard(insets)`. And a test of "above the keyboard"
    passes a field 867 px above it: measure that the panel sits on the keyboard and the box is in the middle.

80. **Nothing read off the owner's photos goes into the repository.** Five customers' numbers and a customer's name from
    his photo of the Duplicate screen were written into a comment of a public file (6 Nov 2026), and the search tests
    had carried names from his real book since July; the whole history had to be rewritten (8 Nov). Say what a photo
    shows in words ("two numbers one digit apart") with made-up figures (0300 1234567, 0300 0000001) and made-up names,
    in code, comments, tests and commit messages alike — "shaped like the real book" means invented in that shape.

81. **A limit anyone can spend is a limit everyone loses.** A server-wide count an anonymous caller can use up (new
    shops an hour, files, one byte budget shared with live sync) is a switch that turns the feature off for every shop
    (7 Nov 2026: Waris vaults could stop live sync; throwaway shops could stop every khata link). Give each feature its
    own budget, cap what is new per day, let a shop spend only its own share, and sweep what was made and never used.

82. **A key in a copy is a key for whoever holds the copy.** What can be made again (Waris' W) stays out of every export
    and is made anew after a restore; a copy that leaves the owner's hands (secrets = false) carries no server's pass or
    keys (the customer pages'); a notice's tap carries a one-time ticket, never a fixed key — Android hands a task its
    first intent again from Recents.

83. **A phone cuts an icon to its own shape.** Android 12+ shows the splash mark inside a circle a third of
    the canvas wide (192 of 288 dp), and a launcher icon is cut to the phone's shape (a circle shows 72 of 108 dp,
    only the middle 66 dp is promised). The splash's rounded square and the icon's gold ring reached past both,
    so their corners went on some phones and not on older ones (10 Nov 2026, the owner's test phones).
    `scripts/check_icon_fit.py` (Strings CI) measures both; artwork is shrunk to fit, never stretched.

84. **`View` has no ELEVATION property.** Its animator properties are ALPHA, TRANSLATION_X/Y/Z, ROTATION(_X/_Y),
    SCALE_X/Y, X, Y, Z; `View.ELEVATION` failed both phone builds (11 Nov 2026). Elevation is animated by name
    (`PropertyValuesHolder.ofFloat("elevation", …)`) or through TRANSLATION_Z.

85. **A keyword is a whole word.** VoiceQuestion looked for its words anywhere in a sentence: "Saleem ka baqaya"
    held "sale" and asked for the month's sales, "Ali Wholesale" too, "Kalabagh" the profit, Urdu سودا the profit
    (12 Nov 2026, found while giving Hudhud names). Words match whole, with only the pieces their language joins to
    them (Arabic's article in front, Bengali's endings behind, an English plural of four letters or more); a phrase
    matches as a run of whole words; a phrase's words are set aside from name search only when the phrase is said.
    A chip's own label must be understood as its own question in all nine languages (HudhudWordsTest) — eight were not.

86. **A page that lets one child draw past its edges lets them all.** Home's root turned clipChildren off so Hudhud's
    crest could rise above his bar; the grid's ScrollView had clipToPadding off, so nothing clipped it any more and
    its tiles were painted past its own edges — under the morning greeting (12 Nov 2026, the 150% proofs) and over
    the header once scrolled. Taking clipToPadding="false" away did not help (4aee94d's proof still showed the
    tiles): a ViewGroup clips to its padding only when it HAS a padding. A scroll on such a page sits in a frame of
    its own, which clips it (`featureFrame`).

87. **An enum class is not a value.** `val w = VoiceQuestion.Window` failed every build of the tests ("does not
    have a companion object", 3b2e3de); import the enum and write `Window.TODAY`.

88. **A size set while a view is being laid out is drawn but never measured.** `doOnLayout { FitOneLine.fit(…) }`
    shrank the greeting's title inside the layout pass: View.layout clears the request the new size made, so the
    words were drawn on one line and the bubble kept two lines' height (a963f5d's proof). Change a size after the
    pass — `post { }` from the layout callback, as Home's balance does.

89. **A result comes back before its screen is resumed.** The voice-search box hands its words to onActivityResult
    while it still holds the microphone and the sound: Hudhud's quick answers (a choice of names) were said into that
    and lost, slow ones (a sum) came late enough to be heard, so "the speaker is on but he says nothing until Hear
    again" (the owner, 13 Nov 2026). Before the speaker or the microphone is used after another screen: wait for
    this one (`lifecycle.withResumed`, then the window's focus, then a breath).

90. **A recycled row keeps every transform an animation left on it.** A shared-element return, the platform's
    reenter transition and an item animator's move set translation, scale or alpha on a row; one cut off mid-flight
    and handed to another customer kept them — cards over each other and gaps between (the owner's photos, 1 and 13
    Nov 2026; making the row visible again was not enough). A row is made plain whole (`RowToScreen.plain`:
    translation X/Y/Z, scale, rotation, clip bounds, animation matrix), the list ends its animations before settling,
    and the first update after coming back has no item animator.

91. **Snackbar's swipe-away belongs to CoordinatorLayout.** A Snackbar (or a card shown like one) in
    `android.R.id.content`, a FrameLayout, cannot be swiped aside; the Saved card carries its own (`SwipeAwayLayout`).

92. **One spelling, two words in two languages.** "رقم" is a telephone number in Arabic and an amount of money in
    Urdu; "من" is "who" in Arabic and "me" in Persian; "کی" is "of" in Urdu and "when" in Persian; "آیا" is "came" in
    Urdu and a question's start in Persian; "تو" is Urdu's "then" and Persian's "you". Such a word is never put in one
    concept for everyone: the sentence's own language decides (`HudhudMind.arabicOnly`: no letter or little word only
    Urdu, Sindhi or Persian writes) or a phrase does ("دفتر من"). Found only by reading the app's own chip words in all
    nine languages — HudhudWordsTest holds them (13 Nov 2026).

93. **The shared module's plain Kotlin can be compiled without Gradle.** Maven is closed in this session, but Gradle's
    own `kotlin-compiler-embeddable` (2.0.21, in /opt/gradle/lib) compiles the pure shared files with two stand-ins
    (`words.W` and `hijriUmmAlQura`) and a small JUnit stand-in, and runs their tests in 15 s (13 Nov 2026: Hudhud's
    whole engine, 164 tests, before any push). Only plain JVM code: the app's Android files still need CI.

94. **A row added under a design is placed by the design's own arithmetic, never at a fixed height.** The 8 Nov address
    rows were drawn at fixed heights beneath sign-offs the designs had not moved, so a long address or an email touched
    the seal, the name or the phone on Fitr, Ramazan, Jumu'ah, 14 August, Adha and Thanks (13 Nov, review item M18).
    The foot is one pure piece of arithmetic (`PosterFoot.plan` / `column` / `stack`, `PosterFootTest`): a design hands it
    the top it may not pass (`topLimit`) and draws where it is told; a new foot row goes into it, with a test. The proofs
    are drawn with a long address AND an email, in Urdu (Nastaliq rows are 58 apart, Latin 48), brand mark on and off.

95. **Letter-spacing is for Latin.** A tracked word in Arabic script is pulled apart letter by letter, and in the desktop
    proofs Hindi and Bengali words split too ("बं द", "ছা ড়": the signs belong to the letter before them). `PosterKit.canTrack(text)`
    says whether words may be tracked — ask it before any `letterSpacing` on words (a phone number is digits and keeps its
    spacing). The phone's own text engine was not run for Indic scripts here; the rule costs a Latin-only look at most.

96. **A default that differs by region reads one property of the shop's country (lesson 29), and a saved choice is never
    overwritten by it.** The Hours poster's Friday-prayer row was on for every shop. It is now on by default only where
    `ShopCountry.oic` (the app's 28 OIC member states, Wikipedia 12 Nov 2026 — the same list as Hudhud's salaam, so the two
    cannot disagree); `PosterFields.fromJson` reads `optBoolean("prayerBreak", default)`, so only a field that was never
    saved takes it. A second list of countries for the next regional default is the mistake this prevents.

97. **A new use of a stand-in is drawn before it is trusted.** New stock's flat crate wears the shop's own trade emblem
    (`PosterEmblems`, generated from `ic_trade_*.xml`). All 25 icons use SVG arcs, which the desktop `gfx` PathParser (the
    android.graphics stand-in) did not know: the first draw threw "path command 'A' is not supported". Found by drawing,
    not by reading; the stand-in has arcs now. A new picture source is drawn for every trade and the four scripts.

98. **Anything scattered at random is kept off the text.** The background specks sat on the Hours card's words and read
    as bullets (the 13 Nov proofs). `PosterNewStock.drawBackground(keepClear = panel)` skips specks near a panel; a new
    design that draws a card over a scattered background passes the card's rectangle.

99. **A rule that gives way is proved three ways.** The Thank-you card's mark steps out of the frame when nothing else clears the
    seal (`PosterFoot.stack`, 13 Nov 2026). It is held by (1) a test that every layout that fitted before is exactly as it was,
    (2) pairs of pictures of the same poster showing that only the mark moved, and (3) a close look: the first stepped-out mark drew
    36 px of ink into a 40 px band and touched the outer border while the arithmetic passed — `PosterKit.mark(maxInk)`.

100. **A drawing test compares two pictures of the same poster, and is proved by breaking the code.** `PosterFootDesktopTest`
    compares the bare foot with the full one and the mark on with off, with margins measured on real renders (the foot's first
    ink row 1612 against the seal's bar 1604), so it does not care which font draws. Then the code was broken five ways on purpose
    (the old overlap, no clearing, the mark on the frame, always out, a wrong `nameHalf`) and the test had to fail every time. A test
    never seen failing is not yet a test.

101. **A phone number typed into a box is cleaned on the way in, compared by its last ten digits and kept only whole.**
    `PosterContact`: any script's digits become 0-9, only `+ - ( )` and single spaces stay, 24 characters at most; "0300 1234567",
    "300-1234567" and "+92 300 1234567" are one number, one digit apart is another, under 7 digits is never "the same"; a number
    that is not 7 to 15 digits is not kept, so a half-typed one is never drawn. The call number typed again as the WhatsApp number
    is the call number with its chat mark, not a second line.

102. **When a list can grow, the test names every member.** `NewStockWordsTest` places each `Trade` in one family on purpose and
    fails for one that is unplaced or placed twice: a trade added to the picker breaks it until somebody decides what its poster
    says, instead of quietly saying "new stock has arrived" for a barber (as `HudhudBook.screenOf` does for the feature sheets).

103. **A limit is measured before it is written down.** Phase 1 said the poster proofs used "the container's fonts, not the app's";
    one render with the font folder and one without (258,577 pixels differ) showed they use the app's own files. What the harness
    really cannot show is Android's text engine (Java2D shapes the text) and a real phone — that is what is written now. A wrong
    limit sends the owner looking for a fault that is not there and away from the one that is.

104. **A clone made for one branch knows one branch.** The poster session's clone could not see kmp-desktop-16 moving, and a
    merge check against a stale ref would have passed. Before any merge check read the live head (`git ls-remote origin <branch>`)
    or fetch the branch by name (`git fetch origin <b>:refs/remotes/origin/<b>`).

105. **In a perceptron a tie is a mistake.** With every weight at nought every meaning scores the same; a rule that learnt
    only when a wrong meaning scored strictly higher would never have learnt anything (`HudhudSense.learn`: `bestScore >= own`).

106. **A model learnt for the phone is learnt the same way on every computer.** `Math.log` may differ in its last bit from one
    machine to another and a hash set's order from one run to the next: Hudhud's sense uses `StrictMath.log`, sorted features
    and `Random(313)`, so CI learns the very asset the app ships (HudhudModelTest). A change to the bank, to
    `HudhudSense.features`, or to how HudhudMind or VoiceQuestion read a sentence is learnt again (`HudhudModelTest.main`
    writes the asset) in the same commit.

107. **A learnt sense is measured on sentences it never saw, and its thresholds come from that measure.** The 1,170 held-out
    sentences (`heldout.tsv`) are never learnt from; on them the sense read 72% at first and 91% with the rules now. Every
    threshold in `Hudhud.decide` is the held-out set's own figure (what share was right at each certainty), not a guess.

108. **A sense is surest where the words say least.** It was sure of "money collected" for "Ali ki aakhri wusooli" and of a
    shop's figure for "a customer's number": the words for the fact were there, the person was not. A reading that names
    somebody, or asks somebody's fact with nobody named, stays the rules' unless the sense agrees about the person
    (`namedBy`, `Ask.NeedName(facet)`).

109. **A short name is also a word.** In Arabic "Ali" folds to the letters of اللي, عليه and عليا: a book with an Ali read
    Arabic sentences as him. A name is said surely only by a word of it of four letters or more that is no word of the
    language, or by two of its words (`namedSurely`); a person carried on from the last answer must be in `before`.

110. **A view added to a window is placed after the window lays it out.** Hudhud's flier was set with `setX` before its first
    layout, and a start gravity then hung it from the right edge in Urdu and Arabic: hang it from LEFT|TOP and place it in
    `doOnLayout` (HudhudActs).

111. **What the rules know about a language, the learnt sense must know too.** HudhudMind took Arabic's joined article
    off ("الرقص" is "رقص"), the sense's features did not: to it "الرقص" and "رقصة" shared nothing but "ال", so "هل
    تستطيع الرقص" was read as the bank's one "هل تستطيع الطيران" — flying. Giving the sense the word without its article
    (`HudhudSense.articleless`, Arabic sentences only) took Arabic's held-out reading from 83% to 92% with no new
    sentence. Look for such a gap in the code before writing more of the bank — and never write bank sentences to fit
    the held-out misses: that measures memory, not understanding (13 Nov 2026).

112. **A sense learnt again is checked against the app's own chips, not only the held-out set.** Every retrain moves
    every language a little; the Arabic one passed 155 shared tests and the held-out floor, then failed CI on one Farsi
    chip (HudhudWordsTest is a desktop test, it reads the app's strings.xml) — no APK that day. It runs locally without
    Gradle (lesson 93): stub `Words` as a plain interface with a `desktopWords` that opens
    `app/src/main/res/<folder>/<file>`, copy XmlWords without its `expect` line plus a plain `pluralCategory`, compile
    with HudhudModelTest and HudhudWordsTest, run from `shared/`. Run it after every retrain and before the push. And when
    a chip is misread, ask first whether the chip's own words say two things ("Money in" is the Cashbook's button) (13 Nov 2026).

113. **A borderless ripple belongs to a background, never a foreground.** As `android:background` it is drawn on the
    nearest parent's surface, a circle; as `android:foreground` it is drawn in the view's own canvas and cut to the
    view's rectangle — on Hudhud's stage a grey box behind a character (the owner's video, 13 Nov 2026). A character
    answers a touch with its own movement; a focus ring is for the keyboard.

114. **Two drawings swapped quickly are frames of one motion only if they line up where the eye looks.** Hudhud's wing
    beat swapped two poses whose heads were 9 dp apart: the eye followed the head and saw shaking, not wings. Measure the
    offset (match the heads), draw the frame shifted by it, and check by overlaying the two (13 Nov 2026).

115. **What lands on a view follows it while in the air.** A landing place worked out at take-off is stale as soon as
    the layout under it changes (a sheet that fits its content shrank while Hudhud flew). Move the flier's layer with
    the target before every frame (a pre-draw listener), and ease the layout change itself (13 Nov 2026).


116. **A retrain is judged on the owner's kind of question, not only the held-out set.** Adding AI-written how-to
    sentences to the bank raised the held-out set by four and dropped the owner's own list from 55 to 47 (14 Nov 2026);
    it was reverted. `HudhudOwnerSetTest` holds his sentences with floors.

117. **Filament's UiHelper says 0×0 when a TextureView is attached again.** `TextureViewHandler` calls
    `onSurfaceTextureAvailable(st, 0, 0)` for a surface that already exists, so the poster's live 3D kept a still's
    projection — the clock went up and to the right, magnified. Take the view's own size (`LiveSize.pick`) and project
    again whenever the size the camera was set for differs.

118. **A reading made on purpose is protected from the sense.** A help page is MEDIUM ground and the sense at 0.60 turned
    "bill banao" into a count of supplier bills; deliberate routes are listed in `decide` (`featureNamed`, the new asks).

119. **What an automation says in detail, the daily sweep must not say again.** Cheques and expiry were told by the bell,
    by a daily sweep and (once automations existed) by an automation: three notices of one thing, each with its own idea of
    "due". One rule decides what is due (`ChequesDue`, read by the bell, the count and the notice) and one mapping says
    which sweep notice an automation covers (`Automations.coveredBy` / `leftToAutomations`, both platforms); a notice an
    older build left behind is cancelled, and the sweep speaks again the day the automation is switched off. A new
    automation that overlaps a sweep adds its line to that mapping in the same commit, with a test that the three agree.

120. **The owner's own check logs are read by class, never copied.** The check log (`HudhudCheck`/`CheckLog`, More →
    Hudhud's voice) holds his real customers' names and his recogniser's garbles. It stays in the app for him to mark
    Right/Wrong. What comes out of it is the CLASS of each miss (a question word read as a name, "mujh par", a polite
    wrapper) with made-up names, never a row (lesson 80); the bank and the anonymised log test hold only invented ones.

121. **A narrow ask gets a strict reader, not a retrain; a date nobody can prove is asked, never said.** Hudhud's history,
    his own story and the matters of faith (14 Nov 2026) are read by `HudhudStory` and `HudhudFaith` over `StrictWords`: a
    sentence is theirs only when every word is the topic's own or a little word that asks nothing, by whole words and never
    by sound, and never when it holds a word of the book (`StrictWords.BOOK`); a name (Muhammad, Nabi, Ali) is read as a
    matter of faith or of history only when the book has nobody by it. `HudhudMind`, the bank and `sense.bin` were not
    touched, so nothing the sense learnt moved (lessons 106, 111, 112, 116). A date goes into an answer only when a record
    proves it (`AppHistory`): the repository's first day is "the first work saved", never "made on"; the day the app first
    came on Google Play is not in the records, so only the two days that are (Google's production access, and "public by")
    are said and nothing between; and the word is "published", never "launched", in any language (`check_strings.py`'s
    `history_failures` fails a launch word, or a name for the queen, in those keys).

122. **A word of the ask is not a part of a name.** The private note's word is also in a customer's name ("Note House"):
    bare "note", "uska note" and "my notes" found him, and "Note House" alone became a note ask (found by the way test's
    first book with such a name, 14 Nov 2026). The ask's own words are taken out of the sentence before a name is looked
    for (`HudhudNote.isNoteWord`, `Hudhud.noteAsk`); a name that holds the word is the customer unless the sentence has more
    of the word than the name has or says whose (niji, uska, mera, kis kis). Any new concept word — a figure, a feature, a
    facet — that a shop may also have in a name gets the same care and a book with such a name in its test.

123. **`internal` belongs to a module, and :app is another module.** `internal object HudhudNote` in :shared could not be
    seen by :app, which calls it; a public member that exposes an internal type must itself be internal (`HudhudNote.Read`,
    `read` and `isNoteWord` are internal, `linesOf` and `secretsIn` public). The local harness (lesson 93) compiles the
    shared files as one module, so it cannot show this: read each call made from :app against the visibility of what it calls.

124. **A comment that says what something carries is checked against the code that carries it.** `PartyNote`'s note and
    `showPartyNote` said a helper's copy of the book carries the private note — `BackupCodec` writes it only with `secrets`,
    and a helper copy is `secrets = false` — and `HudhudGate`'s note said the shop's country was not behind the gate while the
    code gates it. Hudhud answers from what the book holds: believing the first comment he would have said "no note is
    saved" on a phone whose copy cannot hold one. Read the line that makes the copy, the export or the gate, not the comment
    above it, and correct the comment in the same commit.

125. **A checker that holds a list to the code protects against drift; it proves nothing.** The catalog
    (`scripts/gen_hudhud_catalog.py`) fails for a column nobody decided, a screen, tile or More entry with no decision, a
    secret told, a gate looser than its own screen's; it cannot say that a `READ` is true. Its `--explain` finds a column's
    name anywhere in Hudhud's code, with false hits. Every `READ` line is read by hand against the reader before it is
    written, and a column nobody has read is a `GAP`, never a guess.

126. **A new test is broken on purpose once, one change at a time — as deep as the feature's importance number says
    (lessons 100 and 127).** The note's
    code was changed 17 ways, one each on a private copy (a constant, a word list, a condition, a carried name); 15 failed a
    test at once, two survived the 41 — a name said by one of its words with a marker ("house ka niji note"), and the edge
    where nine digits all told make a number (eight are a day) — and each has its own test now. Run the variants in the background while something else is checked; one compile and run is about a minute with
    Gradle's own compiler (lesson 93), so the whole pass costs a few minutes, not an afternoon. That depth is for a feature
    graded 8-10 (lesson 127): the note was a small ask, about a 6, and the whole feature took three to four hours. A 4-7
    feature breaks only the guards that decide what it refuses or who may see it, re-runs the survivors alone (lesson 129)
    and stops; a 1-3 breaks nothing.
127. **The importance number sets the depth; the work is always finished (the owner, 14 Nov 2026, said it twice).** The
    private note was a small ask and took three to four hours, because it was given the depth of a money feature: misreading
    guards in nine languages, a catalog check of 392 columns, screens and menus, 43 tests with 17 deliberate breakages, CI
    waits of forty to fifty minutes. He asked why, when a supplier bill (products, batches, ingredients) is far bigger, and then
    said I had not understood (lesson 132): the rule is not "be faster" and not "do less" — judge each function's importance,
    work to it, finish it all, and do nothing twice. Before a phase say its number from 1 to 10 and the estimate. Ask: does it
    touch money, stock or private data? does it change or delete something? is it used every day? is it the owner's own
    priority? 8-10: deep research, class by class, every check, the guards broken one at a time (lesson 126). 4-7: a good
    reader or screen, its gate and one or two tests. 1-3: the build and one test. The number sets how deep, never whether it
    is done and never whether it is professional, and it comes from what the function does, not from its kind (a "setting"
    can be a 3 or an 8). An estimate that is passed is said before going deeper. The calibration is under "Working with the
    owner".
128. **Look for what already exists before writing anything: a test, a check, a helper, a string, a list, a lesson.** The same
    mistake has cost builds and bugs in different clothes — a DAO read with an existing read's name (73), a string key that was
    already there (7), a second list of countries for a regional default (96), three notices for one cheque (119). On 14 Nov
    2026 the owner made it a rule: no work done twice. Before starting, search the code and the tests, `git log --grep`, the
    steps of `.github/workflows/strings.yml`, the Hudhud catalog and this file for what already answers the need, and extend
    it or point to it. The plumbing is common — one local harness, one catalog, one gate — so a new feature gets no module of
    its own for its tests. A lesson that turns out too broad or wrong is amended where it stands (126 said "even for a small
    feature" until 127), not contradicted by a new one beside it.
129. **A guard that another layer also enforces survives its own removal.** The look reader's guards (no figure, not too many
    words, "?" asks, a size word in a theme sentence, "off" flips only what it names, an adjective with "set" is a level) were
    each broken on a private copy: seven stayed alive through 47 tests, because HudhudMind, the sense or the caller's
    `calling` check refused the same sentence anyway. Every test went in at `Hudhud.understand`, where the layers vote, so a
    guard taken out changed no result. For each guard write one test where only that guard can refuse — the reader called
    directly with `calling = { true }`, a sentence in no other layer's words (a figure, a sentence over the word limit, Arabic's
    "؟") — then re-run only the survivors: six new tests killed all seven. A survivor is a missing class of sentence, not a
    flaw in the mutation. A clause no caller can reach (`ruled is Ask.LookDone` in `decide`: the app makes that card and it
    never passes through `understand`) is dead code: delete it, do not test it.
130. **A command that changes a setting is decided by a pure function of the setting's current value, and every change can be
    taken back.** "Bara karo" twice, "large" when it is already the largest, "dark mode" when it is already dark: the words
    cannot say what an order means; the value and its edges do. `HudhudLook.read` turns words into a `Request` (Show, SizeTo,
    SizeStep, ThemeTo) and does nothing; `HudhudLook.plan(request, current)` answers Change, Same, Limit or Show; a change
    carries `Made(from, to)`, so Undo is `reversed()` (its card says it was taken back and offers no second Undo). What the
    tests hold: a step word is one step and an absolute word a level, the two never mixed ("bara karo" in Roman Urdu, Hindi
    and Urdu is a step, English "large" a level, an adjective beside "set" or "rakho" a level even with a doing word); the
    setting's bare name with "mode" is an order and a "?" or a question word is a question; "off" flips only the theme it
    names; two settings or two values in one sentence, a figure and a "how do I" are not read at all. One setting at a time,
    never guessed. (The shared logic only; the phone's side is lesson 134's.)
131. **A test run's verdict is the summary line, read from the whole output in a file.** The local harness (lessons 93, 112)
    cut its output at sixty lines unless told otherwise; a full run of 23 classes is 456 lines and says "OK (324 tests)" only
    on line 455, so a cut screen shows dots and no verdict — or hides a failure below the cut. It also compiles only the test
    classes it is given: one not named is not run and not reported (HudhudWordsTest needs the Words stand-ins and has its own
    runner). Send the output to a file with the limit raised, read `^OK`, `^Tests run` and `^FAILURES`, and check that the
    classes that ran are the classes that exist. For a run of variants (mutations, deliberate breakages) read each variant's own
    line in its results file before saying killed or survived, and say "pending" for one still running.
132. **When the owner says "you did not understand", say his rule back in his own measure, with one number and one example
    from his own work, and write it where the next session starts.** On 14 Nov 2026 (19:08) he asked why the private note took
    three to four hours; I gave the reasons and then offered tiers by the kind of feature. At 19:15 he said again that I had
    not understood: the rule is the function's importance, its grade, never its kind. I had turned his rule into my own measure
    (types of feature, my list of checks). What he needed was one sentence in his words — "supplier bill = 10, text size = 4;
    the work is finished either way, nothing is done twice" — and in the same hour it went into "Working with the owner" and
    lesson 127. Answer a "why was it slow" in a few lines, say the rule back, then change how the work is done; do not defend
    the old work and do not ask what he has already answered.
133. **Run every step of the Strings workflow locally before the first push.** The Hudhud round of 14 Nov 2026 was pushed with
    none of its steps run: the workflow failed at its second step (three thin lines read as light-at-night fills) and, because
    a workflow stops at its first failing step, skipped the rest. Running the others by hand found two more — the send plane
    missing from the icon-direction check's list of pointing shapes, and the computer's poster copies stale since an earlier
    commit (9496dbc). One push shows one problem; running everything shows all three. The list is the steps of
    `.github/workflows/strings.yml` (13 that day: strings, dark colours, dark pairs, PDF right-to-left, icon direction, icon
    fit, the four generated-copy checks, the bank, read-only, the catalog): read the file, do not recall it, run all of them
    in one go, and fix what fails in one commit. A generated copy is re-run whenever its source file is touched.
134. **A change that rebuilds the screen takes the screen's open sheet with it: the new screen shows the answer, from a note kept
    outside the old one.** Hudhud's look orders (the text size and the theme, 14 Nov 2026) end in the phone rebuilding the screen
    his sheet is over — a text size is read when a screen is built, a theme that turns the screen from day to night is rebuilt by
    AppCompat, and the manifest has no `configChanges` — and `DialogLife` dismisses a sheet with its screen, so a card shown by the
    old sheet would be shown to nobody. `HudhudLookDoor` is the one place a look is written (`check_hudhud_readonly.py` refuses it
    in every other file of his): it writes the setting, leaves a short note in memory (what changed, the words that asked for it,
    whether that sheet may speak; ten seconds, never in the book, a backup or a sync) and asks for the rebuild; the new screen's
    `BaseActivity.onResume` calls `HudhudLookDoor.resume`, which — when the screen is the same kind and the old one is gone —
    opens his sheet again with the card and its Undo. A change that does not rebuild (a theme from "same as phone" to the one the
    phone is in) is shown at once by the sheet that made it, and a rebuild that never came is shown after 1.5 s. The card says where
    the phone stands now, never what the order said (`lookDone` reads the setting again); an Undo is the same door with the change
    reversed, so a taken-back card offers no second Undo. A state a rebuilt screen must keep does not live in a field of the screen
    (lessons 39, 89) — here it lives in the note.
135. **A scripted edit of several files keeps each file's text under its own path, and is read back after it ran.** A helper that
    decided which file an edit belonged to by comparing strings with `is` applied one of the four door edits, wrote the other
    three into nothing and printed "ok" (14 Nov 2026); only a `grep` of the result showed it. Validate every anchor first
    (lesson 9), key the texts by file name, and after the script look at the lines that must have changed.
136. **A name across scripts is met on the letters, not on two lossy folds.** "बशीर" and "Bashir" meet through the Latin letters the Indic or Arabic word reads as (`HudhudNameBridge`); two folds that each lose something agree by chance. A tie between several names is a choice (`resolveNames`), never a guess (15 Nov 2026).
137. **A concept word that is also a name is soft in every script, and a soft word yields only to a question it makes itself.** Malik, Store, Din and their Urdu, Hindi and Bengali spellings: found as a name only when no concept reads the sentence.
138. **A word that calls or befriends can also be a name** (`CALLS_AS_NAMES`: bhai, jan, dost…): soft, only the listed words, and "bhai jaan" alone is an address, not a customer.
139. **A loose cross-script match must not name a man or a product when the word is an ordinary word of the language** (`HudhudSense.knowsWord`, `ordinaryWord`): the sense has seen the word often as a word and never as a name. Held-out 1067 of 1170.
140. **The search's script-blind sound fold also made ordinary words names** (Hindi "बात" = Butt, Bengali "উড়ে" = Urea): `foldBlocked` keeps that route shut for ordinary words, and one reusable sweep over the nine languages serves every list (customers, products, anything later).
141. **A greeting's first word written without its article is a name too** ("سلام" / "اسلام" / "Aslam"): `salaamHeadRead` decides by the whole head of the sentence.
142. **A courtesy the sense learnt as the whole sentence must not overturn a question the rules read.** `STOP_SET` holds question and book words, so it is no list of little words. A courtesy label (salaam, hello, thanks, bye) stands only when the sentence is courtesy-only (`courtesyOnly`/`asksBook`); a greeting or thank-you word is quiet (`COURTESY_WORDS`), never sound-matched, and never shown to the sense in front of a question (`senseHeard`). Bias on purpose: a greeting plus a real question is the question; "thanks Ali Raza" is the customer. `HudhudCourtesyTest` holds 11 rows in nine languages with the courtesy word in front and behind.

143. **Room parses every @Query with its own SQL grammar, stricter than SQLite's.** An alias named `first` ran in SQLite 3.53 and failed `:shared:kspKotlinDesktop` ("extraneous input '('", 15 Nov 2026) because FIRST is a keyword to Room. Name aliases `firstAt`, `lastAt`, `total` — never a bare SQL word — and remember that a local sqlite3 run proves nothing about Room.

144. **A percent of progress is a count of the owner's own list, never a feeling.** On 15 Nov 2026 I said "about 55%" for the
    finalize plan after an earlier "6%" the same day; the second number had a different, unwritten denominator, and he read it
    (rightly) as steps skipped. Say progress only as "N of M items of the list, accuracy X% of his own questions against his
    target", and say what is not counted (real-phone tests, the lists he has not sent). A number that jumps is not believed.

145. **A new rule is judged through the whole pipeline, never by the rules alone.** `byRules` read "Kaun sa bill baqi hai" right in its own
    test while `decide` handed it back to the sense (15 Nov 2026): the owner's list moved by 2, not 22. A rule the sense may overturn goes into
    `featureNamed` or its own guard in `decide`, and its test calls `Hudhud.understand` with the sense attached and the page list.

146. **A reader that fires first takes the sentences of the readers after it.** The counter's staff question ("kis cashier ne sab se zyada becha") was read as a staff record
    because that reader came first (15 Nov 2026). Order readers by how narrow they are and run the whole set after every merge, not each reader's own test alone.
147. **A review's sentences are kept, not thrown away.** The 1,115 of 15 Nov are `review_d.tsv`: the ones read as meant are held to their exact reading (`HudhudReviewSetTest`), the
    rest are listed to be promoted. It costs a test run, and it finds the next fix that costs another class. Helpers save time, not tokens.

148. **A guard that keeps the rules' reading from the sense must ask whether the rules read it from a stated cue.** The money-side
    guard first kept every TO_GET the rules gave; one of them came only from a bare word of debt ("كم علي من ديون"), which the sense
    had been placing right, and the review set caught it turning wrong (16 Nov 2026). Protect a reading only where the sentence
    itself says it (`VoiceQuestion.sideSaid`); leave the defaults to the layer that was getting them right.

149. **Every bug class goes into the register with its test, in the same commit as the fix** (the owner, 16 Nov 2026).
    `docs/bug-classes.tsv` lists each class, its root cause, the guard in code and the test that holds it;
    `scripts/check_bug_classes.py` (Strings CI) fails when a named test or guard does not exist. A class with no test says
    `NONE` there: that row is the honest backlog, never a test invented to fill it.

150. **An imported balance is owed money, not a sale.** The CSV import wrote opening balances as ordinary "I gave" rows and
    every sales figure counted them on the import day. A row's meaning that the figures must read goes into the row
    (`entryKind`), and every query that counts sales says which kinds it takes.

151. **Score the entity, not only the meaning.** The review sets held 2,115 readings "right" while 14 put the money on the
    wrong side and none checked an entry's amount: they spelled only "Ask:Figure" or "Entry" (16 Nov 2026). `HudhudEntityMetricsTest`
    reads the side, amount, person, product and days of every labelled reading, floors the wrong ones per set, and is lowered with
    every fix. A guard that keeps one side from the sense must be run against it too: the first payable guard turned the Farsi
    "biggest debtor" and a Bengali "owes me" the other way, and the same test caught both at once.

152. **A generator that scans source text scans the comments too.** The phone's WordIds collects every `W.x` in the shared
    sources; a doc comment that said "`W.x`" named a string "x" and the phone failed to compile (16 Nov 2026, BC-105). It now
    skips comment lines, and `scripts/check_word_keys.py` (Strings CI) holds every key the shared code names to values/ in
    seconds. Any build-time scan of names (WordIds, the catalog, the readonly check) is checked against comments before it is trusted.

153. **A deliberate breakage runs on a committed tree.** `git checkout -- file` to undo a mutation also threw away a helper's
    uncommitted edits to the same file (16 Nov 2026); they were found missing and written again. Commit (or copy the file
    aside) before breaking anything, and let `mutate.sh` put the file back.

154. **`HttpURLConnection.disconnect()` from another thread waits for the read it should end.** A server that sent its
    headers and then stayed silent held the kill-switch read 4 s past a 1 s deadline, and the seal's 45 s deadline held only
    between reads (17 Nov 2026, found by a test written to kill a surviving breakage). A whole deadline cuts the connection on
    a daemon thread of its own (`Rfc3161.cut`) and the caller stops waiting; a test with a stalling server holds it.

155. **A figure counted by who wrote a row needs the writer on every row, kept by every edit, and the rows another rule
    counts left out by their link.** A shift's drawer counted only its person's tickets (17 Nov 2026, L108): cashbook rows
    had no writer, and a khata entry's writer was set by the forms, not the door. The writer is now filled at the one
    insert door (`EntryWriter` in `insertEntryNumbered`, `insertCashEntryAudited`), kept by `updateEntryWithItems`, and
    the counter's rows are left out by what points at them (a ticketless return's refund has no saleId — "saleId is null"
    alone would have counted it twice). A row with no writer (the owner's, or older than the column) is nobody's: it
    stays where it was counted before, never guessed into a drawer.

156. **SQL's LIKE is blind to case and its `_` is any letter.** A test listed the uid indexes with `LIKE 'index_%_uid'`;
    schema 46's `index_sales_heldUid` matched it (Uid = uid, `_` matched anything) and the test failed for a name that
    was not a uid index at all. A name pattern that must match exactly is a `GLOB` (case-sensitive, `*` and `?`).

157. **A bitmap a view was given is never recycled by hand.** The poster's design pager showed a thumbnail as a
     page's placeholder; drawing the thumbnails again recycled the old one while that page still showed it, and the
     next frame ended the app ("Canvas: trying to use a recycled bitmap": Play's crash of 4 Nov 2026 on Android 16,
     the first in production). Android frees a bitmap's pixels with the bitmap since Android 8; `recycle()` is only
     for a bitmap no view, row, page or fading dialog was ever handed. `check_repo_guards.py`'s
     `shown_bitmaps_never_recycled` holds it by name (an alias such as `old = shown` is not followed, so write the
     rule beside such a place too).

158. **A layout made for a full page is checked with every part taken away.** Five poster designs were set at fixed
     heights for a foot with a call button and an address; a shop that shows neither got the same body in the same
     place and the lowest quarter to a third of the picture empty (the owner's photos, 19 Nov 2026) — and the 13 Nov
     round had proved only that a FULL foot does not overlap. What is optional says how much room it does not need
     (`PosterBody.foot`), the body takes it (the hero grows a little, the gaps open), and the test draws every state:
     nothing, name only, number only, everything. A design is looked at in its emptiest state first.

159. **CI's pictures can be read from here: through the release-asset REST call.** `gh release download` is refused
     (it speaks GraphQL), and a run's artifacts live on a host this session may not reach, but a release asset comes
     back with `gh api -H "Accept: application/octet-stream" repos/<owner>/<repo>/releases/assets/<id>` (ids from
     `releases/tags/<tag>`). So the Poster proof workflow (run by hand: `actions/workflows/poster3d-probe.yml/
     dispatches`) shows the real Filament render and the video's frames (ffmpeg is here). The 3D gold was tuned that
     way in three runs, each looked at and measured (19 Nov 2026): a look is never tuned blind when CI can draw it.

160. **A view laid over a picture is hung from LEFT by name, and a screen is looked at the way the owner reads it.**
     A FrameLayout hangs a child with no gravity from its START: in an Urdu, Sindhi, Arabic or Farsi window that is
     the right edge, and `leftMargin` is then never read. The posters' live 3D hero stood its own left margin to the
     right of its place on the owner's Urdu phone (19 Nov 2026: the clock 88 px off on a 500 px poster), and the
     statement's stamp was placed the same way. Every proof until then drew the poster's PICTURE (`PosterImage.draw`)
     or an English screen; none went through the screen's own live layer in Urdu. `PlaceAt.params` names the side, a
     repo guard refuses a `leftMargin` anywhere else, and the screen proof now runs in Urdu and measures the view.
     (Lesson 110 was the same class for a view moved with `setX`.)

161. **One thing on a screen is drawn from one source.** The poster's design was drawn three ways: the page, the
     small picture and the live layer each built their own input, and only the live one had the 3D hero and the
     owner's words, so the strip showed one mosque and the big picture another and a chosen design changed under the
     eye. Every place that shows a design now takes `pageInput` and `heroShot`; a layer that comes up over another
     waits for its content's first real frame (`HeroStage.liveFrameUp`), never for a guessed number of frames.

162. **What a cache lets go is decided by what is on show, not by what was asked for last.** The poster's pages sat
     in an LruCache of 5; the pager binds the chosen design, two either side and sometimes one more, and the chosen
     page, drawn first, was the least lately asked for: the sixth page pushed out the one on show, and nothing asked
     for it again. `PosterPageKeep` keeps by nearness to the chosen design, whose own page never goes. Found only
     because the proof WAITED for the page and said what it was waiting for (`Proof.state`): a test that only looks
     at a screenshot would have passed, the live layer covered the hole. When a proof times out, make it say the
     screen's state before guessing: a guess was wrong here before the state (a finished job, no page) and the log
     (five pages asked on every opening, the cache's whole room) pointed at the cache.

---

163. **A learnt reading is held by its rules, or it is held by one shuffle.** Learning Hudhud's sense again from the very
     same bank with another seed (314, 315 for the app's 313) moved the owner's short list by up to 10 of 200, changed 18-28
     rows of each review set and failed about 25 guard tests — a money side and an order to a machine among them (23 Nov 2026,
     BC-240). Every floor was measured at one shuffle. What must never move (which way money is owed, a write ordered of the
     machine) is said by the rules, and HudhudSeedSafeTest learns five other senses to prove it; everything else is expected to
     move at a retrain and is re-checked then, row by row. Before any retrain: measure two other seeds first, so the change
     the data makes is not mistaken for the change the shuffle makes.

164. **A scripted insert is placed by structure, then compiled.** A new function was put "before the doc comment above
     `fun items(`" by searching backwards for `/**`; the nearest one was a field's comment inside a data class, and both
     builds failed (25 Nov 2026, CashFlow.load). Anchor an insert on a declaration line (`    private const val`, `fun`,
     `object`), and compile the file before the push (lesson 93: a single shared file compiles here with stand-ins for
     the DAO in seconds, as `/tmp/cfstub` did).

165. **A model that changes shape takes its thresholds with it.** `Hudhud.decide`'s certainties (0.95 to turn the
     rules, 0.60 to answer, 0.30 to guess) were measured on one perceptron (lesson 107). The 15-seed ensemble of 25 Nov
     2026 is surer: right only 68% of the time at 0.95-0.97 on the held-out set, so it turned thirty of the owner's own
     readings ("Cash kitna bacha hai" became the month's profit) while the held-out figure rose 1,076 -> 1,100. A retrain
     that changes the model's kind (an ensemble, another learner, another feature set) measures its certainty-to-accuracy
     table on the held-out set again and re-derives every threshold from it (`SENSE_FIRM_TURN` 0.99, BC-289), and is
     compared sentence by sentence with HEAD on the owner's lists (`comm` of the two miss lists), not only by count.
166. **A sum with a "not" or a "still to" is no movement, and a side nobody said is asked.** The entry readers took any
     amount with a verb as money that moved ("nahi diye", "lene hain", "dunga" opened entries, one dated yesterday), and the
     side default answered sentences that run both ways ("Kitna qarz baqi hai"). `VoiceQuestion.moneyNotMoved`, `saysFuture`,
     `shopWillPay` and `sideUnsure` decide by words in nine languages, on Hudhud and the Khata microphone alike (Marhala 1,
     25 Nov 2026, BC-318..325). A class is kept the same in every language even when one set's label disagrees, and the
     disagreement is reported to the owner, not fitted.
167. **A threshold is judged by what it changes on the owner's lists, not by its precision on the bank.** Out-of-fold
     calibration (`scripts/hudhud_calibrate.sh`, folds by paraphrase family across scripts) proposed per-meaning gates that
     cut the owner's 1,000 list from 812 to 801-804 and fixed none of the four wrong money sides; a wrong side the sense is
     0.997 sure of is a rule's job (BC-330, BC-336). A tool that measures a change to `decide` patches a copy in build/,
     never the source.
168. **A data file is listed with where it came from before it is used.** `scripts/hudhud_manifest.py --check` finds
     Hudhud's data by location, refuses a file with no stated origin, fails when one moves without its row, and holds the
     rights register and the decision log; what the repository cannot prove is written "unknown", an unread licence
     "verify" (BC-340..342). Helpers that work in parallel get their own worktree and their own files; only the session
     that started them merges and pushes (25 Nov 2026: four helpers, no conflict).

169. **A merge of two lanes that each add a case to a sealed answer type compiles only when the lane that owns the
     `when` knows the other's case.** Lane K added `Hudhud.Ask.Knowledge` and lane M6 the Coordinator's exhaustive `when`
     over every Ask: each branch compiled alone, the merge did not (26 Nov 2026). When two helpers touch a sealed type and its
     consumers, the lead compiles the merged tree before the push, and a helper's brief names every exhaustive `when` over
     the type it extends.

## Working with the owner

- **Reply in Roman Urdu** unless English is asked for.
- **Confirmation first.** Present the plan, wait for approval, then build.
  Push only after an explicit yes — the standing yes below is one.
- **Standing yes (the owner, 14 Nov 2026: given at 09:57, kept at 19:08).**
  Commit and push to `kmp-desktop-16` — never to `main` — and watch CI through
  the check-run annotations, without asking each time. Still waiting for his
  word: a push to `main`, a paid step, a deploy or an upload. **Given 15 Nov 2026 (10:43):** a stronger model
  (Opus) for the final review before the final APK, and a free hand in choosing the best way to build Hudhud's
  understanding, accuracy first — read as development help only (writing and checking sentences, reviewing code); an
  LLM inside the app, a download or a paid call stays his word (the app stays light, offline and figures come only from
  the book).
- **Never hide facts**, good or bad. No false guarantees. Say plainly what was
  verified and what was not — in particular, code checked by reasoning is not
  code tested on a real device.
- **Root-cause debugging.** Find the real reason; do not guess.
- **Ask before spending** any paid credits.
- **Flag privacy concerns unprompted**, and Shariah concerns too — while
  noting you are not a mufti and pointing to a qualified scholar.
- **Professional standard.** No rough or quick fixes.
- **The importance number sets the depth** (14 Nov 2026, lessons 127, 128, 132).
  Before a phase say its number, 1 to 10, and the estimate. A starting point,
  the owner's to change: 10 = money, stock, backup and restore, security, the
  supplier bill; 7-9 = documents, returns, sync, reports with figures; 4-6 =
  readers, settings, reminders, new chips; 1-3 = words, colours, icons. 8-10
  gets deep research, class by class, every check; 4-7 a good reader or
  screen, its gate and one or two tests; 1-3 the build and one test. Every
  grade keeps the professional standard: the number changes how much is
  checked, never whether it works. The work is always finished, nothing is
  done twice, and an estimate that is passed is said first.
- Content and store copy are planned bilingually: Urdu for local trust,
  English for reach.

---

## Where the project stands

**Roshan Khata is public on Google Play** (`com.innovation313.roshankhata`:
production access 16 Sep 2026, the first public release sent for review
19 Sep; the owner confirmed it public on 28 Oct 2026). A review on 28 Oct
called it unpublished from an old line here — read this section and the
owner's memory before saying anything about the store. Every upload needs a
higher versionCode (aab.yml refuses one not above the last). Data safety: NOT "no data
collected" any more (8 Nov 2026): customer khata pages are readable by the host, and
Firebase, ML Kit and the relays handle IDs; the answers are in the 8 Nov marhala 5 notes. The Windows MSI is on the
desktop-test pre-release (not signed yet).

Use dummy data for store screenshots. Real customer names and numbers must not
appear in a public listing.

**Google Drive backup** asks for one Drive scope, `drive.appdata`, which
Google classes as **non-sensitive** (checked 9 Oct 2026 on Google's "Choose
Google Drive API scopes" page): no sensitive-scope verification, no 100-user
cap, no security audit. Basic brand verification (homepage, privacy policy,
domain ownership) is still worth doing so the consent screen shows the app's
name and logo. Do not add a sensitive Drive scope without re-checking this.

Sign-in needs an **Android OAuth client per package + SHA-1 pair** in the
`roshan-khata` Cloud project, beside the Web client the app passes as
serverClientId. The CI test APK is `com.innovation313.roshankhata.dev`
(client added 9 Oct); the Play build is `com.innovation313.roshankhata`
signed by Play's app-signing key, whose SHA-1 is in Play Console. A missing
pair shows as "cannot sign in"; the Backup screen's sign-in dialog prints the
running build's package and SHA-1 for exactly this.

**Data import from other ledger apps** is built on Windows only (`CsvImport`:
name, phone, balance as one opening entry each, in one transaction); the phone
has no such screen yet. Merging duplicate parties is built on both platforms.

Smaller and deferred: a WhatsApp number on the Help screen (a cashbook line's day and time and a pending
cheque's day are corrected since 17 Nov 2026, on Windows too: CashEditDialog.kt).

**Marhala 3, data and backup safety (M3-M9, M85, M86, M89-M92, L10-L14; CI only, nothing deployed):**
- Kill switch (M3): a process Firebase starts cold reads `live.json` once (`LiveControl.haltedAfterFirstRead`, 5 s + 5 s
  bound) before `takeCarried` writes a pushed parcel. Remove device (M4): the key cannot be rotated without re-pairing,
  so the two confirmation texts now say a lost device keeps the key and how to cut it off (stop live sync, pair again).
- Daily-copy restore (M5, `Snapshots.keepAccess`): this book's access keys and Waris secrets are read before the swap
  and written back after it by `Waris.restored`'s rule (removed heirs of both, this book's vault). RestoreCheck (M6) also
  counts products, plans, staff, schemes (by uid), seals (by count) and the book's own settings a copy lacks. Merge (M8)
  matches a customer by uid first. Waris card (M9) is deleted 10 minutes after the share returns (or when the screen next
  opens). Heir copy (L11) is loaded from the file by `ViewerSync.loadFile`, never one String.
- Drive: the shop's name is a property of the backup file (`shop`, M7; older files stream the JSON skipping the ledger);
  the photo archive uploads from the file and is skipped when its SHA-256 is unchanged (M89); a failed photo upload
  marks `drive_images_dirty` so the next run retries even when the text is unchanged (L10); half-downloaded restore files
  are deleted and swept after an hour (L12); the authorization request is bound to the chosen account (L13); lookups
  take the newest file (L14).
- Daily health check failing (M85) shows a bell row until it passes (`Snapshots.unhealthySince`). Bill lines survive a
  process kill behind the camera (M86), the Cashbook money form keeps its typed boxes across rotation (M90, partly: not the
  chips, the day or the picture).
- Erase and delete shop (M91, M92, `Businesses.endSharing`): before the books go, Waris is turned off on every relay and
  every customer link is stopped and its page taken off the server (`CustomerLink.stopAll` + flush), each shop, 20 s each.
  Best effort: a relay or the hosting not reached leaves its copy until its own sweep.

### 8 Nov 2026 review fixes, marhala 6B: the minor findings m8-m66 (words in nine languages, small code; CI only)

- **Words.** Net balance is "net" (khalis/शुद्ध) in Urdu, Roman Urdu and Hindi; Hindi's second reminder is a noun
  ("दूसरा रिमाइंडर"), Sindhi's step 2 the same noun as step 1; Bengali "Settled" is "পরিশোধিত"/"মিটে গেছে"; Arabic cheque
  "Cleared" is "تم صرفه"; Farsi Quotation is "پیشنهاد قیمت" and Proforma "پیش‌فاکتور", its Bills tile "فاکتورها"; the
  credit-limit help reads right in Arabic; six Arabic plurals have their own one/two/few/many forms; Arabic customer
  words say عميل except the walk-in's "زبون عابر", and the entry message opens "مرحبًا" (no "Mr."; Bengali and Farsi
  first messages were already neutral — Farsi's now bold the name); Urdu says "کھاتہ" (4 stray "کھاتا"), "گاہک" (not
  "کسٹمر"), "قسطیں" for Plans and "بعد میں" for Maybe later; Sindhi uses "اڌار", "ادائيگي", its own app name in the privacy
  and Drive-offer texts, Sindhi letters (کاتو, ٺهي, توله) and a full stop "." not "۔"; Farsi/Sindhi percent is "%";
  Hindi "रकम/बाकी" without the nukta; Bengali "রোশন খাতার/-কে" one form and "Android 13" in digits; the FAQ names the
  Backup screen by its real title. Roman Urdu: one spelling each for udhaar, wusooli, naqd, qistein, zaban, nahi,
  mohtaram, indiraaj, -ein — and `ROMAN_GLOSSARY` in check_strings.py warns on the old ones; its Add buttons are sentence
  case like English. **The brand is "Innovation 313" everywhere** (strings, both privacy policies, the khata page, the
  homepage, README); `SCRIPT_EXEMPT_PREFIX` for screen_privacy_ is gone, so those texts are now held to their script.
- **New keys (nine languages):** `party_entries_hint` (an empty customer page says to tap I Gave / I Got),
  `home_backup_to_drive` (Home's chip said "Continue with Google" in an app with no account), `po_saved`,
  `business_switch_open_named` (the shop's name inside the sentence, not glued after the verb). `po_book` says "On record"
  instead of "Book"; `coach_desc_business` names Counter sale and the sales report.
- **Code.** The saved card reads the number the DAO gave the entry (the entry in hand had none); Windows' counter line is
  "Tax %: 33"; the language list says "Bahasa Indonesia"; the "already open" box speaks the computer's language;
  `DayCloseMath.startOf` finds a day's first moment through the calendar (Cairo, Beirut and Gaza change the clock at
  midnight; java.time is not used — minSdk 24); a cleared cheque's "I got" carries the cheque number as its reference; a
  first Close the day's audit row has its id; a helper's copy (and the Waris snapshot) carries no private party note and no
  cost price; `LogText` scrubs file paths and names; the UDP "who has the book" call is answered only for local addresses;
  the register's dates carry the year; the inspector's monogram skips a word that starts with a figure, its no-expiry card is
  only for AGRI/MEDICAL, its no-total note moves to a new page when the page is full; a card's cut name has no space before
  "…"; Selection bar's Delete is no longer capped at 130 dp; ReminderWorker.countDue lost two unused parameters; the khata
  page's English line under an error is its own LTR block; api.php ids end at `\z`; the relay finds its store beside
  public_html like the khata page; Supabase compares the keep-alive secret in constant time; compiled `.pyc` left git.
- **Skipped / owner:** m20 (a removed staff member keeps his name by design — shifts and audit rows are filed by name, R84),
  m44 (the phone's bell has no late-payers row while Windows' does, and Windows' late line is red where the phone's is gold:
  which bell is right is the owner's call), m58 (the Kitab ki Muhar family keeps "کتاب" as the feature's name; only the stock
  count's word changed), m29 is a comment only. Sindhi and Bengali wording marked in the result file for a native read.

### 8 Nov 2026 review fixes, marhala 5: privacy and Play (M39, M93, M94, M98, L156-L158, m96-m100; text only)

- **Both privacy policies** (`docs/privacy-policy.html`, `-ur.html`, dated 8 Nov 2026; **bump the date on every edit**, m100):
  new section 23 (customer khata link and Mera Khata: name, shop, balance and side, last-written day kept readable on
  khata.ehtisham.shop; anyone with the link opens it; Stop removes it; 180-day idle expiry; the hosting sees address and
  time) and section 24 (every place the app contacts: Drive, the relays, FCM, the hosting, the time services, GitHub's
  stop-switch file, Google's scanner); former 23-28 are now 25-30. Section 22 says Cloudflare and the hosting only
  (Supabase is out of `LiveCloud.others`, m96). The permissions "Internet" line lists those uses, the uninstall bullet says
  what outlives an uninstall (Drive backup, an heir's vault until Waris is turned off or 1,095 idle days, khata pages), and
  a data-protection bullet names Innovation-313 as controller of the little it holds, the legal basis (consent, the feature
  asked for) and the right to complain (GDPR/UK GDPR/DPDP, L158). **Any new feature that sends anything off the phone adds
  itself to section 24, the listing's privacy line and the homepage in the same commit.**
- The homepage and all seven store listings no longer say "we run no server" / "never collect" alone (M98); `photo_privacy_note`
  in nine languages no longer says "never uploaded" (the Drive backup carries it, m97).
- **Play Console answers, Contacts prompt and targetSdk 37 are the owner's / a later bump**: see phase5-result.md in the session
  notes. Data safety is no longer "no data collected" (m99): see the answers there.

### 8 Nov 2026 review fixes, marhala 7: Windows and growth (M80-M84, M95-M97, L132-L139, L160-L168, m84-m90; CI only)

- **Windows (M80-M84, L132-L139):** a Windows account named in Urdu, Hindi or Bengali made the temp folder non-ASCII and
  SQLite's native library could not load: `asciiTempFolder()` moves `java.io.tmpdir` to `ProgramData\RoshanKhata-tmp`
  (else Public, else the drive root) before anything loads (M80). The window's scope is supervised with a handler: a failed
  write (disk full, antivirus) is written to errors.log and told as "not saved" (`save_failed_not_saved`) instead of
  ending the app (M81; the typed form is gone by then, the words say to enter it again). The firewall hint says private
  AND public networks, nine languages (M82). The MSIX manifest turns `desktop6:FileSystemWriteVirtualization` and
  registry virtualisation off with `unvirtualizedResources`, so a Store build writes the real AppData and a reinstall
  keeps the book (M83; **check with a real Store package before upload**). The counter's open ticket is kept by the
  window above Book (`counterDraft`), so App Lock coming back no longer drops it; half-typed dialogs still go (M84). The
  first input after a long quiet locks first (a sleeping laptop, L132). `PRAGMA synchronous = FULL` (L133). Automations'
  "said today" marks are per business (L135; business 1 keeps its old key). PDFs go to OneDrive\Documents when that
  exists (L136). The bell and chips are worked out again when the day changes (L137). Customer Excel keeps a phone's
  first 0 as `="0300…"` (L138, `BookExport.phoneCell`). A lock that throws IOException (a network share) runs without the
  guard instead of saying "already open" (L139). m84 `setReceipt` synchronized; m85 `rk-copy-*.tmp` older than an hour
  swept; m86 the desktop.yml comment corrected (a queued run IS cancelled); m87 stale header comment; m88 a clock set
  back makes the update check due; m89 the mail body is capped at 900 letters and the whole report goes to the clipboard;
  m90 the title bar follows the dark theme (`DwmTitleBar`, JNA named in :desktop's dependencies).
- **Khata-link install path (M95):** the web page's Play link carries `referrer=khata=1`; `InstallSource.checkOnce` (Google's
  free Install Referrer library, 2.2) asks Play once on a first start and GateActivity opens My Khata, whose empty text
  says to open the shop's link, instead of the setup. A flag only: the page's key is NOT put in Play's address (Google
  could read the page). The setup button clears it. Needs web/khata/view.js uploaded.
- **Rating (M96):** `AppRating.maybeAsk` on Home, only after 5 entries on 3 days and 3 days since the first, once in 120 days,
  Play's own card with no question of ours first and no store listing opened when it does not show; the Help button now
  opens the listing (Google forbids tying the card to a button). `AppRatingRuleTest`.
- **Listings (M97, L163-L165):** ar, fa, hi-IN, bn-BD and id rewritten from en-US (counter, documents, Radar, staff, 25 trades), each
  description opening with the shop's name in its own script; a Zakat / Qarz-e-Hasna bullet in every listing; en-US title
  "Udhar". **Paste with the upload that carries the counter, as the notes in each file say.**
- **Growth (L160, L166-L168):** PDF store links carry `utm_medium=pdf`, the landing page `utm_source=landing`, More has Share
  Roshan Khata (`utm_medium=share`); og tags on the landing page and the khata page (no image: the khata page is private
  and an image needs an absolute address); JSON-LD on the landing page.
- **Not done:** L134 (shared desktop-test release: needs a workflow redesign), L140 (signing), L141 (roadmap), L161 (new
  screenshots), L162 (a DOWNLOAD link in Windows PDFs, which are page pictures), L169 (a WhatsApp number cannot be written into
  this public repository), L170 (the owner's decision on posters).

### 8 Nov 2026 review fixes, marhala 8A: the mediums no other phase covered (M2, M10, M11, M13, M14, M20-M22, M33, M38, M60, M61; CI only)

- **M10/M11:** `AgingMove` and `SeasonBook.Line` carry `id`/`pairedEntryId`; Dues by age and the season queue net a paid-now sale's two lines (`PaymentRadar.netPairs`) first, so today's cash neither makes an old debt look young nor pays an old season's credit. **M13:** `SaleInsights.lastMonthSoFar` (last month up to the same moment) is what the percentage and its figure compare. **M14:** shift hours are exact, rounded to 2 places only for display and the weekly sum (not by the currency's decimals).
- **M20/M21 (Windows):** a tick on a customer the search hides is dropped; the credit-limit warning treats a paid-now sale as leaving the balance as it was. **M60:** the poster's WhatsApp share tries each package (no `resolveActivity`, which Android 11+ answers empty). **M61:** the notification reason shows at most once a week. **M38:** Home's empty-book card (`home_add_first_customer`, nine languages). **M2/M33:** `live_relay_help` says a small sealed change may ride in Firebase's message; the Drive section is titled "Cloud backup" (auto is a switch below it). **M22:** `ACCESS_LOCAL_NETWORK` declared; the runtime ask comes with the targetSdk 37 bump.

### 8 Nov 2026 review fixes, marhala 8B: what earlier phases skipped as "design" (M18, M40, M57, M69, M71, M87, M88, M90; CI only)

- **M40:** money PAID to a supplier (an "I gave" with no goods) now asks "How was it paid?" and starts as Cash on both platforms, so
  `khataCashBetween(given = true)` finally sees cash leaving the drawer; goods sent back to a supplier carry none; a customer's sale
  still carries none (its paid-now "I got" half does). Old supplier payments stay unmarked (no migration: their meaning is unknown).
- **M69 (phone):** Recent sales is a searchable list of all 60 days (`SaleSearch`, shared with Windows' `ticketsMatching`) and has a
  Credit note button: the 60 days' returns, searchable, each openable as a credit note or voided (`askVoidReturn`, VOID gate, the
  DAO's `returnVoidRefusal`).
- **M71:** the invoice options sheet reads the extra charge with its sign (`CalcPad.signedFigure`): a ticket's round-off down is a
  negative charge and Apply made it positive. **M57:** every money argument of a phone sentence is `Format.moneyLtr` (51 places) and
  names/bill numbers in the supplier lines are `isolate`/`ltr`.
- **M87/M88/M90 (phone): one pattern for forms that must outlive their screen.** Small forms: `ui/FormDraft` (the Cashbook form's
  pattern, shared) — a screen `open`s a draft with the form's text boxes, `closed` from the dismiss listener (a rotation is not a
  close), `save`s in onSaveInstanceState and reopens the form from `saved()` in onCreate: Close the day, Cheque (new; direction and
  due day ride in `arg`), Plan (new, and a payment), Staff (person, advance/pay; the PIN is never kept), Edit entry. The invoice editor
  saves its whole draft as one JSON text (`draftJson`/`restoreDraft`) and puts it over a new or an edited invoice. Long forms —
  stock count, return, purchase order — keep their text in `PrefsDraftKeep` (`DraftKeep`, shared interface; the computer passes none):
  CountDraft/ReturnDraft/OrderDraft have `snapshot()`/`restore()`; a screen opened fresh clears the keep (`clearOnFreshStart`), a
  rebuilt one reopens the form (count and return with who allowed it). An order being edited (not new) is not kept. Test: OrderDraftKeepTest.
- **M18:** the Eid ul-Adha poster draws the address/email line (the sign-off closes up 10-24 px to make room only when one is ticked);
  the desktop copy is regenerated.
- **Left, with the reason:** M84 half-typed Windows dialogs are discarded when App Lock re-locks after 15 idle minutes — keeping them
  needs the book composed behind the lock (against "nothing composed until the PIN") or every dialog's state hoisted; the counter's
  ticket survives (the valuable one). M27 the customer page's counter `q` follows the device clock: a fix needs the counter in the
  synced book or a server read before every send (hosting load); neither is built.

### 8 Nov 2026 review fixes, marhala 8C: low findings (L1, L15, L18, L20-L22, L32, L34, L36-L38, L40, L42; CI only)

- L1 a failed kill-switch read is retried after 10 minutes, not 6 hours. L18 `CsvImport.decode` reads a file's bytes as UTF-16 (mark), UTF-8 or
  Windows-1252 (Excel's "CSV (Comma delimited)"); the customer and product imports use it. L20 a khata sale's invoice rate keeps 6 decimals
  (3 x 333.333333 = 1,000). L21 a sale line's cost keeps 6 decimals (no-decimal currencies were off up to 6%). L22 dead stock no longer counts
  goods given to a supplier (customer parties only). L32 the phone's register prints its footer on every page. L34 Windows' receipt: signature,
  advice and season ask EDIT_BOOK and write "entry_edited" in who did what. L36 faces decode off the window's thread (`Photos.rememberBitmap`).
  L37 the invoice form's party hits are `remember`ed. L38 the plain invoice print runs to as many pages as it needs, totals on the last.
  L40 turning the relay off while offline leaves the FCM token deletion owed and tried again (`delete_owed`). L42 WarisWorker retries a
  failed daily run and passes a cancel on. L15 was already fixed (the rollback passes `allowedBy`).

### 8 Nov 2026 review fixes, marhala 8D: low findings (L63-L103; CI only)

Each point read in the code first. Money and data: `Calc.evalAmount` rounds to the shop's coin ("1000/3" is a whole coin, L69);
`InvoiceMath.totals` rounds every step (L68); the sales register's SQL takes the coin's decimals as `:scale` (KWD/BHD, L74;
`salesRegister`/`salesAdjustments`/`walkInSales*` gained `scale`); stock value counts no negative shelf (L73); `Aging` and
`PaymentHabit` read `Money` instead of 0.005 (L87); `Digits.decimalComma` is also true for an Indonesian shop with the app in English
(L72); `updateEntryWithItems` never un-bins a row a stale screen wrote back (L70); a customer's "delete forever" notes the RK number first
(L67); `LiveSync.MONEY_TABLES` gained products, schemes, staff (L76); Insights' "Given" uses the sales rule (L80); the "yesterday's
drawer not counted" bell row counts cash that moved, not only counter tickets (L81). Gates and audit: customer/supplier type change
asks EDIT_BOOK and is written (`PARTY_TYPE_CHANGED`, L79); bin restore/purge/empty are written (L75); Windows cheque delete asks first
and is written, the phone's is written (`CHEQUE_DELETED`, L89); Windows Khata Report PDF asks EXPORT (L82); a cashier's Follow-up shows
no Radar (L88); a read-only phone cannot open the counter (L90). Forms: Add Party stays open on a missing name and asks before
discarding (L63); `AppDialog(dirty = …)` asks before Esc/✕ throws typing away — used by Add bill and Edit bill (L83; the other
Windows forms still close at once: pass `dirty` as each is touched); a customer without a number offers the edit form (L65); Windows has
Add product (`ProductEditDialog` with id 0 → `addProduct`, L91). Words: "Tax" for an amount, "Tax %" only for the rate (`pos_tax_total`,
L92); invoices in the Urdu/Sindhi restore warning (L93); Arabic/Farsi menu names carry the English too (L94); counter slip names the
sides (L85, text slip only). Phone: no "never backed up" nag on the first day (L64); crash file names in English digits (L95);
AutomationWorker sets the default locale to the app's for its run (L96); Waris notice and "link stopped" toasts use `AppLanguage.context`
(L97, L98); shared Compose names `TextAlign.Start` (L99); HintFit lets a fixed-height box grow (L100); a note for Android Go phones on
Android 10 or older (`paisa_access_go`, L101); backups saved to Downloads are media-scanned on Android 7-9 (L102); the invoice goes to
WhatsApp Business when only it is installed (L103). New strings (nine languages): audit_cheque_deleted, cheque_delete_confirm,
audit_party_type, audit_bin_restored/_purged/_emptied, pos_tax_total, paisa_access_go. Not done: L66 (Pashto, Punjabi: a language needs a
checker), L71/L77 (two devices clearing or converting one document: a conflict rule), L78 (four reminder counts), L84 (the day report
hidden with the big-shop tools off was an earlier audit's choice), L86 (phone totals whole book, Windows by tab).

### 8 Nov 2026 review fixes, marhala 8E: low and minor findings no phase covered (L142-L155, L159, m1-m7, m67-m83, m91-m95, m101-m103; CI only)

- **Phone:** a rotation or theme change no longer counts as leaving the app (`isChangingConfigurations` in the lifecycle
  watcher: it stopped live sync and queued a backup on every turn); Khata's order, side, tab and day filter survive a
  rotation; Follow-up reads only while on screen (`repeatOnLifecycle`); Sales report's restored range picker is closed
  (its callback was the old screen's); the stock adjust and count run on `AppScope` and say a failure (a failed count
  read "0 saved"); the batch return form stays open over a refused value; a save waiting for the Downloads permission
  survives a rebuilt screen; Android 7.x takes down yesterday's automation notices (no `setTimeoutAfter` before API 26);
  an automation whose computation failed is not marked said; the empty Recent sales says `pos_tickets_none`; the
  after-sale daily copy is written at most once in 30 minutes; the Drive content signature is streamed; PushWake's 8 and
  10 second limits hold (`within`: its own thread, the caller stops waiting); cleartext is refused by default on Android
  7-8 (base-config); an SMS-capable app is never read or listed (`neverRead` asks the phone, a `<queries>` entry);
  notification access has its disclosure (`paisa_disclosure`, nine languages); the rate note no longer says "instead".
- **Printed:** a receipt's discount line no longer includes the points spent (they have their own line) and a line sold
  from two batches prints once; credit and debit notes use the newest document's design (`newestDocumentTemplate`) and
  a walk-in credit note names "Walk-in customer"; the footer strip's page is filled on dark designs; non-invoice
  headings are upper case like INVOICE; percent labels use the reader's decimal mark (`Format.percent`); the Khata
  Report PDF has its page line on every page; the rate-list picture prints native digits when chosen; PDF DOWNLOAD links
  reach pages under nested /Pages nodes (a 12-page statement).
- **Money rules:** the Radar's "nothing left" and the counter's checks use half the shop's smallest coin
  (KWD 0.0005), not 0.5/0.005; the Seasons median of an even count is the mean of the middle two (since 25 Nov 2026 rounded half up by `Median.of`, one rule with the Radar and Follow-up, BC-295); the report's expenses
  skip only counter refunds ("Return" by hand counts); a shift's refused close says it in the owner's words.
- **Windows:** purchase-order Send reads off the window thread; the phone-pull book is written straight to bytes.
- **Release:** `check_16kb.py` reads an .aab and aab.yml runs it (x86_64 Filament); README says it is published; the
  notes (DriveBackup header, OTHERS_MS, NumberWords, 3.5 px/pt) say what the code does.
- **Left:** m1 (LiveSync.apply/snapshot are used by tests; removing them means rewriting those tests), L146 (auto-hold
  an open ticket on stop: writes held sales on its own, the owner's choice), L153 (known, the streamed restore), m101
  (the feature graphic is a picture the owner re-renders), L152's full temp-file stream (WifiSync takes bytes), m80's
  24-hour time, m68's second raw-pixel view (not found).

### 8 Nov 2026 review fixes, marhala 8F1: low items earlier phases skipped (L2, L4, L5, L6, L7, L9, L19, L23, L33, L35, L39, L49, L51, L53, L57, L59; CI only)

- **L2:** the copy's log line is held (`LiveRound.holdFrom`) the moment it is read, before the book is exported, on the computer's give and the phone's send; a failed give lets it go (`releaseEarlyHold`). **L4:** `takeJoins` runs only after the sender is a member of the book. **L5:** a relay parcel that opens but is not a parcel (JSONException) is passed over and noted, so the cursor still moves.
- **L6/L53:** the live port judges a round's length before it unseals the book key, and the body has one 90 s deadline (`ROUND_BODY_MS`). **L49:** a scanned code naming 127.* is refused (`WifiSync.allowLoopback`, tests only). **L57:** the pull answer is a file streamed from the computer's disk (`receive(giveFile)`), not a byte array.
- **L51:** a PIN wait is also kept on the monotonic clock while the app runs (`Access.monoUntil`; only for callers using the real clock). **L59:** a secure phone that answers NO_DEVICE_CREDENTIAL is asked through the system credential screen (OK opens, else the app closes); only a phone with no screen lock is let in.
- **L7:** the phone's whole-book fingerprint waits for the charger (or 24 h). **L9:** Waris K_OFF is a list of unfinished turn-offs. **L19:** a line split across batches keeps six decimals (a carton's bottles were off by 0.004). **L23/L35:** Who did what is checked a slice at a time (`AuditChain.verifyAll`, `auditSliceAfter`) and again when the newest row changes. **L33:** the Khata ledger's figure columns grow with the text size. **L39:** an invoice design is applied by `setInvoiceTemplate` (a status another device moved stays); the cheque edit already reads the stored row.
- **Not done, with the reason:** L3 (relay-only fingerprint needs a handshake for "same moment"), L8 (a device id on the Waris vault changes all three relays), L43 (the statement's counting pass is the render itself; a dry layout is a rewrite), L52/L61/L62 (what to do when the PIN file is edited, a passphrase backup, counter roles on Windows: the owner's decisions), L54 (the lock-screen face is already the title alone, and titles carry no figures).

### 8 Nov 2026 review fixes, marhala 8F2: the last skipped and partly fixed items (L81-L85, L106, L109, L111-L113, L134, L152, L162, m80; CI only)

- **L109:** a return of a closed shift is not voided (`returnVoidRefusal` asks `closedShiftsCovering` like a sale's void; `pos_return_void_shift_closed`, nine languages, worded on both counters).
- **L106:** a customer chosen after a weighed line moves the line's `labelShelf` with its list price, so the re-price is not a manual price change. **L111:** Hold asks first when payments or a promised day were typed (`CounterDraft.holdLoses`, `pos_hold_loses`, `pos_hold_anyway`; both platforms). **L112:** the phone opens the drawer when a cash sale is saved, printed or not (`TextReceipt.kickDrawer`, silent, the printer used last); Print no longer kicks it again. **L113:** the phone's receipt picture has one text direction for the whole slip (the app language's), not each line's first letter.
- **L81:** the evening notice counts cash moved TODAY (it used the drawer's since-the-last-count cash, so an uncounted drawer made every evening say "moved"). **L82:** the phone's Khata Report Preview, Share and Download ask EXPORT and are audited (`needExport`). **L83:** Windows' product, staff (person, advance/salary) and cashbook forms ask before Esc or the cross throws typing away (`AppDialog(dirty)`). **L85:** return slips and the Windows counter's thermal slip name who owes whom (`ReceiptBalance.named`).
- **m80:** `DateWords.clock` also turns "hh:mm a" into 24-hour where the shop's country writes it; the phone's date-time picker and the poster's time picker follow the shop's clock, not the phone's. **L152:** a pulled-book copy a killed app left in `to-phone` (older than an hour) is deleted when the next pull is prepared (the streaming itself was already done in L57).
- **L134:** desktop.yml does not upload an MSI when the release already holds a newer commit (`compare` says ahead): an old push finishing last no longer makes the old MSI the new one. **L162:** a saved Windows PDF carries a link over the DOWNLOAD pill (`Canvas.links`, noted by `PdfBranding`, written by `PdfFiles.write` as a PDAnnotationLink to the tagged Play URL). **L141:** Windows has Add product since L91; its empty-list words (`no_products_pc`) now say so.
- **Left, with the reason:** L108 (a shift's drawer ignoring khata and cashbook cash: those rows carry no `createdBy`, so one person's share cannot be told from another's without a schema 45 and a rule for who owns an unattributed row — the owner's call); L141's rest (khata link, seal, Waris, payment voice on Windows: a roadmap); L161 (new store shots need a seeded counter/documents book and an emulator run to be looked at); L153 (a streamed restore: BackupCodec.parseFile and the restore core both hold the parsed book — the plan: stream-parse table by table into a temp book file, restore from it in one transaction, keep the in-memory path as the fallback, and a test that restores one book both ways and compares fingerprints; not done blind, with no compile or run here).

### 12 Nov 2026: handover fixes (calculator range, the seal never alone, SMS bold; CI only)

- **Calculator range** (`Calc.MAX_ABS` = 9,999,999,999,999.99): a Double is exact to the paisa only to about 13 digits
  and the paisa, so every number typed, every step of a sum and its answer are held to it; past it `eval` returns
  null (every box's own "not a figure"), never a figure whose last digit is a little wrong. `Calc.tooBig` says why, and
  both calculators show `calc_too_big` (nine languages) instead of a blank answer. CalcRangeTest.
- **The seal never opens a page alone.** Invoices (all designs): before the terms and signature a design checks
  `InvoiceTemplateKit.closingRoom` (terms + signature as laid out, and the seal with its gaps when one prints) against
  the maker's strip (PAGE_H - 96), so the terms, signature and seal move to the next page together. The Khata Report
  keeps its last rows (three at most) with the seal (`keepWithSeal`). The statement's own rule is bf5bca6; the
  register's seal stands between its signatures. The computer's invoice copies are regenerated
  (`gen_desktop_invoice.py`). **The stamp animation (StampMoment) assumes the seal is on the last page** — keep it so.
- **SMS:** the payment block's heading is bold in every language (`pay_heading`, *How to pay*); an SMS reminder
  strips the whole message (`Reminder.buildMessage(forSms)`), not only the body.
- **Lost:** the handover's local calculator commit (7c0b836, uncompiled) was never pushed and is not in this
  repository; c014f1b / 671cc21 / cc0b22f (round keys, the form pad) are.

### 12 Nov 2026: Hudhud, the shop's assistant (Marhala 1; the owner's chosen place and name; CI only)

Phone only (Windows has none yet). Named Billy in the mockups until 12 Nov (the owner: Hudhud, an Islamic name).

- **Where:** a bar at the foot of Home only (`hudhudBar` in activity_main.xml; the grid ends above it, so it never
  covers a tile): his face (`hudhud_face`, its ring centred on the 54 dp box, the crest up to the bar's edge — the
  face's -21 dp top margin keeps the FrameLayout the box's height), the box ("Ask Hudhud…") and a green microphone,
  as a chat's message bar. Face → sheet, box → sheet with the keyboard, microphone → sheet listening
  (`MainActivity.bindHudhud`; he is mirrored in right-to-left and nods on Home the first 3 times). Insights' "Ask
  by voice" opens him listening: its own dialog, `askByVoice`/`compute` and `vq_understood`/`vq_not_understood` went.
- **The sheet** (`ui/HudhudSheet`, `sheet_hudhud.xml`, theme `ThemeOverlay.RoshanKhata.HudhudSheet`: the frame
  itself is `hudhud_sheet` with 24 dp top corners, so the colour runs under the navigation bar): his pose over a
  warm glow at night (`hudhud_glow`), name and state ("Listening…", "Looking in your book…", "Speaking"); the
  speaker switch (prefs "hudhud", kept for good); "Heard: …" for a spoken question, "You asked: …"
  (`hudhud_you_asked`) for a typed one or a chip; the answer card (label, one figure, lines, up to five customers
  that open their page, a note) with Open (the one screen it comes from) and Hear again; chips; box and microphone.
  Poses cross-fade (`hudhud_idle/listening/thinking/talking/happy/alert`), thinking only after 300 ms, glad of good
  news (a hop the first 5 times, `Motion.firstTimes`), concerned while something waits; three breaths on opening;
  a nod per spoken word. With animations off he changes pose without fading and never moves.
- **His ears** (`data/Hudhud`, shared, HudhudTest): "how" asks for a help page first; then a customer or supplier
  the question names (`NameSearch.confidentMatch`, else up to five strong hits near the best — a choice, never a
  guess), unless it asks a figure other than to get / to give; VoiceQuestion's eight figures; the backup; the
  drawer; a help page by IDF over the FAQ and the feature sheets (in the app's language and English, and both Urdu
  scripts on an Urdu phone); salaam; hello; else "I can't answer this yet" with the chips. **VoiceQuestion now
  matches whole words** (lesson 85), learnt faida, baqi, bika, sell, expiring, terbesar and the app's own chip
  phrasings; Farsi بدهی is what the shop owes.
- **His answers** (`data/HudhudBook`) only READ, each by the rule of the screen they name: sales by
  `salesTotalBetween` over Insights' day and month, profit by `Profit.thisMonth`, to get / to give by `PartyTotals`,
  who owes most from the same balances, the drawer by `DayCloseMath.drawerByTheBooks`, the backup as the bell judges
  it. Every figure and the drawer need REPORTS (a cashier is told only the owner or a manager sees it; the drawer's
  expected cash is not told before a count). A feature sheet added later does not build until `screenOf` names its
  screen.
- **His voice** (`ui/HudhudVoice`): the phone's own offline voice only (`PaymentNotice.offlineVoice`; a network
  voice would send names and amounts to a server), Urdu and Roman Urdu said from the Urdu words with ur-PK,
  USAGE_ASSISTANT. **Voice in, voice out:** he speaks only an answer to a spoken question; typed or a chip, he
  writes it and offers Hear again. An amount is never said aloud while Home's balance is hidden (hidden by default),
  and he says so once (`hudhud_quiet`); no offline voice for the language: `hudhud_no_voice`. The engine wakes only
  when the microphone opens and is shut when the sheet closes.
- No new permission (the microphone is the phone's recogniser, RecognizerIntent, as voice entry); the app sends
  nothing (the recogniser is Google's own service, as for voice entry). Both privacy policies' section 11 says so
  (12 Nov 2026). Strings (nine languages): hudhud_* (18). Tests: HudhudTest, VoiceQuestionTest (+5),
  HudhudWordsTest (desktop: every chip label in nine languages), HudhudOnDeviceTest (the face opens the sheet, a turn
  closes it, a made-up customer asked by name is answered with his balance); proofs 50-hudhud-answer,
  51-hudhud-help.
- **Not yet (later marhalas):** "show me" (he points at the screen), the tour in his words, his face on
  notifications, Windows.

### 12 Nov 2026: Hudhud, Marhala 2 (the owner's yes to the review's four recommendations; CI only)

- **An entry said as a fact** ("Ali ko 500 diye": an amount, which way it went, no question word — `Hudhud.QUESTION`;
  kya/kia/کیا ask only as a sentence's first word, later they are "did"): `Ask.Entry`. Nothing is written: the card
  says who, how much and which way, and "Fill in the entry" opens his page with voice entry's own extras
  (`HudhudBook.entryForm`), where the form's checks run and the owner saves. Several or no names: each offered,
  nearest first (voice entry's picker), one tap opens the form filled in for him. A read-only phone is told it cannot.
- **Voice entry reads who gave** (`VoiceEntry.customerActs`, both the Khata microphone and Hudhud): "Ali ne 500 diye"
  is money IN — Urdu and Hindi mark the doer with ne; "main ne", "maine", "ham ne" (and "aap ne") are the shop, any
  other doer the customer. It read as "I gave" before, the wrong side of the book. VoiceEntryTest (+2).
- **When he will pay** (`Ask.WhenPays`: a named party with "kab dega", "when will … pay"; `WILL_PAY`, or `PAY` beside
  `WHEN`/`WHO`): the Payment Radar's reading by its own rules (REPORTS, `RadarUi.on`, customers only; his lines,
  promised day and PromiseLog) with `RadarUi.reasons`; said aloud is only the likely days ("Likely 8 Nov – 12 Nov"),
  never the judgement. No name ("aaj kaun dega", the chip `hudhud_chip_likely`): who is in his usual paying days
  (`PaymentRadar.likelyNow`).
- **Spans of days** (`VoiceQuestion.Window`, `windowOf`: today, yesterday, this week, last week, this month, last
  month in nine languages; Urdu script's yesterday only as "کل کی/کا/کے" or "گزشتہ روز" — کل is also "total"):
  `Ask.Period` for a sale or a profit over a span other than the eight figures' own; `Hudhud.span` gives [from, to)
  as the screens read it (the week from the shop's own first day). Sales by `salesTotalBetween`, opened on the sales
  report over the same days (`SalesReportScreen(startPeriod, startCustom)`, `SalesReportActivity.EXTRA_PERIOD /
  EXTRA_FIRST_DAY / EXTRA_LAST_DAY`); profit by `Profit.between`, opened on Insights for this and last month (a day's
  or a week's profit is on no screen: no button). `Ask.Moved`: what a named customer paid or took over a span ("Ali
  ne kal kitna diya"), a figure question winning over it.
- **The morning greeting** (the owner's rule: "Assalam-o-Alaikum" in Pakistan and the Muslim countries — the OIC's
  member states among the app's countries, checked on Wikipedia 12 Nov 2026 — at any hour; elsewhere the hour's own
  greeting, `Hudhud.greeting`): once a day, the first time Home comes forward after the tour, a bubble between the
  grid and his bar (`hudhudGreeting`, the grid ends above it) with one line of counts — whom to remind
  (`Automations.collect`, now with `top` and `likelyIds`), else the bell's rows, else nothing waiting — never an
  amount, never aloud; a tap opens `Ask.Today` on his sheet (`HudhudSheet.open(today = true)`): the greeting, those
  counts, the bell's own rows and the first three to remind. ✕ puts it away for the day; More → Morning greeting
  (`ui/HudhudGreet`, prefs "hudhud") turns it off. "Good morning", "aaj ka khulasa" and the chip
  `hudhud_chip_today` ask for the same summary.
- Strings (nine languages): hudhud_sales_*/profit_* (9), hudhud_fill_entry, hudhud_entry_check,
  hudhud_radar_customers, hudhud_likely_none, hudhud_radar_see, hudhud_greet_* (8), hudhud_chip_today,
  hudhud_chip_likely; plurals hudhud_greet_remind, hudhud_greet_alerts. Tests: HudhudTest (+7), HudhudWordsTest (his
  own chips in nine languages), VoiceEntryTest (+2), HudhudOnDeviceTest (+2: the entry offered, the greeting once);
  proofs 52-hudhud-greeting, 53-hudhud-today, 54-hudhud-entry, 55-hudhud-radar.
- **From the proofs (the same evening):** Home's grid sits in a frame that clips it (lesson 86: its tiles showed
  under the bubble);
  the greeting is one line at any text size (`FitOneLine`: "Assalam-o-Alaikum!" left its "!" alone at 150%); only
  the sheet's middle scrolls, Hudhud at the top and the chips and box at the foot (`hudScroll`: a help page or the
  Radar's reasons pushed the box under the navigation bar), each new answer read from its top; what was asked is
  isolated in its sentence (`Format.isolate`: a question that begins with a figure keeps it in front in an Urdu
  line — an English question wrapping in an Urdu sentence is the normal layout, not a fault); the bell's expiry row reads
  "Batches expiring within 60 days: 1" (it said "1 batches"; the bell's other counts still need plurals).

### 13 Nov 2026: Hudhud listens himself, says every answer, talks a little (phone; CI only)

The owner's round: no voice-search box ("Hudhud se direct poochhein"), an answer said without Hear again, two or
three ways of speaking, "aap kya bata sakte ho" and a little haal-chaal, and no growth in the app's size. Nothing
bundled: his ears and voice are the phone's own (+0 MB). Not tried on a real phone.

- **His voice says every answer while it is on** (the owner: "jab upar on hai to neeche bhi awaaz aani chahiye"),
  however it was asked; the old "voice in, voice out" is gone. The bug: an answer was said the moment the
  voice-search box gave its words back, before the screen was resumed (lesson 89) — now `sayWhenHere`: resumed, the
  sheet's window focused (at most 1.5 s), 250 ms, then said; not said if the app was left meanwhile (10 s). He turns
  to speak as the answer lands. A part the engine drops is tried once more (700 ms), an 8 s start watchdog, then
  `hudhud_voice_failed` on the card — never silent without saying so. An amount is still not said while Home's
  balance is hidden. His greeting (now with the owner's chosen name, `hudhud_greet_named`) is said once a day when
  the sheet is opened just to talk (`HudhudPrefs.helloDue`).
- **His voice** (`HudhudVoice`, `HudhudStyle`, `HudhudPrefs`; More → Hudhud's voice and the sheet's "Voice
  settings", `HudhudVoiceSheet`): the phone's offline voices only (`PaymentNotice.offlineVoices`, by name so "Voice 1"
  stays Voice 1, at most six offered), three styles — Gentle 0.95/1.0, Lively 1.08/1.15, Serious 0.9/0.86 (rate/pitch)
  — heard at once when chosen, the phone's own voice downloads (`ACTION_INSTALL_TTS_DATA`), what he calls the owner
  (30 letters). An answer is said a sentence at a time with 280 ms between (`HudhudSpeech.parts`, shared); a help
  page is said up to 320 letters of whole sentences, then "the rest is on the screen". Kept on this phone only.
- **His ears** (`HudhudEars`, RECORD_AUDIO — asked only from his microphone or his settings, after `hudhud_mic_why`;
  `uses-feature microphone required=false`): Android's SpeechRecognizer without a box, the words shown as heard, the
  microphone growing with the voice and a stop button while open (a stop before it opens cancels; after, what was
  said is answered). On the phone itself when it has the language (Android 12+; Android 13+ asks the phone which it
  has — `checkRecognitionSupport` — and can download the phone's own pack, `triggerModelDownload`), else online,
  else he says why (`Trouble`: nothing heard, offline, a pack to download, not offline here, busy). Refused the
  microphone: the voice-search box as before, `EXTRA_PREFER_OFFLINE` without internet. Voice entry on Khata keeps
  the box. Both privacy policies (sections 11, 24, permissions) say what goes where.
- **What he can tell and a little talk** (`Hudhud.Ask.Abilities`, `Ask.Chat(Talk, salaam)`, nine languages): his
  first chip is "What can you tell me?" — the list, by what this person may see (REPORTS, the Radar, a helper's
  phone); how are you, who are you, thanks, bye, praise, "theek hoon" — a warm line that turns back to the shop, a
  salaam answered first. Talk is understood only when every word is talk's own (before names: "Ali Raza kaise ho" is
  Ali; names that are talk words — Hafiz, Kamal — stay names), and never takes a figure, today or an entry.
  "I can't answer this yet" points at the list. HudhudTest (+4), HudhudSpeechTest, HudhudWordsTest (the chip in
  nine languages), HudhudOnDeviceTest (+2: the list and "kaise ho"; his settings open).
- **The Khata list** (the owner's photos: cards over each other, gaps between; "fixed on the 12th, still not"):
  lesson 90 — `RowToScreen.plain` resets every transform, `settleNow` ends the list's animations first, the first
  update within 3 s of coming back has no item animator; the card's press is a rounded ripple (`fg_party_card`), not
  a grey square. **The Saved card swipes away** sideways (`SwipeAwayLayout`, lesson 91). **Import from Contacts'
  two prompts are by design**: the app's card says why, then Android's own dialog — once; not changed. **The
  customer link dialog** works and is honest; a preview of what the customer will see is the owner's call.

### 13 Nov 2026: Hudhud Brain v2 — he reads the whole book, in all nine languages (phone; CI only)

The owner: "Hudhud ko har cheez ka pata ho… accuracy 100%, fake data nahi… kya, se, main, ko aa jaye to bhi samjhe…
tamam languages mein". Deterministic and offline (no model, +0 MB); every answer only READS, by the rule of the
screen it opens. Not tried on a real phone.

- **The engine** (`HudhudMind`, shared, internal): each word means one or more concepts (`C`, 82 of them — YOU, NAME,
  PHONE, LIMIT, PRICE, SUPPLIER, CAME, CREDIT…), in the nine languages and their scripts, many from the app's own
  translations; a question is the set of concepts, in any order, with any little words between (the cause before: a
  phrase matched only as one unbroken run, so "aap ka kya naam hai" failed). Matching, most certain first: the word,
  its joined pieces (Arabic's article in front and, in an Arabic sentence, its "-k"/"-i" behind; Bengali endings;
  English plural; Indonesian -nya/-mu/-ku), phrases, then by sound within one letter (Roman words of five letters or
  more, never a book name). Soft words that are also name parts (Malik, Store, Din…) count only when no name is found.
  Words that differ by language: lesson 92.
- **What he now answers** (`Hudhud.Ask`: Person, Goods, Shop, About, Clock, Count, Status, Deliveries, Activity,
  Collected, NeedName, DidYouMean; the app's `HudhudFacts`): a customer's number (shown, never said aloud), details,
  first and last entry, last payment, limit and how much of it is used, promised day; a product's price, stock (by
  `Valuation`), cost, each supplier's last rate cheapest first with its day, last delivery, who bought it, how much sold;
  the shop's profile (a field never filled is said to be empty); about the app, its maker (Innovation 313), privacy,
  languages, version; the owner's name; today's date with the Hijri date by calendar (said to be worked out — the
  moon may differ by a day) and the Jalali where the shop keeps it; how many customers, suppliers, products, staff,
  entries, invoices, bills and counter sales (a span, or today with the whole book's count); cheques, plans, unpaid
  bills, low stock, salaries due (`Payroll`), the whole book; goods that came in on bills; what happened today and who
  did it (the day book's rows and the audit log — edits, deletes, voids, by whom); money that came in by way of paying.
  Figures, costs, salaries and activity need REPORTS. "Whose?" (`NeedName`) when a facet names nobody; a choice
  (`DidYouMean`) when a word could be three things ("number": the shop's or somebody's).
- **Talk carries on** (`before`): a bare question after a customer's or a product's answer is about him or it —
  "number?", "aakhri adaigi", "udhaar ki hadd", "kab dega?", "rate?", "kis ne khareeda" — with no "uska"; a figure
  word stays the shop's figure ("aaj ki sale"), naming the product asks the product's. A question back ("whose?",
  "did you mean") keeps the one the talk was about.
- **Names across scripts** (`Hudhud.acrossScripts`): a name saved in Roman letters and asked in Urdu or Arabic script
  ("بشیر" for "Bashir") meets it when the Latin spelling is the other with only vowels put in; "Bushra" is not "بشیر".
  Only when the name search found nobody; a choice of at most five.
- **App's own counts** (`UsageLog`): app opens (the screens on show going from none to one; a turn of the phone is not
  one) and calculator sums (a real sum, not a figure carried over), one number a day for 40 days, in prefs
  "usage_log" — never in the book, a backup or a sync, never what was opened or worked out. Counted from the day this
  build first runs; Hudhud says since when. Both privacy policies' section 11 say so.
- **The sheet**: his face says who he is (`hudhud_intro`, aloud each time while his voice is on); chips are the
  answer's next questions (`HudhudBook.next`, at most four, REPORTS-filtered), the choices offered, or the nearest
  questions to words he could not place (`Hudhud.closest`); the day's own (what the bell has) while his first card is
  up (`HudhudBook.suggested`). A row can open a screen (`Row.open`).
- Strings (nine languages): hudhud_l_* (labels), hudhud_t_* (titles), hudhud_chip_* (17), hudhud_about_*,
  hudhud_can_people/_goods/_book/_shop, hudhud_intro, hudhud_owner_named/_unnamed, hudhud_need_name,
  hudhud_did_you_mean and the "none" lines (102 keys). Tests: HudhudMindTest (44, nine languages — any order,
  fillers, typos, follow-ups, raqam, names across scripts), HudhudWordsTest (desktop: every new chip in all nine,
  typed alone or after a customer's or a product's answer), HudhudOnDeviceTest (a real book: a customer's number, a
  product's price, customers counted, today's date, the face's introduction).
- **Not yet:** a product name across scripts ("यूरिया" for "Urea"); "Ali ne Urea kab liya" (a customer and a product in
  one question); Windows.

### 14 Nov 2026: Hudhud reads the owner's own questions (phone; CI only — nothing tried on a real phone)

The owner's night of lists (00:00–01:00): two short lists (200 sentences) and 1,000 sentences, 50 meanings × 20 ways
(master v18 outside the repository: 13,183 unique questions). Measured by `HudhudOwnerSetTest` on made-up names:

- **Before → after:** short lists 128 → 142 of 200; the 1,000 sentences 511 → 711; held-out 1,067 of 1,170 unchanged.
  The floors are this build's figures — raise them, never lower them. Acceptance per meaning is in the resource files
  (owner_set.tsv, owner_1000.tsv): a figure from the book, the person or product named, or the help page of a screen
  Hudhud has no figure for. Never fit the bank to these sets (lesson 111); the rules were fixed by class.
- **Rules by class** (`Hudhud.byFeature`, before figures, only with nobody and no product named): a feature named by its
  own word opens its page if the book offers it (Zakat/nisab, seasons/fasal/Kharif/Rabi, schemes, posters, cards — a
  customer's card is `intro_customer_qr` —, cash flow and "agle 30 din"/andaza, invoices and "bill banao/PDF/print",
  another shop/karobar → `faq_business`, utility bills and kiraya → `intro_cashbook`, delete/undo/bin → `faq_delete` /
  `screen_bin`); "aaj ka khata/hisaab", "din kaisa raha" → Today; "samajh nahi aa raha", "madad chahiye" → Abilities;
  "maine kis se saman khareeda", "supplier se maal liya" → Deliveries (the owner's screenshot opened purchase orders'
  help); udhaar given in a span (today's with no verb too, never "aaj tak") → Activity(window); money paid out
  ("supplier ko kitna diya", "payment out", "chukaya") → the day book, not Collected (`byWay`). `decide` never lets the
  sense turn these (`featureNamed`, which also holds the bin and fix words — the sense had turned them into acts).
- **New asks:** `Voice(AGAIN, SLOWER, FASTER, QUIET, OFF, ON, VOLUME)` — only when the sentence is nothing else ("phir se
  Ali ka hisaab" is Ali's); the sheet repeats the last real answer (`lastReal`), keeps a pace (`HudhudPrefs.pace`,
  0.6–1.5, times the style's rate), stops, turns his voice off/on; louder is the phone's buttons. `TopGoods(window)`
  (Insights' `topProductsBetween`, REPORTS), `Qarz` (Zakat's split, `observeZakatBalancesByParty`, REPORTS),
  `Automations` (each one's state and hour; Open shows `AutomationsDialog` — he changes nothing himself), `NeedGoods`
  (a product's fact with none named: products as rows that ask, `Row.ask` — the cross-question).
- **The app's language first** (the owner: some words are alike in several languages): `HudhudMind.read(said,
  language)` and `arabicOnly(said, language)` read a sentence that could be either in the app's language; Arabic only
  for an Arabic app or with a word only Arabic writes (`ONLY_ARABIC_WORDS`). The sense is unchanged (it learnt without).
- **He listens with his body:** leans in from his feet with the voice (`attend`, smoothed RMS, 6° at the loudest, never
  during an act), nods when a word arrives (`onPartial` → `bob`), turns to listen while the owner types and eases back
  1.6 s after (`easeAfterTyping`). No new drawings: eye contact needs a front-facing pose (not drawn).
- **Privacy, once:** the first introduction adds `hudhud_privacy_once` (the book stays on this phone; he shares it with no
  one); after that only when asked (About:PRIVACY). **Why "Hudhud":** `AboutTopic.NAME_STORY` (`hudhud_about_name_story`).
- **The owner's check of a test build:** More → Hudhud's voice → the check switch (`HudhudCheck`, `CheckLog`): each answer
  is written to `files/hudhud_check.tsv` on this phone (3,000 rows at most), Right/Wrong under the card, the count and
  percentage in the settings, Share as a TSV. Off by default; nothing leaves the phone unless he shares it.
- **Also:** the poster's live 3D after a still or a video (Filament's UiHelper reports 0×0 on reattach — `LiveSize`,
  re-projected each frame, lesson 117); the language row and Zakat's toggles no longer baseline-align their segments.
- **Not done, by decision:** a new automation (a "cheques due" notice) — it touches both platforms' workers and settings
  and cannot be compiled here; an on-device language model (Gemini Nano runs only on some flagship phones and is not in
  the emulator; MediaPipe/Gemma is hundreds of MB) — Hudhud stays rules + the learnt sense, figures always from the book.

### The posters, a high-end pass (13 Nov 2026, branch poster-highend-13nov — the owner: "study the posters deeply, point out every flaw per niche, improve them, commit, do not push yet")

The stills and the flat fallbacks (thumbnails, phones without 3D, Windows). **Not touched, another session's:** PosterMotion,
PosterVideo, poster3d/* (Hero, HeroStage, Studio, Ktx, CoinFace, SealFace), assets/poster3d, store/poster3d, the poster3d-probe
workflow and Poster3dOnDeviceTest/PosterVideoOnDeviceTest; every design still returns the same `PosterMotion.Spec`
(`PosterNewStock.DUST` is as it was). **Nothing was seen on a phone**: the proofs are the desktop copies drawn headless by a
harness outside the repo (flat heroes; the app's own font files, Sora and Nastaliq included, shaped by Java2D — not by Android's
text engine; corrected 13 Nov, phase 1 said "the container's fonts"), in English, Urdu, Hindi,
Bengali, Indonesian, Arabic, Farsi and Sindhi, for a dozen trades, with a long address and an email, with no phone number, and
with the brand mark on and off (it is OFF in the real app, `Branding.ON_POSTERS_AND_CARDS`). No Gradle on that machine (Maven
Central is closed to it): the pure logic was run for real with kotlinc + JUnitCore on the junit 4.13.2 jar of the Gradle
distribution (PosterFootTest 20, PosterKitTrackTest 4, PosterFieldsFridayTest 2, the first two of ShopCountryOicTest; the foot's
constants were changed one at a time and a test failed each time); the Hudhud case of ShopCountryOicTest and everything that
needs Android were not run — CI is the first real build.

- **The foot (critical, review item M18; lesson 94):** `PosterFoot` (shared by the designs, copied to Windows) is the arithmetic of
  the bottom of a poster — `plan` for the sign-off designs (seal, phone, address rows, brand mark), `column` for Eid ul-Adha's
  left column, `stack` for Thank you's centred block (name, phone, address). Each takes the top it may not pass and gives
  every position back; an address is one row when address and email fit in 900 px and two rows when not (rows 48 apart, 58 in
  Arabic script); then the seal shrinks (never under `SEAL_FLOOR` 104), the "from" line drops and the rows tighten, in that order,
  before anything touches. Fitr, Ramazan, Jumu'ah and 14 August call `PosterKit.foot(…)` with their own limits, Adha `column`,
  Thanks `stack`. Before, a long address or an email touched the seal, the name or the phone on six designs.
- **New stock for every trade:** the flat crate is an emerald crate on a gold-rimmed plinth whose plaque wears the shop's own trade
  emblem (`PosterEmblems`, written by `gen_desktop_poster.py` from the 25 `ic_trade_*.xml`; the script refuses an icon that is not
  two paths on a 24 x 24 canvas, so a changed trade icon changes the poster and CI's `--check` sees it; `TradeVocab.key(context)`
  names the trade, a book with none is agri as everywhere). Windows' `gfx` PathParser learned SVG arcs for it (lesson 97). The 3D
  crate of the live preview, the video and the shared still is the other session's and unchanged (poster3d/* has no trade logic).
- **Friday prayers (lesson 96):** the Hours poster offers the row by default only where `ShopCountry.oic`; a saved choice stays.
  Hudhud's salaam reads the same property (`Hudhud.greeting`; its private list went). Decided by the owner's norm, one line to
  revert: `PosterFields.prayerBreak`'s default.
- **Words and specks (lessons 95, 98):** no letter-spacing on Arabic-script, Devanagari or Bengali words (`PosterKit.canTrack`: the
  kicker, the closed sign, the custom tag); the Hours card keeps background specks off its text (`drawBackground(keepClear)`).
- **Tests (CI runs them):** PosterFootTest, PosterKitTrackTest, PosterFieldsFridayTest, PosterEmblemsTest (every `Trade` has an
  emblem — also cross-checked by a script), ShopCountryOicTest.
- **Left, with the reason (for the owner; (1), (3) and (8) were built the same day, see "The posters, phase 2" below):** (1) New stock says one thing three times — kicker "Just arrived", headline "New stock has
  arrived!", message "Fresh stock is in…" — and a restaurant, salon, tailor or fuel station has no "stock": per-trade occasions and
  wording (rate board, new collection, fresh today, new menu) need strings in nine languages and a native read for Sindhi and
  Bengali. (2) Only 14 August is limited to a country (`PosterOccasion.offeredIn`); other national days need each country's verified
  date, flag and wording. (3) One phone number serves both the call and WhatsApp (a separate WhatsApp number is a profile field); a
  number is printed as typed (`DuplicateDetector.displayPhone` could shape it). (4) WhatsApp Status's safe zones (what its own
  buttons cover at the top and foot) are not checked against a real phone. (5) The thumbnails' tick badge and the four-item New stock
  line size are XML and device matters. (6) The app's own Urdu and Other-script fonts on a phone, and the poster's look at 150% text,
  were not seen. (7) For the other session: `CoinFace.kt` line 73 still letter-spaces the coin's word in Hindi and Bengali (a
  one-line fix, `if (PosterKit.canTrack(word))`), and the 3D crate wants the same emblem as its plaque. (8) Known residual: Urdu with
  two address rows and the brand mark ON lets Thank you's name come within a shadow of the seal.

### The posters, phase 2 (13 Nov 2026, branch poster-highend-13nov — the owner: do the New stock wording, the separate call/WhatsApp number, the hand-off for the other session and the known residual; no national day but 14 August)

Pushed on the owner's word (13 Nov); Android CI run 43378566956, run by hand on the branch, passed (desktop.yml was not run there);
merged into kmp-desktop-16 the same day. The same limits as phase 1: nothing was seen on a phone; the proofs are the desktop copies drawn headless with the app's own font
files through Java2D (Android's text engine and a real phone's Nastaliq are what they cannot show). Numbers in the proofs and the
tests are made up (0300 1234567, 0300 7654321).

- **New stock says a different thing on each of its three lines, and says it for the shop's trade** (`NewStockWords` in
  `data/Poster.kt`, copied to Windows): five families from `TradeVocab.key` — GOODS (13 trades; "New stock has arrived!" as
  before), FRESH (dairy, bakery, meat, produce: "Fresh today!"), COLLECTION (clothing, footwear, cosmetics, furniture: "Our new
  collection is here!"), MENU (restaurant: "Now on our menu!"), SERVICE (salon, tailor, fuel: "Now available!"). The corner label
  is "JUST ARRIVED" for the first three and the short "NEW" (`poster_kicker_new_short`) for MENU and SERVICE; the line under the
  headline says what to do, no longer "fresh stock is in" again (`poster_new_stock_msg` is now "Come and see it today.", so a shop
  that never edited it reads the shorter line). A trade nobody named is GOODS. Every screen asks `PosterOccasion.titleIn(context,
  trade)` / `messageIn` / `hasWords` — the "original" buttons, the design pills, the thumbnails, the share and Windows' page — never
  `getString(title)`; a title or message is stored only when the owner changed it (`save(kind, text, default)` drops text equal to
  the design's own words for this shop), so a shop that changes its trade later gets the new words wherever it had not edited them.
  `NewStockWordsTest` places every `Trade` in exactly one family on purpose: a trade added to the picker fails there until somebody
  decides what its poster says. Tailor is SERVICE (stitching and alterations are not stock; one line in `family` to change it).
  Strings (nine languages): poster_new_fresh/_fresh_msg, _collection, _menu/_menu_msg, _service/_service_msg,
  poster_kicker_new_short, poster_call_urgent_wa, poster_wa_other/_other_help, poster_wa_number_is, poster_wa_remove,
  poster_wa_number_bad (14 new keys; poster_new_stock_msg reworded). **Sindhi and Bengali wording is for a native read.**
- **A WhatsApp number of its own** (`PosterContact`, pure rules in `ui/`, copied to Windows): a shop often takes calls on one
  number and answers WhatsApp on another. The call number is the shop profile's phone, as always. The poster has its own optional
  WhatsApp number (`PosterFields.whatsappNumber`: in the phone's poster prefs JSON; on Windows `poster_b<id>.properties`, key
  `whatsappNumber`) — **never written into the shop profile**, so an invoice or a statement says what it always said. What shows
  (`PosterContact.of(phone, onWhatsapp, whatsappNumber)`): no number of its own — the call number alone, with its chat mark when
  "On WhatsApp" is ticked, exactly as before; **the call number typed again is one number on WhatsApp** (`same`: the last ten
  digits when both have that many, else the digits without leading zeros; under 7 digits never the same), so the chat mark and no
  second item; a different number — two items, the call number first; a WhatsApp number can stand alone when the call number is
  not shown. Drawn (`PosterKit.contactRow`, `numberPill`, `PosterGlyphs.chat/chatLine`): the sign-off designs, the Adha column and
  the Thank-you card show one line, a handset before the call number and a chat bubble before the WhatsApp one, both shrunk together
  (36 down to 26) until they fit 940 px, the first on the reading side (the right in Urdu); the designs with the gold call button
  get two slim pills in the button's place (`PILL_GAP` 14, `SLIM_TEXT` 0.68, number floor 30) with a handset and a bubble in
  their discs; Closed says `poster_call_urgent_wa` when no call number is shown. The "On WhatsApp" tick goes while a number of its
  own is typed (it belongs to the call number). A typed number is `clean`ed (any script's digits to 0-9, only `+ - ( )` and single
  spaces, 24 at most) and **kept only once it has 7 to 15 digits** (`kept`), so a half-typed number is never drawn; the phone's
  window (`askValue`'s new `initial`, `message`, `problem`, `onRemove`: Remove) and Windows' box both go through it, and
  `PosterFields.fromJson` cuts a longer one from a file. Printed as typed, not shaped (`DuplicateDetector.displayPhone` could).
- **The Thank-you card's known residual is closed** (phase 1, item 8; `PosterFoot.stack`'s `bottomOutside` / `Stack.markOutside`,
  `PosterKit.mark(maxInk)`): Urdu + phone + two address rows (a long address and an email) + the brand mark ON left no layout
  that cleared the seal — the name's tails ran about 13 px into it. `stack` now tries its three rungs (roomy, gaps closed, rows
  sunk 8) with the mark inside the frame, then the same three with the mark **stepped out under the frame** (cy 1900, `maxInk` 30 so
  the tall ink of Nastaliq, Devanagari and Bengali fits the band under the border); the mark is the least important row, so it
  gives way, not the owner's. Every layout that fitted before is exactly as it was; the only combination that steps out is that one,
  and with the mark out the card is the same as with the mark off. The mark is OFF in the shipped app
  (`Branding.ON_POSTERS_AND_CARDS`), so this matters the day it is turned on. `nameHalfOf` (42 for Nastaliq, 24 for Latin) was
  measured with Java2D's shaping, not a phone's.
- **Not added, by the owner's decision:** any national day but 14 August. 14 August stays limited to Pakistan
  (`PosterOccasion.offeredIn`, untouched); other countries get nothing new.
- **For the other session** (hand-off kept outside the repository, nothing of theirs touched; `git status` of poster3d/*,
  assets/poster3d and store/poster3d is empty): a note and a one-line patch — `CoinFace.kt` line 73 letter-spaces the coin's word
  in Hindi and Bengali (`if (PosterKit.canTrack(word))` fixes it; the patch needs this branch's `canTrack`), and the 3D crate wants
  the shop's trade emblem on its plaque as the flat crate has it (`PosterEmblems.draw`, the plaque's numbers are in
  `PosterNewStock.flatCrate`; `Hero.CRATE.face` and a `PlaqueFace` like `CoinFace`, and `make_heroes.py` for the plaque material).
  Merging: re-run `gen_desktop_poster.py` after either side touches a phone poster file.
- **Tests (CI runs them; the pure ones were run here with kotlinc + JUnitCore):** phone — `PosterFootTest` (24: the ladder, the
  mark stepping out, no regression for the layouts that fitted) and `PosterContactTest` (14) were run here; `NewStockWordsTest`
  (4) and `PosterFieldsContactTest` (5, Robolectric) were **not run here** (the desktop copy of the family rule was, by
  `NewStockWordsDesktopTest`). Windows — `PosterContactDesktopTest` (7: what is DRAWN for the
  rules above, a different number moves nothing above it), `NewStockWordsDesktopTest` (4: the words of each family in nine
  languages and five pictures per language), `PosterFootDesktopTest` (5: **pairs of pictures of the same poster compared with
  measured margins** — the foot's first ink row 1612 against the seal's bar 1604, the mark's ink rows 1885–1914 inside the band
  1881–1918 — so it does not depend on the font; five deliberate breakages, the old overlap, no clearing, the mark on the frame, the
  mark always out and a wrong `nameHalf`, each failed it). Pictures go to `build/poster-proof` (lesson 16).
- **Left, with the reason (for the owner):** (1) A profile-wide WhatsApp number for invoices, statements and receipts is a larger,
  separate change (a profile field on both platforms and in the backup); the poster's own number does not reach them. (2) WhatsApp
  Status's safe zones are still not checked against a real phone. (3) The poster's look on a real phone (Android's text engine,
  the app's Nastaliq at 150% text) and the 3D heroes were not seen. (4) The two slim pills were drawn with the longest number the
  box keeps (15 digits, 24 characters with its marks: "+971 (50) 123 45 67 89 0") in English and Urdu on the five pill designs and
  it fits both pills at a readable size; how it looks on a phone's screen and on WhatsApp's thumbnail is not seen.

### 13 Nov 2026: Hudhud's second brain, whole answers, his acts (phone; CI only)

The owner's round the same day: tell, never ask ("aap ka kaam batana hai, poochhna nahi"); understand every language, missing
words and spellings ("اپ" for "آپ"); common sense ("بھائی جان" is a calling, "آپ کو کسی چیز کا پتہ ہے" is about knowing, "کیا
آپ مجھ سے بات کر سکتے ہیں" is talk, not a customer); answers from the book, not a page opened ("aaj supplier bill mein kitna
add hua", the calculator's count, the cashbook, returns, the day's close); a quick end to listening; his own name said right;
the owner's name; acts ("urr ke dikhao", a tap on him: fly, flap, dance); the whole confirmed card said aloud and nothing said
for a doubtful one; a professional voice with even pauses; every language spoken. Free only, nothing downloaded, the app light.

- **The sense** (`HudhudSense`, shared): reads a sentence whole — its words, their three-letter pieces, their sound in any
  script (`HudhudMind.skeleton`), words side by side, and what HudhudMind's concepts say they mean — with an averaged
  perceptron learnt from a bank of 13,335 sentences in the nine languages (`shared/hudhud/*.tsv` and `more/`, written in
  this session on the owner's yes; a name is `qqname`, a product `qqitem`, an amount `qqnum`, never a real one).
  `scripts/gen_hudhud_bank.py` writes the tests' `bank.tsv` and the 1,170 held-out sentences it never learns from
  (`heldout.tsv`); Strings CI runs `--check`. Learnt off the phone and the same everywhere (lesson 106), weights as whole
  numbers, gzipped: `app/src/main/assets/hudhud/sense.bin` (≈361 KB), read on the first question (Home reads it 1.5 s after
  it opens, on a thread of its own). HudhudModelTest learns it again from the bank and compares weight by weight.
- **Rules and sense together** (`Hudhud.decide`): the rules' reading stands on firm ground unless the sense is 0.95 sure; a
  named customer or product, or somebody's fact with nobody named, stays the rules' (lessons 108, 109), only talk turning a
  surely named person into something else (0.92); where the rules found nothing, the sense's reading is answered at 0.60 and,
  from 0.30, answered with "Taken as: …" written over the card (`Ask.Guessed`, `hudhud_took_as`) and the other meanings as
  chips — never a question back. "Did you mean" answers its first meaning the same way.
- **Held-out** (1,170 sentences never learnt from): rules alone 50%, rules and sense 91% (1,067; 92% after the article
  fix below, before the Farsi chip's five sentences) — Arabic 90 (was 83 before the article fix), Bengali 90, English 93,
  Farsi 90, Hindi 93, Indonesian 90, Sindhi 92, Urdu 92, Roman Urdu 88. One perceptron learns every language at once and
  every sentence added reshuffles its learning, so a change for one moves the others by a few points either way. The owner's own sentences from his screenshots
  read right (a local probe). A sentence in no shape the bank knows can still be misread: the card says what it was taken as.
- **Answers from the book** (`HudhudFacts`): `Ask.NeedName(facet)` — a fact with nobody named ("customer ka number", "kis
  ki limit") lists the five latest customers with it; `Ask.Cashbook(window)` — money in, money out, the net and the rows
  (REPORTS); `Ask.Returns(window)` — the counter's returns; counts list their rows: the day's supplier bills (who, what they
  came to, the first items), invoices, counter tickets, entries (amounts only with REPORTS); none is said as "none in this
  time" (`hudhud_count_none`, `hudhud_none_yet`). New concepts CASHBOOK and RETURN; "din band" is the drawer; VoiceEntry
  reads "gave me" and Bengali's "to us" as money in.
- **Talk**: `Talk.ADDRESS` ("bhai jaan", his name alone) answers "Ji, <the owner's name>, farmaiye"
  (`hudhud_chat_address(_named)`) and looks up nobody; `Talk.CAN_TALK`; a salaam is answered with the owner's name.
- **What he says** (`HudhudBook.speech`): the whole card — heading and figure, every line, every row — as one utterance, so
  the voice keeps its own even pauses; a guess or a choice of names is not said (`Answer.quiet`); a number on the card
  (phone, account, email, tax number: `Answer.secrets`) is said as "on the screen", and every amount is left out while Home's
  balance is hidden (said once). Answers with words of their own (`spoken`) are only the greeting, his introduction, talk, a
  customer's likely days, today's summary and help pages (320 letters, then "the rest is on the screen").
- **Which voice** (`HudhudVoice.plan`): the app's language when the phone has an offline voice for it, else the nearest —
  Sindhi → Urdu → Hindi → English, Hindi → Urdu → English, the rest → English — in that language's own words (the answer is
  asked again with a context in it, `Answer.ask`), never one language's words in another's voice; the card says once which
  language he speaks and that the phone's own voices can be downloaded (`hudhud_voice_fallback`). Before this a phone with no
  Sindhi, Arabic or Bengali voice said nothing. Styles: Professional (the phone's own pace and pitch, now the default),
  Gentle, Lively, Serious. His name is written for each voice (`HudhudSay.nameWays`: "Hood-hood", "ہُود ہُود", "हुद-हुद"…; another way
  can be chosen in his voice settings, heard when chosen); "!" is read as ".", Rs and ₹ amounts as rupees.
- **When a question is over** (`HudhudEars`): words unchanged for 1.2 s (1.9 s after a word that joins to more,
  `HudhudSpeech.endsOpen`: "Ali ka…") close the microphone; the recogniser then has 1.2 s to hand its words over, else the
  last words heard are the question; nothing heard in 7 s is nothing; 15 s at most; an error after words were heard keeps
  them. The recogniser is asked for the same 1.2 s pause too.
- **His acts** (`HudhudActs`; `Ask.Act`: "urr ke dikhao", "naach ke dikhao", "uchhal ke dikhao"): a tap on him plays one at
  random, never the same twice running — fly off the screen and back over the whole window, flap, dance, hop, spin — with a
  light haptic tick at take-off and landing (CONFIRM on Android 11+, else KEYBOARD_TAP; the phone's own touch-feedback
  setting holds). The wings are his two drawings (happy: raised, idle: folded) changed nine times a second. With the phone's
  animations off: the tick and his glad pose only. Opened from his face, he flaps once as the sheet arrives.
- **The owner's name in setup** (`ShopNameActivity`, `etOwnerName`, "What should Hudhud call you?"): optional, kept on this
  phone only (HudhudPrefs), never in the book.
- Strings (nine languages): hudhud_took_as, hudhud_act_*, hudhud_chat_can_talk, hudhud_chat_address(_named),
  hudhud_salaam_reply_named, hudhud_need_*, hudhud_t_cashbook, hudhud_cashbook_none, hudhud_t_returns, hudhud_returns_none,
  hudhud_l_net/_returned_worth/_refunded/_total/_since_counting, hudhud_count_none, hudhud_none_yet,
  hudhud_chip_cashbook/_returns, hudhud_voice_fallback, hudhud_style_professional, hudhud_name_say(_help); rewritten: the
  greeting, his introduction, the talk lines, "unknown", the voice sample; gone: hudhud_can_spoken, hudhud_need_name,
  hudhud_did_you_mean, hudhud_unknown_try.
- Tests: HudhudSenseTest (held-out floor 88%), HudhudModelTest, HudhudSayTest, HudhudSpeechTest, HudhudTest and
  HudhudMindTest (the owner's sentences), HudhudWordsTest (with the shipped sense; the cashbook's and returns' chips). The
  shared tests were run locally with Gradle's own compiler (lesson 93); the app's files were read, not compiled — **CI is the
  first build, and nothing was tried on a real phone** (the voices and their fallback, the end of listening, the acts, the
  haptics).
- **Arabic's article in the sense (13 Nov 2026, the same day, lesson 111):** in an Arabic sentence (`HudhudMind.arabicOnly`,
  now internal) a word with "ال", "وال", "بال", "فال", "كال" or "لل" in front also gives the sense the word without it —
  its word, sound and three-letter pieces (`HudhudSense.articleless`, at least three letters left). No bank sentence
  added; the sense learnt again (sense.bin ≈365 KB, 14,212 pieces). Shared Hudhud and Voice tests: 155 pass locally.
- **Whole figures to the voice (13 Nov 2026, the owner's phone: "Rs 141,768" heard as 141 rupees and 768, "Rs 159,426" as
  159 and 426):** the voice took the grouping comma for a break. `HudhudSay.plainFigure` hands it the figure whole
  ("141768 رپيا"), a decimal only when there are real paise ("1250.50"); every other comma-grouped figure (another
  currency, a count) loses its commas too (`COMMA_GROUPED`). HudhudSayTest holds both screenshots' figures.
- **Each language speaks only its own (14 Nov 2026, the owner: "Sindhi Urdu mein nahi bolni chahiye"):** the plan no
  longer falls back to another language (`HudhudVoice.chain` is the app's language alone). Google's Text-to-Speech has
  no Sindhi voice (support.google.com/accessibility/android/answer/11101402, checked 13 Nov 2026), so a Sindhi phone
  without one gets the written answer and `hudhud_no_voice` once.
- **The chips after the retrain (13 Nov 2026, the build of f5fd011 failed on HudhudWordsTest):** the Arabic retrain made
  the sense 0.99 sure that Farsi's "امروز چه گذشت" (what happened today, `hudhud_chip_activity`) asked the date — the bank
  had "گذشت" only as "last" (هفته گذشته), never as "happened" — so it overruled the rules' right reading. Five Farsi
  sentences with "گذشت" as "happened" went into `more/fa.tsv` (not the chip's own sentence) and the sense learnt again;
  that turned English "Money in today" (`hudhud_chip_collected`) into the cashbook — "Money in" is the Cashbook's own
  button, so the chip said two things: it reads "Payments received today" now (the other eight languages already said
  "money that came"). HudhudWordsTest can be run locally (lesson 112).
- **Not yet:** Windows has no Hudhud; Roman Urdu now reads lowest on the held-out set (88%); the sense knows only what the
  bank teaches — a new kind of question needs sentences in the bank and the sense learnt again.
- **His acts, from the owner's screen recording (13 Nov 2026, 13 s, read frame by frame at 30 and 54 fps):**
  - A tap on him showed a grey box: the stage's foreground was `selectableItemBackgroundBorderless`, and a borderless
    ripple drawn as a foreground is cut to the view's rectangle (lesson 113); while he hopped out of it, the box stood
    empty. `fg_hudhud_stage` rings him only for keyboard focus; his act is the answer to a touch.
  - He landed 50 dp above his stage and then jumped into it: "I didn't catch that" made the sheet shorter while he was in
    the air, and his landing place had been worked out at take-off. He flies in a layer over the window that a
    pre-draw listener moves with his stage every frame (`HudhudActs.follow`, lesson 115), so every act ends on the stage.
  - The sheet itself dropped in one frame: `SheetEase` leads the sheet's height to its new content over 260 ms
    (`MotionKit.STANDARD`) — only when what the sheet shows changed height, never for the keyboard or insets; the part
    that scrolls takes up the difference, so the box and chips at the foot do not move. Animations off: at once.
  - His wing beat shook his head: "happy" (wings up) and "idle" (folded) are two poses, the head 27 of 512 lower and 12
    to the right in "happy", so swapping them nine times a second jumped his head about 9 dp. In the air "happy" is
    drawn with its head on "idle"'s (`HAPPY_HEAD_X/Y`, measured by matching the heads; `ScaleType.MATRIX`, `frame`); on
    the ground the drawings keep their shared feet (lesson 114).
  - He took off folded whatever the stage showed and landed in a pose the stage did not show; now he takes off in the
    stage's drawing and lands in the one it shows when he is back (`current`, `settle`). The way down starts gently from
    his hover (it darted at full speed) and he turns in 160 ms instead of flipping. Pose changes on the stage: the new
    drawing comes in on top and the old one goes in the second half (both fading at once left him half see-through).
  - Not changed, the owner's to decide: proper flight drawings (wings mid and down) would make the beat a real flap;
    a soft ground shadow while he hops; whether a tap while he listens should play an act. Not seen on a phone yet.

### 14 Nov 2026: Hudhud's history, his own story, the Personal tab, matters of faith, his voice settings, bird calls and flights (phone; CI only — nothing tried on a real phone)

The owner's round of 14 Nov: Hudhud knows when the app was started and published and when he himself was added; tells his
own story as the hoopoe of Sulaiman (peace be upon him), in the first person, with its outcome as the Quran gives it;
answers Tawheed, Hamd and Risalat when — and only when — asked; keeps all of that in a quiet Personal tab; and has a
voice of his own (a Cartoon style, a pace slider, bird calls). **Only plain shared Kotlin was compiled and run here
(lesson 93); every Android file is CI's first build, and no sound, animation, voice, haptic or slider was heard or seen
on a phone.** Nothing in `HudhudMind`, the bank or `sense.bin` changed (lesson 121).

- **Three strict readers** (`HudhudStory`, `HudhudFaith`, over `StrictWords`; lesson 121): `AboutTopic` gained APP_STARTED,
  APP_PUBLISHED, HUDHUD_ADDED, APP_JOURNEY, HOOPOE_STORY, TAWHEED, HAMD and RISALAT (15 in all). The story reader is
  asked first in `byRules`, the faith reader after talk and the address case, both before `HudhudMind`; `decide` never lets
  the sense turn their readings (`STORY_TOPICS`, `FAITH_TOPICS`) and the sense's meaning map has nothing for them.
- **History** (`AppHistory`, `HudhudFacts`): four dates a record proves — the first work saved 13 Jul 2026 (the
  repository's first day, 17:55 UTC), Google's production access 16 Sep, "public by" 28 Oct (the owner's confirmation)
  and Hudhud's first commit 12 Nov. It says "the first work saved", never "made"; the word is **published**, never
  "launched", in every language (`check_strings.py`'s `history_failures`, keys named by `HISTORY_KEY`, also refuses a name
  for the queen). **The day it first became public is not in the records**: this file says the first release was sent for
  review on 19 Sep and an older note of the owner's says 17 Sep, so the answer gives production access and "confirmed
  public by" and nothing between — ask the owner, then add the day to `AppHistory`. The test build says it is not the
  Play one (`hudhud_hist_test_build`); the Windows app's date is not said (nothing proves it). Days since the first work
  and since Hudhud are counted from midday, so a clock change cannot move a day. Chips: `hudhud_chip_published`,
  `_hudhud_added`, `_history`.
- **His own story** (`hudhud_story_1..11`, `hudhud_t_story`, `hudhud_story_note`): the hoopoe of Sulaiman, An-Naml
  27:16–44, first person, in eleven parts, ending with the outcome the surah gives (27:44). The queen is never named. The
  Arabic of 27:26 and 27:44 is shown as text (`HudhudStory.VERSES`); the note says it is a brief telling, not a
  translation, and sends to a qualified scholar. It is spoken in full, a sentence at a time, in the phone's own voice
  ("(27:26)"-style addresses are cut for the ear, `HudhudSpeech.withoutVerseRefs`). It stops with what already stops him —
  the speaker switch, a tap on the round button, "chup"/"bas", or typing; **there is no Stop button of its own.**
- **Matters of faith** (`HudhudFaith`): answered only when asked — never on Home, in a notification, on the lock screen, in a
  document or beside a figure. Verses shown as Arabic text and never spoken: Tawheed 112:1–4, 21:22, 27:26; Hamd 1:2, 17:44,
  24:41, 11:88; Risalat the shahada (shown by name) with 33:40 and 33:56. Taken on 14 Nov 2026 from quran.com,
  quranworld.net, alim.org and tohed.com, each checked against a second site (the shahada: imam-us.org and
  falkirkislamiccentre.org). The meaning is in his own words (`hudhud_faith_*`) under `hudhud_faith_note`. A name that is
  also a matter of faith (Muhammad, Nabi, Ali) is read so only when the book has nobody by it. **Not a scholar's work: the
  chosen verses and the texts want a qualified Hanafi scholar's read, the Sindhi and Bengali wording a native's.**
- **Reverent answers** (`Answer.reverent`, `Mood.CALM`): no bird call, no glad hop, never written to the check log, never put
  in `before` (the talk goes on from the answer before it); the sheet moves to the Personal tab and any other answer moves
  it back.
- **The Personal tab** (`tabHudAsk`/`tabHudPersonal`, `hudhud_tab_ask/_personal`; `HudhudSheet.selectTab` changes only the
  chips): "Ask" is first and open; "Personal" holds `HudhudBook.personalChips()` — his story, Tawheed, Hamd, Risalat. The Ask
  tab's chips never mention faith. **The owner's rule: personal things stay personal, the app's purpose stays the shop.**
- **Hudhud's settings** (`HudhudVoiceSheet`, `sheet_hudhud_voice.xml`; until 23 Dec 2026 "Voice settings"; order held by
  `HudhudSettingsSheetTest`, what is said in each state by `HudhudSettingsRules`): what he calls the owner (`etHudCallMe`, 30
  letters, `HudhudPrefs.CALL_ME_MAX`); the voice — "Voice N" chips for the phone's offline voices (six at most, the chosen one
  always among them), style chips Professional (rate 1.0, pitch 1.0, the default), Gentle (0.95, 1.0), Lively (1.08, 1.15), Serious
  (0.9, 0.86), Cartoon (1.1, 1.5), each heard when chosen, a pace slider 0.6 to 1.5 in steps of 0.1 (`HudhudPace`: `snap` goes
  through BigDecimal because Material's Slider throws at draw time for a value off its steps), the sample, and a fold with the ways
  of saying his name and "Alhamdulillah" as "Way 1, 2, 3" (never the engine's spelling on the screen); the bird-calls switch with
  three chips to hear them; how he listens, its result right under the switch; the faith choice; the original voice settings back
  (asks first; name, faith and listening stay); and the answer log's switch and share behind a collapsed "Tools" row
  (`llHudTools`). Each language speaks only its own voice (no fallback to another): a Sindhi phone has none from Google, so
  it gets the written answer and `hudhud_no_voice`.
- **Bird calls** (`HudhudChirp`, `HudhudChirpPlayer`): HOOP before an answer, READY before the microphone opens
  (`HudhudEars.start(leadMillis)` waits for it, 60 ms gap), GLAD before good news — made from numbers at run time (22,050 Hz,
  peak 16,000; **no sound file, +0 MB**), played as assistant sound. On by default only in the Cartoon style until the owner
  sets the switch himself; none before a reverent answer. Not heard on a phone.
- **Pronunciation** (`HudhudPronounce`): "Alhamdulillah" has three ways in each of en, ur, ar, fa, hi, bn and in, applied to
  every sentence it is in (`apply(text, language, wayOf)`); ﷺ is said in full in the app's language; بکری is read as selling
  only in the two sale frames (the word also means a goat); the developer's first name is spelled for an English voice the
  way it is said. `HudhudWordsTest` fails when a way does not change the settings' sample sentence (broken on purpose once,
  to see it fail).
- **Money in words** (`HudhudMoneyWords`, `HudhudSay.forVoice(signs…)`): the shop's own currency said in words from the
  phone's ICU/CLDR tables (digits `-u-nu-latn`, no grouping; nothing when the tables have no name; `isoOf(sign)` through
  `Currency.CHOICES`), so a dinar is not read as a rupee; the rupee keeps its old path; dinars keep three decimals.
- **The sheet** (`HudhudSheet`, `HudhudActs`, `HudhudMotion`): a sky band with three perches (`bg_hudhud_sky/_perch/_shadow`);
  he flies between them — FLY stays on the new perch, VISIT returns, FLAP, HOP, DANCE, SPIN — on arcs clamped inside the sky,
  mirrored in right-to-left, compact while the keyboard is up. The round button is one (`Action {MIC, SEND, STOP}`).
  **Conversation mode:** after an answer he listens again (450 ms) for at most 12 turns, the talk carried in `before`;
  silence after an answer ends it quietly (`hudhud_conversation_wait`), as do "bas"/"chup"/"khuda hafiz", typing, a tap while
  he listens, or leaving.
- **The developer** (`hudhud_about_maker`): says who made the app and him — the name and company the owner gave — and ends
  with the credit to Allah (`hudhud_faith_credit`); "munshi" is gone from every language, he is the shop's assistant.
- **From the owner's check logs, by class (lesson 120, no row copied):** `Ask.CallMe` — a statement of what to call him
  ("my name is …", "call me …", "mera naam … hai", "mujhe … bulao" in nine languages; never "I am …", never a question or a
  how-to) sets the name he uses, one to three words, 30 letters, kept on this phone only, never carried in `before`, never
  turned by the sense; "do you know my name" and "mera naam bata do" ask it instead (`OWNER_NAME`; `onlyOrBare` lets two
  unknown words stand in "mera naam kya hai"). `WHO_OWES_LEAST` ("who owes least", `owedToUs`). "<somebody> ne … dene hain"
  is that somebody owing, not the shop (`NE_WORDS`, `SHOP_DOERS`, `otherDoer`), and `decide` keeps the figure the rules read
  against the sense (the likely-payers and not-paid answers are the exception). "Whose app is this" asks the maker (`WHOSE_APP`).
- **Hudhud only reads** (`scripts/check_hudhud_readonly.py`, run by `strings.yml`, which now also fires when it or
  `gen_viewer_dao.py` changes): no file of his may call a DAO write, run raw SQL, send, open an intent that sends or make a
  network call — 25 files checked against the 252 DAO writes. He brings the answer; the owner's own tap saves.
- **Measured here on the shared code (14 Nov 2026):** 165 shared tests pass; the held-out set 1,066 of 1,170 (91%); the
  owner's 1,000 sentences 723 (72%), exactly at its floor, so the floors stay as they were (SHORT 142, THOUSAND 723); Roman
  Urdu 115 of 130 (88%); `HudhudWordsTest` 7. New tests: HudhudStoryTest (16), HudhudStoryWayTest (6), HudhudFaithTest (8),
  HudhudChirpTest (6), HudhudMotionTest (7), HudhudPaceTest (7), HudhudPronounceTest (9); HudhudOnDeviceTest's settings test
  reads the style chips and the slider (CI only).
- **Not done, with the reason:** a Stop button for the story; the first public day (the owner's to give); a scholar's read of
  the faith and story texts; a native read of Sindhi and Bengali; a test of `personalChips()` and of the reverent flow on a
  device; and the app side — `HudhudVoiceSheet`, `HudhudChirpPlayer`, `HudhudMoneyWords`, the sheet and the answers — has never
  been compiled.


### 14 Nov 2026: Hudhud reads the private note, asks one gate, and is held to the app's own map (phone; CI only — nothing tried on a real phone)

The owner's rules of 14 Nov (14:16, 14:47): a customer's private note is told in full, written and spoken (the speaker switch
stays his); whoever holds the phone sees everything the app shows him — **a cashier signed in under counter mode sees only what
his own screens show (choice A); the owner, and a phone with counter mode off, see everything**; Hudhud's reach is the app's own
map, not a list somebody remembered; no paid model, nothing downloaded, the app does not grow. Nothing in `HudhudMind`, the
bank or `sense.bin` changed (lessons 106, 111, 116, 121).

- **The private note** (`HudhudNote`, shared, a public object over `StrictWords`; `Ask.Person(ids, Facet.NOTE)` and
  `Ask.NeedName(Facet.NOTE)`, asked in `byRules` after the figure and product readings, before `byFeature`, and never turned
  by the sense — `isNoteAsk` in `decide`, `labelOf(NOTE)` is null). It reads "Bashir ka note", "uska niji note", "kis kis ka
  note hai", "my notes", "who has a note" and their forms in the nine languages (note, memo, yaaddasht, نوٹ, نوٽ, ملاحظة,
  یادداشت, नोट, নোট; Indonesian "catatan" only with "pribadi") **only when every word is the note's own or a little word that
  asks nothing**. Deliberately conservative: an unknown word, a figure, or a note given, written or removed is not read;
  "nota" (a bill), "نوٹس"/"نوٽس" (a notice, banknotes) and "banknote" are never the word; "Bashir ko note do", "note likho",
  "credit note banao" and "100 ke note" are not asks (Hudhud cannot write a note: the owner's tap writes).
- **What the answers are:** a person named — his card, the label "Private note" and the note whole, a line of the note to a line
  of the card (`HudhudNote.linesOf`); long numbers in it (`secretsIn`: 7 or more digits in a row, or 9 in all, in any script's
  digits, with a leading "(" and its closing ")" going with the number; a date, a time and a small sum are not secrets) are shown
  and never said ("on the screen"), and a line with the currency sign and a digit is not said while Home's balance is hidden;
  nobody named — "whose?": `HudhudFacts.notesList`, the customers and suppliers who hold a note (`KhataDao.partyIdsWithNote`,
  read-only), the ones dealt with last first, five rows each asking for that one's note (`Row.ask`), how many in all, and where a
  note is written when nobody has one (⋮ → "Edit details" → "Private note"); a person before in the talk — his note, unless the
  sentence says everybody's or the owner's own; a name that is several people — a choice whose rows ask the note
  (`HudhudBook.pick(facet)`). **A helper's phone holds no private note** (see lesson 124): it says so instead of "none saved".
  The customer's DETAILS card does not include the note. Strings (nine languages): hudhud_need_note, hudhud_l_note_count,
  hudhud_need_note_hint, hudhud_note_none, hudhud_note_nobody, hudhud_note_helper; `hudhud_can_people` lists it. **Sindhi and
  Bengali wording is for a native read.**
- **One gate** (`HudhudGate`, app: `reports()`, `staff()`, `settings()` — each named after the permission it reads): every
  Hudhud file asks "who may see this?" through it, and the catalog's `check_gates` fails a file that asks `Access` itself. What
  the catalog found and was fixed: the staff count and the salaries are the owner's alone (STAFF — Staff is the owner's screen;
  `hudhud_owner_only_exact`, a manager is told so too, the old "owner only" meant owner or manager); the shop's **country**,
  email, tax number and bank details are the owner's (SETTINGS) and the whole-profile card leaves them out for others, so a
  number a cashier may not see is in no line and in no `Answer.secrets` (the country is a small deliberate change: no screen of
  a cashier names it); the shop's name, address, phone, currency and trade are everyone's (they are printed on what a cashier
  hands out). `HudhudBook.next()` offers no staff question to who may not ask it, and HudhudSheet's usual chips ask the gate.
- **The catalog** (`scripts/gen_hudhud_catalog.py`; `shared/hudhud/catalog/decisions.tsv` is the decisions, `catalog.tsv` the
  record the script writes; modes none, `--check`, `--report`, `--explain`; strings.yml runs `--check` and fires on the script
  and the folder): every Room column (31 tables, 392 columns), every profile field (24), screen (63), Home tile (22) and More
  entry has a decision — `READ` (a named reader, gate and screen, checked to exist and to apply the gate), `GAP` (Hudhud could
  tell it and does not yet: the honest backlog), `WITHHELD` (a secret, or a gate he keeps) or `STRUCT` (a key, a flag,
  plumbing). A new column or screen with no decision fails the build, as does a secret told or left undecided and a gate looser
  than its own screen's. Today: columns READ 59, GAP 167, WITHHELD 12, STRUCT 154; profile fields READ 14, GAP 10; screens
  OPEN 31, CHILD 14, OPENED 6, INFRA 6, GAP 6 (DuplicateCustomers, Help, MeraKhata, PaymentVoice, Viewer, Waris: no how-to page
  yet). **Drift protection, not proof** (lesson 125). The private note is `READ` with `reader=HudhudFacts.person`,
  `also=HudhudFacts.notesList`.
- **Settings, by tier** (the owner's yes, 14 Nov 15:02 and 15:26; the text size and the theme are built, see "Hudhud changes the look" at the end of this file): 🟢 LOOK — Hudhud may change at the owner's
  word, with Undo on the card: text size (four levels), theme (Light, Dark, System), his own voice and greeting switches;
  🟡 OPEN — he opens the screen and the owner taps: Automations, Payment Radar, Payment voice, Language, Mera Khata, Help,
  About; 🔴 NEVER — he only says where it is: App Lock, PINs, backup and restore, Waris, the helper phone, the shop's name, bank
  and currency, merging duplicates, erase all, share the app, screen privacy. Text size and theme rebuild the screen
  (`MoreSheet.textSize` → `TextSize.setLevel` + `recreate()`; theme `ThemeMode`), so the Hudhud sheet is opened again on the new
  screen with the card and its Undo (`HudhudLookDoor`, lesson 134), and `check_hudhud_readonly.py` shows that no other Hudhud file
  writes a setting. The other LOOK items (his own voice and greeting switches) were not part of that step.
- **Measured here (shared plain Kotlin, Gradle's own compiler, lesson 93):** HudhudNoteTest 32, HudhudNoteWayTest 11 (the way
  test goes through `Hudhud.understand` with the shipped sense, in a book with customers whose names hold the word), and all
  271 Hudhud and voice tests of the shared module pass together — the figures did not move: held-out 1,066 of 1,170 (91%),
  Roman Urdu 115 of 130, the owner's short lists 142 of 200, his 1,000 sentences 723. **Not compiled or run here:** everything in `app/`
  (HudhudFacts, HudhudBook, HudhudSheet, HudhudGate, the nine strings files' use) — CI is its first build — and nothing was
  tried on a real phone.
- **Not done, with the reason:** the DETAILS card has no note on purpose (asked for by its own words); in a book with a
  customer whose name holds "note", "Noor ka note" and "Store ka note" give his balance, as before the feature (accepted);
  other choice lists (a phone number, a limit) still open the customer's page on a tap instead of asking again; the 167 `GAP`
  columns (deep record questions) and the six screens with no how-to page are the next waves; the owner's offer of a review
  pass by a stronger model before the final APK waits for his yes.


### 14 Nov 2026: Hudhud changes the look — text size and theme, with Undo (phone; CI only — nothing tried on a real phone)

Importance 4 of 10 (the owner's rule, lesson 127): a good reader, the one door, the card and its Undo, the gate and the tests that
decide what is refused. The owner's tiers (15:02, 15:26): the LOOK items he may change at the owner's word, every change taken back
with one tap; everything else he shows, opens or says where it is. Nothing in `HudhudMind`, the bank or `sense.bin` changed.

- **The reader** (`HudhudLook`, shared, over `StrictWords`; lesson 121): an order is a `Request` — `Show`, `SizeTo(level)`,
  `SizeStep(by)`, `ThemeTo(mode)` — and says nothing else; `HudhudLook.plan(request, current)` is a pure function of where the
  setting stands now: `Change(made)`, `Same`, `Limit` (the largest or the smallest already) or `Show`. A `Made(setting, from, to)`
  gives its own `reversed()`, which is the Undo (lesson 130). Read only when every word is the look's own or a little word that asks
  nothing, at most 12 words, no figure: "make the text bigger" / "font bara karo" / "فونٹ بڑا کرو" are a **step** (Roman Urdu, Hindi and
  Urdu "bara karo" always), English "large" a **level**, an adjective beside "set"/"rakho" a level; a bare "dark mode" changes the
  theme, "off" flips only the theme it names; "size" alone shows the text size; a "?" or a question word shows instead of changing; two
  settings or two values in one sentence, a "how do I", a refusal ("don't make it bigger") and an unknown word are not read. Accepted
  edge: a customer named entirely of look words would be read as an order.
- **The one door** (`ui/HudhudLookDoor`, lesson 134): writes `TextSize.setLevel` or `ThemeMode.set`, leaves the note, asks for the
  rebuild; `BaseActivity.onResume` (when the book is not locked) calls `resume`, which reopens his sheet with `Reopen(made, heard,
  speak)`; a sheet opened silent stays silent. `HudhudSheet.current()` (internal) lets the on-device test hold the reopened sheet.
  Conversation mode ends at an order (the sheet is a new one after the rebuild); `before` never carries a look.
- **The card** (`HudhudBook.lookDone`): the setting's own name, where it stands now, "Was: <old>" (or "Taken back."), and Undo in
  the card's button; a `Same`/`Limit`/`Show` answer is told without any change. Strings (nine languages): hudhud_can_look,
  hudhud_look_was, hudhud_look_taken_back, hudhud_look_already, hudhud_look_largest, hudhud_look_smallest. **Sindhi, Bengali and
  Farsi wording is for a native read.**
- **The guard** (`scripts/check_hudhud_readonly.py` rule 4): `TextSize.setLevel`, `ThemeMode.set` and `.recreate(` only in
  `HudhudLookDoor.kt`; `ThemeMode.apply`, `AppCompatDelegate.set*` and `BusinessProfile.set*` in none of his files. Broken on purpose
  once (6 hits), then clean. The catalog (`decisions.tsv`): `more text_size` and `more theme` are `ANSWERED ask=Look tier=LOOK`.
- **Floors:** `HudhudOwnerSetTest.THOUSAND_FLOOR` is 722 (K0731 and K0735 now accept `|Look`; measured 724); the short lists stay 142.
- **Tests:** HudhudLookTest (37) and HudhudLookWayTest (16) in :shared; HudhudWordsTest holds the look chips and the two examples of
  the abilities card in all nine languages; `HudhudLookConstantsTest` (app) holds the reader's numbers equal to TextSize's and
  ThemeMode's; `HudhudOnDeviceTest.aLookOrderRebuildsTheScreenAndTheSheetComesBackWithItsUndo` (order, rebuild, card, Undo, card) — **it
  measures how ActivityScenario behaves after an app-made `recreate()`, which was not known beforehand.**
- **Measured here (plain shared Kotlin, Gradle's own compiler, lesson 93):** 324 tests in 23 Hudhud and voice classes pass,
  HudhudWordsTest 9 of 9, all 13 steps of the Strings workflow pass locally, the sense and the owner's lists keep their floors (the sense was not touched). **Not compiled or run here:**
  every file in `app/` (the door, `HudhudBook`'s look code, the sheet's edits, the `BaseActivity` hook, the on-device test) — CI is its
  first build.

### 15 Nov 2026: Hudhud, #26 deep record questions, names across scripts, spans, courtesy (phone and shared; CI only, nothing tried on a real phone)

Importance 7 (reads money and names). Plain shared Kotlin only was compiled and run here (lesson 93): 456 shared tests, HudhudWordsTest 9, all 13 Strings steps pass; floors held (held-out 1067 of 1170, short lists 143, thousand 724). Every `app/` file is CI's first build.

- **Spans** (`Ask.SpanLimit(options, long)`, `Ask.Now(ask)`, `limitSpan`, `keepWithinReach`, `spanOf`): a question over a span the book cannot answer (a sale over a year when the book is a month old) says so and offers the spans it can; `Now` carries the answer of "now" when the span word is only a setting of the same ask. `VoiceQuestion.Window` gained LAST_6_MONTHS, THIS_YEAR, LAST_YEAR, ALL_TIME (`isLong`); `KhataDao.firstSaleAt` tells where the book begins. A span's own "last" is never read as the customer's last entry.
- **Names across scripts** (`HudhudNameBridge`): an Urdu, Arabic, Hindi or Bengali spelling meets the Latin name by its letters, a tie is a choice. Guards: `knowsWord`/`ordinaryWord`, `foldBlocked`, `salaamHeadRead`, `CALLS_AS_NAMES`, soft words (lessons 136-141). Accepted and recorded: 12 Arabic-script ordinary words still bridge to a name (اسلام, امان, امنہ, ایل, باز, دست, فتح, ماضی, محفوظ, کشف and two more), Bengali ইউসুফ is not bridged, the Khata voice entry (`KhataActivity`) has the same cross-script weakness, Hudhud searches only customers, suppliers and products.
- **Courtesy** (lesson 142): four layers — `talk` refuses thank-you/goodbye when the sentence asks the book, `decide` takes the next non-courtesy guess, the fall-through answers Salaam/Hello only for a courtesy-only sentence, and the sense never sees a one-word courtesy (`senseHeard`).
- **Tests:** HudhudNamesTest, HudhudNameWordsTest, HudhudNameBridgeTest, HudhudSpansTest, HudhudFacetsTest, HudhudCourtesyTest. Not done: mutation pass on the new guards (a second commit), a per-page limits line ("hudood") in `HudhudBook.pages`, the "milega/milna" vocabulary gap (end-of-#26 retrain).

### 15 Nov 2026: Hudhud, #30 how long the shelf lasts (phone and shared; CI only, nothing tried on a real phone)

Importance 7 (reads stock and sales). "Urea kitne din chalegi?", "how long will the DAP last", "kab khatam hogi" in nine languages.

- **The rule** (`StockCover`, shared, pure): days = floor(on hand / (sold in the last 30 days / 30)); one rule for the answer and for the low-stock order
  (`Automations.reorder` now reads `StockCover.soldBase` and `WINDOW_MS`, so the two cannot disagree). Sales are counted in the shelf's unit
  (`Units.toBase`); sales in another unit that cannot be converted are "unknown", never "no sales". Results: `Days`, `NoStock`, `NoSales`, `Unknown`;
  capped at 99,999 days. A book whose first sale is younger than 30 days is divided by its own age (`HudhudFacts.goods`), never by 30.
- **The reader** (`Hudhud.withCover`, `asksCover`; `GoodsFacet.COVER`): a cover phrase, or a word for lasting with a word for time, or a run-out
  word with "when", or "how many days" without since/ago/old/passed. A lasting word alone ("kafi", "enough") is not enough. Only a stock,
  overview, cost or sold reading of a named product is turned; "kafi mehnga" stays the price, "kab aayi thi" the last delivery. With no product
  said, the product the talk was about is the product, replacing the readings that name nothing (Unknown, Clock, About, Drawer, Figure, Count,
  Today, an empty WhenPays; with no product at all, the products to choose from — told, not asked — except the expiring figure: "Expiry wala maal kab khatam hoga" stays the batches); a guess whose cover reading is sure is no guess. A cover ask is no span of the book (`standsNow`).
- **The answer** (REPORTS; a cashier is told only the owner or a manager sees it): the days as a figure, the shelf and the pace behind it
  (`hudhud_cover_basis`); under a day, out, no sales in 30 days and no movement are said in words. The chip is `hudhud_chip_cover` (nine languages;
  Sindhi, Bengali and Farsi wording is for a native read); HudhudWordsTest holds it as its own question in all nine.
- **Tests:** StockCoverTest (shared desktopTest; CI), HudhudCoverTest (5, nine languages, native-script product names: lesson 139), the chip in
  HudhudWordsTest. Mutations of the reader's guards run one at a time (`mut_cover.py`, 23 variants).
- **Not done:** a product's name across scripts is still not read; the pace is the last 30 days' sales, so a seasonal product is told the same
  as any (the card says "going by the last 30 days"); "how many days since Urea came" reads as OVERVIEW (before this change too).

### 15 Nov 2026: Hudhud, #26 step 4: who bought it, over the days asked (phone and shared; CI only, nothing tried on a real phone)

Importance 7 (reads sales and customers). "Aaj Urea kis ne khareedi", "who bought Urea yesterday", "is mahine Urea kis kis ne li".

- **The bug class:** the reader already attached the days to a buyers question, but `spanMatters`/`longOk` left BUYERS out, so the ask was wrapped in
  `Ask.Now` ("as it stands now") and a span the book cannot reach was never told; and the app's BUYERS branch (`HudhudFacts.goods`) ignored `window` and
  listed every sale ever. Now BUYERS is a span ask like SOLD (long spans are limited the same way), the branch reads `Hudhud.span(window)` and says the
  days on the card; none in the days is `hudhud_buyers_none_span` (nine languages; Sindhi, Bengali, Farsi for a native read). No span: every sale, as before.
- **"Urea kitni bik gayi":** the stem "bik" alone is selling, but only with a product named, a count asked (`HOW_MANY`) and no "nahi" (`soldStem` in
  `byRules`). It is NOT in `VoiceQuestion.SALES`: put there it turned "kaun sa maal nahi bik raha" (dead stock) into a sales figure and the owner's short
  list fell from 143 to 142 (caught by the floor).
- **Not done:** "Urea kal kis kis ko bechi" loses "kal" (ambiguous word); `ProductCustomersActivity` has no date range, so Open still shows every buyer.
- Tests: HudhudBuyersSpanTest (4); mutations in /tmp (`mut_buyers.py`, 6 variants).

### 15 Nov 2026: Hudhud, the hudood line on each help page (phone; CI only, nothing tried on a real phone)

Importance 5 (a reader's words, no figure moves). A help page now ends with who may open its screen on a counter phone ("only the owner,
with the PIN" / "the owner or a manager"); a screen anyone may open says nothing.

- **One source** (`HudhudGate.pageLimit`): the screen's own gate `AccessUi.needs(screen)` (the table every screen asks) and `Access.ownerOnly`
  (settings, backup and staff are the owner's alone). No list of Hudhud's own, so a gate changed there is told here with no second edit.
  `Page.gate` defaults to the screen the page opens; the three pages that only say where a screen is (Duplicates, Helper's phone, Waris)
  name that screen's class. Spoken after the page's words. Strings `hudhud_limit_owner`/`_manager` (nine languages; Sindhi, Bengali, Farsi
  wording for a native read). HudhudPageLimitTest (app).
- **Not said:** an action's own gate inside a screen (a cashier opens Cashbook but needs a manager's PIN to void) is the screen's to ask;
  the line says only who opens the screen.

### 15 Nov 2026: Hudhud, a bare "bill" (phone and shared; CI only, nothing tried on a real phone)

Importance 6 (words only, no figure moves). The owner's list had 22 misses on the word "bill" alone (meanings 30, 33): a shop says it for the
paper it hands a customer, the one a supplier sends and the one the light company sends.

- **The rule** (`Hudhud.byFeature`, `BILL_EDIT`, `BILL_DUE`, `PURCHASE_SIDE`): with no supplier or purchase word, making, sending, changing a bill
  or one customer's is the documents page; owing, late, a day, a reminder is `DidYouMean([Help(intro_cashbook), Status(BILLS)])` (utility or
  supplier). A supplier or purchase word keeps the supplier's bills as before.
- **The class it taught (lesson 145):** a rule the rules read is not yet the answer: `decide` lets the sense overrule a reading unless it is
  listed (`featureNamed`, `isBareBillChoice`). The sense learnt every "bill" as a count of supplier bills and turned the rules' reading at once;
  the first tests called `byRules` alone and passed while the pipeline did not. The probe harness passes NO topics, so a page rule shows as
  missing there: judge a page rule by a test through `Hudhud.understand` with the page list (HudhudBillWordTest does).
- **Measured here:** owner's 1,000 sentences 727 -> 735 (floor raised to 735), short lists 143, held-out 1068, 479+ shared tests, 13 Strings steps pass;
  the three guards were broken one at a time, each killed by a test.

### 15 Nov 2026: Hudhud, the best and the worst of the goods (phone and shared; CI only, nothing tried on a real phone)

Importance 5 (a reader's words, no figure moves). "Kaun si cheez par nuqsan hai", "sab se zyada munafa kis item par hai", "sab se kam kya bikta
hai", "kaun sa maal chal nahi raha" read as supplier figures or a count of low stock.

- **The rule** (`Hudhud.itemRankPage`, in `byFeature` and `featureNamed`): an item word (cheez, item, maal, product, nine languages) with a profit or
  loss word opens Insights (it ranks the products by profit); an item word with "not moving" words, or "least" with a selling word and no day,
  month or customer word (`NOT_GOODS`), opens the sales report (it names the dead stock). A count ("kitne") is never read. The top sellers stay `TopGoods`.
- **Measured here:** owner's 1,000 sentences 735 -> 739 (floor 739), held-out 1068, 484 shared tests, 13 Strings steps pass; four guards broken one at a
  time, the day/customer one survived at first and has its test now. HudhudItemRankTest runs through `understand` with the sense (lesson 145).
- **Not done:** "dobara mangwani chahiye" and "demand zyada" still read as low stock (arguably right; the owner's list wants the sales pages);
  "sab se mehnga item kaun sa bika" and "season ka sab se achha item" are other readings.

### 15 Nov 2026: Hudhud, whom to remind, and a short word that was taken for a product (phone and shared; CI only, nothing tried on a real phone)

Importance 6. Two classes found in the owner's list, one fix each.

- **Whom to remind** (`Hudhud.remindPage`, `REMIND_WORDS`, `WHOM`): "Kis ko yaad dilana hai" was read as who made the app, "Kis ko phone karna hai" as somebody's
  phone number. Reminding for money is now the Follow-up page; a sentence that also asks WHOM ("kis ko", "kin se", "whom") is the ones who have not paid
  (`Figure(NOT_PAID)`, as the book holds them); a bill's reminder is the bill rule's, a stock reminder, a supplier's and a setting are other readings.
- **A short word is not a product** (`shortOrdinaryPrefix`, in `namedIn` and `knownName`): the Urdu "par" (on) is the start of "Paracetamol", and the name search took
  it for the product: "WhatsApp par ..." and "kis par" were that product's overview or its buyers, in every sentence with "par" for any shop with such a product
  or a customer called Parvez. A word of at most four letters that the sense knows as a word of the language names something only as a whole word of that name.
  Latin letters only (the other scripts have `foldBlocked`, lesson 139).
- **Measured here:** owner's 1,000 sentences 739 -> 779 (floor 779), short lists 143 -> 146 (floor 146), held-out 1068, 489 shared tests, HudhudWordsTest 9;
  eight guards broken one at a time, two survived at first (the `knownName` use and the whole-word exception) and have their tests now.
- **Recommendation:** run every word of the bank as a one-word sentence against a book with a name for each letter pair, as lesson 140 did for the other scripts,
  to find the next short word taken for a name.

### 15 Nov 2026: Hudhud, old and doubtful dues (phone and shared; CI only, nothing tried on a real phone)

Importance 6 (words only, no figure moves). "Kis ka udhaar sab se purana hai", "kis ka udhaar doob sakta hai", "kaun payment dene mein sust
hai" read as the biggest debt, the shop's own payables or a guess.

- **The rule** (`Hudhud.agedDues`, in `byFeature` and `featureNamed`): an ageing word (`AGED_WORDS`: oldest, overdue, slow to pay, bad debt,
  "bohat dair se", "doob sakta", "sust"... in the nine languages) together with a word for money owed (`OWED_WORDS`), nobody and no product
  named, no bill, supplier, purchase or goods word: the dues by age page (`screen_aging`), which ranks every customer by how long his money
  has stood. "Kis ka udhaar sab se zyada hai" stays the biggest debt (no ageing word).
- **The owner's lists disagree with each other here, said plainly:** P058 (short list) accepted only a figure for "Kis ka udhaar sab se
  purana hai", while L005 ("khata sab se purana") and meaning 19 of the 1,000 accept the aging page. The aging page is the more exact answer,
  so P058 now accepts it too; no other expectation was changed.
- **Measured here:** owner's 1,000 sentences 779 -> 785 (floor 785), short lists 146, held-out 1068, 494 shared tests, HudhudWordsTest 9; seven
  guards broken one at a time, the purchase-side one survived at first and has its test now (HudhudAgedDuesTest, through `understand` with the sense).
- **Not done:** "Kis ne udhaar liya" (meaning 10) still reads as who owes; its accepted readings (Activity, Credit span) need a span or a rule that
  "liya" without a span is the day's credit — undecided, since "kis ne udhaar liya" may also mean who owes now.

### 15 Nov 2026: Hudhud, the catalog's cheques-and-invoices group (phone and shared; CI only, nothing tried on a real phone)

Importance 8 (money: what is owed on a cheque or an invoice). The owner's basis (15 Nov, 12:21): the data is definite (the app's own tables), so the work
is angles over the catalog's columns, each through the whole pipeline. This group moved 3 cheque columns and 8 invoice columns from GAP to READ.

- **Cheques by state** (`Ask.Status(CHEQUES, ChequeState)`, `withCheque`, `chequeState`): "which cheques bounced / cleared" in nine languages (past forms only:
  "bounce"/"clear" alone stay the waiting ones, "kab clear hoga" is a future question). `HudhudFacts.chequesIn` lists them newest due day first with number,
  bank and day on each row; the sum is REPORTS. The list does not carry `settledAt`, so "when did it clear" is not told (GAP, said in the catalog).
- **Invoices with money still due** (`StatusOf.INVOICES`, `unpaidInvoices`, `HudhudFacts.invoicesDue`, `KhataDao.invoicesWithPaymentOnce`, read only): the invoice
  screen's own rule — a balance exists only where an amount received is written (`totals.balanceDue`, `Money.isPositive`). An invoice with a due day and no payment
  written is counted on its own line ("Due day set, no payment written"), never called unpaid. Kind INVOICE only, not cancelled. Not read when a bill word, a
  supplier word or a purchase word is in the sentence (the supplier's papers are another page).
- **The protection (lesson 145):** only the rules make `Status(INVOICES)` (`keyOf` is null: the bank has no meaning for it), and the sense had learnt every
  "invoices" as a count, so `decide` returns it unturned. A quotation / proforma / sales order / challan word opens the documents page (`OTHER_DOCS`, in `byFeature`
  and `featureNamed`; the sense had read "quotations open" as the app's opens). A supplier word does NOT change that: the guard was tried and changed no answer,
  and the documents page is the only one that names quotations — dead code removed (lesson 129).
- **Mutations:** 10 variants one at a time against HudhudChequeInvoiceTest (7); three survived at first (the bill and supplier exclusions, a redundant `featureNamed`
  clause); the clause was removed, two tests added, all killed.
- **Strings (nine languages):** hudhud_t_invoices_due, hudhud_invoices_none, hudhud_l_invoices_unrecorded, hudhud_cheques_bounced_none, hudhud_cheques_cleared_none.
  **Sindhi, Bengali and Farsi wording is for a native read.**
- **Measured here (plain shared Kotlin, lesson 93):** 501 shared tests, HudhudWordsTest 9, all 13 Strings steps and the catalog check pass; floors held (short 146, thousand 785).
  **Not compiled:** `HudhudFacts`, `HudhudBook`, the DAO query and the strings — CI is their first build.
- **Not done:** a person's own cheques ("Ali Raza ka cheque kab clear hoga" stays his page); "Sales order kitne hain" with no topic list reads a sales figure
  (the page rule needs the book's page list, which the app passes); the invoice's phone, note and charge label stay GAP.

### 15 Nov 2026: Hudhud, the transactions group, four helpers' round and a review set (phone and shared; CI green at 0e8fc37, nothing tried on a real phone)

Importance 8 (money, stock, staff). The owner's basis: the data is definite (the app's own tables), so the work is angles over the catalog, each run through the whole
pipeline (lesson 145), whole classes fixed, floors re-measured. He approved four helpers at once (git worktrees, own harness each, none pushed; the lead merged by
cherry-pick, regenerated `catalog.tsv`, ran everything and pushed once).

- **Transactions group** (a46cb53): entry number, way of paying, loan, bin and the entry's goods lines read from `HudhudEntryDetailTest`'s classes.
- **A, the counter** (`HudhudCounter`, `Ask.Counter`, 18 facets, `HudhudCounterFacts`): sales tickets, returns, shifts, discounts given, loyalty, cashiers. Every card is
  REPORTS-only, stricter than the counter's own screens. Its block runs first in `byRules` (before C's staff reader: "kis cashier ne sab se zyada becha" was read as staff).
- **B, papers and records** (`HudhudRecords`, `Ask.Paper`): last bill, order, invoice, schemes; `HudhudFacts` paper/scheme answers; owner_1000 rows K0881, K0889, K0898, K0899
  now also accept `Help:screen_schemes|Paper`.
- **C, staff, plans, cheques, audit** (`HudhudRecordFacts`, `Ask.Record`, `understand(..., staff)`, `auditActionName`, `HudhudFacts.TOP` internal): protected in `decide`.
- **E, everyday phrasing** (`HudhudReviewAnswersTest`, 47 tests): `willPay` negation, `goodsShape`, `partOfDay`, VoiceQuestion's LEAST before MOST, part-of-day and event spans.
  Of 244 misses in the baseline 152 now read right (+5 told as a guess), 86 still miss.
- **D, the review**: 1,115 everyday sentences in nine languages (none from the owner's photos), 865 read as meant (ur-Latn 79.5%, ur 80.6%, en 83%, hi 78%, bn 78%, in 77%, sd 72%,
  ar 71%, fa 71%). They are now **`review_d.tsv` + `HudhudReviewSetTest`**: the 865 are held to the exact reading they have (`HudhudShown.of`, shared with the owner set's test),
  the other 250 are listed so a fix can promote them (write OK in their status column). Broken on purpose once: it fails and names the sentence.
- **Measured here (plain shared Kotlin, lesson 93):** 626 tests in 43 classes, HudhudWordsTest 9, all 13 Strings steps, floors SHORT 148 and THOUSAND 791, held-out 1068 of 1170.
  Catalog: columns READ 207, GAP 19, WITHHELD 12, STRUCT 154. CI at 0e8fc37: Strings, Keyboard, Android, Screen proof, Windows and On-device all green.
- **Honest gaps (the review's, said once):** follow-ups that carry the person need HudhudMind (off limits here); spelled-out amounts in hi, bn, ar, fa, sd, in (a wrong figure is
  worse than a miss, and there is no native check); "tagihan terbesar" reads Count(BILLS); "cash aur card se kitna aaya" reads the cashbook; "aaj ke sab bill dikhao" reads a count;
  "Imran ka phone number" asks for a name; Farsi "...دادیم یا نه" reads an entry; Hindi "आज की हाज़री" reads the clock; multi-word native product names ("ڈی اے پی") are not found;
  K0572 stays a miss (add `Record:PLAN` to its acceptance if agreed); 19 GAP columns remain (profile fields such as terms and receipt header, cashbook.paymentRef, invoice phone and
  note, parties.createdAt). Realistic accuracy on the owner's own kind of questions is about 78%; the 91% held-out figure is optimistic. Sindhi, Bengali and Farsi wording is for a
  native read; the faith and story texts want a qualified Hanafi scholar.

### 15 Nov 2026: Hudhud, the Opus review (set O; phone and shared; CI only, nothing tried on a real phone)

Opus read the build with 1,167 fresh sentences in nine languages (`review_o.tsv`, invented names only): 208 read wrong before, 93 after. `HudhudReviewOpusSetTest` holds the 1,074 right readings exactly and lists the 93 misses; `HudhudReviewOTest` (15 tests) has the guard sentences per class. Classes fixed (rules only; the bank, `sense.bin`, HudhudMind and HudhudSense untouched): the shop's total owed read the wrong way round, a product's cost read as its price, Arabic "how much did I sell" opening a customer, Bengali "please" read as tax, how-to questions opening the wrong help page, delete orders ("khata delete kar do") opening the delete page, "kar do" read as the number 2, PIN and recovery asks opening the lock page, unpaid supplier bills, stopped customers. Change orders only show the current value; nothing is written.
- Floors now SHORT 153, THOUSAND 796; held-out 1,068 of 1,170; 642 shared tests.
- **Left:** 41 of the 93 are a product named in Urdu or Hindi script while the shop saved it in Latin letters (a product-name bridge; bigger and riskier); "kal" (yesterday or total); a cashier asking for the owner's pay list reads the owner's name (the gate decides who sees it).
- On-device CI of 8baa6a8 hit its 80-minute limit and was cancelled (the run before took 52 minutes); the change held only a test file.

### 15 Nov 2026: the last GAP columns, a cost leak and a column check (phone and shared; CI only, nothing tried on a real phone)

Importance 8 (private data, money). The catalog's GAP columns went 19 -> 6, one new permanent check, one real bug, 85 review sentences promoted.

- **GAP columns 19 -> 6** (`HudhudFacts`, `decisions.tsv`): a customer's "Added on", a last entry's rate type, season and recovery doubt, the shop's Urdu name and (owner only, 200 letters) its terms, an invoice's added-on, phone, charge and note (charge and note REPORTS), a cashbook row's payment reference (shown, never said). Still GAP, with the reason in the catalog: book_seals sealedAt/leafCount, loyalty.note, sale_items costRate/taxRate, schemes.createdAt, the profile's trade-other and look fields, receiptHeader. On-device test `theRecordLinesOfTheCatalogAreToldFromTheBook`; `HudhudFacts` is not compiled until CI.
- **A real leak, fixed:** a helper's copy and a Waris snapshot (secrets = false) carried each counter sale line's **costRate**, the owner's cost, while the product's cost price was already held back (8 Nov m42). `saleItemToJson(i, secrets)` now writes null; the helper's profit report shows a dash where it has no cost (as it already did for products). SecurityReviewTest `the helper's copy leaves a sale line's cost out` (desktopTest, CI).
- **`scripts/check_book_columns.py`** (Strings step 14): every Room column is named by `BackupCodec` (only products.nameKey and normalisedName are rebuilt on restore), every column `SyncSchema` names exists, and the five private columns (party note, product cost price, sale line cost, staff PIN hash and salt) are written with `takeIf { secrets }`. Broken on purpose once (it fails). Drift protection, not proof (lesson 125). The `fks` table names in SyncSchema are not checked.
- **Not built, with the reason:** a check of every DAO write against its gate and audit row. A file-level count says nothing (nearly every file mentions a gate somewhere: 246 writes, 1 file without); a real check needs call-site analysis, and ViewerDaoTest (`gen_viewer_dao.py`) already holds every write refused on a read-only phone. **How-to pages**: the six screens already have theirs (`HudhudBook.pages`: screen_duplicates, screen_help, screen_mera_khata, screen_payment_voice, screen_viewer, screen_waris; the catalog says screens GAP 0).
- **Review D:** 85 of the 250 not-yet sentences now read as meant and are promoted to OK (950 held, 162 MISS, 3 GUESS listed); only the clear ones, no delete or change order among them. Still wrong in that list, for the next class: a product written in Urdu or Hindi script read as a help page, a count or the maker; "mujhe samajh nahi aa raha" -> owner's name; Bengali "today's sale" -> backup; "which supplier bills are unpaid" -> a count; "what stock came this week" -> low stock; an interest-free loan -> to get.
- **Product name across scripts, a probe, stopped:** the 41 Opus misses are nearly all loanwords (Urea, DAP, Paracetamol in Urdu or Hindi script). The name bridge matches personal names consonant by consonant; "یوریا" has one consonant against "Urea", "ڈی اے پی" is three words for DAP, so any rule loose enough to meet them meets ordinary words too (lessons 139, 140). Not built. The honest ways: a shop's own "other names" for a product, or a table of the commonest goods per trade in each script, read by a native speaker.
- **Measured here:** 642 shared tests, HudhudWordsTest 9, all 14 Strings steps; floors SHORT 153 and THOUSAND 796 unchanged.

### 15 Nov 2026: Hudhud, review D's four last classes (phone and shared; CI only, nothing tried on a real phone)

Importance 6 (words only, no figure moves). Rules only; the bank, `sense.bin`, HudhudMind and HudhudSense untouched.

- **"Mujhe samajh nahi aa raha kya poochun"** was the owner's name (the sense, hearing "mujhe" and "samajh", was surer): the rules' `Abilities` reading of a `GUIDE_ME` phrase is now kept in `decide`.
- **Bengali "আজকের সেলটা"**: "সেল" (sale) is in `VoiceQuestion.SALES` (the "টা" ending was already stripped); it read as the backup before.
- **A loan "without interest"** (en, ur-Latn, ur, ar, fa, sd, hi, bn, id) is `QARZ`, the Qarz-e-Hasna answer. A plain "loan" is not. **Arabic, Farsi, Sindhi, Bengali and Hindi wording is for a native read.**
- **"What stock came this week"**: `STOCK` with `CAME` is a delivery over the span, not low stock.
- `HudhudReviewDClassesTest` (4 tests, through `understand` with the sense); each guard was broken one at a time (6 variants), all killed. Ten rows of review D now read as meant and are OK (960 held); the "which supplier bills are unpaid" row had already been fixed by an earlier round.
- **Measured here:** 646 shared tests, HudhudWordsTest 9, 14 Strings steps; owner's 1,000 sentences 797 (floor raised to 797), short lists 153, held-out 1068. Remaining review D misses: about 150 (a product written in Urdu/Hindi script for a Latin-saved product is the biggest class; stopped as risky).

### 16 Nov 2026: one permission asker, one picture per tile (phone, with the Windows rail; CI only, nothing tried on a real phone)

Importance 5 (what the owner sees, no figure moves). The owner's rule of 14 Nov: wherever a prompt is duplicated in a way that professionally
should not be, find and fix it across the whole app.

- **`ui/PermissionAsk`** is the one place the app asks Android for a runtime permission: `granted` (a permission this Android does not ask about
  — notifications before 13, Bluetooth before 12 — counts as given), `ask(host, permission, onUnavailable?, onResult)` (answered at once when
  given; nothing told to a screen that was closed or rebuilt meanwhile; a launcher that cannot open is `onUnavailable`, never a recorded refusal)
  and `notificationsWithReason` (Khata's rule: the reason first and at most once a week after a "no", else Android's question). Before: the
  notification permission was asked three ways (Khata, Waris and Payment voice with their own unused request codes 313/314/315), Bluetooth twice
  (an entry's receipt and `TextReceipt`, the second also with its own SDK test in `kickDrawer`) and the microphone twice (Hudhud's sheet and his
  voice settings, each with a cached launcher). **Not moved, on purpose:** the contacts screen (its refused-for-good page is its own) and the
  Downloads permission on Android 7-9 (`BaseActivity.withDownloadsAccess`, an answer that must outlive a rebuilt screen). A new permission asks
  through `PermissionAsk`, never `requestPermissions` or a launcher of its own. A screen rebuilt while Android's question is open drops that one
  answer (the owner taps again and finds the permission given) — the same as `TextReceipt` always did; the entry receipt's old fixed-key launcher
  did keep it. PermissionAskTest (Robolectric at API 30, 32 and 34 — the first test of this app to ask for an SDK other than the properties file's).
- **Sales report has its own tile picture** (`ic_tile_sales`, a receipt, blue family): Home's Sales report and Cash flow tiles both wore
  `ic_tile_cashflow`; the bell's cash-flow row wore Insights' picture (now Cash flow's). Windows' rail takes the same phone picture
  (`Section.SALES`), so the phone and the computer show one picture for one page and `TileIconsTest` still holds each picture worn once;
  `ic_feature_insights` (its old one-colour glyph) is gone, with its line in desktop/build.gradle.kts.

### 16 Nov 2026: Hudhud, review D's last readable classes (phone and shared; CI only, nothing tried on a real phone)

Importance 5 (words only, no figure moves). Rules only; the bank, `sense.bin`, HudhudMind and HudhudSense untouched.

- **76 of review D's 155 not-yet rows already read as meant** (who owes least, who has not paid, the best sellers, who paid today, the staff
  head count, what supplier money is owed, sales since the morning…): promoted to OK, held exactly by `HudhudReviewSetTest`. Another five
  were fixed this round and promoted too. The set now holds **1,041** rows; **114 stay MISS/GUESS** on purpose, with the reason below.
- **Three classes fixed** (`OWE_SUPPLIER`, `STAFF_HEADCOUNT`, `RUNNING_SHORT`, each in `byRules`/`byFeature` and kept in `decide`):
  Arabic "كم يجب أن أدفع للمورد" and Indonesian "berapa yang harus saya bayar ke pemasok" are what the shop owes (the word for "how
  many" is also "how much": they were a count of suppliers); Bengali "কতজন কাজ করে" is the staff count (it was the percent help page);
  Arabic "ما الذي ينقص" and Farsi "چه چیزهایی تمام می‌شود" are the low stock (the sense took the first for the day's summary, the
  rules the second for the expiring batches). `HudhudReviewDMoreClassesTest` holds them through `understand` with the sense (lesson 145).
- **Left, with the reason:** Urdu/Hindi/Arabic-script product names for a Latin-saved product ("یوریا کا ریٹ"; the loose route meets
  ordinary words too, lessons 139-140); Indonesian "siapa yang bayar hari ini" (who pays or who paid today: the word is both, so it
  stays); spelled-out amounts in hi, bn, ar, fa, sd, in ("Ali Raza ko paanch sau diye": a wrong figure is worse than a miss);
  "kal" (yesterday or total); Eid/Ramzan as a span the book cannot reach.
- **Measured here (plain shared Kotlin, lesson 93):** 649 tests in 47 classes, HudhudWordsTest 9, all 14 Strings steps; owner's short
  lists 153, 1,000 sentences 797, held-out 1,068 of 1,170 (unchanged).
- **The owner's two lists, 16 Nov:** questions 2101-3100 (features 22-31) and 6101-7100 (features 62-71) arrived as shared chats saved
  as .mht files; each is exactly 1,000 questions (6101-7100 holds one repeat), none already in master v17. They are mostly "can the app
  do X" questions, so they measure what the app lacks more than what Hudhud misreads. Kept outside the repository.

### 16 Nov 2026: Hudhud and the owner's two new lists (phone and shared; CI only, nothing tried on a real phone)

Importance 7 (a wrong figure shown for a question that is not about the book). The same angle as the earlier sets: run the lists through the
whole pipeline (lesson 145), find the CLASS of each misread, fix by class, keep every floor.

- **What the lists did to him (2,000 questions, measured here, invented names):** 867 are "what if…" sentences ("agar … to kya hoga") and about
  1,000 are "can the app…/is there an option…" questions. He answered them with figures of the book: "if a negative price is typed, will the
  system stop it?" gave this month's sales, "if I delete a chat…" the day's activity, "can the delivery record go to Excel?" the privacy
  page, sixty "if" sentences opened the heir's-key page. Unknown was 100 of the 2,000 before; it is 849 now.
- **Three guards in `understand`/`helpOf`** (`whatIf`, `ASKS_IF`/`APP_CAN`, `HELP_FILLER`): a sentence that BEGINS with the word for "if"
  (Urdu, Roman Urdu, Hindi, Bengali, Sindhi, Farsi, English "if"/"what if"), six words or more, naming nobody and nothing of the book, is "I
  cannot answer this yet" — unless a help page was found by its words, it is a polite "if possible" (`IF_POLITE`), or it is a talk, voice,
  look, name or story ask; a question that begins with "kya" and says what the app can do in the passive or the "is there" form ("ho sakta
  hai", "ja sakta hai", "mojood hai", "option"; Urdu, Roman Urdu, Hindi) is the same; "kya aap … bata sakte hain" asks HIM and is kept. The
  little words ("ایک", "میں", "اگر", "بعد", "جائے"…) no longer find a help page by themselves (`HELP_FILLER`). **Arabic "لو" (please) and
  Indonesian "kalau" (how about…) are everyday asks and are not gated; Arabic, Indonesian, Farsi, Sindhi and Bengali capability questions are not
  gated either (no sentences of theirs in the lists to prove it).** `HudhudWhatIfTest` (5) holds it through `understand` with the sense; nine
  guards were broken one at a time and every one is killed (one two-word rule on help pages survived every test, was dead beside the filler
  list, and was deleted — lesson 129).
- **Floors held:** owner's short lists 153, 1,000 sentences 797, held-out 1,068 of 1,170, review O 1,074 held, review D 1,041 held; 655 shared
  tests, HudhudWordsTest 9.
- **What is still left, said plainly:** "Unknown" is an honest answer, not a good one: the real answer to "can the app do X" is a help page
  for X, and only the features the app has can have one; many of the 2,000 ask for features the app lacks (accounting journal, payroll
  commissions, bank reconciliation, photo recognition…), which is the feature-gap list, not Hudhud's. About 140 still read as the abilities list
  and 60 as the activity of the day for talk about chats and history (Hudhud keeps no chat history).

### 16 Nov 2026: the audit's Batch 1 — money safety in Hudhud (T30, T11, T7, T3, T42; CI only, nothing tried on a real phone)

The Final Master Audit (16 Nov; its files are outside the repository) found 33 findings; the owner asked that every one be
worked through ("jo jo karna hai professionally manage karo"). Batch 1 is the money-safety part, none of it depending on any
AI model choice.

- **T30, shorthand amounts** (`VoiceEntry`): "5k" opened the entry form with Rs 5 and "dedh hazar" with Rs 1,000. A scale
  joined to the figure counts ("5k", "1.5k", "2lac", "5rb"; `JOINED_SCALE`, only with no space: "500 k saman" is "500 ke");
  "dedh"/"derh"/ڈیڑھ are 1.5 and "dhai"/"adhai"/ڈھائی 2.5 (`UNITS`); "sawa", "saade", "paune" (and their Urdu) change only the
  number word or scale straight after them (`MODIFIERS`: "sawa sau" 125, "saade teen hazar" 3,500, "paune do lakh" 175,000).
  Such words are never a name part (`isNoise`). Roman Urdu and Urdu only; other languages' spoken amounts wait for a native
  check (T35). Tests: VoiceAmountShorthandTest, HudhudEntryAmountTest; five deliberate breakages, all caught.
- **T11, which side owes** (`VoiceQuestion`, `Hudhud.decide`): the held-out set read four of 36 the opposite way. New words:
  Farsi "باید بدم…" (TO_GIVE), Hindi देनदारी / लेनदारी, Indonesian "ditagih", "utang aku/utangku" (MY_DEBT), Arabic "علينا", Farsi
  "بدهی مشتریان" (OTHERS_GIVE). And a guard in `decide`: when the sentence says the side outright (`VoiceQuestion.sideSaid`), the
  sense may not turn TO_GET into TO_GIVE or back — a bare word of debt ("كم علي من ديون") is still the sense's to place.
  Held-out strict 1,050 → 1,057, opposite sides 4 → 0 (the held-out set is now dev data: it was used to find these).
  Test: HudhudMoneySideTest (27 sentences, nine languages); six deliberate breakages, all caught.
- **T7, off the book** (`Hudhud.offTopic`, `Ask.OffTopic`, `OffTopicWhy`): "500 aur 300 ka total" and "2+2" opened an entry
  form; "cricket score", "joke sunao", "Pakistan ka capital" showed the profile, the owner's name, About. Now, with nobody and
  nothing of the book named and no giving verb: a sum written with signs is worked out by `Calc.eval` and opens the calculator;
  a sum in words ("total", "jama") opens it; a topic no book holds (`OFF_BOOK`: weather, cricket, joke, film, song, politics, a
  capital city — "mausam" alone is also the season, so only "mausam kaisa") is refused plainly with "what can you tell me" as a
  chip. A word of the book's figures beside it keeps it the book's ("12 / 11 ki sale" is a date). Strings (nine languages):
  hudhud_off_topic, hudhud_sum_here. **Sindhi, Bengali, Farsi and Arabic wording is for a native read.** Test: HudhudOffTopicTest.
- **T3, one rule for money in** (`HudhudFacts.collected`, `activity`): Hudhud summed the day book itself and counted a customer's
  goods return and the owner's own cash put in the cashbook (Rs 1,000 + 300 read as Rs 3,800). The figure is now
  `KhataDao.customerReceivedBetween` — Insights' and the 21:00 notice's own call; the parts are the same rows (khata payments
  without goods, walk-in Sale income). `hudhud_l_cashbook_in` went; the walk-in line uses `pos_walk_in`. Test (on device):
  HudhudMoneyInOnDeviceTest.
- **T42, the book refuses an impossible amount** (`requireBookAmount` in KhataDao.kt): `insertEntryNumbered`,
  `updateEntryWithItems` and `insertCashEntryAudited` refuse a minus, NaN, infinity or a figure past `Calc.MAX_ABS` inside the
  transaction (zero stays: goods at no price). Test (desktop): BookAmountGuardTest.

### 16 Nov 2026: the audit's Batches 2–4, by three parallel helpers (phone, Windows and shared; CI only, nothing tried on a real phone)

The owner's rules of the day: fix faults as an audit finds them, run what agents can do in parallel without conflict, and keep
every bug class in a register with its test. Three helpers worked in separate git worktrees with separate file ownership; the
lead merged by cherry-pick, ran the harness (726 tests) and the 14 Strings steps, and pushed once.

- **Schema 45, backup 20** (`Schema45`, `EntryKind`): `transactions.entryKind` (NORMAL, OPENING) and `products.otherNames`.
  The CSV import writes OPENING; every sales, profit and "money received" query takes `entryKind = 'NORMAL'` (list in the
  helper's report: salesTotalBetween, salesCountBetween, firstSaleAt, top customers and products, khataSaleRowsBetween,
  buyingHabits, salesRegister, salesAdjustments, customerReceivedBetween); balances, statements, aging,
  the Radar's debt and Zakat still count it. `setEntryKind` needs EDIT_BOOK and is audited (`ENTRY_KIND_CHANGED`). Old books'
  imported balances cannot be told apart and stay NORMAL until the owner marks them. **Cash lent is the existing
  Qarz-e-Hasna flag** (checked everywhere it is read): the forms now say "Cash lent: Qarz-e-Hasna (not a sale)"; no new kind.
  A product's other names are searched by `ProductFind` and given to Hudhud as extra names of the same product.
- **Hudhud reads more:** a named day or month ("15 tareekh", "November ki sale", "parson", "pichle jumme") as `Ask.OnDays`;
  two questions joined by "and" (`Ask.Both`) and a comparison of two spans (`Ask.Compare`, the signed difference); Hindi and
  Indonesian spelled amounts in `VoiceEntry` (Bengali, Arabic, Farsi and Sindhi wait for a native check); "weather kharab"
  is no write-off; the owner's name is saved only from the card's Save chip. Floors: short lists 154, 1,000 sentences 799,
  held-out 1,075 of 1,170.
- **Safety:** "Only listen on this phone (never online)" in his voice settings (off by default; with it on, no online
  recogniser and no voice-search box — the box is also online); Hudhud reads staff through `staffCardsOnce` (no PIN hash or
  salt); the check log's shared copies are swept; markup or an unknown word with a figure and nobody named is no entry
  (BC-037). Tests: two businesses never answer from each other's book (on device), a cashier sees no money figure
  (Robolectric), injection-like text is only words, five asks no test named.
- **The register** (`docs/bug-classes.tsv`, 91 classes, 7 with no test yet) and **the harness in the repository**
  (`scripts/shared_harness/`, lesson 93's tool: `run.sh`, `mutate.sh`, `--lists-only` in Strings CI).
- **Open, with the reason:** BC-036 — readers ahead of the name search (audit, low stock, delete) take a concept word inside a
  book name ("DELETE ALL ka rate"); the general fix is to read those readers on the sentence with the book's names taken out
  (task T44, its ignored test in HudhudInjectionTest). Also not done: two entries in one sentence, an entry said with a date
  keeps today's date, slash dates ("12/11"), the Radar still takes pace from an opening lot.

### 16 Nov 2026 (evening): the audit's second parallel round — golden answers, entity metrics, names, windows, the payable side (CI only)

Three helpers (D, E, F) in separate worktrees, merged by cherry-pick; the lead's own fixes after. Local: 743 shared tests, all
16 Strings steps; floors held or raised (short 155, the 1,000 sentences 800, held-out 1,075).

- **Golden answers and parity (T21, D):** `HudhudGoldenAnswersTest` (Robolectric) asks `HudhudBook.answer` every one of the 52
  `Hudhud.Ask` subtypes and their enum values over a seeded book (`HudhudGoldenBook`, invented data, times relative to now),
  as the owner, a cashier and after CallMe; the cards are written as text and compared with `app/src/test/resources/hudhud-golden/`.
  **Until goldens are checked in the test writes them and is skipped** (the first run failed on purpose; changed the same day
  so the build keeps making its APK): build.yml uploads them as the `hudhud-golden` artifact, whose host (Azure blob storage)
  this session's proxy refuses — the owner downloads the zip from the run's page and attaches it; read, then check in. `HUDHUD_GOLDEN_UPDATE=1` rewrites them. `HudhudParityTest`: 13 money figures
  equal the screen's own call (Insights, Profit, SalesReport, PartyTotals, the drawer, Valuation, Zakat). It found the Qarz card
  summing the raw loan column: now `Zakat.qarzOf` per customer (BC-097). No clock hook in production yet: both tests skip the 30
  minutes around midnight UTC.
- **Entity metrics (T10, F):** `HudhudEntityMetricsTest` / `HudhudEntities` (lesson 151). It found 14 readings on the wrong side;
  the lead fixed the class (`VoiceQuestion.payableSaid`, `supplierOwed`, `unpaidByTheShop`, the MY_DEBT branch, "dene wala kaun",
  Farsi "کیست", Bengali "কে আমার কাছে"; `decide` keeps a stated payable side from the sense, and the stated-side guard now covers
  who-owes and not-paid labels). Left on purpose, they read both ways: "Kis ki payment late ho gayi", "Kitna qarz baqi hai",
  "Kis ka maal ka paisa baqi hai". Floors: held-out 0, owner short 1, owner 1,000 3, review sets 0; wrong amount 0 everywhere.
- **A name made of a question's words (T38 / BC-036, E):** `Hudhud.byWholeName` reads the sentence again with a whole book name
  masked (`wholeNamesIn`, `asksOfMasked`, `unmasked`) and the sense no longer takes a figure word as a name slot (`senseNameSlot`).
- **One window rule (T40, E):** `DaySpans` — `[from, to)` wrappers for the six `(from, to]` cash sums (`cashbookCashOver`,
  `khataCashOver`, …) and the working day; Automations' evening notice uses them (it took a row at tomorrow's midnight). A new
  caller of a cash sum uses the `*Over` wrapper. **Calendar day in the bell (T41):** `LedgerAlerts` by the calendar and the working
  day (`yesterdaysDrawer`). **Check log (T37):** each row names its shop; deleting a shop takes its rows (`HudhudCheck.forgetBusiness`).
- **Windows voice (T24, research):** Windows ships no Urdu, Sindhi, Farsi or Bengali voice; no free offline Urdu voice may be
  bundled (eSpeak NG GPL and robotic, Piper has none, MMS non-commercial). Decision for Windows Hudhud: written answers, the
  computer's own voices only for its own languages, said once (audit folder, phase_t24_windows_voice.md).
- Register: `docs/bug-classes.tsv` 101 classes, 94 with a test.

### 16-17 Nov 2026 (night): the audit's third round — one answer layer, Windows Hudhud, why, days, two entries (CI only)

Four helpers in separate worktrees with separate files (G, H, I in the repository, J outside it), merged by cherry-pick; every
merge ran the harness (765 shared tests) and all 19 Strings steps; CI green on Android and Windows. Nothing tried on a device.

- **One answer layer (T22, G):** HudhudBook, HudhudFacts, HudhudCounterFacts and HudhudRecordFacts moved to `:shared` as
  `AnswerBook`, `AnswerFacts`, `AnswerCounterFacts`, `AnswerRecordFacts`, with `AnswerCard` (ScreenId, OpenWith), `AnswerEnv`
  (everything a platform must supply) and `AnswerGate`; words are W keys. The phone keeps thin facades (`HudhudBook`,
  `HudhudFacts`, `HudhudGate`) and `HudhudPhoneEnv` (ScreenId -> Activity). The golden answers did not change. A `%d` in Bengali,
  Farsi or Arabic now formats in 0-9 (lesson 28's screen rule). `AnswerBook.FEATURES` is the shared feature-page list
  (HudhudFeaturePagesTest holds it to FeatureIntro); `chipsFor`, `usualChips`, `carriesOn` are the one chip rule.
- **Hudhud on Windows, typed (T23, G):** `HudhudPane.kt` (`HudhudPanel`, `HudhudDeskEnv`), a header button; no voice, said once
  (`hudhud_intro_pc`); the cashier's gate; pages the computer lacks give no Open. `sense.bin` is copied into the desktop's
  resources at build time. HudhudPanelTest; proof dialog-laptop-hudhud-en. Not yet: what a page opens on, the usage counts.
- **Why (T8, H):** `HudhudWhyAsk` (strict), `Ask.Why(of, window, down)`, `AnswerWhy`: the figure against the span before and
  the parts that moved most (expense categories, customers' money in and balance moves, lines with no cost) — never a cause the
  book cannot show. REPORTS. "Why is your name Hudhud" stays the story. 15 strings.
- **The day of an entry (H):** "kal", "parson", "12/11", "12-11", "12/11/2026" (day first; only "11/25" is read month first)
  carry the day to the entry form (`Ask.Entry.day`, `Hudhud.entryTime`, `OpenWith.EntryForm.time`, phone
  `EXTRA_VOICE_TIME`, the computer's `EntryEditor(startTime)`), never in the future. A date's figures are no amount ("12/11 ko
  Ali ko 500 diye" made Rs 12, BC-112). A promise ("kal 500 dega") is no entry, in Hudhud and on the Khata microphone
  (`voice_future_promise`, BC-113). Two entries in one sentence are offered one at a time (`Ask.Entries`, BC-114).
- **Radar (H):** `LedgerPoint.isOpening`: an opening balance is debt, but not in the pace, the norm or promises kept (BC-115).
- **Data and checks (I):** `scripts/hudhud_sets.py` (JSONL view, `--check` quality gate: leakage with a frozen overlap list,
  real-looking numbers, labels no reading can be, languages, columns); `check_invented_numbers.py` (BC-077),
  `check_room_aliases.py` (BC-078), `check_word_keys.py` (BC-105, the lead) in Strings CI; `docs/hudhud-annotation-guide.md`;
  180 impossible accepted readings removed from owner_1000.tsv (floors unchanged); HudhudNamedPayableTest kills the last survivor.
- **Outside the repository (J):** a sealed test set v1 (1,000 + 150 conversations) in the audit folder — it fails Phase 9's
  leakage gate today (rough count 937 of 1,439 overlap), so it is not frozen; model licences (T19): e5-small and ONNX Runtime
  MIT, Qwen3-0.6B, Gemma 4 E2B and LiteRT-LM Apache 2.0 (Gemma's prohibited-use policy still to be read).
- **The lesson-133 loop now has 19 Python steps:** add check_invented_numbers.py, check_room_aliases.py, "hudhud_sets.py --check"
  and check_word_keys.py to the list in lesson 133's command.
- **Left:** golden answers for Why and Entries (needs a CI artifact); a native read of the new Sindhi, Bengali, Farsi and Arabic
  words; 6 held-out and 254 owner/review sentences that are also train sentences (frozen, removed at the next retrain);
  `gen_hudhud_bank.key()` drops Indic vowel signs (at the next retrain); aab.yml runs only 5 of the Strings checks.

### 17 Nov 2026: the register's last seven untested classes get their tests (CI only)

- **Every bug class in `docs/bug-classes.tsv` now has a test (137 of 137).** `check_dao_gates.py --ratchet` is a Strings
  step: every DAO write needs a gate or an audit row on its path, except those frozen in `WAITING` for the owner's (eleven on 17 Nov morning, one since the owner's yes the same day)
  decision, each at its count of bare call sites; a new ungated write, a new bare path, or a gate taken off (the phone's
  scheme edit, claim and delete were broken on purpose: each failed) fails the build, and a write that became covered
  must leave `WAITING` (BC-194, BC-223). `check_repo_guards.py`: a job that publishes a release holds no secret but
  GITHUB_TOKEN (BC-192), no ignored file is tracked (BC-195), every CSV import reads through `CsvImport.decode`
  (BC-225) — each rule broken once on purpose. `RowLayoutGuardsTest` (Robolectric, not run here): `RowToScreen.plain`
  resets every transform (BC-074) and `TextFit.stackWhenLarge` moves the figure only above `STACK_SCALE` (BC-065).
  **A new bug class goes in with its test in the same commit; NONE is no longer allowed by habit.**

### 17 Nov 2026: Hudhud's left classes (helper Q; phone and shared; CI only)

- `Ask.Took` (a customer with a product: the day he last took it, the rate charged, over a span; `AnswerQ.took`),
  `Ask.NoHistory` (talk about past chats: he keeps none), festival spans (`framedEvent`), ways of paying
  (`cameInByWay`), a capability with a page (`capabilityPage`), stated money sides (`owedToMe`, `payDue`,
  `totalStated`), a bare book name kept from the sense (`nameAlone`), a Stop chip while a long answer is spoken, the
  Khata microphone meets a name in another script through Hudhud's guarded bridge. `HudhudShortWordSweepTest` says
  every bank word alone against a book with a name per letter pair: 109 ordinary words in Arabic, Urdu, Hindi and
  Bengali script still bridge to a name and are frozen in its allow-list (new ones fail). BC-170..179.
- Floors raised to short 157, thousand 807; held-out 1,077 of 1,170. AnswerQ, the Stop chip and the four new strings
  are CI's first build; their Sindhi, Bengali, Farsi and Arabic wording is for a native read.

### 17 Nov 2026: the eleven waiting writes, by the owner's yes (both platforms; CI only)

- A new customer (`insertPartyAudited`), product (`addProduct`, `findOrCreateProduct` when it makes one), supplier
  bill (`insertSupplierBill`), plan (`insertPlanAudited`) and a plan's next day (`setPlanNextDueAudited`) write a Who
  did what row with who did it; no PIN (AuditAction PARTY_ADDED, PRODUCT_ADDED, BILL_ADDED, PLAN_ADDED, PLAN_NEXT_DUE,
  nine languages). The phone asks `AccessUi.edit` for a new plan as Windows does. A rate typed on a sale changes the
  product's own price only with PRICE_EDIT, and only when it differs, written as PRICE_CHANGED.
- A customer's face and card token are one-column writes (`setPartyPhotoPath`, `setPartyQrToken`): `updateParty` of a
  copy read earlier put back a name or limit changed meanwhile (BC-227). Pictures (cashbook, cheque, face) and the
  token are EXEMPT in check_dao_gates.py. Only the tie button (`linkGoodsToProducts`) still waits. BC-226, BC-227;
  AuditedAddsTest (desktopTest).

### 17 Nov 2026: a supplier's "I got" asks Goods or Money (T43, both platforms; CI only)

- `entryKind` has a third value, **`MONEY`** (`KhataMoney`, shared): a supplier's "I got" asks "What did you get? Goods
  (on credit) / Money"; Goods saves no way of paying (C2 stays), Money asks how it came (Cash first). The drawer
  (`khataCashBetween`, every drawer figure) counts a cash "I got" from a customer, or from a supplier only when it is
  `MONEY`, so the old rows with the pre-8-Nov default Cash never start counting. No schema change; an older build
  reads `MONEY` as NORMAL. The kind chooser cannot make or unmake `MONEY` (`EntryKind.Refusal.MONEY`). Both
  statements say "Money · Cash" on such a row (`StatementPrint.rowDetail`, PdfExport): it stays in the "I got" column
  by its side of the balance. Left: Money with an item typed is saved as goods without saying so (low).

### 17 Nov 2026: sync, wake-up and the seal (helper T: L010, L013, L014, L029; CI only)

- **Wake-up for shops that are not open** (`WakeRoute`, shared, pure; `PushWake.roundNow`/`takeCarried`): a message that
  names its book wakes that shop only; an unnamed one wakes the open shop, then up to 3 shops that are not open with the
  relay on, each through `openOther` under a Mutex, never NumberMark from another shop, nothing on a helper's phone. The
  Worker puts the book id ("k") in both FCM messages since 25 Nov 2026 (the owner's yes; privacy policy section 17 says so).
- **Whole deadlines** (`LiveControl.fetchFrom`: 8 s, User-Agent "RoshanKhata", 16 KB cap, one read at a time;
  `Rfc3161.cut` disconnects off the caller's thread — lesson 154).
- **The seal's CA chain** (`Rfc3161.chain`, the JDK's PKIX at the token's genTime; `pinned` trusts a root only by a SHA-256
  written in the code): `BookSeals.ROOT_PINS` is EMPTY on purpose — no root fingerprint could be confirmed from two
  sources here — so the screens still say "answers received". `.github/workflows/tsa-check.yml` (manual) stamps once
  against each live TSA and prints every certificate's SHA-256: run it, check against the TSAs' own pages, then pin.
- `LiveSync.apply` and `snapshot` are gone: every test goes through `applyFrom`. Register BC-200..204. Design notes for L011
  (audit chain across devices) and L039 (fingerprint at a sequence) are in the audit folder, not built.

### 17 Nov 2026: forms that close only once written, the phone's customer import, cashbook edits (helper W: L003, L024, L025, L026, L009, L023; CI only)

- **One Save pattern for money forms** (`FormGuard.onSaveWrite`, `FormGuard.Pending`): the form's checks run on the tap; let
  through, the write goes to AppScope and the dialog stays (Save takes no second tap, Back/Cancel and the discard question wait)
  until it returns — written: `onWritten`, then the form closes; failed: "not saved" (AppFailures) and the form stays with what
  was typed. A `commit` may come later (after a manager's PIN or "proceed anyway?"); one after the form closed does nothing. A
  `FormDraft` (and the cashbook's own `cashFormWriting`) keeps no text while its row is landing, so a turned screen cannot
  reopen it. Phone: cashbook money in/out and its edit, Close the day and its correction, cheque, plan and plan payment, staff
  pay, scheme and claim, edit entry, spray advice (now EDIT_BOOK and ENTRY_EDITED, as Windows), edit bill; a new supplier bill
  (closed before its supplier questions) reopens with its lines and picture when the write fails. Windows: staff pay and a new
  plan wait the same way. **A new money form uses `onSaveWrite`, never `onSave` + a write behind it.** Not covered: the add-entry
  form (its own flow, `saveEntry`), a form turned in the milliseconds of its write whose write then fails. FormSaveWriteTest.
- **The add-entry form keeps its signature and the two product-offer ticks** across a rebuild: the signature waits in
  `cache/entry_form_sig_<party>.png` (written when drawn, gone when removed, reset or the form closes) and comes back as a change
  (`SignatureRow.restoreChanged`); the ticks come back the first time the lookup shows each offer, forgotten once the owner types
  in the item or rate box. EntryFormSignatureTest.
- **"Set the owner's PIN" once per tap burst** (`AccessUi.requireOwnerPin` marks the screen while it looks or asks). OwnerPinOnceTest.
- **The phone's Khata Report reads a page at a time** (`entriesInRangeNewest`, 200 more near the end, `ListWindow`); its counts,
  totals and share bar are the whole window's from the book (`entriesInRangeTotals`, `RangeTotals`), the page's last day counted
  by the book; Excel reads the whole window. ReportWindowPageTest.
- **Import customers on the phone** (Khata → Add party → Import customers; EDIT_BOOK, never on a helper's copy): read up to 16 MB
  (`import_csv_too_big`), `CsvImport.decode/parse`, a preview (count, get and give apart, skipped, unreadable, the owner's sign,
  six rows), then `importOpeningBalances` (OPENING entries, IMPORT in Who did what) through `onSaveWrite`. One rule with Windows:
  `CsvImport.incoming` and `CsvImport.signed`. The preview is not kept across a rotation (the file is picked again). CsvImportTest.
- **Corrections through gated, audited writes:** `KhataDao.editCashEntryAudited` (amount, category, note, day and time, way,
  reference; never direction or picture; a ticket's or return's line refused — `CashEdit`; EDIT_BOOK with `allowedBy`;
  CASH_EDITED) behind the phone's cashbook row → Edit; `KhataDao.editPendingCheque` (only while pending, decided in the DAO;
  CHEQUE_EDITED, "Cheque corrected") behind both platforms' cheque edit. Windows edits a cashbook line
  too since then (CashEditDialog.kt, its day box included). EditCashChequeTest, CashEditDeskTest.
- Strings (nine languages): import_csv_too_big, audit_cheque_edited, cheque_edit_not_pending (Sindhi, Bengali, Farsi and Arabic
  for a native read). L020 (Hudhud's buyers window) was already built (5431270).

### 17 Nov 2026: Windows forms, the bell, the khata link, poster numbers (helper X: L005, L027, L022, L034; CI only)

L006, L007, L012 and L016 of the same list were already done (7c5e78c, c6765af, bafec55, d7d7fe0); the fks check was
broken once more on purpose and failed. Nothing below was compiled here except where said: CI is the first build.

- **A typed Windows form asks before Esc or the ✕ throws it away (L005, BC-206):** every AppDialog closes through
  `CloseGuard` (Shell.kt, pure): an untouched form closes at once, a typed one holds the close and asks, "Discard" runs
  the close it asked about once. Typing is the dialog's `dirty` or what its body reports (`FormTyped`), judged against
  how the form opened (`rememberOpened`/`typedSince`); a typed form's Esc asks even when the caller passed its own key
  handler, and DialogFrame's ✕ (and the entry form's own) asks too (`guardedClose`). Wired: entry, invoice/documents (a
  line typed but not added counts), cheque, plan and its payment, scheme and its claim, purchase order (OrderDraft.snapshot)
  and receiving goods, add/edit party. **A new form inside a dialog says FormTyped** (or passes dirty). Cancel asks too since 25 Nov
  2026 (the owner's yes, as the phone's FormGuard): every closing Cancel is a `CancelButton`, held by
  `check_repo_guards.py::windows_cancel_asks_first` (BC-292). DialogCloseGuardTest (run here against a stand-in for
  Compose's state).
- **The bell once per change of the book (L027, BC-207):** Main worked LedgerAlerts out on every page switch. Now on
  `KhataDao.observeBellSources` (a read like observeBatchMoves over every table the bell reads; first answer dropped,
  800 ms settle), a reload, the day turning and a five-minute tick for live sync's conflicts (not Room's tables).
  Hudhud reads the same list (`HudhudDeskEnv(bell)`). **A table LedgerAlerts starts to read goes into observeBellSources**
  (BellSourcesTest writes to each kind and expects a new answer).
- **The khata link on Windows (L022, BC-208):** the open customer's ⋮ → Send khata link (EXPORT, audited), on the shared
  CustomerLink (`KhataLinkDesk.kt`): send / send again / stop / take over, the phone's refusal words
  (`KhataLinkDesk.trouble`). **Deliberately unlike the reminders:** the message is copied and WhatsApp opened by the number
  alone (wa.me/<number>) — the link carries the page's key, which must not go through an address. Notes in
  `customer_link.properties` beside app.properties (never in the book); a quiet round every 10 minutes keeps sent pages
  current. Strings `clink_*_pc` (five, nine languages). Not done: deleting a Windows business does not stop its links
  (the phone's `Businesses.endSharing`).
- **Poster numbers in the app's one shape (L034, BC-205):** `PosterContact.shown(number, dialing)` prints the call and
  WhatsApp numbers as `DuplicateDetector.displayPhone` does ("+92 300 1234567") when that shape is whole, else as typed;
  `Page(dialing)` from the shop's country on both platforms. Run here against displayPhone's body; three breakages failed.
  PosterNumberShapeTest (phone, Robolectric), PosterContactDesktopTest.

### 17 Nov 2026: schema 46 — the shift drawer by hand, one held ticket rung up once (helper V: L108, L002; CI only)

- **Schema 46, backup 21** (`Schema46`, both migrations, `SchemaRewind.undo46`, Schema46Test; Schema45Test now rewinds 46
  too): `cashbook.createdBy` (who wrote a row, as `transactions.createdBy`: the name signed in, null for the owner and on
  older rows) and `sales.heldUid` (indexed: the uid of the held ticket a sale was rung up or parked again from — the first
  of its line). Both travel in live sync (read from the table) and in the backup (a helper's copy too). **Live sync needs
  both devices at 46.**
- **The shift drawer (L108):** `ShiftMath.drawer` (`ShiftDrawer`) is the float + the person's counter cash − their counter
  refunds + the khata and cashbook cash they moved by hand (`KhataDao.khataCashBy`, `cashbookCashBy`: the drawer's own cash
  rules; never a ticket's or a return's rows, left out by `saleId` and by the return that points at them). The close and the
  shared `ShiftScreen` read the same drawer; the screen shows "Cash in / Cash out (khata + cashbook)" for a named person's
  shift. By person, not device (one open shift a person). **The owner's shift counts nothing by hand**: his rows and every
  row older than its writer column carry no name, so they stay in no shift, as before. The writer is filled at the doors
  (`EntryWriter.of` in `insertEntryNumbered`: a ticket's own rows keep the ticket's writer; `insertCashEntryAudited`; the
  counter's cashbook rows from their ticket or return) and kept by an edit (`updateEntryWithItems`). Not counted (no writer
  column): supplier bills paid in cash and staff pay (`DrawerFigures.otherOut`); `shift_float_help` still says "cash sales
  and cash refunds" in nine languages.
- **One held ticket, rung up once (L002):** `postSale` reads the held ticket through `heldStillOpen` — still on the hook
  and no done sale anywhere carries its name (`doneSaleFromHeld`) — else `CounterRefused.HELD_GONE`; `holdSale(dropId)`
  keeps the name and refuses when that ticket was rung up (a dropped one may be parked again). Two devices that rang it up
  before either heard of the other both keep their sale (money was taken at both counters); `LiveSync`'s counter checks note
  every sale of one held name after the first by uid — the same row on both devices — as a "both" conflict for the bell's
  money row. Nothing is voided by the sync.
- Tests: ShiftByHandTest, HeldTicketSyncTest, Schema46Test (desktop; CI only), ShiftDrawerTest (shared, run here). Register
  BC-184..188, lesson 155.
- **The streamed restore (L001), built 17 Nov 2026 (helper V, five commits; CI only).** A backup **file** larger than
  `BackupCodec.PAGED_RESTORE_BYTES` (32 MiB, both platforms; `pagedFromBytes` is the test's lever) is read a page at a
  time; **every smaller file and every stream** (a file picked through Android's picker, a Drive or helper stream) is read
  and restored exactly as before.
  - **One scan** (`parsePaged`, over `readPages`): the small part and the parties whole, the big tables (entries, goods
    lines, cashbook, tickets, their lines and payments, audit log, seals) only as `BigKeys` (the ids and pointers, as
    numbers) and RestoreCheck's marks, and the file's SHA-256 of every byte (`hashedRead`). `parseRoot` judges it on
    those keys: **one orphan rule and one pairing rule** (`BigKeys.orphans`, `pairKept`) for both paths, the list path
    feeding the same keys from its lists (BigKeysTest holds them to the old row-by-row formula on random files; six
    deliberate breakages, all caught).
  - **RestoreCheck** reads the copy's big tables through `CopyMarks` — the same fields as before, made from the lists for
    a copy read whole — so a small copy's figures cannot change.
  - **One restore body:** `restoreAll` keeps its signature and hands its lists as one page each to `restoreAllFrom`, which
    is its old body with the eight big tables taken through `BigRows` at the same places, in the same order. A paged copy's
    `PagedRows` reads each table again from the file (one pass per table, `JsonStream.skipValue` past the rest, through
    the lock), clears pairings by the same rule, rebuilds a pre-goods-lines file's lines per entry; a pass that finds
    other bytes throws `IOException` inside the transaction, which undoes everything (BC-234).
  - **Callers:** the restore steps count `entryCount`; a merge reads a paged copy whole (`BackupCodec.listed`, BookMerge
    keeps its lists); the phone's single-shop Drive restore keeps a paged copy's download until the next download's
    sweep; the computer leaves a paged phone book in from-phone until the next opening (Replace, Merge and a join as a new
    business read it again); the computer's daily-copy restore reads a paged copy from its own copy (`ownCopy`), as the
    copy kept first may rotate the original out.
  - Tests (desktop, CI only): BackupPagedRestoreTest — one backup read both ways (plain and locked) answers the same, says
    the same loss, restores to the same `LiveSync.fingerprint` and the same row count in every table; holes refused alike;
    a pre-goods-lines file; a merge; a changed file restores nothing; the threshold. BackupPagesTest for the reader.
    **The BigBook heap figure is for CI to print:** BigBookDesktopPerfTest's book is far over 32 MiB, so its "Restore:
    read a page at a time … heap" line in desktop.yml's annotation is the paged figure (the 3 Nov line, before this, was
    327 → 215 MB on the runner). Register BC-189, BC-231..234.
  - **Left, with the reason:** a file the owner picks on the computer from inside the daily-copies folder, restored
    through Replace, could be the copy the "before-restore" copy rotates out — the restore then fails and changes nothing
    (only the daily-copy page takes its own copy first); a file opened on the phone through Android's picker is a stream
    and still read whole; a merge of a big copy still holds it whole, by decision; each pass re-reads the whole file, so a
    paged restore reads it eight times (time, not memory). Nothing of it was compiled or run where it was written.

### 19 Nov 2026: posters fill their picture whatever the foot shows (phone and Windows; CI only, nothing tried on a real phone)

The owner's photos: New stock, Offer, Hours (and Closed, Custom) with the lowest third of the picture empty, because his
shop shows no number and no address on the poster. Importance 6 (what customers see on WhatsApp; no figure moves).

- **The class (lesson 158, BC-236):** the five designs that end in the gold call button were laid out at fixed heights
  for a full foot. **`PosterBody`** (pure, `ui/`, copied to Windows by `gen_desktop_poster.py`): `foot(pill, addressLines,
  mark, pillTop, addressCy)` gives where the button stands (56 lower with no address under it), the lowest the body may
  reach (`limit`: above the button, above a lone address, else `FLOOR` 1790 / `FLOOR_MARK` 1770) and `slack`, the room
  the foot does not need. `newStock`, `hours`, `offer`, `closed` and `custom` hand that room to the body: the hero grows
  a little (never past the picture's sides, shape kept), the rest opens the gaps. **With the button AND an address
  shown, slack is 0 and New stock, Hours, Offer and Closed (owner's own line) are exactly the old designs.**
- **Closed:** the sign, its word and the owner's line are drawn as designed and set where the plan hangs them
  (`PosterKit.within(c, from, to)`); the neon motion gets the real rectangle. With room to spare under the panel it
  says **"Sorry for the inconvenience"** (`poster_closed_sorry`, nine languages — **Sindhi, Bengali, Farsi and Arabic
  wording is for a native read**), never when the foot is full.
- **Custom (the shop's own announcement) is a new layout in every state:** the glass panel is as tall as its words ask
  plus 38% of what is over, standing a little above the middle of its room (it was one fixed box 372–1404, bare under
  a short line); the button stands at 1500 and the address at 1744 (were 1446 and 1690). A heading of two or more
  lines is set in the narrowest box that keeps its line count (`PosterKit.balanced`), so it never ends in one orphan
  word. The aurora keeps clear of the button only when there is one.
- **The 3D hero follows the picture:** `PosterKit.Out.hero` / `PosterImage.Fit.hero` say where a design put its hero
  (null: `Hero.rect`); `PosterActivity` lays the live view there (`heroPlace`), renders the still at that size and hands
  the video the same rectangle (`fit.hero ?: stageHero?.rect`). `drawHero(rect, from)` draws the flat stand-in in its
  design's own numbers, carried to the new place. Aspect is always kept, so the camera's projection is unchanged.
- **Also:** an Arabic-script shop name's seal shows its first word whole up to 9 letters (it was cut at 4: "النور" read
  "النو"); a preview with no shop name yet shows "Shop name" where the name will stand (`nameShown`; a poster is still
  never sent without a name).
- **Tests:** `PosterBodyTest` (17, pure; run here with Gradle's compiler: a full foot is the old numbers, every foot
  state keeps order, stays inside the picture and leaves at most 150 px bare above its limit; 14 deliberate breakages,
  all caught after one test was added), `PosterBodyDesktopTest` (the five designs USE the plan: the body moves when
  the foot empties, the button sinks with no address; its thresholds were measured with the harness first). All eleven
  designs were drawn in Urdu and English in four states (nothing, name, number, everything) and looked at.
- **The 3D gold** (`store/poster3d/tune_gold.py`, run on `assets/poster3d/*.glb`; the two model makers call it after
  export): the heroes' gold was a near mirror (roughness 0.12-0.22) in a dark studio, so a crescent's or a dome's face
  showed the dim wall behind the camera — dark bronze with a thin bright rim on CI's renders. Every gold material now
  has roughness at least 0.26 and an emissive base of 0.06 x its own colour deepened towards amber (glTF core fields,
  no app code). Tuned on CI's own pictures in three runs (lesson 159).
- **On-device proofs added:** `PosterOnDeviceTest.a_poster_with_nothing_at_its_foot_fills_its_picture` (the five
  designs with no number and no address, Android's own text engine, saved as `poster_bare_*`), and
  `Poster3dOnDeviceTest` draws each hero's poster with a bare foot too (`poster3d_bare_*`: the hero keeps its shape,
  stays on the picture, never shrinks). `poster3d-probe.yml` now compiles as instrumented.yml does and says its errors.
- **Not done / not seen:** a real phone; the three-step screen (Design, Writing, Send) itself was not changed; Thank-you with no
  name and no contact keeps a little spare room under its seal.

### Open at the 14 Nov 2026 evening handover (the owner moved the work to a new chat; the owner's list is the source)

- **Waiting for his yes (nothing is built unasked):** a review pass by a stronger model before the final APK; parallel helpers; the
  two checkers of the audit list (every DAO write against its gate and its audit row; every column against backup, sync and the helper
  copy — a count-only dry run first, and first find which checks already exist); one shared asker for the nine runtime-permission
  flows; a distinct icon for the Sales report tile; whether cashier-visible sums should be loosened; whether every choice list should
  ask again.
- **Next waves after the step-0 report:** how-to pages for the six screens with none (DuplicateCustomers, Help, MeraKhata,
  PaymentVoice, Viewer, Waris); the 167 `GAP` columns class by class, by the importance number; then the older list (card animation
  fixes and a GIF on send, news when money arrives, two Hudhuds meeting on pairing, Hudhud in Live Khata and Mera Khata, free premium
  voices, the 3D poster on his "Haan", eye contact — needs a front-facing pose that is not drawn).
- **His to give:** the first public day on Google Play (17 or 19 Sep, the records disagree); the error screenshot of the kmp-test APK
  that "did not install"; the two missing question lists (2101–3100, 6101–7100) and the last one.
- **To say plainly at the end of the round:** the Sindhi, Bengali and Farsi wording, and the faith and story texts (a qualified Hanafi
  scholar — not a mufti's work here), are not native or scholar reads yet; nothing was tried on a real phone; the final APK is one,
  after every fix.

### 19 Nov 2026 (night): the poster screen in Urdu: the hero in its place, one picture of a design (phone; CI only, nothing tried on a real phone)

The owner's photos of the final APK: the clock, the mosque and the crate stood to the right of their place, the small
picture showed another drawing than the big one, and a chosen design showed one picture and then "blinked" into another.
Importance 6. Phone only: the computer draws the heroes flat everywhere, so it shows one picture already.

- **The hero's place (BC-237, lesson 160):** `PosterActivity.placeHero` and `StampMoment` place their views through
  `PlaceAt.params` (LEFT | TOP). The fault was older than the 19 Nov poster work: it showed on any hero narrower than
  the poster, in any right-to-left app language, since the 3D heroes came.
- **One picture (BC-238, lesson 161):** `heroShot(o)` takes each design's 3D hero once on a stage of its own
  (`HeroStage.asLive`: the pose the live view starts in, a clock at the phone's time; the resting pose with animations
  off), one at a time, and keeps it in `cacheDir/posters/hero` by build, key and size (40 at most; a clock's is never
  kept on disk and is taken again after 5 minutes). Pages and small pictures are both `pageInput` + that picture;
  `pageInput` gives every design the owner's own stored words and, on New stock, his photo. A design with a 3D hero
  gets its small picture when the hero's is ready, never the flat one first. If the GPU refuses one picture the designs
  are drawn flat while the screen is open (`shotsOff`).
- **No blink:** the live layer is laid out unseen (alpha 0) and shown once `HeroStage.liveFrameUp` (a frame at the
  view's present size), or after 1.5 s; the page under it is already the same picture. `liveUp` / `revealing` replace
  reading the frame's visibility.
- **Two older faults the Urdu proof found (BC-239, lesson 162):** the chosen design's page was pushed out of memory
  by its neighbours (`PosterPageKeep` now keeps by nearness, room for 7); and `hideLive` forgot the poster was drawn
  whenever the pages moved, so a slide begun and let go left the live poster off the stage until something drew it
  again: only a change of design forgets it now. Both made a design show a blown-up small picture or its page in the
  live poster's place.
- **Kept fresh:** words typed, a tick, the shop's name or a changed profile (`profileNow`) mark the pages stale; the
  small pictures are drawn again with them on Design. The seal's key carries the logo's look (`markOf`), so another
  logo is another seal.
- **Tests:** PlaceAtTest (Robolectric: both directions, and the class itself: a bare left margin lands at the right
  edge); `check_repo_guards.py::left_margins_name_their_side` (broken once on purpose);
  `PosterScreenProofTest.a_design_is_one_picture_in_its_place_in_urdu_too` (English and Urdu, four designs: the hero's
  view on its rectangle, the page not the flat drawing, the small picture nearer the page than the flat one; its
  screenshots go to the poster-proof release; measured on CI: page against flat 19 to 33 of 255, small picture against
  page 2.6 to 3.6); PosterPageKeepTest (pure, run here).
- **Not done:** the live clock's second hand still differs from its page by what the clock has ticked; a real phone.

### 23 Nov 2026: the training handover's and the register's last items (kmp-desktop-16; CI only, nothing tried on a real phone)

The owner: complete what is left of the training handover and the bug register, report, then start the next process.
Importance 6-10 by item. Plain shared Kotlin was compiled and run here (lesson 93): 788 shared tests, all 21 release checks.

- **The register is complete and strict:** BC-168 got its test (`DriveBackup.helperCopy`/`helperReadOf`, HelperDriveLockedTest);
  `check_bug_classes.py` now fails a fixed class whose tests say NONE (only an `OPEN FAULT:` row may) and a Kotlin test file
  whose every `@Test` is `@Ignore`'d. 202 classes, 202 with their test.
- **Hudhud's money side and machine orders no longer hang on one shuffle (BC-240, lesson 163):** `VoiceQuestion.othersHoldMine`
  ("logon ke paas mere paise" is the shop's to get), `Hudhud.sideShaped` (a side said by the whole shape beats the privacy page),
  Bengali/Hindi accountant words in `OWED_SAID`, Arabic "أستلمه" a word of getting, `MACHINE_ORDER` (an order to the machine
  never opens a write; book names stood aside). `HudhudSense.train(lines, seed)` (the app's stays `SEED` 313).
  HudhudSeedSafeTest learns five other senses. Six breakages: four killed, two redundant guards removed. No figure moved at the
  app's sense: owner short 157, 1,000 sentences 807, held-out 1,077 of 1,170, review sets 0 changed.
- **The owed retrain (audit L017) waits for the next training step, by measurement:** the Indic-safe sentence key (it dropped
  Devanagari and Bengali vowel signs: 43 sentences wrongly left out) and leaving the 6 held-out copies out of the bank were tried
  and work, but any retrain moves about 25 guard readings (lesson 163); it is done once, with the new data and a stable recipe,
  not twice. The recipe: in gen_hudhud_bank.py keep marks in U+0900-U+09FF when comparing, leave a first-round copy of a held-out
  sentence out of the bank, then learn again and re-check every floor; the 23 Nov handover has the measured figures. Owner and review sets stay regression floors that share sentences with the bank (Phase
  9: only the sealed set is said as accuracy).
- **Cashbook money form (audit L160, BC-241):** a rebuilt screen keeps the way paid and the day picked
  (`CashbookActivity.keptForm`, CashFormKeepTest).
- **Checked and closed, no change needed:** L006 (aab.yml runs run_release_checks.sh since 17 Nov; since 19 Dec it runs merge_gate.sh), L021 (Windows Hudhud opens
  on the card's window: `DeskStart`, and keeps its own counts), L161 ("Imran ka phone number" with no Imran asks whose: right),
  L162 ("Ali Raza se kitna milega" is his balance: right), T19 (Gemma's prohibited-use page read: audit phase_t19).

### 26 Nov 2026 (night): master plan v1, Marhalas 5-10 worked now (kmp-desktop-16; CI only, nothing tried on a real phone)

The owner (25 Nov 03:44 and the night after): no phase kept for 2027; helpers in separate worktrees, the lead merges. D16's
timing moved, its limits did not; D22 (OpenStax replaced as a source) and D23 (Zakat kept: the page, rulings to a qualified
Hanafi scholar) recorded.

- **Marhala 5, the model decision** (`docs/hudhud-learners-26nov2026.md`, `scripts/archive/finished-experiments/hudhud_learners.sh`): logistic regression
  and a linear SVM measured beside the perceptron ensemble; **the ensemble stays** (LR's gain on the owner's lists is inside
  noise and it reads two rows on the opposite money side; the SVM is worse). LR's better calibration is written down for a
  later round, with what shipping it would need.
- **Marhala 6** (`HudhudCoordinator`, `HudhudCertainty`, `docs/hudhud-label-map.tsv` + `check_label_map.py`): every reading
  has one outcome (ACCEPT, CLARIFY, SAFE_GUESS, REFUSE, DRAFT, NO_DATA), a certainty per part, and "no record" is never "Rs 0".
- **Marhala 7** (`HudhudDialogue`): the talk is one state on both platforms; "no, the other Ali", follow-ups, yes/no/cancel
  (BC-381..388).
- **Marhala 8, preparation** (`scripts/hudhud_cycle.sh`, `docs/hudhud-training-cycle.md`): the training cycle as one reviewed
  command, its self-test in Strings CI. The retrain waits for the owner's check log from his two-day phone test.
- **Marhala 9, business knowledge** (`HudhudKnowledge`, `AnswerKnowledge`, `PriceMath` F65-F69, `shared/hudhud/knowledge/atoms.tsv`
  + `check_knowledge_atoms.py`): eight modules, every atom with its source and date, cricket/jokes/general knowledge still refused.
- **Marhala 10, advice** (`HudhudAdviceAsk`, `HudhudAdviceRules`, `AnswerAdvisor`): "should I give him more credit" shows his
  balance, his pace and whether he is late, then "the decision is yours" — never yes/no, no risk label; credit concentration is
  the share only (F65, no alert: D19); the profit why adds each span's margin and khata buyers. REPORTS only. BC-395..402.
- **Marhala 9's modules 3-8** (K2): 30 atoms in all, every one "pending" a person's review (the card says general guidance);
  the Zakat atoms want a qualified Hanafi scholar; OpenStax refused by the checker (BC-403..407).
- **Speed** (S1, BC-353..358): a name index; 1,000 names p50 34 -> 6.4 ms, 10,000 names 387 -> 28 ms.
- **One name that is several products (BC-408, 26 Nov 2026 11:23, `1d24c70`; the owner's check log of 26 Nov 11:04: "how much
  Urea is in my stock" answered "which one?" with company names):** Hudhud read the question right; the card was wrong.
  `HudhudGoodsTotal` + `AnswerFacts.severalGoods`: a stock or price ask for a name that is several products answers a row
  each with its company, and a total only when every shelf is known and in one unit; other facts (cost, suppliers, buyers)
  still offer a choice, whose rows now ask the same fact of the one tapped. Tests: `HudhudGoodsTotalTest`,
  `HudhudGoldenAnswersTest`. (docs/archive/handover-29nov2026.md first said 29 Nov: wrong; corrected 29 Nov.)
- **Figures after the M7 merge, M9, M10 and BC-408:** owner short 159/200, the 1,000 sentences 813, held-out 1,080 strict /
  1,096 lenient, review D 1,047 and O 1,074 held, wrong side/amount/person/product 0 on every set; **1,044 shared tests**
  (harness run again 29 Nov: OK, 92 classes); bug register **355 classes**, each with its test. On a quiet machine the
  held-out median read is 6.1 ms (5.4 ms on 25 Nov: the new readers).
- **Left:** the owner's two-day phone test and its check log (then Marhala 8's retrain); the sealed set v2 (the owner's and a
  second writer's); native reads of Sindhi, Bengali, Farsi and Arabic; five rights-register licences a person must verify.
  The owner's first check log (29 Nov, 10 spoken answers, 6 wrong) is only a start: its classes are in
  `docs/archive/handover-29nov2026.md` section 8b (a spoken "yaar" read as a customer's name, a capability question read as
  "Rs 1, I took", a lone unknown nickname answered with the book's overview) — not yet reproduced or fixed.

