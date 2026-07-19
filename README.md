# WarzoneRotator

[![Build](https://github.com/wsg138/WarzoneRotator/actions/workflows/build.yml/badge.svg)](https://github.com/wsg138/WarzoneRotator/actions/workflows/build.yml)
[![Codacy Analysis](https://github.com/wsg138/WarzoneRotator/actions/workflows/codacy.yml/badge.svg)](https://github.com/wsg138/WarzoneRotator/actions/workflows/codacy.yml)
[![Codacy Grade](https://app.codacy.com/project/badge/Grade/e081750fef7a495db5be1ef746db14a6)](https://app.codacy.com/gh/wsg138/WarzoneRotator/dashboard)

WarzoneRotator is a focused Paper plugin that rotates one WorldGuard warzone through ordered PvP metas. A meta restricts use of configured vanilla materials and controls whether temporary cobweb combat is available. Rotation deadlines and cobweb expirations use persisted real-world timestamps, so restarts, reloads, low TPS, and freezes do not lengthen them.

The current `2.0.0-beta.1` build is a prerelease. It requires Java 21, Paper or Leaf 1.21.11, WorldGuard, WorldEdit, and MaceGuard. PlaceholderAPI is optional.

| Download | Version | Runtime |
| --- | --- | --- |
| [WarzoneRotator.jar](https://github.com/wsg138/WarzoneRotator/releases/download/latest/WarzoneRotator.jar) | rolling `main` prerelease | Java 21, Paper/Leaf 1.21.11 |

## Installation

1. Install WorldEdit and WorldGuard, and optionally PlaceholderAPI.
2. Put `WarzoneRotator.jar` in `plugins/` and start the server.
3. Set `region.world` and `region.id` in `plugins/WarzoneRotator/config.yml`.
4. Run `/warzone validate`, then `/warzone reload`.

WorldGuard is a hard dependency. The plugin supports exactly one configured region in one world.

## Configuration

The commented default [config.yml](src/main/resources/config.yml) is the complete reference. Durations accept `30s`, `15m`, `2h`, `1h 30m`, or a legacy integer number of seconds. Rotations run sequentially in YAML order and may be added without a fixed limit.

Each rotation has a stable key, MiniMessage `display-name`, `description`, positive `duration`, `cobwebs-allowed`, `disabled-items`, `start-message`, and optional `end-message` or `warning-message`. `SPEAR` expands to all seven 1.21.11 spear tiers; explicit names such as `IRON_SPEAR` also work.

Global options:

- `rotation.warning-times`: positive warning thresholds. Values not shorter than a particular meta are skipped with a warning.
- `messages.blocked-message-cooldown`: per-player/per-material denial cooldown; zero disables rate limiting.
- `messages.warning-audience` and `transition-audience`: `global` or `warzone`.
- `cobwebs.clear-after`: positive temporary cobweb lifetime.
- `cobwebs.clear-on-meta-change`: clear tracked webs when entering a no-cobweb meta.
- `cobwebs.clear-on-disable`: safely clear loaded tracked webs during normal shutdown.

Player text uses MiniMessage. Edit `messages.yml` for denial and warning text. Available message tags are `<meta>`, `<meta_id>`, `<item>`, `<time_left>`, `<changes_at>`, `<next_meta>`, and `<cobweb_clear_time>`.

### Pearl/cobweb invariant

A meta may disable ender pearls only while cobwebs are available. This prevents a meta from removing both escape options. Startup, validation, reload, and administrative activation all use validated immutable rotations. Invalid input is rejected with:

```text
Rotation "web-lock" is invalid: ENDER_PEARL cannot be disabled while cobwebs are unavailable.
```

## Commands and permissions

`/warzone` is the same summary as `/warzone info`. Aliases `/warzonerotator` and `/wzr` are preserved.

| Command | Permission | Default |
| --- | --- | --- |
| `/warzone [info]` | `warzonerotator.command.info` | everyone |
| `/warzone items` | `warzonerotator.command.items` | everyone |
| `/warzone next` | `warzonerotator.command.next` | everyone |
| `/warzone skip` | `warzonerotator.command.skip` | op |
| `/warzone force` | `warzonerotator.command.force` | op |
| `/warzone set <id>` | `warzonerotator.command.set` | op |
| `/warzone extend <duration>` | `warzonerotator.command.extend` | op |
| `/warzone reload` | `warzonerotator.command.reload` | op |
| `/warzone validate` | `warzonerotator.command.validate` | op |
| `/warzone debug` | `warzonerotator.command.debug` | op |

`warzonerotator.admin` grants every command permission and `warzonerotator.bypass`. Bypass permits restricted actions and cobweb placement.

## Placeholders

The persistent `warzone` expansion provides:

```text
%warzone_current_meta%          %warzone_current_meta_id%
%warzone_description%           %warzone_time_left%
%warzone_time_left_words%       %warzone_time_left_seconds%
%warzone_changes_at%            %warzone_next_meta%
%warzone_next_meta_id%          %warzone_disabled_items%
%warzone_disabled_items_count%  %warzone_cobwebs_allowed%
%warzone_cobweb_clear_time%
```

Values are plain text for compatibility with TAB scoreboards, holograms, and menu plugins. Example TAB text: `Meta: %warzone_current_meta% (%warzone_time_left_words%)`.

## Persistence and reloads

`state.yml` stores the active ID, original start/end timestamps, next ID, emitted warnings, and coordinate-keyed cobweb expirations. Writes go through a flushed temporary file, keep `state.yml.bak`, and use an atomic replacement where supported. An invalid state file is preserved as a timestamped `.bak` before safe fallback.

Startup advances across every elapsed offline rotation but announces only the resulting live transition. Unexpired webs retain their deadlines; expired tracked cobwebs are removed without drops after verifying the block is still a cobweb. Missing worlds are warned about and their records remain recoverable.

Reload is transactional: the candidate file is fully parsed and validated, and a loaded WorldGuard region is verified before any live value changes. A failed reload leaves the active timer, settings, scheduler, and cobweb records untouched. A successful reload preserves the active deadline when its ID remains; removing that ID selects the first configured rotation and logs the change.

## MaceGuard and WorldGuard setup

MaceGuard remains the build authority. WarzoneRotator supplies only the current temporary-cobweb decision through MaceGuard's `WARZONE_ROTATOR` cobweb policy. Do not grant broad cobweb placement in MaceGuard.

The broad WorldGuard warzone must not deny `build`, `block-place`, or `block-break`; use `passthrough allow` there so MaceGuard can apply its selective rules. KOTH and other immutable regions may keep those deny flags and should also set `warzonerotator-cobwebs deny`. Item limits still apply throughout the configured warzone, including KOTH.

```yaml
- name: warzone
  priority: 10
  world: world
  min: { x: -130, y: -60, z: -130 }
  max: { x: 130, y: 319, z: 130 }
  allow_all_place: false
  allow_all_break: false
  allowed_place: []
  allowed_break: []
  deny_place: []
  cobweb_policy: WARZONE_ROTATOR
  allow_break_replaceable: true
  confine_liquids: true
  block_infinite_sources: false
  ttl_seconds: 0
  full_reset_minutes: 0
  reset_mode: SPARSE_SNAPSHOT
  reset_scope: CHANGED
  weekly_reset: { enabled: true, day: SUNDAY, time: "04:00", timezone: America/Indiana/Indianapolis }
```

## Migration from 1.x

Prototype files without `config-version` are detected as legacy. `target-region`, integer `duration`, and per-rotation `message` are migrated in memory with console warnings; the world defaults to `world`. Copy values into the version 2 layout after validating. Invalid materials are now errors instead of being silently discarded. Legacy metas that disable `ENDER_PEARL` must explicitly enable cobwebs or be corrected before startup.

## Build, test, and release

Use JDK 21 and the checked-in wrapper:

```bash
./gradlew clean check shadowJar
```

`check` runs JUnit 5, ktlint, Detekt, and Kover XML coverage. The server-ready output is `build/libs/WarzoneRotator.jar`. Every push to `main` verifies the build and replaces the rolling `latest` prerelease asset; version tags publish immutable prereleases. Codacy runs separately when `CODACY_PROJECT_TOKEN` is configured.

Manual server testing should cover WorldGuard boundaries, interactions with the server's protection plugins, all projectile consumption paths, PlaceholderAPI reloads, and shutdown while a configured world is unloaded.

## Troubleshooting

- Region unresolved: verify the world is loaded, spelling/case, and WorldGuard region with `/warzone debug`.
- Reload rejected: run `/warzone validate` and read every detailed console error.
- Cobweb placement denied: verify MaceGuard is enabled, the active meta allows cobwebs, and the WorldGuard `warzonerotator-cobwebs` flag is not denied at that block.
- Placeholder text missing: confirm PlaceholderAPI loaded before WarzoneRotator and use `/papi reload` only after both are enabled.

Licensed under GPL-3.0; see [LICENSE](LICENSE).
