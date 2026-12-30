package com.example.chainmailunderarmor.mixin;

import com.example.chainmailunderarmor.ArmorSlots;
import com.example.chainmailunderarmor.ChainmailUnderArmor;
import com.example.chainmailunderarmor.UnderlayAccess;
import com.example.chainmailunderarmor.UnderlayNetworking;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ScreenHandler.class)
public abstract class ScreenHandlerMixin {
    @Inject(method = "onSlotClick", at = @At("HEAD"), cancellable = true)
    private void chainmailUnderArmor$consumeOuterArmorClick(int slotIndex, int button,
                                                             SlotActionType actionType, PlayerEntity player,
                                                             CallbackInfo ci) {
        if (slotIndex < 0) return;

        ScreenHandler handler = (ScreenHandler) (Object) this;
        Slot target = handler.getSlot(slotIndex);
        if (!(target.inventory instanceof PlayerInventory inventory) || inventory.player != player) return;

        if (actionType == SlotActionType.QUICK_MOVE
                && chainmailUnderArmor$shiftClickArmorOverChainmail(handler, target, inventory, player)) {
            ci.cancel();
            return;
        }

        EquipmentSlot equipmentSlot = ArmorSlots.fromPlayerInventoryIndex(target.getIndex());
        if (equipmentSlot == null) return;

        ItemStack existingUnderlay = UnderlayAccess.get(player, equipmentSlot);
        if (!existingUnderlay.isEmpty()) {
            if (actionType == SlotActionType.PICKUP && handler.getCursorStack().isEmpty()) {
                ItemStack outer = target.getStack();
                UnderlayAccess.set(player, equipmentSlot, ItemStack.EMPTY);
                UnderlayNetworking.sync(player, equipmentSlot);
                target.setStack(existingUnderlay.copy());
                ChainmailUnderArmor.playEquipSoundIfSuppressed(player, outer, existingUnderlay);
                handler.setCursorStack(outer);
                ci.cancel();
            }
            return;
        }

        if (actionType != SlotActionType.PICKUP) return;

        ItemStack underlay = target.getStack();
        ItemStack cursor = handler.getCursorStack();
        if (!ChainmailUnderArmor.isChainmailForSlot(underlay, equipmentSlot)
                || !ChainmailUnderArmor.isArmorForSlot(cursor, equipmentSlot)) return;

        UnderlayAccess.set(player, equipmentSlot, underlay);
        UnderlayNetworking.sync(player, equipmentSlot);
        target.setStack(cursor.copyWithCount(1));
        ChainmailUnderArmor.playEquipSoundIfSuppressed(player, underlay, cursor);
        ItemStack remaining = cursor.copy();
        remaining.decrement(1);
        handler.setCursorStack(remaining);
        ci.cancel();
    }

    private boolean chainmailUnderArmor$shiftClickArmorOverChainmail(ScreenHandler handler, Slot source,
                                                                     PlayerInventory inventory, PlayerEntity player) {
        if (ArmorSlots.fromPlayerInventoryIndex(source.getIndex()) != null || !source.canTakeItems(player)) return false;

        ItemStack stack = source.getStack();
        if (!(stack.getItem() instanceof net.minecraft.item.ArmorItem armor)) return false;
        EquipmentSlot equipmentSlot = armor.getSlotType();
        if (!ArmorSlots.ORDER.contains(equipmentSlot) || !UnderlayAccess.get(player, equipmentSlot).isEmpty()) return false;

        Slot armorSlot = null;
        for (Slot candidate : handler.slots) {
            if (candidate.inventory == inventory
                    && ArmorSlots.fromPlayerInventoryIndex(candidate.getIndex()) == equipmentSlot) {
                armorSlot = candidate;
                break;
            }
        }
        if (armorSlot == null || !ChainmailUnderArmor.isChainmailForSlot(armorSlot.getStack(), equipmentSlot)
                || !armorSlot.canInsert(stack)) return false;

        ItemStack moved = source.takeStack(1);
        if (moved.isEmpty()) return false;

        ItemStack underlay = armorSlot.getStack();
        UnderlayAccess.set(player, equipmentSlot, underlay);
        UnderlayNetworking.sync(player, equipmentSlot);
        armorSlot.setStack(moved.copyWithCount(1));
        ChainmailUnderArmor.playEquipSoundIfSuppressed(player, underlay, moved);
        source.onTakeItem(player, moved);
        source.markDirty();
        armorSlot.markDirty();
        return true;
    }
}
