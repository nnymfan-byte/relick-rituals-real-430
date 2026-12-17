# Relics & Rituals — full mod (Fabric 1.21.11, Mojang mappings, Java 21)

All phases are in this project. Players MUST install the mod client-side (keybinds + /settings).

## Run on Mac
1. `brew install --cask temurin@21`
2. Open this folder in IntelliJ IDEA (Gradle project), or use the Terminal:
3. `./gradlew runClient`   (client test)   /   `./gradlew runServer`  (dedicated server, accept eula in run/eula.txt)
4. `./gradlew build` -> `build/libs/relics-rituals-0.1.0.jar` (put the same jar on server and clients, with Fabric API)

## Quick test (as admin / op)
- `/relic test @s void` then put the Relic in your OFFHAND, press **R** (primary) / **G** (secondary)
- `/relic give <player> time`, `/relic cooldown reset <player>`, `/relic list`
- `/settings` (client) opens the settings screen

## Set up Rituals
1. Stand where you want an altar, look in the direction you want, run: `/relic ritual setup void initial`
   (builds the altar 4 blocks in front of you and saves it in config/relics/rituals.json). Repeat for each relic / `recovery`.
2. A player right-clicks the lodestone with the materials in their inventory -> preparation countdown -> Hunt.
3. Test without materials: `/relic ritual start <player> <relic>`; stop with `/relic ritual cancel`.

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
