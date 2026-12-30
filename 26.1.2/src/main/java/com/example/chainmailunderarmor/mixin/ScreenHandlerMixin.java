package com.example.chainmailunderarmor.mixin;

import com.example.chainmailunderarmor.ArmorSlots;
import com.example.chainmailunderarmor.ChainmailUnderArmor;
import com.example.chainmailunderarmor.UnderlayAccess;
import com.example.chainmailunderarmor.UnderlayNetworking;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.core.component.DataComponents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractContainerMenu.class)
public abstract class ScreenHandlerMixin {
    @Inject(method = "clicked", at = @At("HEAD"), cancellable = true)
    private void chainmailUnderArmor$consumeOuterArmorClick(int slotIndex, int button,
                                                             ContainerInput actionType, Player player,
                                                             CallbackInfo ci) {
        if (slotIndex < 0) return;
        AbstractContainerMenu handler = (AbstractContainerMenu) (Object) this;
        Slot target = handler.getSlot(slotIndex);
        if (!(target.container instanceof Inventory inventory) || inventory.player != player) return;
        if (actionType == ContainerInput.QUICK_MOVE
                && chainmailUnderArmor$shiftClickArmorOverChainmail(handler, target, inventory, player)) {
            ci.cancel(); return;
        }
        EquipmentSlot equipmentSlot = ArmorSlots.fromPlayerInventoryIndex(target.getContainerSlot());
        if (equipmentSlot == null) return;
        ItemStack existingUnderlay = UnderlayAccess.get(player, equipmentSlot);
        if (!existingUnderlay.isEmpty()) {
            if (actionType == ContainerInput.PICKUP && handler.getCarried().isEmpty()) {
                ItemStack outer = target.getItem();
                UnderlayAccess.set(player, equipmentSlot, ItemStack.EMPTY);
                UnderlayNetworking.sync(player, equipmentSlot);
                target.setByPlayer(existingUnderlay.copy());
                ChainmailUnderArmor.playEquipSoundIfSuppressed(player, outer, existingUnderlay);
                handler.setCarried(outer); ci.cancel();
            }
            return;
        }
        if (actionType != ContainerInput.PICKUP) return;
        ItemStack underlay = target.getItem();
        ItemStack cursor = handler.getCarried();
        if (!ChainmailUnderArmor.isChainmailForSlot(underlay, equipmentSlot)
                || !ChainmailUnderArmor.isArmorForSlot(cursor, equipmentSlot)) return;
        UnderlayAccess.set(player, equipmentSlot, underlay);
        UnderlayNetworking.sync(player, equipmentSlot);
        target.setByPlayer(cursor.copyWithCount(1));
        ChainmailUnderArmor.playEquipSoundIfSuppressed(player, underlay, cursor);
        ItemStack remaining = cursor.copy(); remaining.shrink(1); handler.setCarried(remaining); ci.cancel();
    }

    private boolean chainmailUnderArmor$shiftClickArmorOverChainmail(AbstractContainerMenu handler, Slot source,
                                                                     Inventory inventory, Player player) {
        if (ArmorSlots.fromPlayerInventoryIndex(source.getContainerSlot()) != null || !source.mayPickup(player)) return false;
        ItemStack stack = source.getItem();
        Equippable equippable = stack.get(DataComponents.EQUIPPABLE);
        if (equippable == null) return false;
        EquipmentSlot equipmentSlot = equippable.slot();
        if (!ArmorSlots.ORDER.contains(equipmentSlot) || !UnderlayAccess.get(player, equipmentSlot).isEmpty()) return false;
        Slot armorSlot = null;
        for (Slot candidate : handler.slots) {
            if (candidate.container == inventory && ArmorSlots.fromPlayerInventoryIndex(candidate.getContainerSlot()) == equipmentSlot) {
                armorSlot = candidate; break;
            }
        }
        if (armorSlot == null || !ChainmailUnderArmor.isChainmailForSlot(armorSlot.getItem(), equipmentSlot)
                || !armorSlot.mayPlace(stack)) return false;
        ItemStack moved = source.remove(1);
        if (moved.isEmpty()) return false;
        ItemStack underlay = armorSlot.getItem();
        UnderlayAccess.set(player, equipmentSlot, underlay); UnderlayNetworking.sync(player, equipmentSlot);
        armorSlot.setByPlayer(moved.copyWithCount(1));
        ChainmailUnderArmor.playEquipSoundIfSuppressed(player, underlay, moved);
        source.onTake(player, moved); source.setChanged(); armorSlot.setChanged(); return true;
    }
}
