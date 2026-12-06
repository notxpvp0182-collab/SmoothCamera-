# Smooth Camera

Client-side Fabric mod for **Minecraft 1.21.11** that smooths camera motion, transitions and first-person animations without changing gameplay.

Requires [Fabric API](https://modrinth.com/mod/fabric-api). [Mod Menu](https://modrinth.com/mod/modmenu) is optional.

## Features

- Smooth rotation, F5 perspective, ender-pearl teleport, step height, sprint FOV, damage tilt, hand/equip
- Bed enter/leave blend (position + rotation)
- Circular rotating **Nether portal** transition synced to dimension loading
- **End arrival** falling transition
- Shield, bow, crossbow, spear and totem animations
- Category-based settings screen, direct **Open Settings keybind** (unbound by default)
- GitHub release update notification (never auto-installs)

## Settings

Open it with the *Open Smooth Camera Settings* keybind (Options > Controls > Key Binds > Smooth Camera), or through Mod Menu.
Config file: `config/smoothcamera.json`. Existing settings are kept when updating.

## Compatibility

Smooth Camera only adds visual offsets and never alters gameplay. It yields to vanilla cinematic camera and to any non-player camera entity (freecam, replay, spectate). With *Auto-yield* on, it also backs off from the overlapping effect when it detects Better Combat (spear thrust), Camera Overhaul or RealCamera (damage tilt / camera position). If an internal effect keeps failing, the mod switches itself off until the next world join instead of crashing.

These rules are conservative and **have not been verified against every mod version**. Please report conflicts with the mod list and log.

## Building

Requires JDK 21.

```
gradle wrapper --gradle-version 9.2.1   # once; commit gradlew, gradlew.bat and gradle/wrapper/*
./gradlew build                         # compiles, runs tests, produces build/libs/smoothcamera-<version>+mc1.21.11.jar
bash scripts/verify_jar.sh              # validates the jar contents
```

## CI/CD

| Workflow | Trigger | What it does |
|---|---|---|
| `ci.yml` | push to `main`, pull requests | build, test, verify jar, upload artifact. **Never publishes a release.** |
| `release.yml` | push a tag `vX.Y.Z`, or manual run with a version | validates the version against `gradle.properties` and `CHANGELOG.md`, builds, tests, verifies the jar, then (only if all that passed) creates the GitHub Release with the jar and notes |

To release: bump `mod_version` in `gradle.properties`, add a `## [X.Y.Z]` section to `CHANGELOG.md`, merge to `main`, then either push tag `vX.Y.Z` or run the *Release* workflow manually.

## License

MIT, see `LICENSE`.
