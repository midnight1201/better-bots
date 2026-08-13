# Better Bots

A [Carpet](https://github.com/gnembon/fabric-carpet) extension that adds owner-linked fake players (`/bot`) as an alternative to `/player`.

Requires Minecraft 26.2, Java 25, Fabric Loader, Fabric API, and Carpet.

## Setup

1. Enable the Carpet rule: `/carpet betterBots true`
2. This forces `commandPlayer` off. The two rules cannot be on at the same time.
3. Enabling `betterBots` disconnects existing fake players.

| Rule | Default | Notes |
| --- | --- | --- |
| `betterBots` | `false` | Survival/command. Turns on `/bot`. |
| `botTimeout` | `12` | Hours an owner can be offline in multiplayer before their bot logs out. `0` disables the timeout. Allowed range 0–1024. |

Each player can have one bot. In multiplayer the bot stays online if the owner logs out (until `botTimeout`). In singleplayer the bot leaves with the owner.

`/bot join` respawns at the bot's last disconnect position. The first join uses your current position.

Bot names, spawn points, color, and mask are saved per world.

## Commands

All `/bot` commands require `betterBots` to be enabled. Only real players can use them; they always control your own bot.

### Lifecycle

| Command | Usage |
| --- | --- |
| `/bot join` | Spawn your bot. Auto-names it from your name if you have not set one. |
| `/bot leave` | Disconnect your bot. |
| `/bot name <name>` | Set or rename the bot. Must be a valid player name. |

### Spawns

Spawn labels are sanitized into valid player names (spaces become `_`, invalid characters are stripped). `/bot spawn at` also renames the bot to that label.

| Command | Usage |
| --- | --- |
| `/bot spawn set <name>` | Save your current position as a named spawn. |
| `/bot spawn remove <name>` | Delete that spawn. |
| `/bot spawn at <name>` | Leave (if online) and rejoin at that spawn, renamed to `<name>`. Applies that spawn's mask if one is set. |

### Appearance

Bots spawn with a random shirt color. Wide arms and skin overlay layers are enabled.

**Colors:** `black`, `blue`, `gray`, `green`, `orange`, `pink`, `purple`, `red`, `white`, `yellow`

**Masks:** `bedrock`, `bee`, `blaze`, `chick`, `chicken`, `cobble`, `cow`, `creeper`, `dirt`, `drowned`, `enderman`, `fox`, `ghast`, `guardian`, `husk`, `illager`, `iron`, `log`, `magma`, `mooshroom`, `moss`, `obsidian`, `pig`, `piglin`, `sand`, `sheep`, `skeleton`, `slime`, `spider`, `stone`, `villager`, `wiskel`, `witch`, `wither`, `ziglin`, `zombie`

| Command | Usage |
| --- | --- |
| `/bot color <color>` | Set the bot's shirt color (persistent). |
| `/bot mask <mask> <name>` | Stamp an 8×8 mask on the head base layer and attach it to spawn `<name>`. `/bot spawn at <name>` applies it. |

### Actions

These match Carpet `/player` actions, but always target your bot.

Timed actions (`use`, `attack`, `jump`, `drop`, `dropStack`, `swapHands`) accept:

- *(none)* / `once` — run once
- `continuous` — keep doing it
- `interval <ticks>` — repeat every N ticks

| Command | Usage |
| --- | --- |
| `/bot stop` | Stop all actions and movement. |
| `/bot use [once\|continuous\|interval <ticks>]` | Use item / interact. |
| `/bot attack [once\|continuous\|interval <ticks>]` | Attack or break blocks. |
| `/bot jump [once\|continuous\|interval <ticks>]` | Jump. |
| `/bot drop [once\|continuous\|interval <ticks>]` | Drop one item from the selected slot. |
| `/bot drop all\|mainhand\|offhand\|<slot>` | Drop one item from that slot (`slot` is 0–40). |
| `/bot dropStack [once\|continuous\|interval <ticks>]` | Drop a full stack from the selected slot. |
| `/bot dropStack all\|mainhand\|offhand\|<slot>` | Drop a full stack from that slot. |
| `/bot swapHands [once\|continuous\|interval <ticks>]` | Swap mainhand and offhand. |
| `/bot hotbar <1-9>` | Select a hotbar slot. |
| `/bot sneak` | Start sneaking. |
| `/bot unsneak` | Stop sneaking. |
| `/bot move` | Stop walking. |
| `/bot move forward\|backward\|left\|right` | Walk in that direction. |
| `/bot look north\|south\|east\|west\|up\|down` | Face a direction. |
| `/bot look at <pos>` | Look at a position. |
| `/bot look <rotation>` | Look at a yaw/pitch. |
| `/bot turn left\|right\|back` | Turn 90° / 180°. |
| `/bot turn <rotation>` | Turn by a relative rotation. |
| `/bot mount [anything]` | Mount the nearest rideable (or any nearby entity). |
| `/bot dismount` | Dismount. |

## License

MIT. See [LICENSE.txt](LICENSE.txt).
