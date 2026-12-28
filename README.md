<!-- [![Join the Discord](https://img.shields.io/discord/1487928162636533871?label=Join%20the%20Discord&logo=discord&color=5865F2&logoColor=white)](https://discord.gg/R5NdTVRDpb) -->

> [!WARNING]
> This is NOT the official DRT so if you download the mod from this repo, please DO NOT report any bugs to upstream.

# DungeonRunTracker [DRT]

A Hypixel SkyBlock Fabric mod that tracks Catacombs and Kuudra runs, chest loot, and profit.

**Integrated build:** `v2026.12.27-4` (`2026.12.27-4+26.1.2` / `2026.12.27-4+26.2` / `2026.12.27-4+26.3`)

## Screenshots

![DRT Loot Screen](assets/DRT_Loot_Showcase.png)

## Features

- **Unified DRT window** with Overview, Runs, Loot, Overlay, and Settings tabs
- **Run tracking** for Catacombs floors and Kuudra tiers, including timing and completions
- **Loot logging** for reward chests, with cost, items, profit, ROI, profit/run, profit/hour, average run time, and run association
- **Croesus support** for run linking, profit overlay with a draggable position editor, and reward-chest browsing in the Dungeon Hub
- **Fancy Menu** (optional) replaces reward-chest inventories with DRT's reward panel
- **Live pricing** from the Vyriv v2 price API, with separate bazaar and auction data, valuation confidence, and freshness checks
- **HUD overlays** with presets, custom layouts, scale, visibility modes, and moveable positioning
- **Themes** for the DRT window, with discovery of user-added theme files
- **Statistics Sharing** uploads DRT-captured runs and chests to Vyriv services when enabled
- **First-run setup** covers faction, profit options, Fancy Menu, Croesus overlay, and sharing preferences
- **Signed shared updates** for DRT and BetterPV, with manual confirmation, integrity checks, backups, and multiplayer-instance locks
<!-- - **Bug reports** from chat links via `/drt debug` helpers -->

## Commands

| Command | Opens |
|---|---|
| `/drt` | Overview |
| `/drt runs` | Runs |
| `/drt loot` | Loot |
| `/drt overlay` | Overlay settings |
| `/drt config` / `/drt settings` | Settings |
| `/drt export` | Copies a single-use export code to your clipboard |
| `/drt import <code> combine` | Prepares a merge with local history |
| `/drt import <code> override` | Prepares a replacement of local history |

Click the chat warning's confirmation link or repeat the import command within 60 seconds.

<!-- When DRT reports a tracking issue in chat, its links use `/drt debug` commands to open or export the bug report. -->

The HUD is hidden while chat is open. In the player inventory it is drawn above the inventory background, and its shortcuts are clickable: click `DRT` to cycle visibility modes, click the floor to cycle floors, and click profit to open Loot.

## Installation

1. Install [Fabric Loader](https://fabricmc.net/use/installer/) for Minecraft **26.1.2**, **26.2**, or **26.3**
2. Install [Fabric API](https://modrinth.com/mod/fabric-api)
3. Drop the matching jar into your `mods/` folder:
   - `DungeonRunTracker-2026.12.27-4+26.1.2.jar`
   - `DungeonRunTracker-2026.12.27-4+26.2.jar`
   - `DungeonRunTracker-2026.12.27-4+26.3.jar`

## Requirements

- Minecraft 26.1.2, 26.2, or 26.3
- Fabric Loader 0.19.3+ (26.1.2 / 26.2) or 0.20.1+ (26.3)
- Fabric API
- Java 25+

## Bug reports

<!-- Report issues in Discord with the Minecraft version, DRT jar name, and the `/drt debug` export when DRT posts a tracking report link. -->
Report issues in [GitHub Issue](https://github.com/NotKeKe/DRT/issues).
DO NOT use `/drt debug`
