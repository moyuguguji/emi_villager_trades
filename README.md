# EMI Villager Trades

[中文](#中文简介) | [English](#english)

---

## 中文简介

适用于 **Minecraft 1.21.1 (NeoForge 21.1.267)** 的 **[EMI](https://modrinth.com/mod/emi)** 附属模组，直接在 EMI 中展示村民与流浪商人的交易配方。

### 主要功能
- **完整的原版与模组交易覆盖**：
  - 通过 Mixin 访问器解析全部原版 `VillagerTrades.ItemListing` 实现（含附魔书及精确绿宝石价格区间、随机附魔装备、药水箭、探险家/藏宝图、染色皮革甲、迷之炖菜、群系专属交易以及 1.21.1 交易重平衡实验性交易池）。
  - 自动提取 NeoForge `BasicItemListing` 与第三方模组自定义 `ItemListing`，并提供安全模拟回退。
- **工作站与实体集成**：
  - 自动解析原版及模组村民职业的工作站点方块（`PoiType`），并注册为 EMI 工作站/催化剂。
- **丰富的 EMI 配方卡片**：
  - 展示职业名称、交易等级着色（新手 → 大师 / 普通 & 稀有）、群系限制、工作站槽位、输入/输出槽位、最大交易次数、村民经验、价格区间与价格倍率提示。
- **联机与单机就绪**：
  - 服务端提取交易并通过 `SyncVillagerTradesPayload` 在玩家加入和 `/reload` 时同步；连接未安装本模组的服务端时自动回退为客户端解析。
- **可配置项（`config/emi_villager_trades-client.toml` & `config/emi_villager_trades-common.toml`）**：
  - 开关村民 / 流浪商人交易显示；
  - 切换统一标签页或按职业分标签页；
  - 开关附魔书与药水箭展开显示。

### 构建与运行
```powershell
.\gradlew.bat build
.\gradlew.bat test
.\gradlew.bat runClient
```

### 许可证
本项目采用 [CC BY-NC-SA 4.0](https://creativecommons.org/licenses/by-nc-sa/4.0/) 协议开源，详见 [LICENSE](LICENSE)。

---

## English

An **[EMI](https://modrinth.com/mod/emi)** addon mod for **Minecraft 1.21.1** (**NeoForge 21.1.267**) that displays Villager and Wandering Trader trade offers directly inside EMI.

### Features

- **Complete Vanilla & Modded Trade Coverage**:
  - Parses all vanilla `VillagerTrades.ItemListing` implementations via Mixin accessors (including enchanted books with exact emerald price ranges, randomly enchanted gear, brewable tipped arrows, explorer/treasure maps, dyed leather armor, suspicious stews, biome-specific trades, and 1.21.1 Trade Rebalance experimental pools).
  - Automatically extracts NeoForge `BasicItemListing` and custom third-party modded `ItemListing` implementations with safe simulation fallback.
- **Workstation & Entity Integration**:
  - Automatically resolves job site blocks (`PoiType`) for vanilla and modded villager professions and registers them as EMI workstations/catalysts.
- **Rich EMI Recipe Card**:
  - Displays profession name, color-coded trade level (Novice → Master / Common & Rare), biome restriction (if any), workstation slot, both input slots, output slot(s), max uses, villager XP, price range, and price multiplier tooltips.
- **Multiplayer & Singleplayer Ready**:
  - Server-side trade extraction with optional NeoForge payload synchronization (`SyncVillagerTradesPayload`) on player join and `/reload`, plus automatic client-side fallback when connected to unmodded servers.
- **Configurable (`config/emi_villager_trades-client.toml` & `config/emi_villager_trades-common.toml`)**:
  - Toggle villager trades / wandering trader trades.
  - Switch between a unified Villager Trades tab or separate tabs per profession.
  - Toggle enchanted book expansion and tipped arrow expansion.

### Build & Run

```powershell
.\gradlew.bat build
.\gradlew.bat test
.\gradlew.bat runClient
```

### License
Licensed under [CC BY-NC-SA 4.0](https://creativecommons.org/licenses/by-nc-sa/4.0/). See [LICENSE](LICENSE) for details.
