# Relics & Rituals — Paper 1.21.11

Build with Java 21 and Maven:

    cd paper-plugin
    mvn package

Install `paper-plugin/target/relics-rituals-paper-1.0.0.jar` in the server's `plugins` folder and restart Paper 1.21.11.

## Commands

- `/relic ping`, `/relic help`, `/relic info`
- Creative self-give: `/relic give <relic>`
- Admin give: `/relic give <player> <relic>`
- `/relic locate [relic]`
- Admin altar setup: `/relic ritual setup <relic> <initial|recovery>`
- Admin altar list: `/relic ritual list`
- Primary ability keybind bridge: `/relicfx r`
- Secondary ability keybind bridge: `/relicfx z`

## Altars and Trials

Run `/relic ritual setup <relic> initial` while looking at the block that should become the center of the altar. The plugin builds the altar around it and changes the center to a Lodestone. Set up a separate `recovery` altar for each relic if you want recovery rituals.

Right-click the central Lodestone to activate the altar. The plugin checks your inventory and lists exactly which materials and quantities are missing. Materials are only consumed when all requirements are met.

Default costs:
- Initial ritual: 8 diamonds + 16 themed items for that relic.
- Recovery ritual: 24 diamonds + 2 netherite ingots + 32 themed items for that relic.

After activation, the initiator has a 150-second preparation phase and must stay within 12 blocks of the altar. Nearby players within 40 blocks receive opposing Trial objectives. The Hunt then lasts 180 seconds by default. The initiator must complete their assigned objective; nearby hunters try to defeat the initiator. A successful ritual grants the relic and records its owner. If the owner dies while carrying a relic, it becomes eligible for recovery by that player.

Settings can be changed in `plugins/RelicsRituals/config.yml`, including costs, preparation time, Hunt duration, Trial type, radii and cooldowns.

## Abilities

Hold the relic in your offhand. Left-click uses the primary ability; sneak + left-click or sneak + right-click uses the secondary ability. If your client keybind sends commands, bind R to `/relicfx r` and Z to `/relicfx z`. The plugin includes effect handlers for all 22 ability slots (two for each of the 11 relics).

## Paper limitations

A Paper plugin cannot add a client keybind or custom 3D item models on its own. A resource pack is required for custom 3D visuals. This port uses vanilla items with persistent item data.
