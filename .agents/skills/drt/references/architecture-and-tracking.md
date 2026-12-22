# 目錄、進入點與追蹤引擎

## 目錄地圖

```
DRT/
├─ .github/workflows/nightly.yml     push master / dispatch（可指定 version）→ JDK 25 → build（26.2、26.3）
├─ .github/workflows/release.yml     GitHub Release（vYYYY.MM.DD[-N] 或 N.N.N）→ 下載 jar → Modrinth（有設定時）
├─ build.gradle.kts                  Fabric Loom build、JUnit、benchmark、buildAndCollect
├─ build.obf.gradle.kts             舊的 remap/obf build；沒有任何地方引用（見 build-and-versions）
├─ settings.gradle.kts               Stonecutter 三個版本、vcsVersion = 26.2
├─ stonecutter.gradle.kts            active "26.2" 與版本替換規則
├─ gradle.properties                 mod_version=2026.12.20、maven_group=dev.vy.drt、JVM 參數
├─ versions/<mc>/gradle.properties   MC / loader / Fabric API / ModMenu / java 設定
├─ src/main/java/dev/vy/drt/         與 Minecraft client 無關的核心（main source set）
│  ├─ DungeonRunTracker.java         ModInitializer：load config、啟動 PriceCache
│  ├─ api/                           遠端 stats 回應 DTO：DungeonPlayerStats、PlayerStatMath
│  ├─ config/                        設定、JSON 持久化、紀錄類別、backup、主題、dedupe（29 檔）
│  ├─ tracking/                      證據狀態機、解析器、diagnostics、clock（40 檔）
│  ├─ history/                       run/chest 關聯、投影、編號、Croesus/recovery（15 檔）
│  ├─ price/                         定價、ExpectedLootTables、手動 loot 建議（6 檔）
│  ├─ sync/                          純函式：StatsUploadPlanner、StatsSyncSchedule、StatsSyncResponse
│  └─ http/VyrivHttp.java            User-Agent / 403 ACCESS_RESTRICTED 提示
├─ src/client/java/dev/vy/drt/client/
│  ├─ DrtClient.java                 ClientModInitializer：事件註冊、tick、開畫面
│  ├─ DrtCommands.java               /drt Brigadier 指令樹（package-private，有測試）
│  ├─ DrtModMenuIntegration.java     ModMenu → DrtScreen(SETTINGS)
│  ├─ FancyMenuRenderContract.java   Fancy Menu 呈現契約
│  ├─ VyaddonsUpdateChecker.java     更新檢查
│  ├─ tracker/                       DungeonRunTrackerFeature（8,000+ 行）、NeuItemResolver、TabReader
│  ├─ screen/                        DrtScreen（4,000+ 行）與各種獨立編輯畫面、純 layout 類別（32 檔）
│  ├─ overlay/                       OverlayPreset、OverlayLayouts、CustomOverlayParser、OverlayStats 等
│  ├─ render/                        GuiShape/GuiGeometry/RoundedUiRenderer、DrtUiText
│  ├─ cosmetics/                     NameStyler、PlayerCustomizationRegistry、cape、remote content
│  ├─ sync/                          DrtStatsSync、DrtApi、DebugTransfer、DrtActivityPinger、sync.json 存取
│  │  └─ auth/                       DrtSessionAuth、DrtInstallKey、SessionAuthPolicy 等
│  └─ compat/                        SdlScreen、GLFW、SdlCompat（26.3 用）
├─ src/client/java/dev/vy/drt/mixin/ 20 個 mixin（package 是 dev.vy.drt.mixin，不是 ...client.mixin）
├─ src/main/resources/               只有 fabric.mod.json、drt.mixins.json、assets/drt/icon.png
├─ src/test/java/...                 對應 main/client 套件的 JUnit 測試
├─ src/test/resources/replay/<name>/ 35 個 replay fixture（events.jsonl、expected.json、manifest.json）
├─ assets/                           README 用的展示截圖
├─ AGENTS.md                         入口與紅線（指向這個 skill）
└─ .agents/skills/drt/               這個 skill（SKILL.md + references/）
```

`src/main` 與 `src/client` 由 Loom 的 `splitEnvironmentSourceSets()` 分開。
**`src/main` 不要 import client 套件或 `net.minecraft.client.*`**（實際上 src/main 連
`net.minecraft.*` 都沒有）；client 可以依賴 main。`src/test` 的 compile/runtime classpath
額外拿到 client output 與 client 依賴（見 `build.gradle.kts`）。

fabric.mod.json 的 entrypoints：main = `dev.vy.drt.DungeonRunTracker`、
client = `dev.vy.drt.client.DrtClient`、modmenu = `dev.vy.drt.client.DrtModMenuIntegration`；
`environment: client`。

## 進入點與執行流程

### main — `DungeonRunTracker`

`onInitialize()`：`DrtConfigManager.load()` → `PriceCache.start()` → log。主要初始化只有這些；
其他是 client 事件。

### client — `DrtClient.onInitializeClient()`

- 建立 `DungeonRunTrackerFeature`（靜態 accessor `DrtClient.getTracker()`）並 `applyConfig`。
- `DrtCosmetics.initialize()`、`VyaddonsUpdateChecker.initialize()`。
- 註冊 `ClientPlayConnectionEvents`：INIT / JOIN / DISCONNECT 給 `DrtSessionAuth`。
- 註冊 `ClientTickEvents.END_CLIENT_TICK`：`tracker.tick`、`DrtConfigManager.tickDeferredSaves()`、
  `DrtActivityPinger.tick`、`DrtStatsSync.tick`、icon cache 載入、首次 onboarding / DrtScreen / LOOT
  畫面排隊。
- `ClientCommandRegistrationCallback`：`DrtCommands.drt(...)`。
- 聊天事件：`ClientReceiveMessageEvents.GAME` → `handleGameMessage`；
  `ALLOW_CHAT` → `handleChatMessage`（不取消訊息）；系統封包由 mixin 的 `handleRawSystemMessage`
  捕獲。Hypixel 的玩家聊天可能和伺服器通知共用 system chat，因此 `handleMessage` 會先用
  `PlayerChatLine.isPlayerChat`（main/tracking 的 pure helper）略過玩家頻道、公開／私訊、
  NPC／Boss 對話，不把它們餵給通關或 loot parser。通關摘要（`Team Score: ...`、
  `Defeated ... in ...`、`EXTRA STATS`、樓層標題）必須保留為結構化訊息。
- HUD：26.1+ 用 `HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, ...)`；
  舊版 fallback 是 `HudRenderCallback`（目前只用 >=26.1 分支）。
- `ScreenEvents.AFTER_INIT` + mouse allow 事件：HUD / overlay 命中時攔截輸入。
- CLIENT_STOPPING：`DrtConfigManager.flushDeferredSaves()`。
- `VyrivHttp.restrictionNotifier(...)` 設為把 403 限制訊息送到玩家聊天列。

**畫面不是從 callback 直接開**：`DrtClient` 用 `openUnifiedScreenNextTick`、
`pendingUnifiedTab`、`pendingUsesTrackerLootFilters`、`openOnboardingNextTick` 等旗標，
在下一個 client tick 的 `client.gui.setScreen(...)` 開。新增由網路事件 / command 觸發的畫面時，
沿用這個 next-tick pattern，不要在封包或背景 thread 直接碰 screen。

### 主要 client tick / 資料流

```
封包 / 聊天 / tab / scoreboard / screen / container snapshot（MC 層）
        │  mixin、Fabric events、DungeonRunTrackerFeature.tick / handle*()
        ▼
DungeonRunTrackerFeature（8,000+ 行的整合層、所有 live state）
        │  建立事件、餵證據、解析 Hypixel 文字
        ▼
TrackingSession / RunSession / ChestSession / DiagnosticRecorder（純狀態機，無 MC import）
        │  完成時 commit
        ▼
DrtConfigManager.addRunCompletionRecord() / addRunRecord()
        │  單例 DrtConfig → JSON
        ▼
LootHistoryProjection / RunsDashboardData / OverviewDashboardData → DrtScreen（唯讀投影）
```

- `ClientPacketListenerRunDetectionMixin` 在 `handleSystemChat` HEAD 把 overlay=false 的
  system chat 直接送進 tracker（`DrtClient.getTracker().handleRawSystemMessage`）。
  Fabric 的 GAME / ALLOW_CHAT 事件是另一條入口；`DungeonRunTrackerFeature` 內部有訊息去重
  （`markMessageForProcessing`，約 2 秒 window）。
- `tick(client)` 會做 `updateDungeonContext`（讀 screen/tab/scoreboard）、treat container snapshot、
  更新 party、獎勵箱預覽/購買 capture、modifier scan 等；有些檢查以 10 ticks 為間隔。
- `DrtCommands` 的 tab shortcut 只設定 pending 狀態；指令實作詳見 `ui-and-mixins.md`。
- DrtScreen 需要更新資料時，讀 `DrtConfigManager.historyRevision()` / PriceCache revision 等
  快取失效鍵；history 改動後別忘了 bump revision（見 `data-and-network.md`）。

## 追蹤引擎：主要角色

| 類別 | 位置 | 職責 |
|---|---|---|
| `DungeonRunTrackerFeature` | client/tracker | 極大的 façade：吃 Minecraft 事件、解析 chat/GUI/scoreboard、管理 live run/chest/loot、畫 HUD 與 chest overlay、diagnostics 入口、`/drt debug` 實作。**大部分整合 bug 在這裡，但新邏輯應盡量抽到可測試的 helper。** |
| `TrackingSession` | main/tracking | 不依賴 Minecraft 的 session 狀態機：runs、chests、事件、診斷；`startRun`、`completeRun`、`openChest`、`observeLoot`、commit 等。 |
| `RunSession` / `ChestSession` | main/tracking | 單次 run / 寶箱的狀態與各欄位證據（`EvidenceValue<T>`）。 |
| `EvidenceValue<T>` | main/tracking | 有強度、來源、事件序號、歷史與衝突清單的值。 |
| `EvidenceStrength` / `DetectionSource` | main/tracking | 證據強度排序與來源分類。 |
| `TrackerInvariant` | main/tracking | 17 條不可違反的保證；violation 會被 `DiagnosticRecorder` 記錄並可能通知玩家。 |
| `DiagnosticRecorder` | main/tracking | 512 事件 ring buffer、decision、incident、human report、replay zip。 |
| `RewardChatBlock`、`KuudraTierDetector`、`ChestCostParser` 等 | main/tracking | 各種 Hypixel 文字/狀態解析。 |
| `RunOwnership` / `RunHistoryLinks` / `Croesus*` | main/history | 依證據把寶箱關到某次完成（或保留 unlinked/orphan）；Croesus 選取與恢復。 |
| `LootHistoryProjection`、`RunsDashboardData`、`OverviewDashboardData`、`FloorRunNumbering`、`RunScore` | main/history、client/screen | 顯示用投影與分析，不修改持久資料。 |

其他值得一提的 tracker helper：`NeuItemResolver`（NEU item id/icon 補齊，抓 GitHub repo）、
`TabReader`（readRawLines / readServerLines，後者刻意讀原始 server component，避免被
cosmetic 或 SkyHanni 改寫）、`TabReader.FactionReputation`。

## 證據規則

`EvidenceStrength` 由弱到強：

```
NONE(0) < FALLBACK_GUESS(1) < USER_SELECTION(2) < RECENT_CONTEXT(3) <
GUI_TITLE_INFERENCE(4) < CONFIRMED_TAB(5) < STRUCTURED_CHAT(6) <
CONFIRMED_COMPLETION(7) < CONFIRMED_SCOREBOARD(8) < CONFIRMED_GUI_COMPONENT(9) <
AUTHORITATIVE_INTERNAL_IDENTITY(10)
```

- 同一欄位收到第一個有效證據：接受。相同值：corroborate。**更強**：取代。
  **更弱**：拒絕並記錄 conflict（不可覆寫）。**同強度但不同值**：`CONFLICT`，
  run/chest 狀態可變為 `CONFLICTED`。不要把弱的資料 hard-code 成能蓋掉強證據。
- `PLAYER_INVENTORY` 來源的證據不能設定 run floor / mode / chest cost（`TrackerInvariant`
  會記錄）。位置、最近玩的樓層、物品欄只是低強度線索，不是 owner 證明。
- 容器標題只是弱證據：`RewardMenuTitles` 只接受已知的獎勵選單形狀（Catacombs run view、
  `Kuudra - <tier>`）；玩家 profile viewer（例如 `HateKuudra's Profile`）或任何含 `PROFILE`
  的標題永不進入 chest / loot / Croesus / fancy-menu 流程，也不能用標題推論 run context。
  不要再用裸 `title.contains("KUUDRA")` 判斷獎勵寶箱。
- 沒有 owner 的寶箱是 `ORPHANED`，不是「自動發明一次 run」。沒有證據就是未知；
  不要把未知當成 0、空字串或上一筆的值。
- 已 `COMPLETED` 的 run 與 `COMMITTED` 的 chest 不可再被證據改寫；
  重複完成的去重、fingerprint 規則是在保護這點。
- `TrackerInvariant` 完整名稱在 `src/main/java/dev/vy/drt/tracking/TrackerInvariant.java`；
  包含例如 `COMMITTED_RUN_IS_IMMUTABLE`、`ONE_RUN_COMPLETION_COUNTS_AT_MOST_ONCE`、
  `ORPHAN_CHEST_CANNOT_SILENTLY_INVENT_RUN`、`UNKNOWN_ITEM_CANNOT_USE_FIRST_SEARCH_RESULT`、
  `PHYSICAL_LOCATION_DOES_NOT_IMPLY_CHEST_OWNERSHIP` 等 17 條。改追蹤邏輯前先看
  有沒有既有 invariant / replay 在保護它。
- `EvidenceValue.update()` 會保留 `history` 與 `conflicts`；`RunSession`/`ChestSession` 的
  update 方法在 conflict 時改 state，並用 `DiagnosticRecorder` 記錄 decision。
- `PLAYER_INVENTORY` 違規是示範：`TrackingSession.updateActiveRunFloor` 明確拒絕該來源，
  記錄 invariant violation 後回 false。其他欄位也有各自 guard。

## Run / chest 的生命週期

- `RunState`：`CREATED`、`ACTIVE`、`COMPLETION_PENDING`、`COMPLETED`、`ABANDONED`、
  `CONFLICTED`。`RunSession` 建構後就是 `ACTIVE`；進入 `COMPLETED` 後不再接受改寫
  （`rejectCommittedMutation`）。
- `ChestState`：`DISCOVERED`、`PREVIEWED`、`OPENED`、`COLLECTING`、`RECONCILING`、
  `COMMITTED`、`ORPHANED`、`CONFLICTED`。實際轉移以 `ChestSession` 方法為準
  （`open`、`observeLoot`、`commit` 等；不是每個 enum 值都有獨立入口）。
- `RewardChestCapture`：獎勵 GUI 內容可能分多次 snapshot 才填滿。
  `RewardOpenRefusal`：Hypixel 拒絕開寶箱（例如少 key）時，不能把 preview 當 loot commit。
  `KismetChargeLedger`、`WheelOfFateEvidence` 處理 Kismet / Wheel of Fate 證據。
- `LootIdentityStrength`：`UNRESOLVED < STRICT_ALIAS < STRUCTURED_CHAT < EXACT_COMPONENT_ID`。
  未知 item **不能**拿第一個搜尋結果硬猜。`EnchantedBookIdentity` 有精確附魔書身份。
- Run 完成時間來源：`DungeonRunCompletionRecord.runTimeEvidenceRank()` 偏好
  multiline summary > single-line summary > manual > measured；`plausibleRunTime()` 只接受
  20 秒～3 小時；`effectiveRunTimeSource()` 會排除不合理的值。
- 手動編輯與自動完成分流：`updateRunRecord`（自動更新，保留 manual 標記）vs
  `editRunRecordManually`（玩家改動，會把 chest 和 linked completion 都標 manual）。
- `RewardChatBlock` 只讀縮排在 `CHEST REWARDS` header 後、沒有中斷的 line；
  不要把普通聊天當 loot。`KuudraTierDetector` 不把建謎期 Fresh Tools 的 T1/T2/T3 當難度。
- **Croesus／獎勵箱歸屬**：點下一個 Croesus run 時可以立即更新 `rewardRunOwner`，但不可先改
  `pendingChestOwner`；上一箱的獎勵 chat 可能還在收集，必須讓 `bindSelectedCroesusRun` 先用
  舊 pending owner flush 完，才能把 pending owner 換成新 run，否則獎勵會被記到下一場。
  `LootHistoryProjection` 對已 realised 的胸種不再加入同標題 offer（即使 preview loot 不同），
  避免同名 tabs 重複顯示 `Gold #151` 與 `Gold`。
- **Dungeon Hub 覆寫進場 grace**：`DUNGEON_SIGNAL_GRACE_MS` 是 15 秒，不能讓它蓋過已確認的
  Dungeon Hub；`DungeonPresence.insideDungeon(...)` 在 `inDungeonHub` 為 true 且沒有明確
  dungeon scoreboard／tab 訊號時回 false，feature 同時把殘留的 `dungeonSignalUntilMillis`
  清零，避免 hub 內查看 Croesus 歷史被當成 active dungeon context。

## 提交與去重

- **run 完成**：`DrtConfigManager.addRunCompletionRecord(record)`。
  會 normalize、補 `completionFingerprint` / `completionId`、在欄位為空時補目前帳號
  `playerUuid`、附加 pending chest offers，並以 `completionFingerprint` 或 `runSessionId` 去重；
  指紋相同或等價 → 保留既有；衝突 → 保留既有並回 `CONFLICT`。
- **寶箱紀錄**：`DrtConfigManager.addRunRecord(record)`。拒絕沒有 loot 的 record；
  有 `LINK_LIVE` / `LINK_CROESUS_UNIQUE` / `LINK_RECOVERED` 時要求 `linkedRunId` 指向的
  completion 存在（且不是 debugImported）；補 `commitFingerprint`、`recordId`、
  `runSessionId`、`chestSessionId`；交給 `RunRecordDeduplicator` 判斷
  KEEP / REPLACE / ADD / CONFLICT。
- `RunHistoryLinks.resolve(...)` 是**唯讀**的「這個 chest 屬於哪次完成」解析（live、Croesus、
  recovered、legacy exact）。不要把顯示層解析出的 link 寫回既有紀錄；
  `FloorRunNumbering` 也只是顯示投影，不會改 stored ids。
- `RunOwnership` 決定一眼 Croesus / 已開寶箱的 owner；`CroesusRunSelection` 只在足夠證據下
  配對，否則回 AMBIGUOUS / NO_MATCH / INSUFFICIENT_EVIDENCE，不 fallback 到最新完成。
- `RunRecordDeduplicator` 以 commitFingerprint、chestSessionId、同 run 同 loot 形狀、
  legacy shape 判斷重複；不同 linked run 且不同 stable id 可視為不同 chest。
- `RunCompletionHistory.normalize` 在 load 時重建 completion 指紋 / completionId、合併
  重複 completion（會併補 scored/party/offers 等）與檢查 score/time 等欄位；改欄位時要注意。
- 指紋與去重欄位（`completionFingerprint`、`commitFingerprint`、`recordId`、
  `completionId`、`runSessionId`、`chestSessionId`）是資料 identity；不要拿顯示用
  `runNumber` / `chestNumber`（可因 renumber 重排）當 stored identity。

## 診斷與 bug report

- `TrackingSession` 內建 `DiagnosticRecorder`；schema 常數：
  `REPORT_SCHEMA = drt-tracker-report-v1`、`REPLAY_SCHEMA = drt-replay-v1`。
- `DiagnosticRecorder` 記錄 `DetectionEvent`（ring buffer 512）、decision、invariant incident、
  human report；`saveReplayBundle` 可以存 replay zip。
- `DungeonRunTrackerFeature` 的 `/drt debug ...` 指令把資料放到 Fabric config 目錄的
  `drt/replays/`（例如 `drt-report-<id>.zip`）。
- 改 tracking 行為時，除了單元測試，新增或修改 replay fixture 通常是驗證時序 / conflict
  最有效的方法（見 `testing-and-replay.md`）。

## 快速導航：從問題找檔案

| 你要改的東西 | 先看 |
|---|---|
| 獎勵寶箱 preview / open / cost | `DungeonRunTrackerFeature` 的 `captureRewardChestCosts`、`currentOverlayChestData`、`handleLootMessage`、`ChestSession`、`ChestCostParser` |
| 通關偵測、加入新 chat 格式 | `DungeonRunTrackerFeature.handleMessage` / `handleCompletionLine` / `updateDungeonContext`；`TrackingSession` |
| 寶箱 owner / Croesus 配對 | `RunOwnership`、`RunHistoryLinks`、`CroesusRunSelection`、`CroesusPartyRecovery` |
| 哪些紀錄可以上傳 | `StatsUploadPlanner`、`DrtStatsSync`、`DrtSyncState` |
| 歷史顯示 / 編號 / 搜尋 | `LootHistoryProjection`、`FloorRunNumbering`、`RunsDashboardData`、`OverviewDashboardData`、`LootHistorySearchIndex` |
| 價格 / 成本利潤 | `DungeonProfitPricing`、`PriceCache`、`LootFloorGuards`、`ExpectedLootTables` |
| 設定欄位 / 存檔 | `DrtConfig`、`DrtConfigManager`、`DrtSettingsValidation`、`AtomicJsonFileStore`、`HistoryBackups` |
