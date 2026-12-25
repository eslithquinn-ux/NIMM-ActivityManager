# Technical notes

How activity is recorded, and how to build the mod.
For normal use, the [README](README.md) is enough.

## How activity is recorded

The mod records logins and logouts in `<world>/data/nimmerland-activity.json`. For existing players without a record, it uses the player save's modification time when available. For players without a save file, the longer of `inactivityDays` and `newPlayerGraceDays` counts.

The first scheduled check runs about one minute after startup, and again one minute after `/activity reload`. Online players are skipped. `/activity cleanup confirm` works out again who is inactive before it removes anyone.

A player taken off by a cleanup gets the record `-1`. If they are whitelisted again, their time starts from the next check instead of the old date, so they are not removed right away.

## Performance

UUIDs and names come straight from the loaded whitelist (a small access transformer opens `StoredUserEntry.getUser`). Up to 1.0.0-alpha the names went through the profile cache, which asks Mojang's web service on the server thread for every name it has forgotten, exactly the players who have been away. This also skipped players who changed their name. Between checks the mod only compares the clock.

## Build

Run `gradle build --no-daemon` with Java 21 and Gradle 8.12. Find the JAR in `build/libs/` or see the [build workflow](.github/workflows/build.yml).
