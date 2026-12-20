# 建置、版本與 Stonecutter

## 環境

- Windows（PowerShell）：JDK **25.0.5.1**（Eclipse Adoptium Temurin）裝在
  `C:\Program Files\Eclipse Adoptium\jdk-25.0.5.10002-hotspot`；`JAVA_HOME` 沒設定，
  但 `java` / `javac` 在 PATH，Gradle toolchain 找得到 JDK 25。**不需要 JDK 21。**
- Gradle wrapper：**9.5.0**。Fabric Loom plugin 版本 **1.17-SNAPSHOT**（實際解析到 1.17.21）。
- 語言等級：`--release 25`、Gradle toolchain 25。
- 版本：Stonecutter **0.9**，`vcsVersion = 26.2`，active = **26.2**。
- `gradle.properties`：`mod_version=2026.12.19-3`、`maven_group=dev.vy.drt`；
  `version` 會組成 `2026.12.19-3+<minecraft_version>`。release tag 可帶 `v`，但 Fabric mod
  version 不可帶 `v`（Fabric Loader 會拒收）。
- 依賴：Fabric Loader、Fabric API、compileOnly ModMenu、Gson（Minecraft 內建）、
  JUnit Jupiter 5.10.3（`testImplementation`）、`junit-platform-launcher`。
- 沒有 formatter、Checkstyle、Spotless、SpotBugs。`check` 在目前設定下只有
  `test` + `validateAccessWidener`（repo 沒有 access widener）。
- 授權 MIT；mixin config 的 `compatibilityLevel` 是 `JAVA_21`（不等於要降 Java toolchain）。

## 指令（repo 根目錄）

PowerShell / cmd 用 `gradlew.bat`；Linux/macOS 改成 `./gradlew`。

| 目的 | 指令 |
|---|---|
| active 版本（26.2）全部測試 | `.\gradlew.bat :26.2:test --console=plain` |
| 全部三個版本測試 | `.\gradlew.bat :26.1.2:test :26.2:test :26.3:test` |
| 單一測試類 | `.\gradlew.bat :26.2:test --tests "dev.vy.drt.tracking.TrackingSessionTest"` |
| CI 的建置指令 | `.\gradlew.bat :26.2:build :26.3:build` |
| 建置並收集 jar 到 `dist/` | `.\gradlew.bat :26.2:buildAndCollect` |
| name matcher 微基準 | `.\gradlew.bat :26.2:benchmarkNameStyleMatcher` |
| 進遊戲手動驗證 UI | `.\gradlew.bat :26.2:runClient` |
| 反編譯 Minecraft 查 API | `.\gradlew.bat :26.2:genSources` |

- Gradle project 名稱就是版本號：`:26.1.2`、`:26.2`、`:26.3`。根專案本身不是可測試的 Java 專案。
- 第一次建置會下載 Gradle、Minecraft、Fabric API、ModMenu；可能數分鐘，之後有 cache 很快。
- 測試報告：`versions/<mc>/build/reports/tests/test/index.html`；
  XML：`versions/<mc>/build/test-results/test/`。
- 產物：`versions/<mc>/build/libs/DungeonRunTracker-<version>+<mc>.jar` 與 `-sources.jar`。
  `buildAndCollect` 是 `Copy` task，會把目前版本的 `jar` 與 `sourcesJar` 複製到 repo 根的
  `dist/`（`.gitignore` 已忽略）；只排除檔名含 `-beta` 或開頭為 `DRT_BETA-` 的檔案，
  **不排除 nightly**（`nightly-...` 版仍會收集）。
- `runClient` 不會幫你處理 Minecraft 帳號/環境；要手動確認。
- Gradle 測試 JVM 的 `Unsafe` / LWJGL warning 是環境雜訊，不是測試失敗。

**本次調查基準（2026-12-20，版本 `v2026.12.19-3`；已發布 Latest Release）**：
26.1.2、26.2、26.3 各 **481 tests / 106 test classes / 0 failures**；
`:26.1.2:build :26.2:build :26.3:build` 全成功，jar 皆為 `2026.12.19-3+<mc>`。
測試輸出有 35 個 replay fixture；總 Java 檔 317（main 100、client 107、test 110）。

## 版本矩陣

| project | Minecraft | Fabric Loader | Fabric API | ModMenu | Java |
|---|---|---|---|---|---|
| `:26.1.2` | 26.1.2 | 0.19.3 | 0.155.2+26.1.2 | 18.0.0 | 25 |
| `:26.2`（active / vcs） | 26.2 | 0.19.3 | 0.157.0+26.2 | 20.0.1 | 25 |
| `:26.3` | 26.3 | 0.20.1 | 0.166.0+26.3 | 21.0.0 | 25 |

各版本設定在 `versions/<mc>/gradle.properties`；`settings.gradle.kts` 只註冊這三個。

- **README 只列 26.2 / 26.3**，CI 也只 build 與上傳 26.2、26.3；但 `settings.gradle.kts`
  有 26.1.2，且它目前可以 build/test。不要因為 README 漏列就把 26.1.2 的相容性弄壞。
- **`versions/1.21.11/gradle.properties` 是沒被註冊的殘留**（MC 1.21.11、Java 21、
  `mod_version=1.0.8+1.21.11`）。`stonecutter.gradle.kts` 裡 `current.parsed < "26.1"`
  的替換規則因此目前不會用到。不要把它當第四個支援版本。
- **`build.obf.gradle.kts` 沒被任何地方引用**（不在 `settings.gradle.kts`、CI 不用）。
  它是舊的 remap/obf 世代（`fabric-loom-remap` 1.16-SNAPSHOT、`modImplementation`、
  `remapJar`），和現行 `build.gradle.kts` 不同。除非任務就是要處理舊 obf build，否則不要改。
- README 的 stable 字樣是 **`v2026.12.19-3`**，`gradle.properties` 的 `mod_version` 是
  **`2026.12.19-3`**；建置產物是 `2026.12.19-3+<mc>`。之後 bump 時兩者要一起更新，且除非任務是
  release 否則不要 bump。

## CI / release

- `.github/workflows/nightly.yml`：push `master` 或 workflow_dispatch（可帶選填 `version`，
  例如 `2026.12.19-3`；開頭的 `v` 會剝除）→ `actions/setup-java@v4` Temurin JDK 25 →
  把根 `gradle.properties` 的 `mod_version` 改成指定 version 或
  `nightly-<UTC yyyymmdd-HHmm>`（只改在工作樹）→ `./gradlew :26.2:build :26.3:build --no-daemon`
  → 上傳 `DungeonRunTracker-<version>+26.2.jar`、`+26.3.jar` 作為 artifacts。
- `.github/workflows/release.yml`：GitHub Release published（或 workflow_dispatch 指定既有 tag）
  → 接受 `vYYYY.MM.DD[-N]` 或舊 `N.N.N`、非 draft/prerelease → 下載 release 的
  `DungeonRunTracker-<tag 去掉開頭 v>+<mc>.jar` → 有 repo variable `MODRINTH_PROJECT_ID`
  和 secret `MODRINTH_TOKEN` 時呼叫 Modrinth publish（matrix 26.2 / 26.3），缺任一項就跳過
  Modrinth、不讓 workflow 失敗。
- release 命名：當天第一版 `vYYYY.MM.DD`，同一天後續版本 `vYYYY.MM.DD-2`、`-3`…
  必須維持 Fabric 可解析的 mod version（`YYYY.MM.DD[-N]`，不含 `v`）。

## Stonecutter 如何運作

- **編輯的永遠是根目錄** `src/main`、`src/client`、`src/test`。不要手改
  `versions/<mc>/build/generated/stonecutter/...` 或 `versions/<mc>/build/stonecutter-cache/...`；
  那些是 build output。
- 每個版本子專案由 `stonecutter.gradle.kts` 的 active version + 文字替換 + `//? if` 條件式處理。
  想 debug 版本差異時，看 `versions/<mc>/build/generated/stonecutter/...` 的產物最快。
- canonical source 是 **26.2** 的 API 寫法。例如 `GuiGraphicsExtractor`、`Screen`、
  `client.gui.setScreen(...)`、`client.getConnection()`。
- `stonecutter.gradle.kts` 主要替換：
  - **26.3**：SDL 取代 GLFW → `extends Screen` → `extends dev.vy.drt.client.compat.SdlScreen`；
    `org.lwjgl.glfw.GLFW` → `dev.vy.drt.client.compat.GLFW`；
    `event.button()` → `SdlCompat.mouseButton(event.button())`；
    `Util.getPlatform().openUri(` → `SdlCompat.openUri(`。
  - **>= 26.2**：`client.screen` / `client.setScreen` / `minecraft.setScreen`、
    `client.gui.getTabList`、chat 存取；玻璃片/陶瓦的 item 常數；
    `client.getVersionType()` 的替代。反方向是為了 26.1.2。
  - **< 26.1**：`ClientCommands`、`GuiGraphics`、`extractBackground` 等舊名（目前 dead，見上）。
- `//? if` 未啟用的分支通常包在 `/* ... */` 裡。例如 `DrtClient`：
  `//? if >= 26.1 { import ... } else { /* 舊 import *///?}`。不要手動解開/刪掉那些註解。

## 改版本敏感程式時

1. 用 canonical（26.2）風格寫。需 26.3 才有的 API 時，在 `client/compat/` 加一層相容轉接，
   搭配 `//? if >=26.3` 區塊；參考 `SdlScreen`、`GLFW`、`SdlCompat`。
2. 替換是**文字/正則**層級的，註解、字串、識別字也可能被命中。不要發明撞既有 replacement
   的識別字；改完後看其他版本的 generated source 確認被正確轉寫。
3. 跑三個版本的測試。若某版 compile 失敗，先看 generated source，再決定補 `//? if`
   還是改 `stonecutter.gradle.kts`。
4. 新增 `Screen` 子類別會自動在 26.3 變成繼承 `SdlScreen`（提供文字輸入焦點處理）。
   26.3 滑鼠按鍵慣例也不同；新程式沿用既有 `event.button()` + `GLFW.GLFW_MOUSE_BUTTON_*`
   寫法，讓替換處理。`compat/GLFW` 只定義常數，不是完整 GLFW API shim。
5. 不要新增支援版本卻只改一半：要同步 `settings.gradle.kts`、`versions/<mc>/gradle.properties`、
   `stonecutter.gradle.kts` 替換規則、README、`.github/workflows/*`。
6. 不要把 `versions/*/build`、`.gradle`、`dist` 的產物提交或手改。

## 版本相容性的實務提醒

- `fabric.mod.json` 有 `environment: client`、entrypoints（main/client/modmenu）、
  `depends`（fabricloader、minecraft、java、fabric-api）。ModMenu 是 compileOnly optional；
  不要亂改 entrypoint/依賴字串格式。
- HUD 註冊在 >=26.1 用 `HudElementRegistry` + `VanillaHudElements.HOTBAR`；
  `//? if >= 26.1` 以外的 `HudRenderCallback` 分支目前不會被選到。
- `DrtClient` 的輸入、screen API 是版本敏感改動的高風險區；詳見
  `ui-and-mixins.md` 與 `architecture-and-tracking.md`。
