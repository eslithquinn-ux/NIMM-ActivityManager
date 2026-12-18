<div align="center">

# Nimmerland Activity Manager

Review inactive whitelist entries and protect exempt players before cleanup.

`1.0.0-alpha` · `NeoForge 21.1.265` · `Java 21` · `Server only`

[**First run**](#first-run) · [**Commands**](#commands) · [**Configuration**](#configuration) · [**Build**](#build)

</div>

## First run

1. Back up `whitelist.json` and place the mod JAR in the server’s `mods/` directory.
2. Start the server and run `/activity check`. The default threshold is **30 days**. Automatic cleanup starts disabled.
3. Review the list and add exemptions. Run `/activity cleanup` for a final preview.

> [!WARNING]
> `/activity cleanup confirm` recalculates eligibility and removes qualifying players from the whitelist. Before removing entries, the mod copies the whitelist to `<world>/data/activity-backups/`. Player saves stay in place.

## Commands

All commands require permission level **3** or higher.

| Command | Effect |
| --- | --- |
| `/activity check [days]` | Preview inactive players. A custom threshold applies only to this check. |
| `/activity info <player>` | Show the last recorded activity for a whitelisted player. |
| `/activity exempt add <player>` | Exempt a name or UUID. |
| `/activity exempt remove <player>` | Remove an exemption. |
| `/activity exempt list` | List explicit exemptions. |
| `/activity cleanup` | Preview the configured cleanup. |
| `/activity cleanup confirm` | Apply the configured cleanup. |
| `/activity reload` | Reload the configuration and schedule a check in one minute. |

## Configuration

Edit `config/nimmerland-activity.json`. The server skips online players and checks explicit exemptions by name or UUID.

| Setting | Default | Purpose |
| --- | --- | --- |
| `automaticCleanup` | `false` | Allow scheduled whitelist removals. |
| `inactivityDays` | `30` | Minimum time since recorded activity. |
| `checkIntervalHours` | `24` | Time between checks after the first check. |
| `newPlayerGraceDays` | `30` | Minimum grace period for players without a save file. The longer threshold wins. |
| `exemptOperators` | `true` | Protect server operators. |
| `exemptPlayers` | `[]` | Additional names or UUIDs to protect. |

The first scheduled check runs about one minute after startup. The mod records logins and logouts in `<world>/data/nimmerland-activity.json`. For existing players without a record, it uses the player save’s modification time when available.

## Build

Run `gradle build --no-daemon` with Java 21 and Gradle 8.12. Find the JAR in `build/libs/` or see the [build workflow](.github/workflows/build.yml).
