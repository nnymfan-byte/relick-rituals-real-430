# Relics & Rituals — Paper 1.21.11

This is a server-plugin port of the Fabric project. Build with Java 21 and Maven:

    cd paper-plugin
    mvn package

Install paper-plugin/target/relics-rituals-paper-1.0.0.jar into the server's plugins folder and restart a Paper 1.21.11 server.

## Commands
- /relic ping, /relic help, /relic info
- Creative self-give: /relic give <relic>, /relic test <relic>
- Admin give/test: /relic give <player> <relic>, /relic test <player> <relic>
- /relic locate [relic]
- /relic ritual setup <relic> <initial|recovery> (looks at a block within 6 blocks)
- /relic ritual list

## Abilities
Hold a Relic in your offhand. Left-click to use its primary ability; sneak + left-click or sneak + right-click uses its secondary ability. Cooldowns and range are configurable in plugins/RelicsRituals/config.yml.

## Port limitations
Paper plugins cannot add custom client keybinds or custom 3D item models by themselves. This port uses vanilla items with persistent item data; a resource pack is required for custom 3D visuals. This initial port implements the 11 relic items, all 22 ability entry points, basic cooldowns, commands and altar location setup. The full Fabric ritual preparation/Hunt/trial system, player ownership persistence and settings UI are not yet ported.
