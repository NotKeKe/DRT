# 測試與 replay fixtures

## 基本慣例

- JUnit Jupiter 5.10.3；`useJUnitPlatform()`。**沒有 Mockito 或其他 mock framework**。
- 測試多為 package-private 類別 / 方法、靜態 import assertions；用 `FakeTrackerClock` 控時間、
  `@TempDir` 控檔案。測試 package 對應被測程式（`src/test/java/dev/vy/drt/...`）；
  測試 resource 在 `src/test/resources/`。
- client 相關測試只測純 helper（layout、theme、search policy、pricing 等），不會啟動
  Minecraft client。不要在 unit test 建立整個 `DrtScreen` / `DungeonRunTrackerFeature`。
- 測試執行會出現 Unsafe / LWJGL warning，是正常的。
- 基準（2026-12-25，三個版本皆同）：107 個測試類、489 個 `@Test`、0 failures；
  `26.2`、`26.3` build 成功。加測試後請更新 skill 的數字。
- 執行：
  - 全部三版：`.\gradlew.bat :26.1.2:test :26.2:test :26.3:test`
  - 單版：`.\gradlew.bat :26.2:test --console=plain`
  - 單一測試類：`.\gradlew.bat :26.2:test --tests "dev.vy.drt.tracking.TrackingSessionTest"`
  - XML 報告：`versions/<mc>/build/test-results/test/`；HTML 報告在
    `versions/<mc>/build/reports/tests/test/index.html`。

重要的測試集中區（例子，不是完整清單）：

| 區域 | 測試檔 / 主題 |
|---|---|
| 證據狀態機 | `tracking/TrackingSessionTest`、`EvidenceValueTest`、`KismetChargeLedgerTest`、`WheelOfFateEvidenceTest` |
| replay 時序 | `tracking/ReplayFixtureTest` + 35 fixtures |
| 通關/獎勵解析 | `client/tracker/DungeonRunCompletionParsingTest`、`tracking/RewardChatBlockTest`、`tracking/PlayerChatLineTest`、`RewardChestCaptureTest`、`KuudraTierDetectorTest` |
| 歷史與關聯 | `history/RunHistoryLinksTest`、`RunOwnership...`（若有）、`Croesus*Test`、`LootHistoryProjectionTest`、`FloorRunNumberingTest` |
| 設定/遷移 | `config/DrtConfigSnapshotTest`、`PersistedRunOwnershipMigrationTest`、`RunRecordDeduplicatorTest`、`DebugHistoryTest`、`ThemeDiscoveryTest` 等 |
| 上傳規劃 | `sync/StatsUploadPlannerTest`、`StatsSyncScheduleTest`、`StatsSyncResponseTest` |
| UI 純邏輯 | `client/screen/*LayoutTest`、`*Search*Test`、`OverviewDashboardDataTest`、`RunsDashboardDataTest`、`Theme*Test`、`client/overlay/HudRenderPolicyTest`、`history/LootProfitRateTest` |
| cosmetics | `client/cosmetics/NameStylerIntegrationTest`、`NameStyleMatcherTest`、`FontCosmeticsMixinRecursionTest` |
| 定價 | `price/DungeonProfitPricingTest`（含 Order 模式以 `ib`/`is` 近似及缺值 fallback 的回歸）、`ExpectedLootTablesTest`、`LootFloorGuardsTest` |

## Replay fixtures

位置：`src/test/resources/replay/<fixture-name>/`，每個 fixture 有三個檔案：

- `events.jsonl`：每行一個 JSON event；`advanceMillis` 預設 1（毫秒），把 `FakeTrackerClock` 往前推。
- `expected.json`：`clockStart`（可選，預設 `2024-01-01T00:00:00Z`）與期望值。
- `manifest.json`：`{"schema":"drt-replay-v1", "fixture":"<name>", "synthetic":true}` 等 metadata
  （有些 fixture 的 synthetic 欄位可省略；schema 皆為 `drt-replay-v1`）。

`ReplayFixtureTest` 以私有 helper `runFixture(name)` 逐個執行 **全部 35 個** fixture；
清單是手動列在測試裡（兩個 @Test 方法：m7-player-inventory-infernal-key、historical-reward-
during-active-dungeon，以及 `expandedReliabilityReplayFixtures` 中一大串）。新增 fixture 要加進
清單，或新增一個 `@Test` 呼叫 `runFixture("name")`。

`ReplayFixture.replayInto(TrackingSession, FakeTrackerClock)` 支援的 event `type`：

```
startRun                  mode, floor, source, strength
updateActiveFloor         floor, strength, source
playerInventoryFloorEvidence  floor（用 PLAYER_INVENTORY / FALLBACK_GUESS）
completeRun               run ("active"/"last"/id), floor, grade, fingerprint
completeKnownRun          run ("last"/id), floor, grade, fingerprint
abandonActiveRun          eventType, source, reason
openChest                 owner ("active"/"last"/id 或 ""), chestTitle, containerId, source
commitChest               chestId ("last"/id), fingerprint
updateChestCost           chestId, baseChestCostCoins, dungeonChestKeyCostCoins,
                           kismetFeatherCostCoins, wheelOfFateCostCoins, kuudraKeyCostCoins,
                           usedDungeonChestKey, usedKismetFeather, kismetRerolledChestOpened,
                           usedWheelOfFate, usedKuudraKey, source
updateChestContextFloor   chestId, floor, strength, source
updateChestContextMode    chestId, mode, strength, source
observeLoot               chestId, observationId, eventSequence, source, rawName, normalizedName,
                           itemId, identityStrength, quantity, containerId, slotIndex, slotOwner, dedupKey
```

`updateChestCost` 沒有 `baseChestCostKnown` 欄位；上述以外的 key 會被忽略並用 0 / false 的
fallback，不會讓 fixture 失敗，所以必須使用完整精確的欄位名。

`expected.json` 的 `clockStart` 只用來設時鐘（不是 assertion）。可斷言的鍵：

`activeFloor`、`activeMode`、`activeRun`、`completedRuns`、`abandonedRuns`、`orphanChests`、
`chests`、`committedChests`、`chestCostCoins`、`usedKismetFeather`、`usedWheelOfFate`、
`chestFloor`、`chestMode`、`invariants`、`loot`（`itemId`、`quantity`）。

`invariants` 的值是 `TrackerInvariant` enum name 字串；`loot` 只檢查有沒有任一 chest loot 符合
itemId + quantity；`chestCostCoins` / `used*` / `chestFloor` / `chestMode` 也是「存在任一符合」。

新追蹤行為若涉及時序、重複事件、證據衝突、歸屬、immutability，先想能不能用 replay fixture
重現，再寫單元測試。新增 fixture 時請盡量小、只放與該行為相關的 event，並用 `expected.json`
斷言真正重要的結果 + invariant。

## 其他入口 / 注意事項

- `benchmarkNameStyleMatcher`（Gradle `JavaExec` task，非 JUnit）→ 跑
  `dev.vy.drt.client.cosmetics.NameStyleMatcherBenchmark`，輸出 old/indexed median 與 allocation；
  用 `.\gradlew.bat :26.2:benchmarkNameStyleMatcher`。它在 test source set 裡，不是一般測試。
- 不要為了讓測試過而新增 mock framework 或將 client 類別靜態初始化搬進測試；
  把邏輯抽出 main/helper 才符合現有架構。
- 原本是 `AGENTS.md` 的完整說明；改行為時順手更新本 skill 的基準 / 已知不一致段落。
