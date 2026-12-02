# Party XP Share

Forge 1.20.1 · server-side only (players without the mod can join) · by yoyolegrand

Share mob XP with everyone who helped kill it, and with your party.

## Modes
| Mode | What happens (a mob worth 100 XP) |
|---|---|
| `DAMAGE` | Split by damage dealt: 20% of the damage → 20 XP |
| `EQUAL` | Same share for every participant: 4 players → 25 XP each |
| `HYBRID` | The killer gets `killerBonusPercent` (30% by default), the rest is split by damage |

- **Minimum contribution** (5% by default): one hit and wait gets nothing. It only applies to players who hit the mob.
- **Share radius** and **contribution timeout**: you must stay in the fight.
- **Group bonus** (0% = off by default): extra XP per additional participant.
- **Pets / summons** count for their owner, including summons from other mods (Iron's Spells…); fire, poison, etc. count for the last player who hit the mob.
- **Delivery**: XP orbs on each player, or direct XP. Mending works in both cases.
- **Random rounding**: a 5 XP zombie split between 4 players still gives 5 XP on average.
- **Orb sharing** (off by default): picked-up orbs from any source are split with nearby players (`SPLIT`) or give them a bonus (`BONUS`).
- Mob **blacklist / whitelist** (ids or `#tags`).
- Solo kills are untouched (vanilla drop).
- Only **vanilla experience** is shared. Skill XP from mods like Project MMO is not affected.

Damage tracking is one map lookup per hit, nothing runs every tick.

## Parties and teams
Teammates come from three sources, each can be turned off in `[teams]`:
- **Built-in parties** (no other mod needed): `/partyxp party create [name]`, `invite <player>` (clickable Accept / Decline, 60 s), `accept`, `decline`, `leave`, `kick <player>` (leader only), `info`. Max size `party.maxSize` (8). Saved with the world.
- **FTB Teams** parties, if installed (the personal team FTB gives every player does not count).
- **Vanilla scoreboard teams** (`/team`).

Two players are teammates as soon as one source says so. `[teams] mode`:
- `AUTO` (default): the killer has a group → only teammates share; no group → everybody who helped shares.
- `TEAM_ONLY`: only the killer's teammates share; a player without a group shares with nobody (vanilla drop).
- `OFF`: no team check.

If the killer is not a player (fire, arrow, pet…), the player who dealt the most damage is the reference. Orb sharing and the Wave Survivor support share follow the same rule.

**Party share** (`includeNearbyTeammates = true`): teammates within the share radius get a share even if they did not hit the mob. `EQUAL`: a full equal share each; `DAMAGE` / `HYBRID`: they split `teammateSharePercent` (25%). A kill with a teammate nearby is never a solo kill. In Wave Survivor hordes this replaces the support share for teammates.

## Bosses
Section `[bosses]`: bosses (`#forge:bosses`, Wither, Elder Guardian, Warden by default) use their own rules: `EQUAL` by default, share radius 96, no minimum contribution. Action bar: `(boss · equal share)`.
Wave Survivor horde bosses keep the `[waveSurvivor]` rules unless `overrideWaveSurvivor = true`.

**Ender Dragon**: its XP appears directly as orbs and never goes through the kill split, so it is only shared by **orb sharing** (when enabled).

## Presets
`/partyxp preset casual|fair|competitive` (operators) changes a few key options at once and lists what changed. `/partyxp preset list` describes them.
- `casual`: equal shares, no minimum, group bonus +10% (max 50%), orb sharing, nearby teammates, radius 48.
- `fair`: the default settings.
- `competitive`: by damage, 10% minimum, radius 24, no teammate share, no orb sharing, no group bonus.

Presets never touch the language, mob lists, Wave Survivor or boss settings.

## Statistics and opt-out
- `/partyxp stats`: XP received from sharing, XP given to others on your kills, shared kills, top 3 partners. Operators: `/partyxp stats <player>`, `/partyxp stats reset <player|all>`.
- `/partyxp optout` / `optin`: an opted-out player receives nothing, their kills keep the vanilla drop and their damage does not count for others. Operators can forbid it (`general.allowOptOut`).

## Configuration
`config/partyxpshare-common.toml` — every option is commented and the file reloads when saved.

In game (operators):
```
/partyxp                                  status (everyone)
/partyxp mode damage|equal|hybrid
/partyxp toggle
/partyxp preset casual|fair|competitive|list
/partyxp set <option> <value>             e.g. /partyxp set minContribution 10
/partyxp blacklist add|remove|list <id or #tag>
/partyxp whitelist add|remove|list <id or #tag>
```
Options: `enabled language messages allowOptOut killSharing mode killerBonus minContribution radius timeout groupBonus groupBonusMax pets summonLookup indirectDamage delivery orbSharing orbMode orbBonus orbRadius teams teamMode teammates teammateShare builtInParties ftbTeams vanillaTeams partyMaxSize partyInviteSeconds bosses bossMode bossRadius bossMinContribution bossGroupBonus bossOverrideWs ws wsMode wsRadius wsMinContribution wsSupport wsGroupBonus wsHideMessages`

Everyone: `/partyxp party …`, `/partyxp stats`, `/partyxp optout|optin`.

## Wave Survivor compatibility
Detected automatically, no hard dependency. Horde mobs, bosses and Kingdom units get their own settings:
- `mode`: own mode, or `GLOBAL` to follow the main one
- `shareRadius` (64 by default: arenas are big)
- `supportSharePercent` (10% by default): part of each horde mob's XP goes to nearby players who did not hit it (builders, healers…)
- own minimum contribution and group bonus
- action bar messages hidden during hordes (Wave Survivor uses the action bar)

XP bonuses from Wave Survivor (Shrine gear) are applied before the split.

## Changelog
See [CHANGELOG.md](CHANGELOG.md).

## Build
`./gradlew build` → `build/libs/partyxpshare-1.20.1-<version>.jar`
