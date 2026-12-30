# Chainmail Under Armor — Minecraft 26.1.2

Fabric port of Chainmail Under Armor targeting Minecraft 26.1.2. It keeps the vanilla armor slots and does not require Trinkets.

## Port status

The project compiles and builds with Java 25, Fabric Loader 0.19.5, Fabric API 0.155.3+26.1.2, and Fabric Loom 1.18.2. Protection combining was verified in an in-game test. Other features have not been comprehensively retested for this release.

The port includes underlay storage, durability handling, armor attribute selection, inventory interactions, combined tooltip code, and a client renderer that draws a narrowed and stretched chainmail underlay before the outer armor. Protection effects are evaluated for each damage source and the stronger armor layer is used per slot.

## Build

Use Java 25 and Gradle 9.7. Run `gradle build`; the jar is written to `build/libs/` as `chainmail_under_armor-v1.0.1-mc26.1.2.jar`.
