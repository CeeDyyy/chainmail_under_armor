package com.example.chainmailunderarmor.mixin;

import com.example.chainmailunderarmor.ArmorSlots;
import com.example.chainmailunderarmor.UnderlayAccess;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractContainerScreen.class)
public abstract class HandledScreenMixin {
    @Unique private Slot chainmailUnderArmor$shiftedSlot;
    @Unique private int chainmailUnderArmor$originalSlotX;
    @Unique private int chainmailUnderArmor$originalSlotY;

    @Inject(method = "extractSlot", at = @At("HEAD"))
    private void chainmailUnderArmor$drawUnderlayIcon(GuiGraphicsExtractor context, Slot slot, int mouseX, int mouseY, CallbackInfo ci) {
        chainmailUnderArmor$shiftedSlot = null;
        Slot inventorySlot = slot instanceof CreativeSlotAccessor creativeSlot ? creativeSlot.chainmailUnderArmor$getSlot() : slot;
        if (!(inventorySlot.container instanceof Inventory inventory)) return;
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || inventory.player != client.player) return;
        EquipmentSlot armorSlot = ArmorSlots.fromPlayerInventoryIndex(inventorySlot.getContainerSlot());
        if (armorSlot == null) return;
        ItemStack underlay = UnderlayAccess.get(client.player, armorSlot);
        if (underlay.isEmpty()) return;
        context.item(underlay, slot.x + 1, slot.y + 1, slot.getContainerSlot());
        chainmailUnderArmor$originalSlotX = slot.x; chainmailUnderArmor$originalSlotY = slot.y;
        chainmailUnderArmor$shiftedSlot = slot;
        SlotAccessor accessor = (SlotAccessor) slot;
        accessor.chainmailUnderArmor$setX(slot.x - 1); accessor.chainmailUnderArmor$setY(slot.y - 1);
    }

    @Inject(method = "extractSlot", at = @At("TAIL"))
    private void chainmailUnderArmor$restoreOuterIconPosition(GuiGraphicsExtractor context, Slot slot, int mouseX, int mouseY, CallbackInfo ci) {
        if (chainmailUnderArmor$shiftedSlot != slot) return;
        Minecraft client = Minecraft.getInstance();
        Slot inventorySlot = slot instanceof CreativeSlotAccessor creativeSlot ? creativeSlot.chainmailUnderArmor$getSlot() : slot;
        EquipmentSlot armorSlot = ArmorSlots.fromPlayerInventoryIndex(inventorySlot.getContainerSlot());
        if (client.player != null && armorSlot != null) {
            ItemStack underlay = UnderlayAccess.get(client.player, armorSlot);
            if (!underlay.isEmpty()) context.itemDecorations(client.font, underlay, chainmailUnderArmor$originalSlotX + 1, chainmailUnderArmor$originalSlotY + 1);
        }
        SlotAccessor accessor = (SlotAccessor) slot;
        accessor.chainmailUnderArmor$setX(chainmailUnderArmor$originalSlotX); accessor.chainmailUnderArmor$setY(chainmailUnderArmor$originalSlotY);
        chainmailUnderArmor$shiftedSlot = null;
    }
}

