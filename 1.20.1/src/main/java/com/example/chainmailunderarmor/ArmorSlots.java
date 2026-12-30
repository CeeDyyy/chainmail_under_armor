package com.example.chainmailunderarmor;

import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.item.ItemStack;
import net.minecraft.entity.attribute.EntityAttributes;
import com.google.common.collect.Multimap;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class ArmorSlots {
    public static final List<EquipmentSlot> ORDER = List.of(
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET);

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

    public static Map<EntityAttribute, Double> attributeAmounts(ItemStack stack, EquipmentSlot slot) {
        Map<EntityAttribute, Double> amounts = new HashMap<>();
        if (stack.isEmpty()) return amounts;
        Multimap<EntityAttribute, EntityAttributeModifier> modifiers = stack.getAttributeModifiers(slot);
        for (EntityAttribute attribute : List.of(EntityAttributes.GENERIC_ARMOR,
                EntityAttributes.GENERIC_ARMOR_TOUGHNESS,
                EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE)) {
            double total = 0;
            for (EntityAttributeModifier modifier : modifiers.get(attribute)) {
                if (modifier.getOperation() == EntityAttributeModifier.Operation.ADDITION) {
                    total += modifier.getValue();
                }
            }
            if (total != 0) amounts.put(attribute, total);
        }
        return amounts;
    }
}
