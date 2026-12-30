package com.example.chainmailunderarmor;

import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;

public interface UnderlayAccess {
    ItemStack chainmailUnderArmor$get(EquipmentSlot slot);
    void chainmailUnderArmor$set(EquipmentSlot slot, ItemStack stack);

    static ItemStack get(PlayerEntity player, EquipmentSlot slot) {
        return ((UnderlayAccess) player).chainmailUnderArmor$get(slot);
    }

    static void set(PlayerEntity player, EquipmentSlot slot, ItemStack stack) {
        ((UnderlayAccess) player).chainmailUnderArmor$set(slot, stack);
    }

    static void clearIfOrphaned(PlayerEntity player, EquipmentSlot slot) {
        if (player.getEquippedStack(slot).isEmpty() && !get(player, slot).isEmpty()) {
            set(player, slot, ItemStack.EMPTY);
            UnderlayNetworking.sync(player, slot);
        }
    }
}
