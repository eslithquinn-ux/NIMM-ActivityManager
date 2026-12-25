<p align="center">
  <img src="src/main/resources/nimmerland_activity_icon.png" alt="Nimmerland Activity Manager icon" width="128">
</p>

# Nimmerland Activity Manager

Finds players who have been away for a long time and takes them off the whitelist when you say so.

`1.0.1-alpha` · `Minecraft 1.21.1` · `NeoForge 21.1` · `Server only`

## How to use it

1. Back up `whitelist.json`.
2. Download the `.jar` from [Releases](https://github.com/eslithquinn-ux/NIMM-ActivityManager/releases), put it in the server's `mods` folder and start the server.
3. Run `/activity check` to see who has been away for 30 days or more. Nothing is removed yet.
4. Protect players who should stay with `/activity exempt add <player>`.
5. Run `/activity cleanup` for a last look, then `/activity cleanup confirm` to remove them.

Only the whitelist changes. Player saves stay, and the old whitelist is copied to `<world>/data/activity-backups/` first. A player you whitelist again later starts fresh.

## Commands

For operators (permission level 3).

| Command | What it does |
|---|---|
| `/activity check [days]` | Show inactive players, with your own number of days if you like |
| `/activity info <player>` | Show when a player was last active |
| `/activity exempt add <player>` / `remove <player>` | Protect a player, or stop protecting them |
| `/activity exempt list` | Show protected players |
| `/activity cleanup` | Show who would be removed |
| `/activity cleanup confirm` | Remove them from the whitelist |
| `/activity reload` | Load changed settings |

## Settings

In `config/nimmerland-activity.json`:

| Setting | Default | Meaning |
|---|---|---|
| `automaticCleanup` | `false` | Remove inactive players without asking |
| `inactivityDays` | `30` | Days away before a player counts as inactive |
| `checkIntervalHours` | `24` | Hours between checks |
| `newPlayerGraceDays` | `30` | Extra time for players who never joined |
| `exemptOperators` | `true` | Always protect operators |
| `exemptPlayers` | `[]` | Other players to protect |

[Technical notes](TECHNICAL.md) · [Licence (MIT)](LICENSE)
