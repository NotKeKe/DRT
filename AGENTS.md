# AGENTS.md — DungeonRunTracker (DRT)

這個 repo 的完整開發指南是 **project skill `drt`**：

- 主檔：`.agents/skills/drt/SKILL.md`
- 參考檔：`.agents/skills/drt/references/`（依需要再讀）

**動工前先載入這個 skill。** DSH 環境用 `skill({ name: "drt" })`；若你的工具沒有 skill 機制，
或 skill 目錄沒有列出它，直接讀 `.agents/skills/drt/SKILL.md`，再依主檔的導覽表讀相關參考檔。
不要把完整指南再複製回這個檔案。

## 不要對上游提交 PR

**不要嘗試對上游 `Vyriv/DRT` 提交 pull request**；不要用 `gh pr create`、GitHub API 或其他方式
替上游開 PR。`NotKeKe/DRT` 是本專案自己的 repo（`origin`，Vyriv/DRT 的 fork），不在這個禁令內。

## 最重要的紅線（完整說明在 skill）

- DRT 是 Hypixel SkyBlock 的 client-only Fabric 模組，支援 Minecraft **26.1.2 / 26.2 / 26.3**；
  active 與 canonical source 是 **26.2**。`src/` 是唯一編輯來源，
  不要改 `versions/*/build/generated/...`；版本敏感改動要跑三個版本的測試。
- 追蹤核心以證據強度為準：弱證據不能蓋強證據；未知不是 0；沒有 owner 的寶箱是 ORPHANED；
  已 COMPLETED 的 run 與已 COMMITTED 的 chest 不可再被改寫。不要繞過
  `TrackingSession` / `DungeonRunTrackerFeature`
  的狀態機直接改歷史紀錄。
- `config/drt/drt.json` 的欄位名就是資料 schema。新增/修改欄位要考慮舊檔缺欄位、
  `DrtConfig.snapshot()`、record 的 `copy()` / `normalize()`、`DebugHistory` 與上傳規則。
- 不要把 Minecraft access token、JWT、install key 寫進 log；`manual` 與 `debugImported` 紀錄
  永不上傳。`DrtActivityPinger` 送帳號 UUID/版本且不能被使用者關閉，與 `statsSyncEnabled` 無關。
- 沒有 formatter / linter / Checkstyle / Spotless；沒有 i18n / lang 檔（UI 文案是 Java 字串）。
  新邏輯盡量抽成可測試的 pure helper，不要繼續膨脹 `DrtScreen` / `DungeonRunTrackerFeature`。
- 追蹤行為變更以 JUnit + replay fixture 驗證；指令與基準見 skill 的
  `references/testing-and-replay.md`。JDK 需求是 **Java 25**（本機已安裝）。

## 常用指令

```powershell
.\gradlew.bat :26.2:test --console=plain
.\gradlew.bat :26.1.2:test :26.2:test :26.3:test
.\gradlew.bat :26.2:build :26.3:build
.\gradlew.bat :26.2:test --tests "dev.vy.drt.tracking.TrackingSessionTest"
```

（Linux/macOS 用 `./gradlew`。）完整環境、版本矩陣、Stonecutter、架構、資料格式、UI/HUD、
mixins、食譜與陷阱都在 skill 的參考檔；本檔只保留入口與不可忘記的紅線。
