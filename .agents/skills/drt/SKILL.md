---
name: drt
description: "DungeonRunTracker (DRT) 專案開發指南。Use when working in the DRT Hypixel SkyBlock Fabric mod repo (Minecraft 26.1.2 / 26.2 / 26.3, Java 25, Stonecutter, Gradle): architecture, tracking evidence rules, config/history persistence, UI/HUD, mixins, sync/privacy, tests and replay fixtures. Load before editing under DRT/."
---

# DungeonRunTracker（DRT）專案 skill

完整專案工作地圖。`AGENTS.md` 只留入口與紅線，細節在 `references/`。
以下相對路徑以本檔所在目錄（`.agents/skills/drt/`）為基準。

文件基準：`master` / `c2c014a`（2026-12-19）。**程式碼與測試是最終事實來源**；
若本 skill 與 repo 現況不一致，以 repo 為準並回頭更新本 skill。

## 先記住

- DRT 是替 Hypixel SkyBlock 記錄 Catacombs（F1–F7、M1–M7）與 Kuudra（K1–K5）通關、
  獎勵寶箱、成本、收益的 **client-only Fabric 模組**（不是伺服器外掛）。
- 根目錄 `src/` 是 **Minecraft 26.2 API 方言**的 canonical source；Stonecutter 會產生
  `:26.1.2`、`:26.2`、`:26.3` 三個版本的實際編譯碼。**不要編輯 `versions/*/build/generated/...`。**
- 版本敏感程式（Minecraft API、mixin、UI、輸入）改完後，三個版本都要測：

  ```powershell
  .\gradlew.bat :26.1.2:test :26.2:test :26.3:test
  .\gradlew.bat :26.2:build :26.3:build
  ```

  CI 只建 26.2 和 26.3；26.1.2 只有本機測試會抓到。Linux/macOS 把 `.\gradlew.bat` 換成 `./gradlew`。
- 追蹤核心是證據強度制：弱證據不能蓋掉強證據；未知不是 0 或上一筆；沒有證明 owner 的寶箱
  只能是 ORPHANED；已 COMMIT 的 run / chest 不可被後續證據改寫。詳見 `references/architecture-and-tracking.md`。
- 不要把 `config/drt/drt.json` 的既有 JSON schema 當可拋棄式：欄位名就是 schema，舊檔會缺新欄位。
  欄位/紀錄的 copy、snapshot、migration、export、上傳排除規則要一起處理。詳見
  `references/data-and-network.md` 與 `references/change-recipes-and-gotchas.md`。
- 沒有 formatter / linter / Checkstyle / Spotless；沒有 i18n／`lang` 資源檔（UI 文字直接寫在 Java）。
  不要自行引入格式規範或語言框架。
- 隱私 red line：統計上傳預設開啟，但 `manual`、`debugImported` 紀錄永不送；改動不得繞過。
  `DrtActivityPinger` 送帳號 UUID + 版本且**無法被使用者關閉**，和 `statsSyncEnabled` 無關。
- `DungeonRunTrackerFeature`（8,000+ 行）與 `DrtScreen`（4,000+ 行）是 god class；
  新邏輯盡量抽進可測的 pure helper，不要把更多邏輯塞進去。
- 目前沒有 `src/main/resources/drt/content/people.json`（cosmetics 的 bundled 名單），
  不要把它當成現有檔案。

## 常用指令（repo 根目錄）

| 目的 | 指令 |
|---|---|
| active 版本（26.2）測試 | `.\gradlew.bat :26.2:test --console=plain` |
| 全部三版測試 | `.\gradlew.bat :26.1.2:test :26.2:test :26.3:test` |
| 單一測試類 | `.\gradlew.bat :26.2:test --tests "dev.vy.drt.tracking.TrackingSessionTest"` |
| 正式建置（CI 用的兩版） | `.\gradlew.bat :26.2:build :26.3:build` |
| 產 jar 並收集到 `dist/` | `.\gradlew.bat :26.2:buildAndCollect` |
| name matcher 微基準 | `.\gradlew.bat :26.2:benchmarkNameStyleMatcher` |
| 進遊戲手動驗證 | `.\gradlew.bat :26.2:runClient` |
| 反編譯 Minecraft 查 API | `.\gradlew.bat :26.2:genSources` |

基準：2026-12-22 在三個子專案各跑出 484 tests / 0 failures，`26.2`、`26.3` build 成功
（`mod_version=2026.12.20`）。第一次建置會下載 Gradle 9.5.0、Minecraft、Fabric API，可能數分鐘。
JDK 需求是 **Java 25**（不是 21）；這台機器已安裝 Temurin 25.0.5.1，路徑與細節見
`references/build-and-versions.md`。

## 參考檔（依需要再讀）

| 你需要什麼 | 讀哪個 |
|---|---|
| 建置/CI、版本矩陣、Stonecutter 的 `//? if` 與文字替換、已知 stale 設定 | `references/build-and-versions.md` |
| 目錄地圖、source sets、進入點、tick 資料流、追蹤引擎與證據/狀態/commit 規則 | `references/architecture-and-tracking.md` |
| 紀錄種類、`DrtConfig`/`DrtConfigManager`、檔案路徑與 backup、匯入匯出、網路與隱私 | `references/data-and-network.md` |
| 畫面總表、HUD overlay、主題、 cosmetics、20 個 mixins 的分組 | `references/ui-and-mixins.md` |
| JUnit 慣例、replay fixture 格式與可斷言欄位、benchmark | `references/testing-and-replay.md` |
| 常見修改食譜、新設定 checklists、風格、陷阱與已知不一致 | `references/change-recipes-and-gotchas.md` |

只讀與當前修改相關的參考檔，不需要一次把全部檔案載入。

## 精簡工作流程

1. 先判斷修改落在哪一層：pure logic（`src/main/...`）→ client 整合/畫面（`src/client/...`）→
   資源/mixin（`src/main/resources/drt.mixins.json`）。詳細資料流見 architecture 參考檔。
2. 追蹤行為變更先找 `TrackingSession` / `RunSession` / `ChestSession` 的既有 API、invariant 與 replay。
   用 `EvidenceStrength` / `DetectionSource` 表達新證據，不要繞過狀態機直接改持久資料。
3. 持久資料變更先看 `references/data-and-network.md` 的「新增/修改設定欄位 checklist」；
   檢查 `DrtConfig.snapshot()`、record `copy()`/`normalize()`、舊 JSON 遷移與 `DebugHistory`。
4. 選相稱的測試（純 JUnit / replay fixture），最後跑相應 Gradle 測試；版本敏感改動跑齊三版。
5. 若你的變更證明此 skill 的內容過時，請一起更新它（它是這個 repo 的活文件）。

## 不可違反的核心保證（速查）

- `EvidenceStrength` 由弱到強：`NONE < FALLBACK_GUESS < USER_SELECTION < RECENT_CONTEXT <
  GUI_TITLE_INFERENCE < CONFIRMED_TAB < STRUCTURED_CHAT < CONFIRMED_COMPLETION <
  CONFIRMED_SCOREBOARD < CONFIRMED_GUI_COMPONENT < AUTHORITATIVE_INTERNAL_IDENTITY`。
- `PLAYER_INVENTORY` 證據不能設定 run floor / mode / chest cost；位置不是 owner 證明。
- `RunSession` 已 `COMPLETED`、`ChestSession` 已 `COMMITTED` 後不可改寫；衝突要留 diagnostic。
- `DungeonRunRecord` = **寶箱/loot 紀錄**，不是通關；`DungeonRunCompletionRecord` = 一次通關。
- 未知價格不當 0；成本有 known/unknown 語意（`ChestCostBreakdown`、nullable flags）。
- `runSessionId` / `completionFingerprint` / `recordId` / `commitFingerprint` /
  `runLinkSource` / `linkedRunId` 是去重、歸屬與上傳的關鍵；不要亂改或拿顯示編號當 stored id。
- 任何新程式碼不要列印 token/JWT/install key，不把 Minecraft access token 送往 Vyriv。
