# Which test catches which kind of mistake

Made by `python3 scripts/bug_finder.py --map` from `docs/bug-classes.tsv`; do not edit by hand.
For a new fault: `python3 scripts/bug_finder.py --find "what was seen"` names the nearest known kinds and their tests. Run those first.

1680 kinds of mistake, 1027 tests and checks.

## Same rows twice, or lost, between two devices

105 kinds, 0 open. Run first:

- `GoldenStoriesTest` (6)
- `LiveSyncReviewTest` (4)
- `WarisTest` (4)
- `test_relay.py` (4)
- `LivePeersAndRoadTest` (3)
- `PartyTypeAnswerTest` (3)
- `AnrImagesOffMainTest` (2)
- `AnrLows2OffMainTest` (2)
- `AnrLowsOffMainTest` (2)
- `BookMergeTwiceTest` (2)
- `ChequeClearedTwiceSyncTest` (2)
- `HudhudKnowledgeLifecycleTest` (2)

## Backup and restore

121 kinds, 0 open. Run first:

- `BackupSealTest` (9)
- `BackupLockDesktopTest` (4)
- `BackupPagedRestoreTest` (4)
- `RestoreFuzzTest` (4)
- `BackupSealCodecTest` (3)
- `PrefsFirstReadOffMainTest` (3)
- `test_check_main_thread.py` (3)
- `AnswerFiguresBinAuditTest` (2)
- `BinnedPartyFiguresRuleTest` (2)
- `BookRecoveryOnceTest` (2)
- `HudhudBatchGTest` (2)
- `PaneSaveFailsSaidTest` (2)

## Wrong person or wrong product

41 kinds, 1 open. Run first:

- `HudhudCasualNameTest` (4)
- `HudhudSafeDraftTest` (4)
- `HudhudFrontDoorF17Test` (2)
- `HudhudSameNameTest` (2)
- `HudhudScopeGuardsTest` (2)
- `HudhudWaveThreeTest` (2)
- `AnswerExistsTest` (1)
- `AnswerFiguresCashTest` (1)
- `AnswerFiguresPurchaseTest` (1)
- `BillOwedTest` (1)
- `CsvImportTest` (1)
- `D40ProductTests` (1)

## Wrong side: to give read as to get

168 kinds, 2 open. Run first:

- `HudhudDialogueScenarioTest` (6)
- `HudhudMoneyFirstTest` (6)
- `HudhudSeventhReviewTest` (6)
- `HudhudBatchHTest` (5)
- `HudhudMoneySidePairsTest` (5)
- `HudhudBatchITest` (4)
- `HudhudFrontDoorF17Test` (4)
- `HudhudGroupGuardsTest` (4)
- `HudhudRemainingShapesTest` (4)
- `HudhudWaveTwoTest` (4)
- `HudhudBoundaryAsksTest` (3)
- `HudhudEntityMetricsTest` (3)

## Wrong days: today, month, time zone

154 kinds, 4 open. Run first:

- `HudhudGoldenAnswersTest` (7)
- `AnswerFiguresInsightsTest` (6)
- `AnswerFiguresCashTest` (3)
- `BusinessSuiteTest` (3)
- `HudhudDatesTest` (3)
- `HudhudLeftClassesTest` (3)
- `HudhudMonthWindowTest` (3)
- `HudhudNoDataTest` (3)
- `HudhudWaveThreeTest` (3)
- `HudhudWaveTwoTest` (3)
- `InvoicePagesLookTest` (3)
- `AnswerAheadTest` (2)

## Amount read or written wrongly

188 kinds, 1 open. Run first:

- `HudhudBatchETest` (8)
- `HudhudRoundFourTest` (6)
- `HudhudWriteAsksTest` (6)
- `HudhudSafeDraftTest` (4)
- `HudhudUnitsAndRatesTest` (4)
- `HudhudWaveThreeTest` (4)
- `MoneyRulesReviewTest` (4)
- `CreditLimitRuleTest` (3)
- `HudhudBatchDTest` (3)
- `HudhudBatchHTest` (3)
- `HudhudKnowledgeTest` (3)
- `HudhudMoneyFirstTest` (3)

## Profit, cost, stock value

51 kinds, 1 open. Run first:

- `PremiumLookTest` (4)
- `PosterInkTest` (3)
- `AdjustSignTest` (2)
- `AnswerRanksBookTest` (2)
- `VoiceQuestionRoundFourTest` (2)
- `AnrLows2OffMainTest` (1)
- `AnswerAheadTest` (1)
- `AnswerFailsLoudPolicyTest` (1)
- `AnswerFiguresStockTest` (1)
- `BusinessSuiteTest` (1)
- `CostAtSaleTest` (1)
- `CountWhileSellingTest` (1)

## Cheque, plan, bill, promise

88 kinds, 2 open. Run first:

- `AnrImagesOffMainTest` (2)
- `AuditGapsTest` (2)
- `AuditedAddsTest` (2)
- `BillTypedNameTest` (2)
- `CounterJournalTest` (2)
- `HudhudLeftClassesTest` (2)
- `HudhudWaveThreeTest` (2)
- `PlanCentsTest` (2)
- `PlanOwedOnlyTest` (2)
- `RefusedIsSaidTest` (2)
- `test_check_main_thread.py` (2)
- `AnrLows2OffMainTest` (1)

## Somebody sees what he may not

83 kinds, 0 open. Run first:

- `HudhudVoiceSheetSourceTest` (4)
- `OwnerDecisionsSourceTest` (4)
- `test_check_main_thread.py` (4)
- `HudhudRolesMatrixTest` (3)
- `AccessTest` (2)
- `CardInkTest` (2)
- `CheckLogOwnerOnlyTest` (2)
- `OwnerDecidedGatesTest` (2)
- `Poster3dOnDeviceTest` (2)
- `PrefsFirstReadOffMainTest` (2)
- `SecurityReviewTest` (2)
- `StrictModeLowsOffMainTest` (2)

## Private data leaves or is written down

45 kinds, 1 open. Run first:

- `KeyActionsDialogTest` (2)
- `check_repo_guards.py` (2)
- `AnswerExistsTest` (1)
- `BusinessSuiteTest` (1)
- `CheckLogBusinessTest` (1)
- `CheckLogInputTest` (1)
- `ContactsTest` (1)
- `CustodyTests` (1)
- `DeskWordsTest` (1)
- `Fix1ClaudeInputTag` (1)
- `FormSaveWriteTest` (1)
- `Gate` (1)

## App hangs or is slow

65 kinds, 3 open. Run first:

- `HudhudVoiceSheetSourceTest` (5)
- `HudhudHeldOutClassesTest` (3)
- `PosterInkTest` (3)
- `PremiumLookTest` (3)
- `test_check_main_thread.py` (3)
- `HudhudCrossScriptNamesTest` (2)
- `HudhudGoldenAnswersTest` (2)
- `InvoicePagesLookTest` (2)
- `PrefsFirstReadOffMainTest` (2)
- `ShopVoiceWordsTest` (2)
- `AnrImagesOffMainTest` (1)
- `BellSourcesTest` (1)

## Crash

12 kinds, 0 open. Run first:

- `AnrImagesOffMainTest` (1)
- `AnswerFiguresReturnsTest` (1)
- `AnswerKnowledgeBesideTest` (1)
- `BinnedPartyFiguresRuleTest` (1)
- `CountAndOrderFailTest` (1)
- `CountUnreadableTest` (1)
- `DriveDiscoverWordsTest` (1)
- `HudhudSoldAfterRenameTest` (1)
- `HudhudSoldTwoUnitsTest` (1)
- `InternalErrorTests` (1)
- `KhataLinkDeskTest` (1)
- `OrderSaveFailureKeepsFormTest` (1)

## Text cut, overlapping, too small

38 kinds, 0 open. Run first:

- `CardInkTest` (3)
- `HudhudManySameNameTest` (2)
- `Rows` (2)
- `ButtonBandTest` (1)
- `DeskFilesTest` (1)
- `EveryInputNamedTest` (1)
- `ExpiryWindowCutoffTest` (1)
- `FieldEdgeContrastTest` (1)
- `FixedRowsGrowTest` (1)
- `HudhudBothManyNamedTest` (1)
- `HudhudHearAgainTest` (1)
- `HudhudLoyaltyManyNamedTest` (1)

## Right-to-left, scripts, plurals, translations

78 kinds, 1 open. Run first:

- `HudhudHeldOutClassesTest` (5)
- `BusinessSuiteTest` (2)
- `HudhudAdviceWaysTest` (2)
- `HudhudFrontDoorF17Test` (2)
- `HudhudKnowledgeModulesTest` (2)
- `HudhudOtherNamesTest` (2)
- `HudhudSettingsRulesTest` (2)
- `SealSourceLanguageTests` (2)
- `check_strings.py` (2)
- `AuditActionWordsTest` (1)
- `AuditGapsTest` (1)
- `CardInkTest` (1)

## Print, PDF, cards, posters

59 kinds, 0 open. Run first:

- `HudhudVoiceSheetSourceTest` (3)
- `CardInkTest` (2)
- `HudhudFrontDoorF17Test` (2)
- `HudhudGoldenAnswersTest` (2)
- `HudhudListenTest` (2)
- `InvoicePagesLookTest` (2)
- `AnswerChipsTest` (1)
- `AnswerFiguresLoyaltyTest` (1)
- `BusinessSuiteTest` (1)
- `Custody` (1)
- `DialogCloseGuardTest` (1)
- `EvaluatorTests` (1)

## The app says something untrue

60 kinds, 1 open. Run first:

- `HudhudMicFlowTest` (3)
- `BusinessSuiteTest` (2)
- `HudhudBoundaryAsksTest` (2)
- `HudhudGeneralTalkTest` (2)
- `HudhudSafeDraftTest` (2)
- `HudhudSeventhReviewTest` (2)
- `HudhudVoiceSheetSourceTest` (2)
- `ReadsSaidTest` (2)
- `AnrImagesOffMainTest` (1)
- `Apply` (1)
- `AutomationsClockTest` (1)
- `BusinessApartSourceTest` (1)

## A page answers instead of the figure, or the reverse

38 kinds, 0 open. Run first:

- `HudhudSettingsSheetTest` (2)
- `Ids` (2)
- `Custody` (1)
- `CustomerFaithTest` (1)
- `Determinism` (1)
- `DuplicateDetectorBucketTest` (1)
- `EntryRulesInDaoTest` (1)
- `EvaluatorTests` (1)
- `HalfPairTest` (1)
- `HeaderIdGuardTest` (1)
- `HudhudAdviceWaysTest` (1)
- `HudhudBatchCTest` (1)

## Build, checks and release

128 kinds, 3 open. Run first:

- `check_repo_guards.py` (6)
- `BusinessSuiteTest` (3)
- `HudhudSheetOverlapOnDeviceTest` (3)
- `hudhud_manifest.py` (3)
- `repo_guards_round3.py` (3)
- `AnrSafetyNetTest` (2)
- `AnswerFailsLoudSourceTest` (2)
- `D40ReviewFixTests` (2)
- `HudhudActsTest` (2)
- `HudhudCasualNameTest` (2)
- `HudhudGeneralTalkTest` (2)
- `HudhudSettingsSheetTest` (2)

## Other

158 kinds, 4 open. Run first:

- `HudhudVoiceSheetSourceTest` (5)
- `hudhud_k2_generate.py` (4)
- `FormulaDisagreementsTest` (3)
- `HudhudBothCompareTest` (3)
- `HudhudDialogueTest` (3)
- `HudhudListenTest` (3)
- `HudhudPanelTest` (3)
- `HudhudVoiceModeTest` (3)
- `HudhudWaveTwoTest` (3)
- `VoiceEntryTalkWordsTest` (3)
- `CsvImportTest` (2)
- `EntryFormAsksFirstTest` (2)
