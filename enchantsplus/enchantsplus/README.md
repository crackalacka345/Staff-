# Enchants Plus (NeoForge 1.21.1)

Adds 20 enchantments. Enchantments are data-driven JSON (`data/enchantsplus/enchantment`),
and behaviour lives in the handler classes in `com.enchantsplus`.

Build: copy `src/` (and the `build.gradle`/`gradle.properties` values) into the official
NeoForge 1.21.1 MDK, or add the Gradle wrapper to this folder, then run `./gradlew build`.
Jar ends up in `build/libs/`. Adjust `neo_version` in gradle.properties to the latest 21.1.x.

Sneak while mining to turn off Vein Miner / Excavator / Lumberjack.
Soulbound and Second Chance are treasure enchants (loot / villagers); the rest show up in the enchanting table.
