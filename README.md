# Relics & Rituals — full mod (Fabric 1.21.11, Mojang mappings, Java 21)

All phases are in this project. Players MUST install the mod client-side (keybinds + /settings).

## Run on Mac
1. `brew install --cask temurin@21`
2. Open this folder in IntelliJ IDEA (Gradle project), or use the Terminal:
3. `./gradlew runClient`   (client test)   /   `./gradlew runServer`  (dedicated server, accept eula in run/eula.txt)
4. `./gradlew build` -> `build/libs/relics-rituals-0.1.0.jar` (put the same jar on server and clients, with Fabric API)

## Quick test
- In Creative: `/relic give void` gives you the permanent Void Relic; `/relic test void` gives a temporary test Relic.
- As an OP: `/relic give <player> time`, `/relic cooldown reset <player>`, `/relic list`.
- Put the Relic in your OFFHAND and press **R** (primary) / **Z** (secondary).
- `/settings` (client) opens settings and lets you rebind the ability keys.
- `/relic locate` lists configured altars in your current dimension; `/relic locate void` filters by Relic.

## Set up and activate Ritual altars
1. An OP stands where the altar should be, faces the desired direction, then runs: `/relic ritual setup <relic> <initial|recovery>`. It builds the altar 4 blocks ahead and saves its coordinates in `config/relics/rituals.json`.
2. Repeat for each Relic and each type of altar you want. Altars are **not generated automatically**; this command places them.
3. To start one, the player must meet that altar's ownership rules and have all required materials in their inventory. Right-click the central **lodestone** with the main hand. Materials are consumed, then the preparation countdown and Hunt begin.
4. An initial altar is for a player with no Relic. A recovery altar is only for the player who lost that same Relic.
5. Admin test without materials: `/relic ritual start <player> <relic>`; cancel with `/relic ritual cancel`; list all entries with `/relic ritual list`.

### Default Ritual materials
- Initial: 8 diamonds + 16 of the Relic's themed material.
- Recovery: 24 diamonds + 2 netherite ingots + 32 of the Relic's themed material.

| Relic | Themed material |
|---|---|
| Void | Ender pearl |
| Storm | Lightning rod |
| Blood | Redstone block |
| Gravity | Amethyst shard |
| Phantom | Phantom membrane |
| Frost | Blue ice |
| Ember | Blaze rod |
| Echo | Echo shard |
| Aegis | Iron block |
| Nature | Moss block |
| Time | Clock |

## Config (config/relics/)
relics.json, abilities.json, cooldowns.json, rituals.json, trials.json, discord.json (webhookUrl), settings.json.
`/relic reload` re-reads them.

## Notes / known limits
- Default keys are R and G (F is Minecraft's swap-hands key). Change in Options > Controls or /settings.
- Vanish uses the invisibility effect: worn armor stays visible.
- Root Trap / Time Stop use extreme Slowness: targets cannot walk but can still hop in place.
- Ice walls / clones are cleaned on server stop; if the server crashes they are cleaned up on next load (clones) or remain (ice).
- Ritual state is not resumed after a restart: an active Ritual is cancelled and materials are refunded.
- Not compiled against Minecraft in my environment: build errors may need small fixes.
