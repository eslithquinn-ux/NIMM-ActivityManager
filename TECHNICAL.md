# Technical notes

How activity is recorded, and how to build the mod.
For normal use, the [README](README.md) is enough.

## How activity is recorded

The mod records logins and logouts in `<world>/data/nimmerland-activity.json`. For existing players without a record, it uses the player save's modification time when available. For players without a save file, the longer of `inactivityDays` and `newPlayerGraceDays` counts.

The first scheduled check runs about one minute after startup, and again one minute after `/activity reload`. Online players are skipped. `/activity cleanup confirm` works out again who is inactive before it removes anyone.

## Build

Run `gradle build --no-daemon` with Java 21 and Gradle 8.12. Find the JAR in `build/libs/` or see the [build workflow](.github/workflows/build.yml).
