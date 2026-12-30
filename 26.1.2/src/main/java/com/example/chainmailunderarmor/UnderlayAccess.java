package com.example.chainmailunderarmor;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

public interface UnderlayAccess {
    ItemStack chainmailUnderArmor$get(EquipmentSlot slot);
    void chainmailUnderArmor$set(EquipmentSlot slot, ItemStack stack);

    static ItemStack get(Player player, EquipmentSlot slot) {
        return ((UnderlayAccess) player).chainmailUnderArmor$get(slot);
    }

    static void set(Player player, EquipmentSlot slot, ItemStack stack) {
        ((UnderlayAccess) player).chainmailUnderArmor$set(slot, stack);
    }

    static void clearIfOrphaned(Player player, EquipmentSlot slot) {
        if (player.getItemBySlot(slot).isEmpty() && !get(player, slot).isEmpty()) {
            set(player, slot, ItemStack.EMPTY);
            UnderlayNetworking.sync(player, slot);
        }
    }
}
