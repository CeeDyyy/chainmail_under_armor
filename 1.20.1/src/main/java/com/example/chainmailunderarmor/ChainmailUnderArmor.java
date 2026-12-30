package com.example.chainmailunderarmor;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ArmorItem;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class ChainmailUnderArmor implements ModInitializer {
    public static final String MOD_ID = "chainmailunderarmor";
    private static final Map<EntityAttribute, UUID> UNDERLAY_MODIFIERS = Map.of(
            EntityAttributes.GENERIC_ARMOR, UUID.fromString("7f298825-5b4e-4df0-bbc0-11d5ac01a120"),
            EntityAttributes.GENERIC_ARMOR_TOUGHNESS, UUID.fromString("7f298825-5b4e-4df0-bbc0-11d5ac01a121"),
            EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE, UUID.fromString("7f298825-5b4e-4df0-bbc0-11d5ac01a122")
    );

    @Override
    public void onInitialize() {
        UnderlayNetworking.registerServerReceivers();
        ServerTickEvents.END_WORLD_TICK.register(this::updatePlayers);
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            clearOrphanedUnderlays(handler.player);
            UnderlayNetworking.syncAll(handler.player);
        });
    }

    private void updatePlayers(ServerWorld world) {
        for (PlayerEntity player : world.getPlayers()) {
            clearOrphanedUnderlays(player);
            updateUnderlayAttributes(player);
        }
    }

    private static void clearOrphanedUnderlays(PlayerEntity player) {
        for (EquipmentSlot slot : ArmorSlots.ORDER) {
            UnderlayAccess.clearIfOrphaned(player, slot);
        }
    }

    private static void updateUnderlayAttributes(PlayerEntity player) {
        Map<EntityAttribute, Double> differences = new HashMap<>();
        for (EquipmentSlot slot : ArmorSlots.ORDER) {
            ItemStack underlay = UnderlayAccess.get(player, slot);
            if (underlay.isEmpty()) continue;

            ItemStack outer = player.getEquippedStack(slot);
            Map<EntityAttribute, Double> underValues = ArmorSlots.attributeAmounts(underlay, slot);
            Map<EntityAttribute, Double> outerValues = ArmorSlots.attributeAmounts(outer, slot);
            for (EntityAttribute attribute : UNDERLAY_MODIFIERS.keySet()) {
                double delta = underValues.getOrDefault(attribute, 0.0) - outerValues.getOrDefault(attribute, 0.0);
                if (delta > 0) differences.merge(attribute, delta, Double::sum);
            }
        }

        for (Map.Entry<EntityAttribute, UUID> entry : UNDERLAY_MODIFIERS.entrySet()) {
            EntityAttributeInstance instance = player.getAttributeInstance(entry.getKey());
            if (instance == null) continue;
            EntityAttributeModifier existing = instance.getModifier(entry.getValue());
            double desired = differences.getOrDefault(entry.getKey(), 0.0);
            if (existing != null && Math.abs(existing.getValue() - desired) < 0.0001) continue;
            if (existing != null) instance.removeModifier(entry.getValue());
            if (desired > 0) {
                instance.addTemporaryModifier(new EntityAttributeModifier(
                        entry.getValue(), "Chainmail under-armor best value", desired,
                        EntityAttributeModifier.Operation.ADDITION));
            }
        }
    }

    public static boolean isChainmailForSlot(ItemStack stack, EquipmentSlot slot) {
        return stack.getItem() instanceof ArmorItem armor
                && armor.getSlotType() == slot
                && armor.getMaterial() == net.minecraft.item.ArmorMaterials.CHAIN;
    }

    public static boolean isArmorForSlot(ItemStack stack, EquipmentSlot slot) {
        return stack.getItem() instanceof ArmorItem armor && armor.getSlotType() == slot;
    }

    public static void playEquipSoundIfSuppressed(PlayerEntity player, ItemStack previous, ItemStack equipped) {
        if (!ItemStack.canCombine(previous, equipped) || player.getWorld().isClient || player.isSilent()
                || !(equipped.getItem() instanceof ArmorItem armor)) return;

        player.getWorld().playSound(null, player.getX(), player.getY(), player.getZ(), armor.getEquipSound(),
                player.getSoundCategory(), 1.0F, 1.0F);
    }

    public static Identifier id(String path) {
        return new Identifier(MOD_ID, path);
    }
}
