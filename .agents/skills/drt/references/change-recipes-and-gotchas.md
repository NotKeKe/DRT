# 修改食譜、風格、陷阱與技術債

## 常見修改食譜

### A. 加一個設定選項 / UI toggle

1. 依 `data-and-network.md` 的「新增或修改一個設定欄位」checklist（`DrtConfig` →
   load-time migration → `DrtSettingsValidation` → `snapshot()` → export allowlist → tests）。
2. UI 在 `DrtScreen` 的對應分頁（Settings 的純布局在 `SettingsLayout`）。若選項影響 tracker，
   `DungeonRunTrackerFeature.applyConfig` 或使用處要讀新欄位；tracker 也有 runtime toggle
   helper（例如 `setEnabled`、`setFancyMenuEnabled`）可參考。
3. 確認 onboarding 預設、`DebugHistory`、`DrtConfigSnapshotTest` 與相關 migration 測試。

### B. 改 tracking 判定（新訊息格式、時間判定、owner 判定）

1. 找到目前由哪個 handler/helper 接收，該事件用哪個 `EvidenceStrength` / `DetectionSource`。
2. 盡量把解析寫成 main 的 pure helper（像 `KuudraTierDetector`、`ChestCostParser`）並補單元測試。
3. 需要新事件 / 新證據時，從 `TrackingSession` / `RunSession` / `ChestSession` 的 API 下手，
   不要繞過它們直接改 `DrtConfigManager` 的紀錄。
4. 補一個 replay fixture（必要時在 `ReplayFixture` 新增 event type；別忘了 expected keys 與
   `ReplayFixtureTest` 的 fixture 清單）。
5. 更新 invariant 或 diagnostic 時保持「violation 可被觀察」；不要把 `CONFLICTED` 當成功。

### C. 改 HUD / 新增 placeholder / preset

- 資料先進 `OverlayStats`；preset 在 `OverlayLayouts`；自訂模板在 `CustomOverlayParser`
  （同時更新 `DrtCustomOverlayEditorScreen.VARIABLE_ROWS` 與編輯器測試）。
- 主題色用 `DrtTheme.color(...)`，新 themeable 角色要進 `ThemeProperties.SUPPORTED`（allowlist）
  並看 `ThemeProperties` / `DrtTheme` 測試。
- 改 `DrtScreen` 的 Overlay 分頁時記得 `OverlayPageState` 的預覽/套用兩階段，不要讓 preview
  直接改存檔。HUD 資料與畫面細節見 `ui-and-mixins.md`。

### D. 新增畫面

- 先問是否真的需要新 Screen；`/drt` 分頁多半是 `DrtNavTab` + `DrtScreen` 新分支。
- 獨立畫面沿用 `DrtClient` 的 next-tick open 模式；用 `Screen`（26.3 會自動換成 `SdlScreen`）
  或既有 `DrtScreen` 模式。
- 注意 26.3 文字輸入焦點、`ScreenEvents`、`onClose` 回到 parent。
- 畫面不是 vanilla widget：`DrtScreen` 用 click/hover targets，其它 editor 自己管理 action 清單。
- 新畫面若在 26.3 需要 SDL 專屬 API，照 `build-and-versions.md` 加 compat 層與 `//? if`。

### E. 新增 mixin

- 依 `ui-and-mixins.md`：檔案放對位置、加入 `drt.mixins.json` 的 `client` 陣列，確認
  `defaultRequire` 與目標存在。可選第三方 mod 用 `@Pseudo` / `targets`。
- 改 injection point 至少跑 26.2 + 26.3 編譯，最好三版。
- 不要為了讓 injection 成功就移除 `@Pseudo` 或降低 `defaultRequire`。

### F. 更改資料模型 / 新增欄位

- `DrtConfig` 是主要 schema；`DungeonRunRecord` / `DungeonRunCompletionRecord` /
  `DungeonChestOffer` / `ChestCostBreakdown` 有各自的 `copy()` / `normalize()`。
- 新增資料要考慮 Gson 讀舊 JSON、`copy()` / `snapshot()`、`DebugHistory` 的 shape、匯入匯出、
  `StatsUploadPlanner` 的 JSON / revision、以及 version-independent tests。
- 若改名或移除欄位，先確認沒有舊檔/舊 sync payload；通常應加新欄位 + migration，而不是直接改。
- 大範圍變更 completion / chest 去重、時間、owner、上傳形狀時，要更新 / 新增 replay fixtures
  與至少相關的 unit tests（見 `testing-and-replay.md`）。

## 風格與工程約定

- 縮排以 tab 為主（少數較新的檔案用 4 spaces，**跟隨該檔既有風格**）；大括號 K&R。
  import 明確列出（少數測試用 `Assertions.*`）。
- Java 25 可用 records、switch expressions、pattern matching 等；類別多為 `final` +
  private constructor 的 static utility。Gson 資料類別例外，保有 public fields、無參 constructor
  與 `copy()` / `normalize()`。
- 日誌用 `DungeonRunTracker.LOGGER`（SLF4J，`[DRT]` 前綴）；不要在 client code 用 `System.out`。
- 使用者字串是英文、直接寫在 Java；保留 `§` colour code 的既有用法。新增文字沿用鄰近語氣。
- 不要新增第三方依賴 / 升級 Gradle、Loom、Loader、Fabric API、Java 版本，除非任務明確要求；
  版本設定是跨版本整體配套（見 `build-and-versions.md`）。
- 不要 bump `mod_version` 或 README 的 stable 版本除非任務是 release。
- 不要編輯 `*build*` / `versions/<mc>/build`、`.gradle`、`dist`；`git status` 應保持乾淨
  （除了這次意圖修改的檔案）。
- 資料/隱私禁忌：不列印 token/JWT/install key、不把 Minecraft access token 送 Vyriv、
  不繞過 `manual` / `debugImported` 的上傳排除規則。
- 行為變更要補測試；至少跑相稱的 Gradle 測試，版本敏感改動跑齊三版。
  建議完成前也跑 `git diff --check`。

## 容易踩的雷（重點提醒）

1. **`DungeonRunRecord` 是寶箱/loot，不是 run completion。** 用錯會導致資料/上傳語意整組錯。
2. **不要改 generated stonecutter 檔**，也不要假設 `versions/1.21.11` 是有效版本。
3. **Gson 不會替你跑新的預設值邏輯**：缺欄位要自己 migrate；`DrtConfig.snapshot()` 要記得 copy。
4. **未知 / 未觀測 ≠ 0、空、false**：價格、成本、分數、owner 都一樣。照 nullable / known flags。
5. **每次 history 變更要維護 `historyRevision`**，否則 UI cache 不會失效。
6. **`save()` 與 deferred save 的差別**：只改 `generation` 的路徑需要 tick/flush；測試環境沒有
   自動 tick，要呼叫適當 manager API 或 flush。
7. **no i18n / no formatter**；不要發明 translations 或 reformat 整個檔案。
8. **client 以外不要拉 Minecraft client 類別到 main**；反之測試也不啟動 client。
9. **不要亂動 `RunHistoryLinks` 的唯讀投影**：它不應該寫回 stored record。
10. **`DrtActivityPinger` 無法被使用者關閉**，和 `statsSyncEnabled` 無關；別在隱私說明裡講反。
11. **Vyriv bazaar 的 `ts` / `tb` 不是 best bid/ask**：`ts` 是收購簿最低端、`tb` 是賣單簿最高端。
    `PriceCache` 已忽略兩欄；Order 模式用 `ib` 近似 sell offer、`is` 近似 buy order，不另外抓
    Hypixel。不要把 `ts` / `tb` 接回價格計算。

## 已知不一致 / 技術債（2026-12-19 調查）

1. **版本陳列不一致**：`settings.gradle.kts` 有三版（26.1.2、26.2、26.3），README 只列
   26.2 / 26.3，CI 也只 build 26.2 / 26.3。26.1.2 目前可以 build / test。
2. **`versions/1.21.11` 是殘留**：舊的 `mod_version=1.0.8+1.21.11`、Java 21 設定，不在
   `settings.gradle.kts`；`stonecutter.gradle.kts` 裡 `< 26.1` 的替換規則因而目前用不到。
   不要把它當第四個支援版本，也不要順手刪掉（除非任務要求）。
3. **`build.obf.gradle.kts` 沒被引用**：不是 `settings.gradle.kts` 的子專案，CI 也不用；
   和現行 `build.gradle.kts`（Loom `splitEnvironmentSourceSets`）是不同世代設定。
   除非任務就是要處理舊 obf build，否則不要改。
4. **版本標示已同步（2026-12-19，`v2026.12.19-3` 已發布 Latest Release）**：README stable 是 `v2026.12.19-3`，
   `gradle.properties` 的 `mod_version` 是 `2026.12.19-3`，建置產物是 `2026.12.19-3+<mc>`。
   release tag 可帶 `v`，但 Fabric mod version 不可；release workflow 會剝除開頭的 `v`。
5. **沒有 bundled cosmetics 清單**：`CosmeticsContentManager` 讀
   `drt/content/people.json`，但 repo 的 `src/main/resources` 沒有這個檔；只靠
   `https://api.vyriv.dev/v1/cosmetics`。若需要離線/bundled 外觀，要先補資料。
6. **沒有 formatter / linter 設定**；`check` 不會做 style 檢查。
7. **沒有語言資源**：所有 UI 文案都在 Java 字串裡（只有英文）。
8. **`drt.mixins.json` 的 `compatibilityLevel` 是 JAVA_21**，儘管編譯與工具鏈是 Java 25。
   這是 mixin 的 class-version 相容設定，不要只因看到 21 就降 Java toolchain。
9. **大量邏輯在 God class**：`DungeonRunTrackerFeature` 8,000+ 行、`DrtScreen` 4,000+ 行。
   小幅修改可先改局部；新功能請找可抽出的 pure helper，否則測試成本會快速上升。
10. **`DrtActivityPinger` 不能被關掉**：`statsSyncEnabled` 的開關不會停用它；
    若任務涉及隱私設定，這點要明確揭露，不要假裝它跟 stats sharing 綁在一起。
11. **`addRunCompletionRecord()` 新增 completion 後沒有遞增 `historyRevision`**：
    `ADD_INCOMING` 分支直接 `save()`；已開啟的 Overview / Runs dashboard 以 revision 為快取鍵，
    可能顯示舊快照，直到其他改動使快取失效。這是目前實作缺口（2026-12-19），不是允許忽略的理由。

## 維護本 skill

- 這個 skill 是 repo 的活文件：若你驗證出目前基準（版本、測試數量、路徑、欄位）已改變，
  請在同一次修改中更新對應的 `SKILL.md` 或 reference。
- 不要把所有內容再複製回 `AGENTS.md`；`AGENTS.md` 只應該是指向此 skill 的短入口 +
  最高優先級的紅線。
- 本 repo 的 project skill 放在 `<git root>/.agents/skills/<name>/SKILL.md`，讓不同 agent
  平台共用同一個入口。在 DSH 中 `.dsh/skills` 是較高優先的搜尋根，`.agents/skills` 也是
  支援的搜尋根；此工作區的 `.dsh/skills/drt` 以 junction 指向 repo 的 `.agents/skills/drt`
  以維持載入。此 skill 的名稱是 `drt`。
