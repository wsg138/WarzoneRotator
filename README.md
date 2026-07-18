# WarzoneRotator

[![Build](https://github.com/wsg138/WarzoneRotator/actions/workflows/build.yml/badge.svg)](https://github.com/wsg138/WarzoneRotator/actions/workflows/build.yml)
[![Codacy Analysis](https://github.com/wsg138/WarzoneRotator/actions/workflows/codacy.yml/badge.svg)](https://github.com/wsg138/WarzoneRotator/actions/workflows/codacy.yml)
[![Codacy Badge](https://app.codacy.com/project/badge/Grade/e081750fef7a495db5be1ef746db14a6)](https://app.codacy.com/gh/wsg138/WarzoneRotator/dashboard?utm_source=gh&utm_medium=referral&utm_content=&utm_campaign=Badge_grade)

WarzoneRotator is a Paper plugin that cycles through configurable combat metas in a WorldGuard region. Each rotation can disable selected Minecraft materials, broadcast a transition message, and expose its state through PlaceholderAPI.

| Download | Version | Build | Runtime |
| --- | --- | --- | --- |
| [WarzoneRotator.jar](https://github.com/wsg138/WarzoneRotator/releases/download/v1.0.0/WarzoneRotator.jar) | [v1.0.0](https://github.com/wsg138/WarzoneRotator/releases/tag/v1.0.0) | [Passing](https://github.com/wsg138/WarzoneRotator/actions/runs/29632502795) | Java 17 / Paper 1.20.4 |

The JAR above is the stable release download. New commits also produce a downloadable artifact in the [Build workflow](https://github.com/wsg138/WarzoneRotator/actions/workflows/build.yml).

## Features

- Time-based rotation cycling.
- Manual rotation changes with `/warzone force`.
- WorldGuard region enforcement.
- Permission-based bypass for staff and administrators.
- Reloadable `config.yml`.
- PlaceholderAPI values for the active meta and remaining time.
- Gradle Shadow packaging for a server-ready JAR.
- GitHub Actions build artifacts on every `main` build.
- GitHub release JARs created from version tags.
- Optional Codacy analysis and quality-grade badge.

## Requirements

- Paper 1.20.4 or a compatible 1.20 server.
- Java 17.
- WorldGuard 7.0.9 or a compatible release.
- PlaceholderAPI is optional and required only for placeholders.

WorldEdit is required by WorldGuard and is normally installed alongside it. The plugin declares WorldGuard as a hard dependency and PlaceholderAPI as a soft dependency.

## Installation

1. Download `WarzoneRotator.jar` from the repository's [latest release](https://github.com/wsg138/WarzoneRotator/releases/latest). For unreleased commits, download the `WarzoneRotator` artifact from the [Build workflow](https://github.com/wsg138/WarzoneRotator/actions/workflows/build.yml).
2. Place the JAR in the server's `plugins/` directory.
3. Start the server once to create `plugins/WarzoneRotator/config.yml`.
4. Create or verify the WorldGuard region named `warzone`.
5. Adjust the configuration and run `/warzone reload`.

## Configuration

The default configuration contains two rotations:

```yaml
target-region: "warzone"

rotations:
  meta-1:
    display-name: "&cMelee Restricted"
    duration: 3600
    disabled-items:
      - MACE
      - TRIDENT
      - WIND_CHARGE
    message: "&8[&c!&8] &cThe Meta has rotated!"
```

`target-region` is matched against WorldGuard region IDs without regard to case. `duration` is measured in seconds. Items listed in `disabled-items` are matched to Bukkit `Material` names. Invalid material names are logged and ignored when the configuration loads. Messages and display names support `&` color codes.

## Commands

| Command | Description | Permission |
| --- | --- | --- |
| `/warzone` | Show available commands | None |
| `/warzone info` | Show the active meta, remaining time, and disabled items | `warzonerotator.command.info` |
| `/warzone force` | Advance to the next rotation immediately | `warzonerotator.command.force` |
| `/warzone reload` | Reload `config.yml` and reset rotation timing | `warzonerotator.command.reload` |

The aliases `/warzonerotator` and `/wzr` are also available.

## Permissions

- `warzonerotator.admin` grants all plugin permissions and defaults to server operators.
- `warzonerotator.command.info` defaults to true.
- `warzonerotator.command.force` defaults to operators.
- `warzonerotator.command.reload` defaults to operators.
- `warzonerotator.bypass` prevents rotation restrictions for the player and defaults to false.

## Placeholders

When PlaceholderAPI is installed, the `warzone` expansion provides:

| Placeholder | Result |
| --- | --- |
| `%warzone_current_meta%` | Active rotation display name |
| `%warzone_time_left%` | Remaining time as `MM:SS` or `HH:MM:SS` |
| `%warzone_time_left_words%` | Remaining time such as `1h 5m 20s` |
| `%warzone_time_left_seconds%` | Remaining time in seconds |

## Building locally

The project uses Kotlin and Gradle. Java 17 and Gradle 8.10 or newer are recommended.

```bash
gradle build
```

The regular shaded JAR is written to `build/libs/` with an `-all.jar` suffix. The release packaging task creates the stable filename used by GitHub releases:

```bash
gradle releaseJar
```

This writes `build/libs/WarzoneRotator.jar`. Build outputs are intentionally ignored by Git and should not be committed.

## GitHub Actions and releases

The `Build` workflow runs on pushes to `main` and pull requests targeting `main`. It compiles the plugin and stores the shaded JAR as a workflow artifact.

To publish a downloadable release JAR, push a version tag:

```bash
git tag v1.0.0
git push origin v1.0.0
```

The `Package release` workflow builds `WarzoneRotator.jar` and attaches it to a GitHub release. The repository's [latest release page](https://github.com/wsg138/WarzoneRotator/releases/latest) always provides the current stable download.

## License

This project is licensed under the GNU General Public License v3.0. See [LICENSE](LICENSE) for the full terms.
