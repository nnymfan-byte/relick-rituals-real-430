# Relics & Rituals — Paper plugin

This branch is the Paper 1.21.11 server-plugin port of the earlier Fabric project. Players do not need a client mod.

## Requirements
- Minecraft server: Paper 1.21.11
- Java: 21
- Gradle: 8.14.3

## Build
Run `gradle clean build` from the project root. The plugin JAR is created in `build/libs/`. Put it in the server's `plugins/` folder and restart Paper.

## Current implementation
- Eight relic item definitions with persistent internal IDs.
- Two server-side ability activations per relic.
- Configurable ability cooldowns and core values.
- Basic relic ownership persistence in players.yml.
- Basic one-relic checks for Survival/Adventure players.
- Creative-mode exception.
- Player commands: /relics help, list, info.
- Admin commands: /relics give and /relics reload.

## Development status
This is the first Paper port foundation. Natural structure generation, recovery-safe one-relic enforcement across every storage edge case, SQLite, ritual progression and all eight complete Trial experiences are not yet implemented. These must be added and tested before calling the plugin feature-complete.

## Commands
- `/relics help`
- `/relics list`
- `/relics info`
- `/relics give <player> <relic_id>` (relics.admin)
- `/relics reload` (relics.admin)

Relic IDs: inferno_core, tidal_heart, storm_sigil, earthen_heart, frost_crown, shadow_essence, celestial_light, natures_soul.