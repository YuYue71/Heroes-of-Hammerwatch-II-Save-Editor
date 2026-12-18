![Version](https://img.shields.io/badge/version-0.5.1-blue)
![License](https://img.shields.io/badge/license-MIT-green)
![Java](https://img.shields.io/badge/Java-17%2B-orange)
![UI](https://img.shields.io/static/v1?label=UI&message=HTML%20%2F%20CSS%20%2F%20JavaScript&color=blue)
![H2SV v2](https://img.shields.io/static/v1?label=H2SV&message=v2%20tested&color=brightgreen)
![H2SV v3](https://img.shields.io/static/v1?label=H2SV&message=v3%20tested&color=brightgreen)
![H2SV v4](https://img.shields.io/static/v1?label=H2SV&message=v4%20tested&color=brightgreen)

[中文](#中文) | [English](#english)

# Heroes of Hammerwatch II Save Editor

- [中文](#中文): [關於](#關於) | [功能](#功能) | [安裝](#安裝) | [使用方式](#使用方式) | [授權](#授權)
- [English](#english): [About](#about) | [Features](#features) | [Installation](#installation) | [Usage](#usage) | [License](#license)

## 中文

### 關於

Heroes of Hammerwatch II 存檔工坊是以 Java 與 HTML 開發的本機存檔編輯工具, 提供中英雙語介面與城鎮資源, 角色資料與屬性點數的結構化編輯. 支援已驗證的 H2SV v2, v3, v4 格式, 編輯結果以獨立 `.hps` 檔案匯出

存檔解析與修改均在使用者電腦完成. 本專案為非官方工具, 不包含遊戲素材或玩家存檔

### 功能

- **存檔管理**: 自動辨識本機與 Steam Cloud 本機副本, 按來源與編號分組, 選取最後修改時間最新的存檔
- **城鎮與角色編輯**: 修改城鎮 NG+, 七種資源, 角色名稱, 等級, 經驗值與其他現有欄位
- **屬性點數分析**: 區分手動投入, 藥劑加成與額外來源, 結合本機遊戲規則計算成就獎勵與剩餘可分配點數
- **專精等級分配**: 識別全部 11 種武器專精, 直接分配到角色並編輯等級. 其他已保存的未知專精保留原始 ID
- **背包與倉庫裝備**: 從此存檔任一背包, 已裝備欄位或倉庫複製有效裝備, 新增到所選背包或既有倉庫分頁. 可修改裝備等級, 強化等級與普通/優良/稀有/史詩品質, 保留配色與詞綴
- **教堂捐贈餘額**: 修改可辨識的七種共用捐贈資源餘額, 不扣除背包資源
- **雙語操作與變更管理**: 即時切換中文或英文, 搜尋欄位與數值, 檢視修改差異並還原變更
- **資料保留**: 保留未修改的區塊與已保存的冒險資料, 初始角色記錄與校驗不符的存檔維持唯讀
- **驗證匯出**: 產生數字檔名的 `.hps`, 重新解析並驗證資料與校驗碼, 保留來源檔案

### 安裝

適用 Windows 64 位元電腦. 已附 Java 執行環境, 不需要另外安裝 Java

1. 前往 [Releases](https://github.com/YuYue71/Heroes-of-Hammerwatch-II-Save-Editor/releases), 取得對應版本的 Windows x64 ZIP. v0.5.1 檔名為 `HoH2SaveEditor-v0.5.1-windows-x64.zip`
2. 一般使用者選 Windows x64 可攜版, 不需要下載原始碼包
3. 在下載的 ZIP 上按右鍵, 選擇 **全部解壓縮**
4. 打開解壓後的 `HoH2SaveEditor` 資料夾, 連按兩下 `HoH2SaveEditor.exe`
5. 編輯畫面會自動在瀏覽器開啟. 這是電腦上的本機介面, 不會上傳你的存檔

**請先解壓縮再執行, 並保留整個資料夾.** `app` 和 `runtime` 都是程式需要的檔案, 不要只把 `.exe` 單獨搬走. 如果想放到桌面, 可以搬移整個資料夾或建立執行檔的捷徑

<details>
<summary>開發者: 從原始碼建置</summary>

需要 JDK 17 以上與 PowerShell. 專案附有 Gson 相依檔案, 可離線建置:

```powershell
.\build.ps1
java -jar .\HoH2SaveEditor.jar
```

保留 JAR 旁的 `lib/`. 也可透過 `pom.xml` 載入 Maven/IDE; Maven plugins 與相依元件需先取得

建立 Windows 可攜版時, 使用 Eclipse Temurin JDK 17 執行 `package-windows.ps1`, 輸出位於 `Releases/v0.5.1/HoH2SaveEditor/`. 若原始碼根目錄名為 `Repo`, Releases 位於其上一層. 可用 `-OutputRoot` 指定其他發布目錄. 發布時封裝完整資料夾. 原始碼包不含 Java 執行環境

</details>

### 使用方式

右上角的 **English** 按鈕可切換為英文, 英文介面按 **中文** 即可切回中文. 程式會記住你的選擇, 切換時保留目前角色, 分頁與尚未套用的輸入

#### 1. 選擇要修改的存檔

先關閉遊戲, 等待 Steam 顯示同步完成, 再開啟修改器

畫面會自動列出找到的存檔. 請核對存檔編號, 來源位置與最後修改時間, 再按 **開啟最新版本**. 本機與 Steam 存檔會分開顯示

如果沒有找到你的存檔, 按 **手動載入** 選取 `.hps` 檔案. 本機存檔通常在遊戲安裝資料夾內的 `saves` 資料夾. 你可以從 Steam 遊戲庫開啟這款遊戲的本機檔案位置, 再進入 `saves`

#### 2. 修改數值

左側選擇 **城鎮與資源** 或要編輯的角色, 在對應欄位輸入數值. 角色清單中的職業與專精會依所選語言顯示, 玩家原本設定的名字會保留

按 **修改清單** 檢查原值與新值. 若改錯, 可以還原單一項目或全部修改. 輸入的變更會先保留在修改器內, 原始存檔不會被覆寫

**武器專精** 可選擇全部 11 種已識別武器專精, 為角色新增分配或修改等級. 等級範圍為 0-2147483647 (INT32). 其他未知專精保留 ID. 專精與技能共用點數, 工具不自動計算最終剩餘技能點或增加額外技能點來源

**武器與裝備** 可調整等級與強化, 並從既有物品複製一件到選定容器. 裝備等級為 1-2147483647, 強化 (額外等級) 為 0-2147483647, 上限只依 INT32 型別. 可選普通, 優良, 稀有或史詩品質, 也可在複製新增時指定品質. 品質修改不會自動新增或重骰詞綴. 本機遊戲腳本對超過 50 的強化另有處理, 大數值可能被修正或溢位, 不代表遊戲能正常套用. 保留範本的物品 ID, 配色與詞綴, 不提供任意物品目錄, 詞綴生成, 刪除或替換穿戴槽. 無法辨識的物品不列入此功能

城鎮下的 **教堂捐贈** 可設定七種已存在的捐贈資源餘額, 供復活與捐贈稱號使用. 不從背包扣款, 也不代表歷史捐贈總量

新增裝備以目的地容器記錄一筆修改. 還原該筆時, 該容器的新增與後續編輯會一起還原. 其他容器與獨立欄位可分別還原

#### 3. 下載修改後的存檔

確認修改內容後, 按右上角 **匯出 .hps**. 檔案會由瀏覽器下載, 通常可在電腦的 **下載** 資料夾找到

例如開啟 `1000_6.hps`, 下載的檔名會是 `1000.hps`. 如果瀏覽器在名稱加上 `(1)` 等字樣, 放回遊戲前請改成純數字檔名, 例如 `1002.hps`

#### 4. 放入遊戲使用

第一次使用建議保留原存檔, 另建一個存檔編號:

1. 打開遊戲安裝資料夾內的 `saves`
2. 找一個尚未使用的編號. 例如沒有 `1002.hps` 或 `1002_` 開頭的備份檔時, 就可以使用 `1002`
3. 將下載的檔案重新命名為 `1002.hps`, 再貼入 `saves`
4. 啟動遊戲, 在 **Save Profiles (存檔設定檔)** 選單選擇剛加入的存檔

如果要替換原本的同編號存檔, 請先關閉遊戲. 以編號 `1000` 為例, 先把原有 `1000.hps`, `1000_1.hps`, `1000_2.hps` 等輪替檔及其 `.bak` 全部移到另一個資料夾備份, 再放入修改後的 `1000.hps`. 只處理這個編號, 保留其他存檔

**Steam Cloud 使用者**: 畫面下方會顯示來源資料夾. 雲端存檔的本機副本與遊戲安裝資料夾的 `saves` 是不同位置. 直接替換雲端副本前, 請先在 Steam 的遊戲內容設定暫停此遊戲的 Steam Cloud, 遊戲內確認結果後再恢復同步. 也可以先依上方步驟建立本機存檔, 再用遊戲的 Save Profiles 複製到雲端

用完修改器後, 按 **結束工具**, 再關閉瀏覽器分頁

#### 操作注意事項

- **最新版本依檔案修改時間判定**. 複製檔案或電腦時間差異可能影響排序, 請核對畫面上的來源與時間. 若最新檔案無法解析, 工具不會自動換成舊檔
- **手動投入點數不等於遊戲面板的最終屬性**. 面板還包含職業, 升級, 藥劑, 裝備與增益. 找不到本機成就規則時, 介面會註明尚未計入成就獎勵
- 等級與經驗值需分別修改. 本版不提供新增/刪除角色, 任意裝備與詞綴生成, DLC 解鎖或存檔版本轉換
- 已驗證存檔解析, 資料保留與匯出. **尚未完成輸出存檔的遊戲內載入與 Steam Cloud 重新同步驗證.** 詳見 [驗證紀錄](docs/VALIDATION.md)

<details>
<summary>進階設定: 存檔位置與指定安裝路徑</summary>

- 本機存檔: 遊戲安裝資料夾的 `saves/`
- Steam 本機副本: `Steam/userdata/<帳號>/619820/remote/saves/`
- 復原備份: `%LOCALAPPDATA%/HeroesofHammerwatch2/save_backups/`

自動掃描納入 `數字.hps` 與 `數字_備份編號.hps`, 排除 `.hps.bak`. 可按 **重新掃描存檔** 更新清單, 也可手動載入其他命名的檔案. 非數字檔名手動載入後, 預設匯出為 `0.hps`

若自動偵測不到安裝位置, 可指定路徑. 以下使用預設 Steam 安裝位置作為範例:

```powershell
.\HoH2SaveEditor.exe --game-dir "C:\Program Files (x86)\Steam\steamapps\common\Heroes of Hammerwatch 2" --steam-dir "C:\Program Files (x86)\Steam"
```

屬性點數公式為 `(等級 - 1) x 每級點數 + 額外來源 + 成就獎勵 - 手動投入總和`. `picked-*` 儲存投入值, `bonus-stats` 儲存額外來源. Mod 可能改變計算規則. 技術結構詳見 [架構說明](docs/ARCHITECTURE.md)

</details>

### 授權

本專案原創程式碼以 [MIT License](LICENSE) 授權. Gson 依 Apache License 2.0 授權, 可攜版的 Eclipse Temurin runtime 依其 GPLv2 with Classpath Exception 及其他附帶條款授權. 第三方元件不改以 MIT 授權. 詳見 [第三方元件說明](THIRD_PARTY_NOTICES.md), `licenses/` 與可攜版的 `runtime/legal/`

## English

### About

Heroes of Hammerwatch II Save Editor is a local editing tool built with Java and HTML. Its Chinese and English interfaces provide structured editing of town resources, character data, and attribute points, supports tested H2SV v2, v3, and v4 formats, and exports changes as a separate `.hps` file

Save parsing and editing take place on the user's computer. This unofficial project includes no game assets or player saves

### Features

- **Save discovery**: Identify local saves and local Steam Cloud copies, group them by source and profile number, and select the most recently modified file
- **Town and character editing**: Edit town NG+, seven resources, character names, levels, experience, and other existing fields
- **Attribute analysis**: Separate allocated points, elixir bonuses, and extra sources; use installed game rules to calculate accomplishment rewards and remaining points
- **Mastery allocation**: Identify all 11 weapon masteries and allocate them to characters. Other saved unknown masteries retain raw IDs
- **Backpack and stash equipment**: Copy recognized items from any saved backpack, equipped slot or stash into a backpack or existing stash tab. Edit item levels, upgrade levels and Common/Uncommon/Rare/Epic quality, retaining colors and modifiers
- **Chapel balances**: Edit the seven recognized shared donated resource balances without deducting backpack materials
- **Bilingual editing and change review**: Switch between Chinese and English, search fields and values, review edits, and revert changes
- **Data preservation**: Retain unedited blocks and saved adventure data; keep initial character records and checksum-invalid saves read-only
- **Verified export**: Generate a numerically named `.hps`, reparse and verify its data and checksum, and retain the source file

### Installation

Requires 64-bit Windows. Java is included; no separate Java installation is needed

1. Visit [Releases](https://github.com/YuYue71/Heroes-of-Hammerwatch-II-Save-Editor/releases) and get the Windows x64 ZIP for the desired published version. The v0.5.1 asset is named `HoH2SaveEditor-v0.5.1-windows-x64.zip`
2. Regular users should choose the Windows x64 portable archive rather than the source archive
3. Right-click the downloaded ZIP and select **Extract All**
4. Open the extracted `HoH2SaveEditor` folder and double-click `HoH2SaveEditor.exe`
5. The editor opens in your browser. It runs on your computer and does not upload saves

**Extract the ZIP before running the application, and keep the complete folder.** The `app` and `runtime` folders are required. To access it from your desktop, move the entire folder or create a shortcut to the executable

<details>
<summary>Developers: Build from source</summary>

Requires JDK 17 or later and PowerShell. Gson is included for offline builds:

```powershell
.\build.ps1
java -jar .\HoH2SaveEditor.jar
```

Keep `lib/` beside the JAR. The included `pom.xml` supports Maven/IDE use; obtain Maven plugins and dependencies beforehand

For a Windows portable build, run `package-windows.ps1` with Eclipse Temurin JDK 17. For a source folder named `Repo`, Releases is placed alongside it. Use `-OutputRoot` to choose another release directory. Archive the complete application folder, `Releases/v0.5.1/HoH2SaveEditor/`. The source archive does not include a Java runtime

</details>

### Usage

Select **English** in the upper-right corner to use English, or **中文** to switch back to Chinese. The editor remembers your choice and preserves the selected character, tab, and pending edits when switching

#### 1. Choose a save

Close the game and wait for Steam synchronization to finish before opening the editor

The editor lists discovered saves automatically. Check the profile number, source location, and modification time, then select **Open latest** (open latest). Local and Steam saves are listed separately

If your save is missing, select **Open file** (manual load) and choose a `.hps` file. Local saves are normally in the `saves` folder inside the game installation. You can open the game's local files through your Steam library, then open `saves`

#### 2. Edit values

Select **Town and resources** (town and resources) or a character on the left, then enter values in the appropriate fields. Class and specialization labels follow your selected language; player-defined character names remain unchanged

Use **Weapon mastery** to allocate any of the 11 identified weapon masteries or edit its level (0-2147483647, INT32). Other saved unknown masteries retain raw IDs. Masteries share skill points with other skills; the editor does not calculate the final remaining pool or change bonus skill sources automatically

Use **Weapons and equipment** to edit item and upgrade levels. Select a template from any character or stash, choose a destination in the selected section, and add one copy. Item levels use 1-2147483647 and upgrade/additional levels use 0-2147483647, bounded only by INT32. Change Common, Uncommon, Rare or Epic quality on an existing or copied item. Quality changes do not add or reroll modifiers. The installed game script handles upgrades above 50 specially; large values may be adjusted or overflow in-game. Item identity, colors and modifiers remain those of the template. Unknown item shapes are omitted; there is no arbitrary item catalog, modifier generator, deletion or equipment-slot replacement

Use **Chapel donations** under the town section to set donated resource balances. These balances support revival and donation-derived titles; they are not lifetime donation totals. Backpack materials are not deducted

Added items are tracked as one change per destination container. Reverting that container also reverts later edits inside it. Other containers and scalar fields can be reverted separately

Select **Change review** (change review) to compare original and edited values. Revert one change or all changes if needed. Edits stay in the editor until export; the source save is not overwritten

#### 3. Download the edited save

Select **Export .hps** (export) in the upper-right corner. Your browser downloads the file, usually to your computer's **Downloads** folder

For example, opening `1000_6.hps` produces `1000.hps`. If the browser adds a suffix such as `(1)`, rename the file to a numeric name such as `1002.hps` before importing it into the game

#### 4. Use the save in-game

For your first edit, keep the original profile and add a new profile number:

1. Open `saves` inside the game installation
2. Choose an unused number. For example, use `1002` only if neither `1002.hps` nor rotation files starting with `1002_` exist
3. Rename the downloaded file to `1002.hps` and copy it into `saves`
4. Start the game and select the added profile through **Save Profiles**

To replace an existing profile, close the game first. For profile `1000`, move the original `1000.hps`, rotation files such as `1000_1.hps` and `1000_2.hps`, and their `.bak` copies to another folder as a backup. Then put the edited `1000.hps` in their place. Keep other profiles unchanged

**Steam Cloud users**: The editor displays the source directory below the editing panel. Cloud copies are stored separately from the game installation's `saves` folder. Before replacing a cloud copy directly, pause this game's Steam Cloud synchronization in its Steam properties; restore synchronization after checking the result in-game. Alternatively, add a local profile using the steps above, then copy it to the cloud through Save Profiles

When finished, select **Stop editor** (stop editor), then close the browser tab

#### Things to know

- **Latest means file modification time**. Copying files or clock differences can affect ordering. Check the displayed source and time. The editor does not automatically switch to an older file if the latest cannot be parsed
- **Allocated points are not final in-game attributes**. Class, level growth, elixirs, equipment, and buffs also contribute. The UI indicates when accomplishment rewards cannot be included because installed rules are unavailable
- Edit level and experience separately. This version does not create/delete characters, generate arbitrary equipment or modifiers, unlock DLC, or convert save versions
- Parsing, data preservation, and export have been verified. **In-game loading and Steam Cloud resynchronization of exported saves have not been verified.** See [validation notes](docs/VALIDATION.md)

<details>
<summary>Advanced: Save locations and installation paths</summary>

- Local saves: `saves/` inside the game installation
- Local Steam copies: `Steam/userdata/<account>/619820/remote/saves/`
- Recovery backups: `%LOCALAPPDATA%/HeroesofHammerwatch2/save_backups/`

Scanning includes `number.hps` and `number_backup-number.hps`, excluding `.hps.bak`. Use **Rescan saves** (rescan) to refresh the list or manually load files with other names. Manually loaded files with nonnumeric names default to `0.hps` on export

If installation discovery fails, provide paths explicitly. This example uses the default Steam location:

```powershell
.\HoH2SaveEditor.exe --game-dir "C:\Program Files (x86)\Steam\steamapps\common\Heroes of Hammerwatch 2" --steam-dir "C:\Program Files (x86)\Steam"
```

Remaining points follow `(level - 1) x points per level + extra source + accomplishment rewards - allocated total`. `picked-*` stores allocations and `bonus-stats` stores the extra source. Mods may change these rules. See [architecture](docs/ARCHITECTURE.md) for implementation details

</details>

### License

Original project code is licensed under the [MIT License](LICENSE). Gson uses Apache License 2.0. The portable Eclipse Temurin runtime uses GPLv2 with the Classpath Exception and its accompanying terms. Third-party components are not relicensed under MIT. See [third-party notices](THIRD_PARTY_NOTICES.md), `licenses/`, and the portable runtime's `runtime/legal/` directory
