# VolcanoWarpEvent (Minecraft 1.16.5)

## Compatibility
- Server: Spigot/Paper 1.16.5
- Plugin bytecode: Java 8 compatible (builds using JDK 17)
- Maven + Spigot API 1.16.5

## Build
Run `mvn clean package`. The JAR will be `target/VolcanoWarpEvent.jar`.

## Install
1. Put `target/VolcanoWarpEvent.jar` into the server's `plugins/` folder.
2. Restart the server.
3. Stand at the crater center and run `/vulqonset`.
4. Run `/vulqonstart` to test, or let the configured schedule run.
5. Zip the *contents* of the `resourcepack/` folder (pack.mcmeta must be at the ZIP root) and host/share that pack with players.

## Commands
- `/vulqonset` — save crater position
- `/vulqonstart` — start eruption
- `/vulqonreload` — reload config

All commands require `volcano.admin` (default: op).

## Notes
- The eruption uses tagged snowballs with CustomModelData 1001.
- Block damage is disabled; the event only creates particles, sound, entity damage, fire, and loot.
- Loot `weight` values are relative weights, not percentages.
- For the custom magma ball to render, players must use the included resource pack.
