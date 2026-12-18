# Relics & Rituals — Paper 1.21.11

A server-side Paper plugin port. Players join with a normal vanilla Minecraft client; no client mod or resource pack is required.

## Requirements

- Paper 1.21.11
- Java 21

## Build and install

Run `./gradlew clean build` (Windows: `gradlew.bat clean build`). The shaded plugin JAR is `build/libs/RelicsAndRituals-1.0.0.jar` (the exact project archive name may vary with the Gradle project name). Put the shaded JAR in the server's `plugins/` folder and restart Paper. The SQLite JDBC driver is bundled in that JAR.

## Gameplay

- Eight relics: Inferno Core, Tidal Heart, Storm Sigil, Earthen Heart, Frost Crown, Shadow Essence, Celestial Light and Nature's Soul.
- Each relic has two server-side abilities, cooldowns, custom display names, descriptions and a vanilla enchanted glint.
- Relic shrines can generate in newly generated chunks. Biome preferences, material palettes and decorative features vary by relic.
- Shrine chests contain ritual offerings, a written clue and treasure. Right-click the lodestone altar with the required offering count to begin the Trial.
- Four Trial styles are implemented: rune sequence, reverse-rune Echo, a four-symbol memory puzzle, and a short parkour ascent to a golden summit. The style is selected by relic.
- No custom bosses, boss bars or boss fights are included.
- Survival and Adventure players are limited to one registered relic. Creative mode is exempt.
- Ownership and ability cooldown expiry times are stored in SQLite (`relics.db`); existing `players.yml` ownership is migrated once. Cooldowns continue counting down across server restarts.
- Extra or foreign relics detected in player or ender-chest inventories are secured in `recovery.yml`, rather than silently deleted. Bound relics are also secured there on death. `/relics recover` restores the player's own registered relic after death, or a quarantined relic once an admin clears current ownership.
- Relic items are unstackable. Bound relics cannot be dropped normally; duplicate stacks are split into individual recovery entries, and common container transfer/theft paths are blocked.

## Commands

- `/relics help`
- `/relics list`
- `/relics info`
- `/relics recover` — restore your registered relic after death, or claim a quarantined relic after an admin clears the current ownership.
- `/relics give <player> <relic_id>` — admin
- `/relics remove <player>` — admin, clears ownership and relic items in the player's inventory and Ender Chest
- `/relics reload` — admin

Relic IDs: `inferno_core`, `tidal_heart`, `storm_sigil`, `earthen_heart`, `frost_crown`, `shadow_essence`, `celestial_light`, `natures_soul`.

## Data files

- `plugins/RelicsAndRituals/relics.db`: SQLite ownership and ability cooldown records.
- `plugins/RelicsAndRituals/structures.yml`: generated shrine locations and relic types.
- `plugins/RelicsAndRituals/recovery.yml`: secured extra relic items.
- `plugins/RelicsAndRituals/config.yml`: structure frequency, spacing, height, ritual count, Trial timer and ability tuning.

## Known limitations — still requires server testing

- Shrine generation runs when a chunk is first generated; existing chunks are not retrofitted and this is not a custom vanilla world-generation registry.
- All eight relics now have distinct compact footprints and themed architectural features (for example, a roofed shadow crypt, tidal cross, frost spires and celestial platform). Each shrine also has a concealed trapdoor, climbable shaft and buried reward chamber. These are compact two-level structures, not large multi-room procedural dungeons.
- Trials currently include rune order, reverse-rune Echo, a four-symbol memory sequence, and a short parkour ascent. These are compact shrine challenges, not multi-room procedural dungeons or complex redstone-like puzzles.
- The ownership guard covers common inventory paths, ender chests, death drops and mailbox recovery, but cannot guarantee protection against every third-party plugin, NBT editor, command, custom trade system or nested shulker exploit.
- Teammate friendly-fire prevention is enabled by default and can be changed in `config.yml`. Relic damage also respects worlds with PvP disabled and normal Bukkit damage-cancellation plugins.
- If a player disconnects or the plugin shuts down during a Trial, the attempt is cancelled and its offering is returned; Trial progress itself is not saved. Test on a staging server before a public SMP launch.
- Abilities, structure terrain placement, multiplayer edge cases, and PvP balance need live testing.

The active Paper port is on `paper-plugin`; the original Fabric source on `main` is preserved separately.
