# 資料模型、持久化、網路與隱私

## 紀錄種類（命名容易混淆）

| 類別 | 意義 | 關鍵欄位 |
|---|---|---|
| `DungeonRunCompletionRecord` | **一次通關**（run completion） | `completionId`、`runSessionId`、`completionFingerprint`、`completedAtEpochMillis`、`floor`、`grade`、`score`、`runTimeMs`、`runTimeSource/Evidence`、`chestOffers`、`partyMembers`、`playerUuid`、`manual`、`debugImported` |
| `DungeonRunRecord` | **一個已開獎勵寶箱 / loot 紀錄**，不是通關紀錄 | `recordId`、`runSessionId`、`chestSessionId`、`commitFingerprint`、`runLinkSource`、`linkedRunId`、`floor`、`chestTitle`、`runNumber`、`chestNumber`、成本欄位、`chestValueCoins`、`chestProfitCoins`、`lootEntries`、`manual`、`debugImported` |
| `DungeonChestOffer` | 購買前「看到」的寶箱報價與內容 | `pendingChestOffers`（key 是 run session id）或 completion 的 `chestOffers` |
| `DungeonLootEntry` | 單一掉落物 | `rawName`、`itemId`、`quantity` |
| `ChestCostBreakdown` | 寶箱成本拆項 | `baseChestCostCoins`、key / kismet / wheel / kuudra key 成本、`used*` flags、`kismetRerolledChestOpened`、`baseChestCostKnown` |
| `DungeonPartyMember` | 隊伍成員 | 名字 / uuid / class / level 等；`PartyMemberReconciler` 負責合併 |
| 兩個 record 的 `manual` | 玩家建立或編輯過的標記 | `ManualRecords` / `ManualRecord`；一旦標記不得清除 |
| `debugImported` | 從 debug / troubleshooting 匯入 | **永遠不可上傳**，即使日後編輯或 claim 舊紀錄 |

要記得的語意細節：

- **`DungeonRunRecord` ≠ run completion**；命名如此但它是 chest/loot record。`runNumber` 是顯示編號，非 identity。
- `chestCostKnown`、`financialsKnown` 是 nullable，但 `null` **不等於未知**：
  `financialsKnown == null`（一般紀錄）視為 known，只有明確的 `false` 才代表價格未知／不完整；
  `chestCostKnown == null` 是 legacy，交由 `hasKnownFinancials()` 判定。未知不要當 0；
  判斷請用 `DungeonRunRecord.hasKnownFinancials()` / `hasKnownChestCost()` / `hasKnownProfit()` /
  `hasIncompleteKnownValue()`。
- `DungeonRunRecord.LINK_LIVE`、`LINK_CROESUS_UNIQUE`、`LINK_RECOVERED`、`LINK_NONE` 是
  `runLinkSource` 常數；`DungeonRunCompletionRecord.RUN_TIME_OFFICIAL` / `MEASURED` / `MANUAL`
  是時間來源。
- `completion.isManual()` 比 `manual != null` 更寬（涵蓋 legacy MANUAL time source / manual fingerprint）。
- `DungeonRunCompletionRecord.plausibleRunTime`：20 秒～3 小時；
  `scoreRecorded` nullable 是為了區分「真的 0 分」與 legacy 未知。
- `DungeonLootEntry` 的 copy 是 deep copy；價格是 coin 整數（long）為主。
- **`DungeonRunCompletionRecord.chestOffers` / `partyMembers`** 是 completion 的一部分；
  `pendingChestOffers` 在 config root，key 是 runSessionId。

## 重要路徑（相對於 Fabric 的 config 目錄，通常是 `.minecraft/config`）

| 路徑 | 內容 |
|---|---|
| `drt/drt.json` | 主設定 + 歷史（`DrtConfig`）；pretty JSON |
| `drt/drt.json.bak` | 最近一次成功寫入前的備份（`AtomicJsonFileStore`） |
| `drt/drt.json.tmp` | 寫入中的 temp（原子換檔） |
| `drt/drt.json.malformed-<instant>` | 主檔壞掉且被保留時 |
| `drt/backups/drt-rolling-*.json` | 每 6 小時最多一份、保留 8 份 |
| `drt/backups/drt-before-clear-*.json` | 清空/清除前快照、保留 10 份（備份失敗會拒絕清除） |
| `drt/themes/*.json`、`*.theme`、`<name>/theme.json` | 使用者主題；`ThemeDiscovery` 掃描 |
| `drt/sync.json` | 上傳 token / 已上傳 revision / 設定；**不可以混進 `drt.json` 或 export** |
| `drt/auth-v2.key` | 安裝金鑰（session auth 用） |
| `drt/replays/` | 診斷 replay / report zip |
| `vyriv-cosmetic-renderer.txt` | `CosmeticRenderer` 的本地狀態檔 |
| `drt.json`（舊） | legacy：只有在 `drt/drt.json` 不存在時才 `Files.copy` 遷移 |

`AtomicJsonFileStore.writeCrashSafe`：寫 temp、parse 驗證、備份舊主檔（或 `.malformed-*`）、
atomic move 取代。`HistoryBackups` 的 rolling / before-clear 備份獨立管理，prefix 不同互不覆蓋。
`DrtConfigPaths.migrateLegacyConfig` 只在 target 不存在時複製舊檔。

## `DrtConfig` 與 `DrtConfigManager`

- `DrtConfig` 是 public-field、Gson-friendly POJO：`enabled`、`trackingEnabled`、
  `croesusOverlayEnabled`、`fancyMenuEnabled`、`essenceCountsTowardProfit`、HUD 欄位
  （`hudX/Y/Scale/VisibilityMode/hudOverlayPreset/customOverlayLayout`）、
  `runHistory`、`runCompletions`、`pendingChestOffers`、`floorRunCounts`、`floorRunTimeMs`、
  Kuudra 設定（faction/reputation/keyshop/pet/crimson bonus/salvage/cool forged/bazaar price mode）、
  `statsSyncEnabled` / `statsSyncSinceEpochMillis`、`selectedTheme` 等。
  **欄位名就是 JSON schema**；不要隨意改名、移除或改單位。
- `DrtConfigManager` 是 synchronized singleton gateway。`getConfig()` 回傳可變 live config；
  大部分變更請走它的 update/add methods 或 `save()`，不要把集合拿去 async thread 改。
  `getRunHistory()`、`getRunCompletions()` 回傳 copy；`getRunCompletion(runSessionId)` 亦同。
- 儲存：
  - `save()` → 立即（同步）寫入、更新 generation（`++generation`）；
  - `tickDeferredSaves()`（`DrtClient` 每 tick 呼叫）→ 對 pending 變更做 `config.snapshot()`，
    交給單一 background writer，約 750ms 最多一次；`CLIENT_STOPPING` 時
    `flushDeferredSaves()`；
  - `AtomicJsonFileStore.writeCrashSafe` 做 temp → 驗證 JSON → backup → atomic move；
  - 大部分歷史/設定 API 自己會 `save()`；只改 `generation` 的路徑（例如
    `recordObservedChestOffer`）要靠 tickDeferredSaves / flush 才落盤，別忘了確認。
- `historyRevision()` 是 UI 快取失效用；history 相關操作（add/update/clear/import）應遞增，
  否則畫面可能顯示舊投影。**已知缺口（2026-12-19）**：`addRunCompletionRecord()` 的
  `ADD_INCOMING` 分支漏了遞增，可能讓已開啟的 Overview / Runs dashboard 沿用舊快照；
  修改該路徑時應補上並加測試。`renumberHistory()` 只重算顯示編號，不改 stored ids。
- `DrtConfigManager` 的重要 API 包括：
  `addRunCompletionRecord`、`addRunRecord`、`updateRunRecord`、`editRunRecordManually`、
  `removeRunRecord`、`clearAllData`、`clearFloorData`、`updateRunCompletionParty`、
  `resolvePartyIdentity`、`updateRunCompletionDuration`、`updateKuudraReputation`、
  `updateOverlaySettings`、`updateSelectedFloor`、`debugExport/debugImport`、…
- Load 的 migration / normalize 在 `normalizeLoadedConfig` 及 helper：
  `normalizeToggleFlags`、`normalizeRunHistory`、`RunCompletionHistory.normalize`、
  `recoverPersistedRunOwnership`、`ManualRecords.markLegacy`、
  `restoreFloorRunCountsFromCompletions`、`migrateOverlayPreset`、
  `normalizeCustomOverlayLayout` 等。壞掉的主檔保留成 `.malformed-*` 並嘗試從 `.bak` 恢復。
- **Gson 缺欄位**：舊 JSON 沒有的新欄位不能假設會拿到 field initializer（尤其預設要 ON 的
  boolean）。`trackingEnabled` 等在 `normalizeToggleFlags` 有明確「缺 key → 給預設」遷移；
  新增欄位照這模式並加舊 JSON 測試。
- `DrtConfig.snapshot()` 會 deep-copy 所有可變集合/物件給 background writer。**新增任何
  mutable 欄位一定要同步更新 `snapshot()`**；若進到 record，也要更新 record 的
  `copy()` / `normalize()`。
- `DrtSettingsValidation.normalize` 會把 `kuudraFaction`、pet rarity/level、cool forged、
  crimson essence bonus、essence 單價、bazaarPriceMode、hudVisibilityMode、selectedTheme …
  夾到合法範圍；新增可調欄位要 here 加 normalization。
- 手動編輯會呼叫 `ManualRecords.mark` / `ManualRecord.merge`；不要清除 manual 標記。
  `updateRunRecord` 自動更新時會合併保留既有 `manual`；`runLinkSource/linkedRunId` 只在
  replacement 的 `runLinkSource == null` 時沿用，replacement 帶非 null `runLinkSource`
  時以 replacement 為準。`editRunRecordManually` 會把 linked completion 也標成 edited。
- `DrtConfigManager.clearAllData` / `clearFloorData` 在清除前會寫 before-clear backup；
  備份寫失敗時 clear 會被取消（尤其是 floor clear）。不要繞過這個保護。

## 新增或修改一個設定欄位（checklist）

1. 在 `DrtConfig` 加欄位，選一個對舊檔合理的預設，想清楚 missing key 的語意。
2. 需要時在 load-time normalize / migration 補值（並 bump `migrated` 讓它存回）。
3. 若是使用者可調，接上 Settings/Overlay UI，並在 `DrtSettingsValidation.normalize()` 夾範圍。
4. 更新 `snapshot()`（若是 mutable）；更新相關 record 的 copy；確認不要存到 `sync.json`。
5. 決定是否可攜：`DebugHistory.SETTINGS` 是 allowlist；沒加就不會進 `/drt export`。
   `DebugHistory` 的 shape 驗證（`checkShape`）很嚴格，新增欄位可能也要調整與其測試。
6. 若欄位影響上傳內容，更新 `StatsUploadPlanner`（它手動組 JSON，不是 Gson 整個 record）。
7. 加測試：舊 JSON 缺欄位、snapshot isolation、validation/round-trip。
8. 若欄位改變 completion / chest 的去重形狀，重新檢查 `RunRecordDeduplicator` /
   `RunCompletionHistory` / `RunHistoryLinks` / upload revision。

## 匯出 / 匯入

- `/drt export` → `DebugTransfer.startExport` → POST Vyriv `/v1/drt/exports` 換一次性 code；
  code 格式是 `DRT-` + 22 個英數 / `_` / `-` 字元。
- `/drt import <code> combine|override` → 使用者要在 60 秒內確認
  （`ImportConfirmation` / `ImportChat`），再向 `/v1/drt/exports/redeem` 換 payload。
- `DebugHistory` 是 `version: 1` 的 portable shape，只含 allowlist settings 與
  `runHistory`、`runCompletions`、`pendingChestOffers`、`floorRunCounts`、`floorRunTimeMs`、
  `legacyRunsCompleted`；上限 16 MiB。匯入紀錄會標 `debugImported`。
- `combine` = 合併；`override` = 換掉本機歷史，靠 `debugRetainedIds` 表示不要動伺服器上既有上傳。
- `DebugTransfer` 的指令 interception 透過 `ClientDebugImportMixin` /
  `ClientDebugImportSuggestionsMixin` 在本機執行；不能讓 `/drt import` 被送到伺服器。
- `DebugHistory` 也支援 `"source":"uploads"`（ fetched uploads 的 shape），與 local export
  不同（local 才有 settings）；改 shape 要同步 tests / server 相容性。

## 網路與外部服務

`DrtApi.BASE_URL` 的預設是 `https://api.vyriv.dev`，可用 `-Ddrt.api.url=http://localhost:3000`
覆寫；**只影響明確從 `DrtApi.BASE_URL` 組出的端點**：stats `register/sync/me`、presence、
exports/imports、dungeon player stats。`PriceCache`（`/v1/prices`）、`CosmeticsContentManager`
（`/v1/cosmetics`）、`VyaddonsUpdateChecker`（`/v1/updates`）與 `DrtSessionAuth`
（`/v1/drt/auth/*`）各自硬編碼 `https://api.vyriv.dev`，不受這個 property 影響；不要把
`-Ddrt.api.url` 當成所有服務都能指向 localhost 的總開關。`PriceCache` 另外硬編碼
`https://api.hypixel.net/v2/skyblock/bazaar` 取得 Order 模式真正的訂單簿頂端。

| 服務 | 端點 / 時機 | 備註 |
|---|---|---|
| 價格 | `GET https://api.vyriv.dev/v1/prices` + `GET https://api.hypixel.net/v2/skyblock/bazaar`，啟動時一次、之後每 10 分鐘 | `PriceCache` daemon thread；Coflnet `https://sky.coflnet.com/item/<tag>` 備援 |
| 統計上傳 | `/v1/drt/stats/register`、`/v1/drt/stats/sync`、`/v1/drt/stats/me` | 預設 **開啟**（`statsSyncEnabled` + `statsSyncSinceEpochMillis` boundary） |
| Session auth | `/v1/drt/auth/challenge`、`/exchange`、`/refresh` | 用 Mojang authlib joinServer proof；Minecraft access token 只給 Mojang，不送 Vyriv |
| Activity presence | POST `/v1/drt/presence` | `DrtActivityPinger`：送帳號 UUID、mod/MC 版本；預設啟動時與每 10 分鐘（server 回應可調 5–60 分）；**無法被使用者關閉，獨立於統計分享** |
| 匯出 / 匯入 | `/v1/drt/exports`、`/v1/drt/exports/redeem` | 一次性 code |
| 外觀 / 更新 | `GET https://api.vyriv.dev/v1/cosmetics`、`GET /v1/updates` | cosmetics 遠端資料、更新檢查 |
| NEU items | `raw.githubusercontent.com/NotEnoughUpdates/NotEnoughUpdates-REPO/...` | `NeuItemResolver` 補 item icon / id；另有一個 skull-era commit pin |

**上傳政策（不可無意破壞）**

- 只上傳 **DRT 自己錄到、屬於目前帳號**的紀錄；手動建立/編輯的紀錄（`manual`）永不上傳；
  曾上傳過而後來被編輯/刪除的，會送 `retract`。`debugImported` 也永不上傳。
- 早於 `statsSyncSinceEpochMillis` 的舊資料預設只留本機；除非玩家明確啟用歷史匯入
  （`historicalImportEnabled`），否則 `StatsUploadPlanner` 不選它們。
  沒有帳號戳記的舊紀錄要有該帳號的 claim（`unstampedOwner`）才會上傳。
- `DrtStatsSync` 的狀態與 tokens / uploaded revisions / rejected 存在 `drt/sync.json`；
  不要放進 `drt.json`、export 或 log。
- `StatsUploadPlanner`：上傳 revision 是「尚未加入 `historical` 與 `rev`」的 upload payload
  JSON 經 SHA-256 後取前 8 bytes（16 個 hex 字元）；這兩個欄位自身的變動不算進 hash，
  其餘欄位改動會改變 revision，導致重送。`revision()` 與 `retractions()` 有測試。
- Session auth 的 JWT / install key（`drt/auth-v2.key`）不要列印；`DrtSessionAuth` 有 401
  處理、refresh、Mojang cooldown 等 policy class（`SessionAuthPolicy`、`SessionAuthConnectionGate`）。
- `VyrivHttp` 對 403 `ACCESS_RESTRICTED` 每分鐘最多一次提示；`DebugTransfer` 的 HTTP 錯誤
  轉成玩家看的文字。
- **測試絕不能真的打這些 API**：不要在 unit test 啟動 `DrtApi` / `DrtStatsSync` /
  `DrtActivityPinger` / `CosmeticRenderer` 等 client 類別；純 `StatsUploadPlanner`、
  `StatsSyncSchedule`、`StatsSyncResponse` 才是被測對象。
- 網路結果通常在 background executor 完成，回 client thread 要 `client.execute(...)`
  （例如 `DrtStatsSync` 的 sync 完成後回 UI 的寫法可參考）；不要直接從 worker 碰 UI / screen。

**Vyriv bazaar 報價的方向**：`is` / `ib` 是 Hypixel `quick_status` 的加權瞬賣／瞬買均價，
對應 DRT 的 `instantSell` / `instantBuy`。Vyriv 的 `ts` / `tb` 則是訂單簿另一端（最低收購單／
最高賣單），**不是 top of book**；Order 模式若拿它們當 sell offer／buy order，會把 loot 估值
拉到極低、把材料成本推到極高（例如 Recombobulator 的 `ts` 可能是 3.9m）。

`PriceCache` 不讀 `ts` / `tb`。Order 模式的 `sellOffer` 從 Hypixel `buy_summary` 選最低
`pricePerUnit`（best ask），`buyOrder` 從 `sell_summary` 選最高 `pricePerUnit`（best bid）——
Hypixel 這兩個欄位的命名方向是反直覺的。Hypixel 請求失敗或該品項缺某一側報價時，欄位留
`null`，Order 模式退回 instant 報價；不要為了備援把 `ts` / `tb` 接回去。

## 相關 helper

- `ExpectedLootTables`：各樓層預期掉落；`LootFloorGuards`：防止 loot 與樓層/寶箱不符。
- `DungeonProfitPricing`：`summarizeLootValue` 回傳 known/unpriced counts，不把未知價格當 0；
  `essenceCountsTowardProfit`、wither/undead essence 單價、Kuudra salvage、bazaar mode 等都在這。
- `PriceCache.revision()`：價格快照換版時遞增；UI 快取用它而不是輪詢。
- `ManualLootSuggestions`：手動輸入畫面的 loot 建議 / 搜尋（有測試）。
- `DrtDungeonStatsClient`：api 玩家 stats 查詢（Runs 分頁看隊友/最近 run）；read-only DTO
  `DungeonPlayerStats`，raw SkyBlock profile 不進 UI。
