# EMI Villager Trades

An **EMI** addon mod for **Minecraft 1.21.1** (**NeoForge 21.1.267**) that displays Villager and Wandering Trader trade offers directly inside EMI.

## Features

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

## Build & Run

```powershell
.\gradlew.bat build
.\gradlew.bat test
.\gradlew.bat runClient
```
