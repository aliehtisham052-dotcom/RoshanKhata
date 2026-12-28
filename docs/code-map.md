# Code map (commit `e85a5465e7`)

Banaya: `python3 scripts/build_code_map.py`. Segment **file ke naam se** tay hota hai, is liye koi file ghalat segment
mein ho sakti hai (**verify nahi hua**). "Jura hua" aur "Tables" script ne code ke naamon se gine hain, chala kar nahi.

## Kaise istemal karein

1. Kaam ka segment chuno; sirf us ki files parho.
2. "Jura hua" wale segments mein se sirf wo class dhoondo jo istemal ho (`grep -rn ClassName`).
3. `python3 scripts/bug_finder.py --find "masla"`, `docs/test-map.md`; assistant ke liye `docs/engine-map.md`.
4. File badle, naya feature aaye: script dobara chalao.

Screen wali line mein: P = Phone, W = Windows, S = Shared. `?` = script ko nahi mila (**verify nahi hua**); "table nahi"
ka matlab yeh nahi ke screen kuch save nahi karti (prefs ya file ho sakti hai).

Raaste: Phone `app/src/main/java/com/innovation313/roshankhata/`, Shared `shared/src/jvmSharedMain/kotlin/` (ya java),
Windows `desktop/src/main/kotlin/`. File ka poora raasta: `git ls-files | grep /Naam.kt`.

## Assistant (Hudhud)

Note (CLAUDE.md se, code se verify nahi hua): Sirf parhta hai, save nahi karta. Tafseel: `docs/engine-map.md`.

- **Phone (29):** **HudhudSheet**, **HudhudVoiceSheet**, HudhudBook, HudhudCheck, HudhudChirpPlayer, HudhudEars, HudhudFacts, HudhudFeet,
  HudhudFlightView, HudhudFocus, HudhudGate, HudhudGreet, HudhudGround, HudhudLookDoor, HudhudMoneyWords, HudhudPhoneEnv, HudhudPrefs,
  HudhudPuppetView, HudhudSettingsRules, HudhudSheetSize, HudhudVoice, HudhudVoiceRing, HudhudWalker, ListenAsk, ListenChoice, ListenChoiceStore,
  PaymentListenerService, PhoneHabits, SpeakingFlow, SpeakingSign
- **Windows (3):** **HudhudPane**, HudhudAliasDesk, HudhudAvatar
- **Shared (93):** AnswerAdvisor, AnswerAhead, AnswerBook, AnswerCard, AnswerCounterFacts, AnswerEnv, AnswerFacts, AnswerGate, AnswerKnowledge,
  AnswerQ, AnswerRecordFacts, AnswerSmallSums, AnswerWhy, Hudhud, HudhudAct, HudhudActChoice, HudhudActing, HudhudAdviceAsk, HudhudAdviceRules,
  HudhudAhead, HudhudAlias, HudhudAliasGate, HudhudAppFigures, HudhudAskedGate, HudhudBareAmount, HudhudCertainty, HudhudChirp, HudhudCoordinator,
  HudhudCounter, HudhudCourtesy, HudhudDialogue, HudhudEveryday, HudhudExists, HudhudExplain, HudhudFaith, HudhudFaithMode, HudhudFirstStage,
  HudhudFlight, HudhudGait, HudhudGolden, HudhudGoodsTotal, HudhudInStock, HudhudKept, HudhudKind, HudhudKnowledge, HudhudKnowledgeAtoms,
  HudhudKnowledgeCardWords, HudhudLips, HudhudListen, HudhudLook, HudhudMeantWord, HudhudMicDraft, HudhudMind, HudhudMotion, HudhudNameBridge,
  HudhudNote, HudhudNotebook, HudhudPace, HudhudPaperOwner, HudhudPicture, HudhudPriceAsk, HudhudPronounce, HudhudQualifier, HudhudQuiet, HudhudRanks,
  HudhudReadFailure, HudhudRecords, HudhudReply, HudhudReplyWords, HudhudRig, HudhudSay, HudhudSendLog, HudhudSense, HudhudSenseState,
  HudhudShopFrames, HudhudShort, HudhudSmallSums, HudhudSmallTalk, HudhudSpeech, HudhudStaffNames, HudhudStory, HudhudTalk, HudhudTaxAsk, HudhudTurn,
  HudhudUtterance, HudhudVoiceLabel, HudhudVoiceMode, HudhudWhyAsk, NotWords, StrictWords, SumWords, VoiceEntry, VoiceLanguage, VoiceQuestion
- **Tables (DAO se):** parties, transactions, sales, sale_returns, entry_items, products, supplier_bills, audit_log, payment_plans, sale_items
- **Jura hua (yeh istemal karta hai):** reports 88, staff 30, stock 29, sync 26, bill 25, khata 19, cashbook 18, design 2
- **Jura hua (ise istemal karte hain, files):** reports 9, khata 7, bill 5, stock 4, staff 3, design 2, sync 2, cashbook 2
- **Staff ijazat (code mein naam):** BACKUP, EDIT_BOOK, HUDHUD, REPORTS, SETTINGS, STAFF
- **Sync:** `SyncSchema` mein naam nahi: audit_log
- **Backup:** har column ki jaanch `scripts/check_book_columns.py` (yahan nahi chalayi)
- **9 zubanein:** 29 files strings istemal karti hain

Screen | data (tables) | kholne wali file | test (naam ka zikr)

- `HudhudPane` (W) | staff products | ? | HudhudPaneWordsKeptTest DeskWordsTest +8

- **Tests (379):** HudhudVoiceSheetSourceTest, HudhudFaithModeTest, HudhudRolesTableTest, HudhudGoldenAnswersTest, HudhudAheadTest,
  HudhudReplyScenarios, HudhudSentenceWritesNothingTest, HudhudCountedNotPaidTest, HudhudOutcomesExporterTest, HudhudRolesMatrixTest, HudhudWordsTest,
  HudhudAnswerClockTest, HudhudCoordinatorTest, HudhudTurnTest, +365 aur

## Sync aur backup

Note (CLAUDE.md se, code se verify nahi hua): Schema badle to dono device update; `SyncSchema` aur `BackupCodec` mein column jorna lazmi.

- **Phone (41):** **BackupActivity**, **LanguageActivity**, **LiveDevicesActivity**, **SnapshotsActivity**, **ViewerActivity**, **WarisActivity**,
  AppLanguage, AutoBackup, Backup, BackupAge, BackupFailedReason, BackupImages, BackupMarks, BackupReminder, BookRecovery, CustomerLinkSync,
  DriveAuth, DriveBackup, DriveFailureWords, EraseAll, ImageReattach, LanRoadAndroid, LiveReceive, LiveRunner, LiveTrafficView, OkLines, PushWake,
  RestoreAfterCommit, RestoreSteps, SheetLanguage, SnapshotSwap, Snapshots, SyncLog, ViewerDao, ViewerMode, ViewerSync, WakeService, WarisAndroid,
  WarisAsk, WarisWords, WarisWorker
- **Windows (10):** BackupLock, BookHealth, CloudFolder, DailyCopies, LiveDesk, LiveRoads, PhoneSync, RestoreAfterCommit, RestoreSafety, RestoreSteps
- **Shared (40):** AppLanguages, BackupCodec, BackupProtection, BackupSeal, BackupSealDevice, BackupShrink, BackupSum, BookMerge, CardLanguage,
  DriveFailure, DriveFeature, EditMerge, JdkLines, LanRoad, LanguageStatus, LiveCloud, LiveControl, LiveCrew, LiveForget, LiveGive, LiveLines,
  LivePeers, LiveRound, LiveSync, LiveTrouble, LiveWhy, LiveWire, MovedBook, PartyMerges, PhotoArchive, PointerMend, RestoreCheck, SyncSchema,
  SyncSql, SyncSqlAndroid, SyncSqlDesktop, WakeRoute, Waris, WarisCrypto, WifiSync
- **Tables (DAO se):** transactions, sale_returns, sales, supplier_bills, parties, cheques, sale_payments, cashbook, bill_items, invoices
- **Jura hua (yeh istemal karta hai):** khata 33, staff 26, bill 22, stock 12, cashbook 10, reports 6, assistant 3
- **Jura hua (ise istemal karte hain, files):** khata 14, assistant 13, reports 9, staff 8, stock 6, design 4, bill 3, cashbook 2
- **Staff ijazat (code mein naam):** BACKUP
- **Sync:** upar wali tables `SyncSchema` mein hain
- **Backup:** har column ki jaanch `scripts/check_book_columns.py` (yahan nahi chalayi)
- **9 zubanein:** 27 files strings istemal karti hain

Screen | data (tables) | kholne wali file | test (naam ka zikr)

- `BackupActivity` (P) | transactions parties book_settings | AccessUi AlertsActivity +8 | AnrLowsOffMainTest BackupGateBeforeConnectTest +20
- `LanguageActivity` (P) | ? | AppLanguages BaseActivity +6 | DeviceSmokeTest EveryScreenHasAGateDecisionTest +7
- `LiveDevicesActivity` (P) | ? | AccessUi BackupActivity +1 | EveryScreenOpensTest LiveStopFailureTest
- `SnapshotsActivity` (P) | ? | AccessUi BackupActivity +4 | EveryScreenOpensTest FailedStepWordsTest +3
- `ViewerActivity` (P) | ? | AccessUi HudhudPhoneEnv +3 | DrivePhotosStreamedRestoreTest EveryScreenOpensTest +1
- `WarisActivity` (P) | ? | AccessUi HudhudPhoneEnv +4 | AnrLowsOffMainTest EveryScreenOpensTest +12

- **Tests (185):** LiveCloudTest, LiveGiveTest, SyncAndHeirSaidTest, OwnerDecisionsDataSourceTest, BackupPagedRestoreTest, LiveDevicesTest,
  AnrLowsOffMainTest, DriveRestoreOwnNumberTest, BackupLockDesktopTest, BackupProtectionDesktopTest, LivePeersAndRoadTest, LiveWireTest,
  RestoreFailsSafeTest, RestoreFuzzTest, +171 aur

## Cashbook, cheque, din band

Note (CLAUDE.md se, code se verify nahi hua): Drawer ka qaida `DayCloseMath.drawerByTheBooks`.

- **Phone (6):** **CashFlowActivity**, **CashbookActivity**, **ChequesActivity**, **DayBookActivity**, CashAdapter, ChequeAdapter
- **Windows (4):** **CashFlowPane**, **CashbookPane**, **ChequesPane**, CashEditDialog
- **Shared (10):** **DayBookScreen**, CashEntry, CashFlow, CashTotals, Cheque, ChequesDue, DayBook, DayClose, ShiftDrawer, ZReport
- **Tables (DAO se):** parties, cashbook, transactions, cheques, sales, sale_returns, day_close, supplier_bills, sale_items, staff_payments
- **Jura hua (yeh istemal karta hai):** staff 14, bill 11, reports 7, khata 5, sync 2, assistant 2, stock 1
- **Jura hua (ise istemal karte hain, files):** assistant 12, reports 5, sync 5, bill 3, khata 2, staff 2
- **Staff ijazat (code mein naam):** EDIT_BOOK, EXPORT, REPORTS
- **Sync:** upar wali tables `SyncSchema` mein hain
- **Backup:** har column ki jaanch `scripts/check_book_columns.py` (yahan nahi chalayi)
- **9 zubanein:** 14 files strings istemal karti hain

Screen | data (tables) | kholne wali file | test (naam ka zikr)

- `CashFlowActivity` (P) | parties transactions | AccessUi AlertsActivity +4 | CashFlowOneLoaderTest EveryScreenOpensTest +3
- `CashbookActivity` (P) | cashbook sales sale_returns +3 | AlertsActivity AutomationWorker +4 | AnrImagesOffMainTest CashFormKeepTest +15
- `ChequesActivity` (P) | parties cheques transactions | AlertsActivity AutomationWorker +2 | AnrImagesOffMainTest DottedLineTest +9
- `DayBookActivity` (P) | ? | AccessUi CashbookActivity +1 | EveryScreenHasAGateDecisionTest EveryScreenOpensTest +4
- `DayBookScreen` (S) | ? | CashbookPane DayBookActivity | ScreensFailLoudSourceTest SharedGlyphButtonsNamedTest
- `CashFlowPane` (W) | parties transactions | Main | CashFlowOneLoaderTest FigureFitTest +3
- `CashbookPane` (W) | cashbook sales sale_returns +17 | CashTotals CashbookActivity +1 | CashEditDeskTest CashPeriodSourceTest +14
- `ChequesPane` (W) | cheques parties | Main | ButtonBandTest ChequeRefusalSaidTest +11

- **Tests (50):** FigureFitTest, LargeTextProofTest, GoldenStoriesTest, GoldenStoryTest, DottedLineTest, CashEditDeskTest, BellSourcesTest,
  DrawerByTheBooksTest, GoldenRules, RoutineBookTest, CashFlowOneLoaderTest, CashPeriodSourceTest, RefusedIsSaidTest, CashFlowTest, +36 aur

## Stock aur products

Note (CLAUDE.md se, code se verify nahi hua): Stock hamesha rows se jama hota hai; batch ka bacha hua sirf `Fefo` se.

- **Phone (24):** **ExpiringActivity**, **InspectorReportActivity**, **JobsActivity**, **OrdersActivity**, **PriceCheckSheet**, **ProductsActivity**,
  **RateListActivity**, **RegisterReportActivity**, **SupplierRatesActivity**, BatchBuyersDialog, BatchReturnDialog, ExpiringAdapter, InspectorReport,
  InvoiceLabels, LabelGuess, PaymentMethodLabels, PosterNewStock, ProductAdapter, ProductDetailsDialog, RateListImage, RegisterReport, RegisterWindow,
  UnitWordsAndroid, VariantLink
- **Windows (14):** **InventoryPane**, **JobsPane**, **LabelSheet**, **OrdersPane**, **RateListPane**, **RegisterPane**, **StockPane**,
  InspectorReport, LabelDialog, LabelPaper, PaperScale, PosterNewStock, ProductEdit, RegisterPrint
- **Shared (29):** **JobsScreen**, **OrdersScreen**, ExpiryWindow, Fefo, Inventory, ItemGrid, ItemGroups, JobCard, JobDraft, NameOrder, OrderDraft,
  PriceTier, Product, ProductCsv, ProductFind, RateList, RegisterStyle, ScaleCode, Serials, ShopRegister, Stock, StockAdjust, StockCountForm,
  StockCover, StockTransfer, SupplierRates, UnitWords, Units, VariantMaker
- **Tables (DAO se):** products, transactions, parties, bill_items, sales, supplier_bills, entry_items, sale_returns, sale_return_items,
  stock_adjustments
- **Jura hua (yeh istemal karta hai):** staff 22, design 21, bill 16, reports 13, sync 6, assistant 4, khata 3
- **Jura hua (ise istemal karte hain, files):** bill 26, khata 15, assistant 12, reports 9, sync 6, design 4, staff 3, cashbook 1
- **Staff ijazat (code mein naam):** EDIT_BOOK, EXPORT, PRICE_EDIT, REPORTS, STOCK_ADJUST, VOID
- **Sync:** upar wali tables `SyncSchema` mein hain
- **Backup:** har column ki jaanch `scripts/check_book_columns.py` (yahan nahi chalayi)
- **9 zubanein:** 33 files strings istemal karti hain

Screen | data (tables) | kholne wali file | test (naam ka zikr)

- `ExpiringActivity` (P) | supplier_bills bill_items sale_return_items +7 | AlertsActivity AutomationWorker +3 | BillFormKeepTest EveryScreenHasAGateDecisionTest +2
- `InspectorReportActivity` (P) | ? | ProductsActivity RegisterReportActivity | EveryScreenHasAGateDecisionTest EveryScreenOpensTest +5
- `JobsActivity` (P) | transactions book_settings staff +3 | CounterSaleActivity MainActivity | EveryScreenHasAGateDecisionTest JobsOnPhoneTest +1
- `OrdersActivity` (P) | ? | AutomationWorker HudhudPhoneEnv +2 | EveryScreenHasAGateDecisionTest ScreenProofPhoneTest
- `ProductsActivity` (P) | products | AlertsActivity DuplicateCustomersActivity +3 | BillFormKeepTest CutListSaysSoTest +13
- `RateListActivity` (P) | products | HomeSlides HudhudPhoneEnv +3 | BusinessApartSourceTest CutListSaysSoTest +9
- `RegisterReportActivity` (P) | ? | AccessUi ProductsActivity | EveryScreenHasAGateDecisionTest EveryScreenOpensTest +7
- `SupplierRatesActivity` (P) | supplier_bills parties bill_items +1 | AccessUi BillsActivity +4 | EveryScreenOpensTest PhoneWindowsGateParityTest
- `JobsScreen` (S) | sales transactions | ? | UrduFormShapeSourceTest
- `OrdersScreen` (S) | purchase_orders parties purchase_order_items +2 | OrdersActivity OrdersPane | CountAndOrderFailTest OrderDoubleTapTest +6
- `InventoryPane` (W) | products book_settings stock_adjustments | Main | ButtonBandTest DeskPanesTruthTest +9
- `JobsPane` (W) | book_settings staff sales +2 | CounterSalePane Main | ScreenProofTest
- `OrdersPane` (W) | purchase_orders parties purchase_order_items +1 | Main | DeskPanesTruthTest MinusBoxesSaveTest +9
- `RateListPane` (W) | products | Main | ControlSemanticsTest DeskPanesTruthTest +4
- `RegisterPane` (W) | parties entry_items sale_returns +1 | Main | DeskPanesTruthTest DottedLineTest +6
- `StockPane` (W) | supplier_bills bill_items sale_return_items +7 | Main | DeskPanesTruthTest LoadStateTest +3

- **Tests (99):** TradeToolsBookTest, ReadsSaidTest, TradeToolsReviewTest, ProductPriceAuditTest, FefoPackTaxTest, ListRulesReviewTest,
  UnitsContractFefoTest, UnitsContractTest, FefoDaoTest, InspectorReportTest, RegisterPrintTest, BatchRuleTest, RegisterGoodsWithNoUnitTest,
  StockTransferUnitsTest, +85 aur

## Bill, invoice, counter (POS)

Note (CLAUDE.md se, code se verify nahi hua): Sale khata ke upar aik document hai; void/return ulta likhte hain, mitate nahi. Invoice hi "Documents" hai.

- **Phone (23):** **BillsActivity**, **CounterSaleActivity**, **DocConvertedSheet**, **InvoiceEditorActivity**, **InvoiceSettingsActivity**,
  **InvoicesActivity**, **SaleSavedSheet**, **SchemesActivity**, **ShiftActivity**, BillAdapter, BillOcr, BillPhoto, BillScanFlow, DocChainMarks,
  InvoiceAdapter, InvoiceFeatureSettings, InvoiceFonts, InvoiceFormRules, InvoicePdfExport, InvoiceTemplateKit, ReceiptPrinter, SchemeSlabs,
  TextReceipt
- **Windows (15):** **CounterSalePane**, **SchemesPane**, BillEdit, BillForm, CounterExtras, CounterJournal, CounterSettings, CounterWork, Documents,
  EntryReceipt, InvoiceDesigns, InvoiceForm, InvoicePdfExport, InvoiceTemplateKit, ThermalReceipt
- **Shared (32):** **CounterSaleScreen**, **ShiftScreen**, BillCheck, BillOwed, BillScan, CashierSales, Commission, CounterDraft, Documents,
  EntryInvoice, EscPos, Invoice, Loyalty, LoyaltyTally, NoteDocument, OrderPaste, PaymentDetails, PaymentRequest, PaymentScan, ReceiptBalance,
  ReceiptGoods, ReturnForm, ReturnReceiptText, ReturnTallies, Sale, SaleInvoice, SaleReceiptText, SaleReturn, SaleSearch, Scheme, Shift, SupplierBill
- **Tables (DAO se):** parties, sales, transactions, sale_returns, supplier_bills, bill_items, products, invoices, sale_items, loyalty
- **Jura hua (yeh istemal karta hai):** stock 65, staff 29, khata 22, design 10, reports 9, assistant 5, sync 3, cashbook 3
- **Jura hua (ise istemal karte hain, files):** reports 20, stock 13, design 11, assistant 10, cashbook 8, sync 8, khata 7, staff 5
- **Staff ijazat (code mein naam):** CREDIT_OVER, DISCOUNT_ANY, EDIT_BOOK, PRICE_EDIT, REPORTS, RETURN, SETTINGS, VOID
- **Sync:** upar wali tables `SyncSchema` mein hain
- **Backup:** har column ki jaanch `scripts/check_book_columns.py` (yahan nahi chalayi)
- **9 zubanein:** 35 files strings istemal karti hain

Screen | data (tables) | kholne wali file | test (naam ka zikr)

- `BillsActivity` (P) | parties supplier_bills bill_items +3 | AlertsActivity EntryDetailActivity +6 | AnrImagesOffMainTest BillFormKeepTest +15
- `CounterSaleActivity` (P) | sales sale_returns transactions +8 | CounterSalePane HudhudPhoneEnv +3 | CounterRecallPostingSourceTest EveryScreenHasAGateDecisionTest +9
- `InvoiceEditorActivity` (P) | invoices transactions parties +3 | CounterSaleActivity EntryDetailActivity +5 | EveryScreenHasAGateDecisionTest EveryScreenOpensTest +12
- `InvoiceSettingsActivity` (P) | ? | AccessUi InvoicesActivity +1 | EveryScreenOpensTest InvoiceSettingsRecreateTest +2
- `InvoicesActivity` (P) | parties invoice_items invoices +1 | HudhudPhoneEnv MainActivity +1 | EveryScreenHasAGateDecisionTest EveryScreenOpensTest +7
- `SchemesActivity` (P) | supplier_bills bill_items products +2 | BillsActivity HudhudPhoneEnv +1 | AnswerFiguresLoyaltyTest BillFormKeepTest +3
- `ShiftActivity` (P) | ? | CounterSaleActivity HudhudPhoneEnv | EveryScreenHasAGateDecisionTest EveryScreenOpensTest +2
- `CounterSaleScreen` (S) | ? | CounterSaleActivity | MoneyTwinsReviewSourceTest SharedScreenStateTest +2
- `ShiftScreen` (S) | shifts supplier_bills parties +16 | CounterSalePane Fluent +1 | OwnerDecisionsSourceTest ScreenProofTest +6
- `CounterSalePane` (W) | sales sale_returns sale_items +7 | HelpPane Main | ButtonBandTest ControlSemanticsTest +14
- `SchemesPane` (W) | supplier_bills bill_items products +2 | Main | AnswerFiguresLoyaltyTest DeskPanesTruthTest +7

- **Tests (140):** ScreenProofTest, WinBSource, MoneyTwinsReviewSourceTest, ControlSemanticsTest, CounterReviewTest, MoneyStaysWholeTest,
  MoneyRulesReviewTest, ShiftDaoTest, DeskFormTruthTest, LoadStateTest, PageKeepTest, SafeScopeTest, DocumentsTest, PerfReviewTest, +126 aur

## Reports

Note (CLAUDE.md se, code se verify nahi hua): Bikri ki rakam `salesTotalBetween`; har figure aik hi qaide se.

- **Phone (30):** **AgingActivity**, **AlertsActivity**, **FollowUpActivity**, **InsightsActivity**, **LapsedActivity**, **LedgerReportActivity**,
  **PdfPreviewActivity**, **ReportActivity**, **ReportProblemActivity**, **SalesReportActivity**, **SeasonsActivity**, **ZakatActivity**,
  AutomationWorker, AutomationsDialog, CsvExport, FollowUpAdapter, HomeAlerts, LedgerReport, PdfExport, ProblemReport, RadarUi, Reminder,
  ReminderConfirm, ReminderLadderAndroid, ReminderLog, ReminderWorker, ReportFacts, SeasonText, StatementDetails, ZakatBox
- **Windows (18):** **AgingPane**, **FollowUpPane**, **InsightsPane**, **ReportPane**, **SalesReportPane**, **SeasonsPane**, **ZakatPane**, Automate,
  PdfPreview, Radar, ReminderDialog, Reminders, ReportPrint, ReportProblem, StatementMarks, StatementPrint, StatementReach, TablePrint
- **Shared (19):** **AgingScreen**, **LapsedScreen**, **SalesReportScreen**, Aging, Automations, FollowUpRank, Insights, Lapsed, LedgerAlerts,
  LedgerCsv, PaymentHabit, PaymentRadar, Profit, ReminderLadder, ReminderText, SalesReport, SeasonBook, SeasonWindow, Zakat
- **Tables (DAO se):** parties, transactions, sales, sale_returns, products, entry_items, supplier_bills, sale_items, payment_plans, cashbook
- **Jura hua (yeh istemal karta hai):** staff 27, sync 25, khata 24, stock 23, bill 21, cashbook 10, assistant 10, design 10
- **Jura hua (ise istemal karte hain, files):** assistant 28, khata 11, stock 9, bill 8, cashbook 6, sync 6, staff 4, design 2
- **Staff ijazat (code mein naam):** EXPORT, REPORTS, SETTINGS
- **Sync:** upar wali tables `SyncSchema` mein hain
- **Backup:** har column ki jaanch `scripts/check_book_columns.py` (yahan nahi chalayi)
- **9 zubanein:** 44 files strings istemal karti hain

Screen | data (tables) | kholne wali file | test (naam ka zikr)

- `AgingActivity` (P) | ? | AccessUi FollowUpActivity +2 | HudhudParityTest PhoneWindowsGateParityTest
- `AlertsActivity` (P) | ? | AutomationWorker HomePane +3 | EveryScreenHasAGateDecisionTest EveryScreenOpensTest +4
- `FollowUpActivity` (P) | parties transactions payment_plans | AlertsActivity AutomationWorker +3 | EveryScreenHasAGateDecisionTest EveryScreenOpensTest +3
- `InsightsActivity` (P) | ? | AccessUi HudhudPhoneEnv +4 | EveryScreenHasAGateDecisionTest EveryScreenOpensTest +7
- `LapsedActivity` (P) | ? | AccessUi HudhudPhoneEnv +1 | EveryScreenHasAGateDecisionTest EveryScreenOpensTest +4
- `LedgerReportActivity` (P) | parties transactions | AccessUi AutomationWorker +2 | EveryScreenOpensTest HudhudSendLogPathsTest +5
- `PdfPreviewActivity` (P) | ? | PdfShare | EveryScreenHasAGateDecisionTest EveryScreenOpensTest +5
- `ReportActivity` (P) | parties transactions | AccessUi Main +2 | AnrImagesOffMainTest CustomerReportRunningWindowTest +4
- `ReportProblemActivity` (P) | ? | HelpActivity HelpPane | EveryScreenHasAGateDecisionTest EveryScreenOpensTest +4
- `SalesReportActivity` (P) | ? | AccessUi HudhudPhoneEnv +1 | CsvSaveTest EveryScreenHasAGateDecisionTest +5
- `SeasonsActivity` (P) | parties transactions | HudhudPhoneEnv MainActivity +1 | AnswerFiguresSeasonTest EveryScreenHasAGateDecisionTest +3
- `ZakatActivity` (P) | parties transactions | AccessUi HudhudPhoneEnv +1 | AnswerFiguresZakatTest EveryScreenOpensTest +6
- `AgingScreen` (S) | ? | AgingActivity | ScreensFailLoudSourceTest SharedScreenStateTest
- `LapsedScreen` (S) | ? | LapsedActivity | ScreensFailLoudSourceTest
- `SalesReportScreen` (S) | ? | MonthWindow SalesReportActivity | HudhudMonthWindowTest HudhudParityTest +3
- `AgingPane` (W) | ? | Main | DottedLineTest MoneyFitTest +2
- `FollowUpPane` (W) | payment_plans parties | Main | DeskPanesTruthTest ScreenProofTest
- `InsightsPane` (W) | ? | Main MonthWindow | DeskPanesTruthTest HudhudMonthWindowTest +3
- `ReportPane` (W) | parties transactions | Main | DateWindowTest DeskPanesTruthTest +5
- `SalesReportPane` (W) | ? | Main | DeskPanesTruthTest DottedLineTest +4
- `SeasonsPane` (W) | parties transactions | HudhudPane Main | AnswerFiguresSeasonTest LoadStateTest +2
- `ZakatPane` (W) | parties transactions | Main | AnswerFiguresZakatTest DeskPanesTruthTest +3

- **Tests (87):** EveryScreenOpensTest, ScreenProofPhoneTest, DeskPanesTruthTest, DeskWordsTest, MirroredFiguresTest, MoneyFitTest,
  ReportExportGateTest, ReportsAgreeTest, ReviewR4SourceTest, AutomationNoticeRulesTest, CostUnknownOnBothPagesTest, ProfitTaxAgreesTest,
  TicketRoundingInProfitTest, CostSameRuleFiguresTest, +73 aur

## Staff ijazat, PIN, audit, seal

Note (CLAUDE.md se, code se verify nahi hua): Naya DAO write: gate ya audit row (`scripts/check_dao_gates.py`), aur `gen_viewer_dao.py`.

- **Phone (16):** **AuditActivity**, **GateActivity**, **LockActivity**, **SealsActivity**, **StaffActivity**, AccessUi, AppLock, BalancePrivacy,
  BookSealsAndroid, FiguresGate, LockAsk, LockFail, ScreenPrivacyDialog, ScreenSecurity, SealOffer, StaffDays
- **Windows (4):** **StaffPane**, AccessDialogs, AppLock, Gate
- **Shared (13):** **AuditScreen**, Access, AuditChain, AuditTrail, BookSeals, PaySlip, PinHash, SealChoice, SealCover, SealMark, SealMath,
  SealedChunks, Staff
- **Tables (DAO se):** book_seals, staff, transactions, parties, audit_log, staff_payments, sale_returns, sales, book_settings, entry_items
- **Jura hua (yeh istemal karta hai):** sync 19, reports 12, khata 6, bill 5, stock 4, assistant 3, cashbook 3, design 1
- **Jura hua (ise istemal karte hain, files):** reports 20, bill 18, assistant 16, stock 15, sync 13, khata 13, cashbook 7, design 4
- **Staff ijazat (code mein naam):** BACKUP, CREDIT_OVER, DISCOUNT_ANY, EDIT_BOOK, EXPORT, HUDHUD, PRICE_EDIT, REPORTS, RETURN, SETTINGS, STAFF,
  STOCK_ADJUST, VOID
- **Sync:** `SyncSchema` mein naam nahi: audit_log book_seals
- **Backup:** har column ki jaanch `scripts/check_book_columns.py` (yahan nahi chalayi)
- **9 zubanein:** 12 files strings istemal karti hain

Screen | data (tables) | kholne wali file | test (naam ka zikr)

- `AuditActivity` (P) | ? | AccessUi HudhudPhoneEnv +1 | EveryScreenOpensTest PhoneWindowsGateParityTest +1
- `GateActivity` (P) | ? | AppLock AutomationWorker +7 | AppLaunchTest DeviceSmokeTest +2
- `LockActivity` (P) | ? | AppLock BaseActivity +4 | AppLockToggleErrorTest EveryScreenHasAGateDecisionTest +2
- `SealsActivity` (P) | book_seals | AccessUi BackupActivity +1 | EveryScreenOpensTest ReadFailedIsNotEmptyTest +1
- `StaffActivity` (P) | staff sale_returns sales +1 | AccessUi CashbookActivity +3 | EveryScreenOpensTest GateOnReturnTest +12
- `AuditScreen` (S) | staff audit_log staff_payments +4 | AuditActivity EntryReceipt | AuditActionWordsTest DottedLineTest +1
- `StaffPane` (W) | staff sale_returns sales +1 | Main | OwnerDecisionsSourceTest PageKeepTest +4

- **Tests (75):** OwnerDecisionsSourceTest, PhoneWindowsGateParityTest, EveryScreenHasAGateDecisionTest, AppLockToggleErrorTest, PinDesk,
  PaySlipSheetTest, BookSealsTest, SecurityReviewTest, AccessTest, ReadFailedIsNotEmptyTest, StaffFutureDayTest, StaffMonthKeptTest,
  StaffPayMonthTest, Schema36Test, +61 aur

## Khata (gahak, udhaar, plans)

Note (CLAUDE.md se, code se verify nahi hua): Qarz-e-Hasna sale nahi. Opening balance (`entryKind`) sale nahi. Supplier ka "I got" Goods ya Money.

- **Phone (28):** **DuplicateCustomersActivity**, **EntryDetailActivity**, **ImportContactsActivity**, **KhataActivity**, **MeraKhataActivity**,
  **NotebookActivity**, **PartyDetailActivity**, **PlansActivity**, **ProductCustomersActivity**, **RecycleBinActivity**, BinAdapter, ContactAdapter,
  Contacts, DuePicker, DuplicateGroupAdapter, EntryAdapter, EntryBar, EntryFormLines, EntrySignature, LinkedEntry, MeraKhataStore, NotebookStore,
  PartyAdapter, PartyBox, PartyPhoto, PlanAdapter, PosterContact, RoshanKhataApp
- **Windows (11):** **DuplicatesPane**, BinKinds, EntryEditor, EntryGoods, EntrySignatures, KhataControls, KhataCustomer, KhataLinkDesk, KhataList,
  PartyForm, PosterContact
- **Shared (24):** **PartyLedgerScreen**, **RecycleBinScreen**, CreditLimit, CustomerLink, CustomerPage, DismissedDuplicate, DueDays,
  DuplicateDetector, Entities, EntryEffect, EntryItem, EntryKind, EntryLines, EntryOwner, EntrySearch, Installment, KhataMoney, LedgerLines,
  PartyNote, PartyPick, PartyTotals, PlanSchedule, RecycleBinRule, RecycleBinSweep
- **Tables (DAO se):** transactions, parties, sales, sale_returns, sale_payments, supplier_bills, entry_items, cheques, installments, products
- **Jura hua (yeh istemal karta hai):** reports 38, sync 31, staff 28, stock 25, bill 23, assistant 21, design 7, cashbook 3
- **Jura hua (ise istemal karte hain, files):** reports 17, sync 17, bill 15, design 9, assistant 8, staff 4, cashbook 3, stock 3
- **Staff ijazat (code mein naam):** CREDIT_OVER, EDIT_BOOK, EXPORT, PRICE_EDIT, REPORTS, SETTINGS
- **Sync:** upar wali tables `SyncSchema` mein hain
- **Backup:** har column ki jaanch `scripts/check_book_columns.py` (yahan nahi chalayi)
- **9 zubanein:** 31 files strings istemal karti hain

Screen | data (tables) | kholne wali file | test (naam ka zikr)

- `DuplicateCustomersActivity` (P) | parties transactions dismissed_duplicates | AccessUi DuplicatesPane +3 | AnrImagesOffMainTest EveryScreenOpensTest +5
- `EntryDetailActivity` (P) | transactions book_seals invoices +10 | EntryReceipt PartyDetailActivity | AnrImagesOffMainTest EntryFormsKeepSourceTest +10
- `ImportContactsActivity` (P) | parties | AccessUi KhataActivity +1 | EveryScreenOpensTest KeyboardOnDeviceTest +1
- `KhataActivity` (P) | parties transactions products | BackupAge BookSealsAndroid +10 | AnrLows2OffMainTest BigBookPerfTest +25
- `MeraKhataActivity` (P) | ? | BaseActivity CustomerLinkSync +3 | AppLockAwayTest EveryScreenHasAGateDecisionTest +2
- `NotebookActivity` (P) | staff parties transactions +1 | MoreSheet | EveryScreenHasAGateDecisionTest EveryScreenOpensTest +2
- `PartyDetailActivity` (P) | transactions entry_items parties +7 | AgingActivity BatchBuyersDialog +13 | AnrImagesOffMainTest AnrLows2OffMainTest +22
- `PlansActivity` (P) | parties transactions payment_plans +1 | AlertsActivity HudhudPhoneEnv +2 | CalcPadDialogsTest EveryScreenHasAGateDecisionTest +9
- `ProductCustomersActivity` (P) | parties entry_items transactions | HudhudPhoneEnv ProductsActivity +1 | EveryScreenHasAGateDecisionTest EveryScreenOpensTest
- `RecycleBinActivity` (P) | parties sale_payments sales +10 | AccessUi BillsActivity +5 | AnswerFiguresBinAuditTest BackupShrinkTest +6
- `PartyLedgerScreen` (S) | ? | KhataCustomer | ?
- `RecycleBinScreen` (S) | ? | Main | RecycleBinKeepAccountsSourceTest
- `DuplicatesPane` (W) | parties dismissed_duplicates | Main | ButtonBandTest RefusedIsSaidTest +1

- **Tests (111):** PhoneEntryAndHomeSourceTest, PhoneTellsTheTruthSourceTest, AnrImagesOffMainTest, RecycleBinKeepAccountsSourceTest,
  WriteSaidOnlyWhenWrittenTest, KeyboardOnDeviceTest, ScreenProofSideTest, SignatureProofTest, SupplierMoneyOnDeviceTest, ListSearchOffMainTest,
  KhataLinkDeskTest, ScrollbarSourceTest, KhataMoneyBookTest, BigBookPerfTest, +97 aur

## Card, poster, PDF look

Note (CLAUDE.md se, code se verify nahi hua): Desktop ki poster/invoice/card copies `scripts/gen_desktop_*.py` se banti hain; haath se na badlo.

- **Phone (39):** **BusinessCardActivity**, **LogoMakerActivity**, **PosterActivity**, CardInk, CardLogo, CardPdf, CardPreviewView, CardTemplates,
  CardVideo, CoinFace, CrateFace, Graves, Hero, HeroStage, Ktx, KtxCube, LogoDesigns, PdfBranding, PdfMaking, PdfRtl, PdfShare, Poster, PosterBody,
  PosterDesigns, PosterEmblems, PosterFields, PosterFlat, PosterFoot, PosterGlyphs, PosterImage, PosterKit, PosterMotion, PosterPageKeep, PosterVideo,
  PosterWords, SavedCard, SealFace, Studio, TemplatePagerAdapter
- **Windows (21):** **BusinessCardPane**, **PosterPane**, CardInk, CardLogo, CardTemplates, CoinFace, Hero, PdfRtl, Poster, PosterBody, PosterDesigns,
  PosterDraw, PosterEmblems, PosterFields, PosterFlat, PosterFoot, PosterGlyphs, PosterKit, PosterMotion, PosterWords, SealFace
- **Shared (3):** Branding, CardFollow, PdfLinks
- **Tables (DAO se):** parties, book_settings, audit_log
- **Jura hua (yeh istemal karta hai):** bill 11, khata 9, staff 5, sync 5, stock 4, reports 4, assistant 2
- **Jura hua (ise istemal karte hain, files):** stock 8, bill 7, reports 7, khata 4, staff 1, assistant 1
- **Staff ijazat (code mein naam):** SETTINGS
- **Sync:** `SyncSchema` mein naam nahi: audit_log
- **Backup:** har column ki jaanch `scripts/check_book_columns.py` (yahan nahi chalayi)
- **9 zubanein:** 18 files strings istemal karti hain

Screen | data (tables) | kholne wali file | test (naam ka zikr)

- `BusinessCardActivity` (P) | ? | HudhudPhoneEnv MainActivity | EveryScreenHasAGateDecisionTest EveryScreenOpensTest +3
- `LogoMakerActivity` (P) | ? | BusinessSettingsActivity | AnrImagesOffMainTest EveryScreenHasAGateDecisionTest +1
- `PosterActivity` (P) | ? | HomeSlides HudhudPhoneEnv +1 | CustomerFaithTest EveryScreenHasAGateDecisionTest +10
- `BusinessCardPane` (W) | ? | Main | PaperS5Test
- `PosterPane` (W) | ? | Main | CustomerFaithTest PaperS5Test +1

- **Tests (46):** Poster3dOnDeviceTest, PosterVideoOnDeviceTest, ShareAndPrintTest, PaperS5Test, Poster3dOffMainTest, SharedRendererTest,
  CardLogoOnDeviceTest, PosterOnDeviceTest, PosterInkTest, PosterLongTextTest, CardInkOnDeviceTest, CardPdfOnDeviceTest, PosterFootTest,
  PosterWordsTest, +32 aur

## Mushtarak: database, settings, zaban, UI

Note (CLAUDE.md se, code se verify nahi hua): Har naya jumla 9 zubanon mein (`app/src/main/res/values*/strings.xml`, `scripts/check_strings.py`).

- **Phone (134):** **AboutActivity**, **BaseActivity**, **BusinessSettingsActivity**, **BusinessSwitchActivity**, **CalculatorActivity**,
  **ChoiceSheet**, **HelpActivity**, **ImageCropActivity**, **MainActivity**, **MoreSheet**, **PaymentVoiceActivity**, **PhoneBudgetActivity**,
  **RowToScreen**, **SettingSheet**, **ShopNameActivity**, **ShopSheet**, **ShopTypeActivity**, **SidePane**, **SignatureSheet**, AlertNotes,
  AliasPrefs, AndroidShopSettings, AndroidWords, AppRating, AvatarHue, BalanceWords, BigBook, BoxFill, BoxLimits, BrandDatePickerDialog,
  BusinessProfile, Businesses, CacheSweep, CalcKeys, CalcPad, CalcRoom, CoachMarkController, CoachMarkOverlay, CopyShop, CountryPicker, CrashLog,
  CropOverlayView, DateRangeFilter, DateTimeField, DecimalBoxes, DeviceRegion, DialogLife, Downloads, EditOpened, EngineDeadline, FabDock, FabRest,
  FeatureIntro, FitOneLine, FoldState, FormBox, FormDraft, FormFocus, FormGuard, FormatColours, FullHeightDialog, GoodsText, GrowingList, HintFit,
  HomeRoutine, HomeSlides, ImageAutoCrop, ImageFiles, InstallSource, KeptPhoto, KeptText, KeyboardFollow, KhataDatabaseAndroid, LatestRender,
  LocaleRefresh, Migrations, Motion, MotionKit, MotionShapes, NumberWords, OffMainPaint, OtherTrade, PageStack, PaymentVoice, PermissionAsk,
  PhonePackParts, PhotoDecode, PlaceAt, PrefsDraftKeep, PrintDigits, ProfileSections, ProgressRing, PromoAdapter, QrImage, QuietFocus, ReadFailed,
  ReadFailedRow, ResultMark, RoutineUi, ScreenInsets, SearchRoom, SendLog, SendPill, SettledCelebration, SetupProgress, ShareFiles, SharingWords,
  ShimmerRows, ShopCalendarAndroid, SignInProblem, SignaturePad, SignatureRow, SmartSuggestAndroid, SpeechLine, StampMoment, StepDots, StepMark,
  SwipeAwayLayout, TextFit, TextSize, ThemeMode, Trade, TradeFeatures, TradePicker, TradeVocab, TypeToConfirm, UsageLog, VideoFile, WholeFit,
  WholeText, WholeViews, ZoneNote, ZoomImageView, ZoomMath
- **Windows (43):** **CalculatorPane**, **HelpPane**, **HomePane**, **PhoneSheet**, **ShopDetailsPane**, AppPrefs, BesideBook, BookExport, Businesses,
  ButtonBand, CommandPalette, Context, DeskKit, DeskWords, DwmTitleBar, FileDrop, Fluent, Graphics, ImageCrop, ImportCsv, MachineId, Main, Motion,
  MotionKit, PageKeep, Panes, Photos, PrintFonts, RecordsPanes, RoutineStrip, RuntimeSelfCheck, ScanBurst, Shell, ShopFigures, SingleInstance,
  StampMoment, SuggestBox, TileIcons, Tour, TradeKit, UpdateCheck, UsageCounts, ZoneDesk
- **Shared (106):** **AboutScreen**, **LicencesScreen**, AppScope, B64, BidiPort, BidiWrap, BigBookProbe, BigBookSeed, BigKeys, BigRows, BookSettings,
  BusinessKeys, CacheEpoch, Calc, CalcBox, ChipRows, ConflictWords, CopyRules, Cost, CsvCell, CsvImport, Currency, DateWindow, DateWords, DayMath,
  DayNumber, DaySpans, DesktopDatabase, DeviceClock, DialledPhone, Digits, DigitsAndroid, DraftKeep, FigureColumns, FileAliasStorage, FileReplace,
  FileShopSettings, FitFigure, Format, GplText, HijriDate, JsonStream, JsonStream.android, JsonStream.desktop, KeyVault, KeyVault.android,
  KeyVault.desktop, KhataDao, KhataDatabase, LargeText, ListWindow, LogText, Median, Money, MonthWindow, NameSearch, NumberMark, NumberWords,
  OpenSourceParts, PaymentNotice, PhoneBudgetRun, PluralCategory.android, PluralCategory.desktop, PriceMath, ProfileChecks, PromisedToday, QrTag,
  RateOffer, ReadBox, ReattachMap, ReceiveMath, ReplaceFile, Rfc3161, RoshanTheme, Routine, RoutineWords, Schema32, Schema36, Schema38, Schema39,
  Schema40, Schema41, Schema42, Schema43, Schema44, Schema45, Schema46, Schema47, ShopCalendar, ShopCountry, ShopDetailsLog, ShopHabits, ShopSettings,
  ShopTools, SmartSuggest, SweepRule, TicketSpread, TradeForms, TransferMarks, UndoDelete, WhatsAppNumber, WhenWords, WholeFigure, Words, XmlWords,
  ZoneWatch

Screen | data (tables) | kholne wali file | test (naam ka zikr)

- `AboutActivity` (P) | ? | AlertsActivity HudhudPhoneEnv +1 | EveryLayoutReadableInDarkTest EveryScreenHasAGateDecisionTest +3
- `BaseActivity` (P) | ? | AboutActivity AccessUi +76 | GateOnReturnTest HudhudKeptAnswerRoleTest +3
- `BusinessSettingsActivity` (P) | ? | AccessUi BusinessCardActivity +9 | AnrImagesOffMainTest EveryScreenOpensTest +6
- `BusinessSwitchActivity` (P) | ? | AccessUi BackupActivity +6 | BusinessSwitchOffMainTest EveryScreenOpensTest +2
- `CalculatorActivity` (P) | ? | CalculatorPane HudhudPhoneEnv +1 | CalcAfterEqualsTest CalcDisplayFitTest +5
- `HelpActivity` (P) | ? | HudhudPhoneEnv MoreSheet | EveryScreenHasAGateDecisionTest EveryScreenOpensTest +1
- `ImageCropActivity` (P) | ? | BusinessProfile BusinessSettingsActivity +3 | EveryScreenHasAGateDecisionTest EveryScreenOpensTest +1
- `MainActivity` (P) | parties transactions payment_plans | AlertsActivity AutomationWorker +15 | AnrLows2OffMainTest BookFirstOpenOffMainTest +19
- `PaymentVoiceActivity` (P) | ? | AccessUi HudhudPhoneEnv +2 | EveryScreenOpensTest
- `PhoneBudgetActivity` (P) | ? | AboutActivity PhonePackParts | AnrLows2OffMainTest PhoneBudgetRunTest
- `RowToScreen` (P) | ? | KhataActivity PartyAdapter +1 | RowLayoutGuardsTest
- `ShopNameActivity` (P) | ? | BaseActivity GateActivity +2 | EveryScreenHasAGateDecisionTest KeyboardOnDeviceTest +1
- `ShopTypeActivity` (P) | ? | BaseActivity GateActivity +5 | EveryScreenHasAGateDecisionTest EveryScreenOpensTest +2
- `SidePane` (P) | ? | KhataActivity MainActivity +1 | SideAndZoomTest
- `AboutScreen` (S) | ? | AboutActivity Main | EveryImageNamedTest ScreenProofTest
- `LicencesScreen` (S) | ? | AboutActivity AboutScreen +1 | ScreenProofTest
- `CalculatorPane` (W) | ? | Main | ClipboardHelperTest ScreenProofTest
- `HelpPane` (W) | ? | Main | DeskWordsTest ScreenProofTest
- `HomePane` (W) | parties transactions | Main | DrawerByTheBooksTest HomeDayTurnTest +6
- `ShopDetailsPane` (W) | ? | Main | DeskWordsTest ReviewR5aSourceTest +1

- **Tests (182):** SchemaRewind, DeskMotionOffTest, CoveringArrayTradeTest, SheetLifeGuardTest, DecimalBoxesTest, SetupProgressTest,
  BusinessPrefsForgetTest, ImportPreviewTest, PlayBookMigrationTest, PromisedTodayTest, ShopCountryTest, FormatShopMarksTest, NumberWordsGroupingTest,
  EveryLayoutReadableInDarkTest, +168 aur
