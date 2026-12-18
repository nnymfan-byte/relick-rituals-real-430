# Relics & Rituals — Paper 1.21.11

A server-side Paper plugin port. Players join with a normal vanilla Minecraft client; no client mod or resource pack is required.

## Requirements

- Paper 1.21.11
- Java 21

## Build and install

Run `gradle clean build` (or `./gradlew clean build`) from the repository root. The plugin JAR is written to `build/libs/`. Copy the JAR into the Paper server's `plugins/` folder and restart the server.

## Gameplay

- Eight relics: Inferno Core, Tidal Heart, Storm Sigil, Earthen Heart, Frost Crown, Shadow Essence, Celestial Light and Nature's Soul.
- Each relic has two server-side abilities, cooldowns, custom display names, descriptions and a vanilla enchanted glint.
- Relic shrines can generate in newly generated chunks. Each relic has its own biome preferences, material palette and decorative structure theme.
- Shrine chests contain ritual offerings, a book and treasure. Right-click the lodestone altar with the required offering count to begin the Trial.
- Trials use a timed three-rune sequence. Completing the sequence awards the shrine's relic.
- No custom bosses, boss bars or boss fights are included.
- Survival and Adventure players are limited to one registered relic. Creative mode is exempt.
- Bound relics cannot be dropped or placed into ordinary containers through the guarded inventory actions.

## Commands

- `/relics help`
- `/relics list`
- `/relics info`
- `/relics give <player> <relic_id>` — admin
- `/relics reload` — admin

Relic IDs: `inferno_core`, `tidal_heart`, `storm_sigil`, `earthen_heart`, `frost_crown`, `shadow_essence`, `celestial_light`, `natures_soul`.

## Configuration and data

- `plugins/RelicsAndRituals/config.yml`: shrine frequency, spacing, height, ritual count, Trial timer and ability cooldowns/damage/ranges.
- `plugins/RelicsAndRituals/players.yml`: persistent player-to-relic ownership.
- `plugins/RelicsAndRituals/structures.yml`: generated shrine locations and relic types.

## Current limitations

- Shrine generation runs when a chunk is first generated; it does not retrofit already-generated chunks or use a custom vanilla world-generation registry.
- The Trial implementation currently provides the rune-sequence challenge, not a full collection of parkour, combat-free hazard and multi-stage puzzle variants.
- Ownership is stored in YAML, not SQLite. The inventory guard covers the common pickup, drop, container-click and drag paths, but has not yet been proven against every plugin, command, ender-chest, death, trade or creative-mode edge case.
- A successful Gradle build confirms compilation only. Live gameplay, structure placement across all biomes, ability balance and multiplayer exploits still require in-server testing.

This branch is the active Paper port; the original Fabric project on `main` is preserved separately.
