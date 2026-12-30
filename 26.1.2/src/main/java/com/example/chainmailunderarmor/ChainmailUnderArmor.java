package com.example.chainmailunderarmor;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.core.component.DataComponents;

import java.util.HashMap;
import java.util.Map;

public class ChainmailUnderArmor implements ModInitializer {
    public static final String MOD_ID = "chainmailunderarmor";
    private static final Map<Holder<Attribute>, Identifier> UNDERLAY_MODIFIERS = Map.of(
            Attributes.ARMOR, id("underlay_armor"),
            Attributes.ARMOR_TOUGHNESS, id("underlay_armor_toughness"),
            Attributes.KNOCKBACK_RESISTANCE, id("underlay_knockback_resistance")
    );

    @Override
    public void onInitialize() {
        UnderlayNetworking.registerPayloads();
        UnderlayNetworking.registerServerReceivers();
        ServerTickEvents.END_LEVEL_TICK.register(this::updatePlayers);
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            clearOrphanedUnderlays(handler.player);
            UnderlayNetworking.syncAll(handler.player);
        });
    }

    private void updatePlayers(ServerLevel level) {
        for (Player player : level.players()) {
            clearOrphanedUnderlays(player);
            updateUnderlayAttributes(player);
        }
    }

    private static void clearOrphanedUnderlays(Player player) {
        for (EquipmentSlot slot : ArmorSlots.ORDER) UnderlayAccess.clearIfOrphaned(player, slot);
    }

    private static void updateUnderlayAttributes(Player player) {
        Map<Holder<Attribute>, Double> differences = new HashMap<>();
        for (EquipmentSlot slot : ArmorSlots.ORDER) {
            ItemStack underlay = UnderlayAccess.get(player, slot);
            if (underlay.isEmpty()) continue;
            ItemStack outer = player.getItemBySlot(slot);
            Map<Holder<Attribute>, Double> underValues = ArmorSlots.attributeAmounts(underlay, slot);
            Map<Holder<Attribute>, Double> outerValues = ArmorSlots.attributeAmounts(outer, slot);
            for (Holder<Attribute> attribute : UNDERLAY_MODIFIERS.keySet()) {
                double delta = underValues.getOrDefault(attribute, 0.0) - outerValues.getOrDefault(attribute, 0.0);
                if (delta > 0) differences.merge(attribute, delta, Double::sum);
            }
        }
        for (Map.Entry<Holder<Attribute>, Identifier> entry : UNDERLAY_MODIFIERS.entrySet()) {
            AttributeInstance instance = player.getAttribute(entry.getKey());
            if (instance == null) continue;
            AttributeModifier existing = instance.getModifier(entry.getValue());
            double desired = differences.getOrDefault(entry.getKey(), 0.0);
            if (existing != null && Math.abs(existing.amount() - desired) < 0.0001) continue;
            instance.removeModifier(entry.getValue());
            if (desired > 0) instance.addOrUpdateTransientModifier(new AttributeModifier(
                    entry.getValue(), desired, AttributeModifier.Operation.ADD_VALUE));
        }
    }

    public static boolean isChainmailForSlot(ItemStack stack, EquipmentSlot slot) {
        if (stack.isEmpty()) return false;
        return switch (slot) {
            case HEAD -> stack.is(Items.CHAINMAIL_HELMET);
            case CHEST -> stack.is(Items.CHAINMAIL_CHESTPLATE);
            case LEGS -> stack.is(Items.CHAINMAIL_LEGGINGS);
            case FEET -> stack.is(Items.CHAINMAIL_BOOTS);
            default -> false;
        };
    }

    public static boolean isArmorForSlot(ItemStack stack, EquipmentSlot slot) {
        Equippable equippable = stack.get(DataComponents.EQUIPPABLE);
        return equippable != null && equippable.slot() == slot
                && ArmorSlots.attributeAmounts(stack, slot).keySet().stream().anyMatch(ArmorSlots.COMBINED_ATTRIBUTES::contains);
    }

    public static void playEquipSoundIfSuppressed(Player player, ItemStack previous, ItemStack equipped) {
        Equippable equippable = equipped.get(DataComponents.EQUIPPABLE);
        if (!ItemStack.isSameItemSameComponents(previous, equipped) || player.level().isClientSide()
                || player.isSilent() || equippable == null) return;
        SoundEvent sound = equippable.equipSound().value();
        player.playSound(sound, 1.0F, 1.0F);
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }
}