package com.example.chainmailunderarmor;

import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class ArmorSlots {
    public static final List<EquipmentSlot> ORDER = List.of(
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET);
    public static final List<Holder<Attribute>> COMBINED_ATTRIBUTES = List.of(
            Attributes.ARMOR, Attributes.ARMOR_TOUGHNESS, Attributes.KNOCKBACK_RESISTANCE);

    private ArmorSlots() {}

    public static EquipmentSlot fromPlayerInventoryIndex(int index) {
        return switch (index) {
            case 36 -> EquipmentSlot.FEET;
            case 37 -> EquipmentSlot.LEGS;
            case 38 -> EquipmentSlot.CHEST;
            case 39 -> EquipmentSlot.HEAD;
            default -> null;
        };
    }

    public static Map<Holder<Attribute>, Double> attributeAmounts(ItemStack stack, EquipmentSlot slot) {
        Map<Holder<Attribute>, Double> amounts = new HashMap<>();
        if (stack.isEmpty()) return amounts;
        ItemAttributeModifiers modifiers = stack.get(DataComponents.ATTRIBUTE_MODIFIERS);
        if (modifiers == null) return amounts;
        modifiers.forEach(slot, (attribute, modifier) -> {
            if (COMBINED_ATTRIBUTES.contains(attribute)
                    && modifier.operation() == AttributeModifier.Operation.ADD_VALUE) {
                amounts.merge(attribute, modifier.amount(), Double::sum);
            }
        });
        return amounts;
    }
}