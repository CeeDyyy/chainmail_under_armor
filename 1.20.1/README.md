# Chainmail Under Armor

A Fabric mod for Minecraft 1.20.1. It uses the four vanilla armor slots and adds no equipment slots or Trinkets dependency.

## Use

Equip a chainmail piece in its normal armor slot first. Then right-click a different armor piece of the same type from your hand, or place it into that armor slot in the inventory, to put it on top. The chainmail piece becomes a hidden underlayer and is saved with the player. Removing the outer piece returns the underlayer to the vanilla armor slot.

Each armor property is chosen independently per body slot. Armor points, toughness, and knockback resistance use the higher value. Protection enchantment values use the higher value for each matching pair, then add across the armor set, as vanilla does. Both the outer item and the underlayer take normal armor durability wear when the player is hurt.

The underlayer remains hidden while the outer armor is worn. It is stored in player data and restored to the vanilla slot after the outer piece is removed. Hovering the combined armor slot keeps the vanilla tooltip layout, shows both armor names, updates the displayed attribute values to the effective combination, and lists the highest level of each enchantment across both pieces.

## Build

Requires Java 17 and Gradle. Run `gradle build`; the mod jar is written to `build/libs/`.
