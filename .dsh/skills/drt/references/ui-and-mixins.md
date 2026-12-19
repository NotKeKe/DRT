# UI、HUD、主題、Cosmetics 與 Mixins

## 指令（`DrtCommands`）

`DrtClient` 註冊 client-side Brigadier `/drt` 樹；`DrtCommands` 是 package-private，靠
`Handler<S>` 把 open/export/import/debug actions 委派出去（有單元測試 `DrtCommandsTest`）。

| 指令 | 作用 |
|---|---|
| `/drt` | 開 DRT 視窗 Overview |
| `/drt runs`、`/drt loot`、`/drt overlay`、`/drt config`、`/drt settings` | 開對應分頁 |
| `/drt export` | 呼叫 `DebugTransfer.startExport()`，把一次性 code 複製到剪貼簿 |
| `/drt import <code> combine|override` | 需 60 秒內確認；實際 import 透過 `DebugTransfer` |
| `/drt debug copyreport <reportId>` | 複製診斷報告 |
| `/drt debug savereplay <reportId>` | 存 diagnostic replay |
| `/drt debug exportbug <reportId>` | 匯出 bug report |
| `/drt debug openfolder <reportId>`、`copyzip <reportId>` | 開資料夾 / 複製 replay zip |
| `/drt debug reprice [chestNumber]` | 重新定價歷史寶箱 |
| `/drt debug renumber` | 重算顯示用樓層編號（不改 stored ids） |

- `/drt import` 與 `/drt confirm-import` 必須本機處理；`ClientDebugImportMixin`
  攔截 `ClientPacketListener.sendCommand` / `sendUnattendedCommand`，`DrtClient.executeLocalImport`
  透過 active dispatcher 執行，不要讓 command 送給伺服器。`DrtClient.LOCAL_IMPORT` regex 雖仍
  匹配 legacy 的 `/drt debug import`，但命令樹已沒有這個路由，呼叫只會失敗。
- 指令本身只設定 `DrtClient` 的 next-tick pending flags；不要在 command callback 直接開 screen。

## 畫面一覽

| 類別 | 角色 |
|---|---|
| `DrtScreen` | 統一主視窗。`DrtNavTab`：`OVERVIEW`、`LOOT`、`RUNS`、`OVERLAY`、`SETTINGS`。**4,000+ 行、自製的自繪 UI**：`extractRenderState` 每次重畫清空並重建 `clickTargets` / `hoverTargets`；`mouseClicked` 從最後一個 target 往前命中並執行 `Runnable`。不是 vanilla widget 樹。 |
| `DungeonLootScreen` | 舊的 LOOT constructor 相容層（`extends DrtScreen`）；也提供 `lootChestIcon/lootItemIcon/lootChestColor/lootItemColor` 等 `ManualRunEntryScreen` 用的 static helper。 |
| `DrtOnboardingScreen` | 首次啟動設定；`!onboardingComplete` 且無其他畫面時，`DrtClient` 自動在下一個 tick 開。可開 `DrtOverlayEditorScreen`。 |
| `DrtOverlayEditorScreen` | 由 onboarding 開啟的 HUD 版面設定畫面：預覽 preset 並可套用，可進自訂文字編輯器或 HUD 位置畫面。主視窗 Overlay 分頁另有自己的 preset/自訂 layout 流程。 |
| `DrtCustomOverlayEditorScreen` | 自訂 HUD 模板文字編輯器（placeholder / colour / gradient 參考、游標、選取、貼上）。 |
| `DungeonTrackerPositionScreen` | HUD 拖曳定位／滾輪縮放。 |
| `DrtThemeEditorScreen` | 主題編輯：內嵌 `DrtScreen` 唯讀預覽、自己處理所有輸入；`ThemePreview` 隔離不影響真實資料。 |
| `ManualRunEntryScreen` | 手動新增／編輯 run 與寶箱紀錄；走 `recordManualRun` / `editRunRecordManually` 等手動路徑並標 `manual`。 |
| `DrtLegacyRecordsScreen` | 問玩家「沒有帳號戳記的舊紀錄屬於哪個帳號」；關掉之後再問；不回答就只留本機。 |

UI 的純計算已拆出方便測試：`MainWindowLayout`、`SettingsLayout`、`RunsPanelLayout`、
`OverlayToolbarLayout`、`ThemeEditorLayout`、`CustomLayoutEditorLayout`、
`OverviewDashboardData`、`RunsDashboardData`、`LootHistoryProjection`、`LootHistorySearchIndex`、
`LootHistoryPresentation`、`LootItemPresentation`、`LootSearchPolicy`、`RunTimeColorScale`、
`ThemeColorPickerModel` 等。**新邏輯優先放這類 helper 加測試**，不要把更多邏輯塞進
DrtScreen / DungeonRunTrackerFeature。

### DrtScreen 的輸入 / 繪製模式

- 每 frame 在 `extractRenderState` 重建 targets（`clickTargets.add(new ClickTarget(...))`、
  `hoverTargets.add(new HoverTarget(...))`），action 是 lambda；`mouseClicked` 由清單尾端
  往前找第一個命中。動態新增按鈕要確保 target 與實際繪製位置一致。
- 有 dropdown / context menu / scrollbar drag 等區域會優先攔截；改這些 behavior 要看
  `DrtScreen` 的 `mouseClicked` / `mouseScrolled` 順序與狀態欄位（`LootContextMenuState`、
  `SettingsDropdown`、`ScrollbarDrag` 等）。
- 開場動畫與座標轉換（`openingScale`、`logicalMouseX/Y`）在 DrtScreen 內；screens 會用
  logical 座標。theme preview 時 `DrtScreen` 只負責 render，不接事件（`DrtThemeEditorScreen` 控制）。
- 風格：純色 constants 很多，但新增可主題化的角色請用 `DrtTheme.color(role, fallback)`。

### Loot 摘要列

- Loot 分頁的 `drawHeader` 面板高 `HEADER_H = HEADER_ROW_H * 2`（上下各 30）。上排四欄
  `Total Cost`、`Total Value`、`Total Profit`、`ROI` 由 `filterSelection()` 加總 visible
  realised records；下排三欄 `Profit/run`、`Profit/hr`、`Avg Run Time` 由
  `LootProfitRate.summarize(tabRunEntries)` 計算。
- `LootProfitRate` 以 linked `DungeonRunCompletionRecord` identity 分組；同一 run 的多個
  purchased chests 利潤相加、run 只計一次，offer-only 不計。`Profit/run` 用全部 realised
  runs（含 untimed／unlinked）的已知利潤除以 run 數；任一 realised chest 利潤不完整顯示
  `Incomplete`。`Profit/hr` 只用有 `RunHistoryLinks.runTime` 的 linked timed runs 的利潤與
  時間，partial timing 用橘色並在 tooltip 註明 `timed/total`。`Avg Run Time` 為 timed runs
  的總時間除以 timed run 數，partial timing 同為橘色，無可用時間顯示 `N/A`。
- 上排 hover target 寬度以 `topColW = w / 4` 計算（ROI 覆蓋右側餘寬），下排以
  `bottomColW = w / 3`（第三欄覆蓋餘寬），兩排各自高 `HEADER_ROW_H`；改欄位時要同步
  hover target 與分隔線。

## HUD overlay

- `DungeonRunTrackerFeature.extractRenderState(...)` 是 HUD 文字/提示的繪製入口（由 `DrtClient`
  註冊）；fancy reward panel（`fancyMenuEnabled`）與 Croesus overlay 在
  `extractChestOverlayRenderState(...)`，Croesus slot borders 在
  `extractCroesusSlotHighlights(...)`（由 mixin 於 `extractContents` 期間呼叫）。
  不要把這些都找進 `extractRenderState`。
- `OverlayStats` 是所有 preset 與自訂 layout 共用的資料模型；`OverlayPreset`：
  `LEGACY`、`MODERN`、`SESSION`、`DETAILED`、`CLASSIC`、`CUSTOM`。
- HUD 欄位在 config：`hudX`、`hudY`、`hudScale` (0.5–2.0)、`hudVisibilityMode`
  (`DEFAULT` / `GLOBAL` / `DHUB`)、`hudOverlayPreset`、`customOverlayLayout`。
  **preset 與 custom text 分開**：選 preset 不改 `customOverlayLayout`；編輯文字只在明確要求
  啟用 Custom 時才切 preset（`OverlaySettings`）。
- `CustomOverlayParser` 支援 `{placeholders}`：
  `floor`、`title`、`runs.total`、`runs.session`、`runs.avg`、`runs.hour`、`runs.s`、`runs.splus`、
  `profit.total`、`profit.session`、`profit.run`、`profit.hour`、`time.session`、`time.total`；
  顏色 `<#RRGGBB>...</#>`、漸層 `<gradient:#RRGGBB:#RRGGBB>...</gradient>`。
  新 placeholder 要同時更新 parser allowlist、編輯器變數清單與測試。
- 相關檔案：`OverlayLayout` / `OverlayLine` / `OverlaySegment` / `OverlayLayouts` /
  `OverlayColumnRows` / `OverlayFormat` / `OverlayPreset` / `OverlayPageState` /
  `OverlayToolbarLayout` / `CustomOverlayParser`。
- HUD 可拖曳、點擊切換模式、滾輪縮放。`HudRenderPolicy` 決定目前 screen 的繪製位置：
  聊天框（`ChatScreen`）開啟時整個 HUD 隱藏；玩家背包（`InventoryScreen`）開啟時不畫在
  一般 HUD layer，而是在該 screen 的 `ScreenEvents.afterExtract` 先 `nextStratum()` 再
  呼叫 `extractRenderState`，因此 HUD 會壓在背包的暗色背景與容器內容之上。只有玩家背包
  會消費 HUD 的滑鼠點擊與拖曳，也只有它會顯示 Reset / Hide UI 列；
  其他畫面維持原本 HUD layer 並保留自己的滑鼠事件。
  `DungeonTrackerPositionScreen` 是 onboarding / overlay editor 進入的拖曳畫面，
  `DrtScreen` Overlay 分頁也可開。

## 主題

- 內建 `Default`；其餘從 `config/drt/themes` 探索（`.json` / `.theme` / 資料夾的 `theme.json`）。
- 畫顏色用 `DrtTheme.color(role, fallback)`；角色在 `ThemeProperties.SUPPORTED`（allowlist）。
  編輯器預覽用 `ThemePreview` / `ThemePreviewDraw`（只記錄/繪製，不應碰持久資料）。
- `DrtTheme.parse` 會先濾掉 JSON 註解樣式的 `#` 行，解析顏色；`profit.positive` 與
  `profit.negative` 對比不足或 alpha 太低時會被移除，維持可讀性。
- `ThemeDiscovery` 掃描 immediate children；大小寫同名衝突先以 case-insensitive、再以 case-sensitive
  的自然順序挑穩定的顯示名稱，不依賴檔案系統列舉順序。`ThemeEditSession` / `ThemePreview` /
  `ThemePickerTextureCache` 等有測試。`DrtTheme` 載入失敗退回 default 並留 diagnostic。

## Cosmetics

- `DrtCosmetics.initialize()` 建立 `CosmeticsContentManager` 與 `CosmeticRenderer`；
  `CosmeticsContentManager` 讀 bundled resource、非同步抓 `GET /v1/cosmetics`，並合併
  bundled/remote 清單；`PlayerCustomizationRegistry` 接收已載入 entries，建立去重後 snapshot
  與 name candidate 索引。`NameStyler`（1,100+ 行）負責名稱漸層/裝飾與快取。
- **目前 repo 沒有 `src/main/resources/drt/content/people.json`**：`loadBundledPeople()` 會回
  空清單，遠端資料才是實際來源。若你要重現 bundled 行為，先確認是否刻意未提交。
- `NameStyleMatcher` / `NameStylerIdentityCache` / `NameStylerLruCache` 有效能與身份快取測試；
  `CosmeticRenderer` 讀 `config/vyriv-cosmetic-renderer.txt` 本地狀態。
- mixin 將裝飾套到 entity display name、name tag、tab、team、scoreboard 等；見下節。
  不要為了 cosmetics 改動核心 tab/scoreboard 資料讀取：`TabReader.readServerLines` 刻意讀原始
  server component，避免被 cosmetic / SkyHanni 裝飾污染。
- Owner cape / 玩家名單 / `LoadedPlayerCustomization` 等請看 `PlayerCustomizationRegistry`、
  `OwnerCape`、`CapeTextureManager`。

## Mixins（20 個）

`src/main/resources/drt.mixins.json`：`package: dev.vy.drt.mixin`、`compatibilityLevel: JAVA_21`、
`injectors.defaultRequire: 1`、全部列在 `client`。**新增 mixin 一定要同時加進 JSON**，
否則不會載入。Java 檔在 `src/client/java/dev/vy/drt/mixin/`，但 package 是 `dev.vy.drt.mixin`。

| Mixin | 作用 |
|---|---|
| `ClientPacketListenerRunDetectionMixin` | inject `handleSystemChat` HEAD，把 overlay=false system chat 直接送 tracker（比 Fabric GAME event 更早/更全）。 |
| `ConnectScreenSessionAuthMixin`、`ClientHandshakeSessionAuthMixin` | 連線開始 / handshake 開始通知 `DrtSessionAuth`；涵蓋手動重連、quick play、server transfer。不要攔截 vanilla I/O。 |
| `ClientDebugImportMixin`、`ClientDebugImportSuggestionsMixin` | 在本機執行 `/drt import`、`confirm-import`，不送伺服器；避免 command 參數洩漏與 suggestion。 |
| `AbstractContainerScreenAccessor` | `AbstractContainerScreen` 的 leftPos/topPos/imageWidth/imageHeight/hoveredSlot accessor。 |
| `AbstractContainerScreenCroesusHighlightMixin` | 在容器 extract 尾端畫 Croesus slot 外框（在 vanilla item 之後、tooltip 之前）。 |
| `AbstractContainerScreenFancyMenuMixin`、`ContainerScreenFancyMenuMixin` | fancy menu 啟用時抑制 vanilla container 呈現 / 背景，改畫 DRT fancy reward panel；改動前先了解繪製順序。 |
| cosmetics 群組 | `EntityCosmeticsMixin`、`EntityRendererCosmeticsMixin`、`FontCosmeticsMixin`、`PlayerInfoCosmeticsMixin`、`PlayerTabOverlayCosmeticsMixin`、`PlayerTeamCosmeticsMixin`、`ScoreHolderCosmeticsMixin`、`PlayerTabOverlayAccessor`：名稱樣式/名字牌/tab/scoreboard 裝飾。 |
| SkyHanni 相容（可選） | `SkyHanniAdvancedPlayerListCosmeticsMixin`、`SkyHanniScoreboardElementPartyCosmeticsMixin`、`SkyHanniScoreboardEventDungeonsCosmeticsMixin`：`@Pseudo` + `targets = "at.hannibal2.skyhanni..."` + `remap = false`；SkyHanni 不在依賴清單，目標不存在時不可 crash。 |

- Mixin 目標版本敏感：改動後至少跑 26.2 + 26.3，最好三版。不要移除 `@Pseudo`，不要改
  `defaultRequire` 來掩蓋失敗 injection。
- `FontCosmeticsMixin` 有 recursion guard（`drt$decorationDepth`），
  `FontCosmeticsMixinRecursionTest` 測這個；改它要很小心。
- `AbstractContainerScreenFancyMenuMixin` 在 `extractRenderState` HEAD cancel 時會跳過
  `extractContents`（Croesus highlight 所在）；Fancy panel 自己要在這個 mixin 裡畫，註解有
  說明；`FancyMenuRenderContract` / `FancyMenuRenderContractTest` 保護這個契約。
- 不要在沒有 version conditional 的情況下直接呼叫 26.3 專屬 API；先讀
  `build-and-versions.md` 的 Stonecutter 章節。
