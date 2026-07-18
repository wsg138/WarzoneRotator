# Changelog

## 2.0.0-SNAPSHOT

- Replaced tick-counted prototype rotation timing with restart-safe absolute deadlines.
- Added transactional configuration validation, atomic state persistence, and legacy migration warnings.
- Added focused item-use, projectile, placement, and temporary cobweb enforcement.
- Added skip, set, extend, validate, debug, items, and next commands while preserving force and aliases.
- Expanded PlaceholderAPI support and moved player text to Adventure MiniMessage.
- Updated to Java 21 and Paper 1.21.11 with wrapper-based CI, JUnit 5, ktlint, Detekt, Kover, and Shadow.
