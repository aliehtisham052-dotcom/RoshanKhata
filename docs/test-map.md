# Which test catches which kind of mistake

Made by `python3 scripts/bug_finder.py --map` from `docs/bug-classes.tsv`; do not edit by hand.
For a new fault: `python3 scripts/bug_finder.py --find "what was seen"` names the nearest known kinds and their tests. Run those first.

1879 kinds of mistake, 1086 tests and checks.

## Same rows twice, or lost, between two devices

126 kinds, 0 open. Run first:

- `GoldenStoriesTest` (6)
- `ThreeDevicesHearAllTest` (6)
- `LiveSyncReviewTest` (4)
- `WarisTest` (4)
- `test_relay.py` (4)
- `LivePeersAndRoadTest` (3)
- `PartyTypeAnswerTest` (3)
- `SyncSkewWireTest` (3)
- `AnrImagesOffMainTest` (2)
- `AnrLows2OffMainTest` (2)
- `AnrLowsOffMainTest` (2)
- `BookMergeTwiceTest` (2)

## Backup and restore

146 kinds, 0 open. Run first:

- `BackupSealTest` (9)
- `DriveRestoreOwnNumberTest` (7)
- `BackupLockDesktopTest` (4)
- `BackupPagedRestoreTest` (4)
- `RestoreFuzzTest` (4)
- `BackupSealCodecTest` (3)
- `CloudCopyGuardsTest` (3)
- `CopyRulesTest` (3)
- `PrefsFirstReadOffMainTest` (3)
- `RestoreUndoneWholeTest` (3)
- `test_check_main_thread.py` (3)
- `AnswerFiguresBinAuditTest` (2)

## Wrong person or wrong product

41 kinds, 0 open. Run first:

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

181 kinds, 1 open. Run first:

- `HudhudDialogueScenarioTest` (6)
- `HudhudMoneyFirstTest` (6)
- `HudhudSeventhReviewTest` (6)
- `HudhudBatchHTest` (5)
- `HudhudHarmClassesTest` (5)
- `HudhudMoneySidePairsTest` (5)
- `HudhudBatchITest` (4)
- `HudhudFrontDoorF17Test` (4)
- `HudhudGroupGuardsTest` (4)
- `HudhudRemainingShapesTest` (4)
- `HudhudTalkFrameTest` (4)
- `HudhudWaveTwoTest` (4)

## Wrong days: today, month, time zone

165 kinds, 1 open. Run first:

- `HudhudGoldenAnswersTest` (7)
- `AnswerFiguresInsightsTest` (6)
- `AnswerFiguresCashTest` (3)
- `BusinessSuiteTest` (3)
- `HudhudDatesTest` (3)
- `HudhudFirstStageTest` (3)
- `HudhudLeftClassesTest` (3)
- `HudhudMonthWindowTest` (3)
- `HudhudNoDataTest` (3)
- `HudhudWaveThreeTest` (3)
- `HudhudWaveTwoTest` (3)
- `InvoicePagesLookTest` (3)

## Amount read or written wrongly

208 kinds, 2 open. Run first:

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
- `HudhudCountedNotPaidTest` (3)
- `HudhudKnowledgeTest` (3)

## Profit, cost, stock value

60 kinds, 0 open. Run first:

- `PremiumLookTest` (4)
- `PaperS5Test` (3)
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

## Cheque, plan, bill, promise

102 kinds, 1 open. Run first:

- `AnrImagesOffMainTest` (2)
- `AnswerToldRightTest` (2)
- `AuditGapsTest` (2)
- `AuditedAddsTest` (2)
- `BillTypedNameTest` (2)
- `CounterJournalTest` (2)
- `CounterWriteTest` (2)
- `DeskFormTruthTest` (2)
- `HudhudLeftClassesTest` (2)
- `HudhudMeantAsSaidTest` (2)
- `HudhudWaveThreeTest` (2)
- `PageKeepTest` (2)

## Somebody sees what he may not

97 kinds, 0 open. Run first:

- `AccessTest` (4)
- `HudhudVoiceSheetSourceTest` (4)
- `OwnerDecisionsSourceTest` (4)
- `test_check_main_thread.py` (4)
- `HudhudRolesMatrixTest` (3)
- `ReviewR4SourceTest` (3)
- `CardInkTest` (2)
- `CheckLogOwnerOnlyTest` (2)
- `OwnerDecidedGatesTest` (2)
- `Poster3dOnDeviceTest` (2)
- `PrefsFirstReadOffMainTest` (2)
- `SecurityReviewTest` (2)

## Private data leaves or is written down

47 kinds, 0 open. Run first:

- `KeyActionsDialogTest` (2)
- `check_repo_guards.py` (2)
- `AnswerExistsTest` (1)
- `BusinessSuiteTest` (1)
- `CardOwnTest` (1)
- `CheckLogBusinessTest` (1)
- `CheckLogInputTest` (1)
- `ContactsTest` (1)
- `CustodyTests` (1)
- `DeskWordsTest` (1)
- `Fix1ClaudeInputTag` (1)
- `FormSaveWriteTest` (1)

## App hangs or is slow

73 kinds, 1 open. Run first:

- `HudhudVoiceSheetSourceTest` (5)
- `HudhudHeldOutClassesTest` (3)
- `PosterInkTest` (3)
- `PremiumLookTest` (3)
- `ShareAndPrintTest` (3)
- `test_check_main_thread.py` (3)
- `HudhudCrossScriptNamesTest` (2)
- `HudhudGoldenAnswersTest` (2)
- `InvoicePagesLookTest` (2)
- `PicturesFollowTheirRowsTest` (2)
- `PrefsFirstReadOffMainTest` (2)
- `ShopVoiceWordsTest` (2)

## Crash

13 kinds, 0 open. Run first:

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
- `ListRulesReviewTest` (1)

## Text cut, overlapping, too small

42 kinds, 0 open. Run first:

- `CardInkTest` (3)
- `HudhudManySameNameTest` (2)
- `Rows` (2)
- `ButtonBandTest` (1)
- `CardPaperTest` (1)
- `DeskFilesTest` (1)
- `EveryInputNamedTest` (1)
- `ExpiryWindowCutoffTest` (1)
- `FieldEdgeContrastTest` (1)
- `FixedRowsGrowTest` (1)
- `HudhudBothManyNamedTest` (1)
- `HudhudFirstStageTest` (1)

## Right-to-left, scripts, plurals, translations

88 kinds, 1 open. Run first:

- `HudhudHeldOutClassesTest` (5)
- `HudhudMeantAsSaidTest` (3)
- `WordsMeanTheSameTest` (3)
- `BusinessSuiteTest` (2)
- `HudhudAdviceWaysTest` (2)
- `HudhudFirstStageTest` (2)
- `HudhudFrontDoorF17Test` (2)
- `HudhudKnowledgeModulesTest` (2)
- `HudhudOtherNamesTest` (2)
- `HudhudSettingsRulesTest` (2)
- `SealSourceLanguageTests` (2)
- `check_strings.py` (2)

## Print, PDF, cards, posters

77 kinds, 0 open. Run first:

- `PaperS5Test` (8)
- `HudhudListenTest` (3)
- `HudhudVoiceSheetSourceTest` (3)
- `ShareAndPrintTest` (3)
- `CardInkTest` (2)
- `HudhudFrontDoorF17Test` (2)
- `HudhudGoldenAnswersTest` (2)
- `InvoicePagesLookTest` (2)
- `AnswerChipsTest` (1)
- `AnswerFiguresLoyaltyTest` (1)
- `BusinessSuiteTest` (1)
- `CounterWriteTest` (1)

## The app says something untrue

66 kinds, 0 open. Run first:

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
- `BookSealsTest` (1)

## A page answers instead of the figure, or the reverse

39 kinds, 0 open. Run first:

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

129 kinds, 2 open. Run first:

- `check_repo_guards.py` (6)
- `BusinessSuiteTest` (3)
- `HudhudSheetOverlapOnDeviceTest` (3)
- `hudhud_manifest.py` (3)
- `repo_guards_round3.py` (3)
- `AnrSafetyNetTest` (2)
- `AnswerFailsLoudSourceTest` (2)
- `D40ReviewFixTests` (2)
- `HudhudCasualNameTest` (2)
- `HudhudGeneralTalkTest` (2)
- `HudhudPuppetViewTest` (2)
- `HudhudSettingsSheetTest` (2)

## Other

179 kinds, 0 open. Run first:

- `HudhudVoiceSheetSourceTest` (7)
- `HudhudTalkFrameTest` (4)
- `hudhud_k2_generate.py` (4)
- `FormulaDisagreementsTest` (3)
- `HudhudBothCompareTest` (3)
- `HudhudDialogueTest` (3)
- `HudhudFirstStageTest` (3)
- `HudhudListenTest` (3)
- `HudhudPanelTest` (3)
- `HudhudVoiceModeTest` (3)
- `HudhudWaveTwoTest` (3)
- `VoiceEntryTalkWordsTest` (3)
