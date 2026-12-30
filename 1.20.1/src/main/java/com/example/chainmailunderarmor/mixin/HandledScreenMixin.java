package com.example.chainmailunderarmor.mixin;

import com.example.chainmailunderarmor.ArmorSlots;
import com.example.chainmailunderarmor.UnderlayAccess;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.slot.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HandledScreen.class)
public abstract class HandledScreenMixin {
    @Unique private Slot chainmailUnderArmor$shiftedSlot;
    @Unique private int chainmailUnderArmor$originalSlotX;
    @Unique private int chainmailUnderArmor$originalSlotY;

    @Inject(method = "drawSlot", at = @At("HEAD"))
    private void chainmailUnderArmor$drawUnderlayIcon(DrawContext context, Slot slot, CallbackInfo ci) {
        chainmailUnderArmor$shiftedSlot = null;
        Slot inventorySlot = slot;
        if (slot instanceof CreativeSlotAccessor creativeSlot) {
            inventorySlot = creativeSlot.chainmailUnderArmor$getSlot();
        }
        if (!(inventorySlot.inventory instanceof PlayerInventory inventory)) return;

        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || inventory.player != client.player) return;

        EquipmentSlot armorSlot = ArmorSlots.fromPlayerInventoryIndex(inventorySlot.getIndex());
        if (armorSlot == null) return;

        ItemStack underlay = UnderlayAccess.get(client.player, armorSlot);
        if (!underlay.isEmpty()) {
            // Keep the rear stack visible while leaving more room inside the armor slot.
            context.drawItem(underlay, slot.x + 1, slot.y + 1, slot.getIndex());
            chainmailUnderArmor$originalSlotX = slot.x;
            chainmailUnderArmor$originalSlotY = slot.y;
            chainmailUnderArmor$shiftedSlot = slot;
            SlotAccessor accessor = (SlotAccessor) slot;
            accessor.chainmailUnderArmor$setX(slot.x - 1);
            accessor.chainmailUnderArmor$setY(slot.y - 1);
        }
    }

    @Inject(method = "drawSlot", at = @At("TAIL"))
    private void chainmailUnderArmor$restoreOuterIconPosition(DrawContext context, Slot slot, CallbackInfo ci) {
        if (chainmailUnderArmor$shiftedSlot != slot) return;

        MinecraftClient client = MinecraftClient.getInstance();
        Slot inventorySlot = slot instanceof CreativeSlotAccessor creativeSlot
                ? creativeSlot.chainmailUnderArmor$getSlot() : slot;
        EquipmentSlot armorSlot = ArmorSlots.fromPlayerInventoryIndex(inventorySlot.getIndex());
        if (client.player != null && armorSlot != null) {
            ItemStack underlay = UnderlayAccess.get(client.player, armorSlot);
            if (!underlay.isEmpty()) {
                context.drawItemInSlot(client.textRenderer, underlay,
                        chainmailUnderArmor$originalSlotX + 1, chainmailUnderArmor$originalSlotY + 1);
            }
        }

        SlotAccessor accessor = (SlotAccessor) slot;
        accessor.chainmailUnderArmor$setX(chainmailUnderArmor$originalSlotX);
        accessor.chainmailUnderArmor$setY(chainmailUnderArmor$originalSlotY);
        chainmailUnderArmor$shiftedSlot = null;
    }
}
