package com.example.chainmailunderarmor.mixin;

import com.example.chainmailunderarmor.ArmorSlots;
import com.example.chainmailunderarmor.ChainmailUnderArmor;
import com.example.chainmailunderarmor.UnderlayAccess;
import com.example.chainmailunderarmor.UnderlayNetworking;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Inventory.class)
public abstract class PlayerInventoryMixin {
    @Shadow @Final public Player player;

    @Inject(method = "setItem", at = @At("HEAD"), cancellable = true)
    private void chainmailUnderArmor$layerInventoryArmor(int index, ItemStack incoming, CallbackInfo ci) {
        EquipmentSlot slot = ArmorSlots.fromPlayerInventoryIndex(index);
        if (slot == null) return;

        Player wearer = player;
        ItemStack current = ((Inventory) (Object) this).getItem(index);
        if (current.isEmpty() && !incoming.isEmpty() && !wearer.level().isClientSide()) {
            UnderlayAccess.clearIfOrphaned(wearer, slot);
        }

        if (ChainmailUnderArmor.isChainmailForSlot(current, slot)
                && ChainmailUnderArmor.isArmorForSlot(incoming, slot)
                && !ChainmailUnderArmor.isChainmailForSlot(incoming, slot)
                && UnderlayAccess.get(wearer, slot).isEmpty()) {
            UnderlayAccess.set(wearer, slot, current);
            UnderlayNetworking.sync(wearer, slot);
            return;
        }

        if (incoming.isEmpty()) {
            ItemStack underlay = UnderlayAccess.get(wearer, slot);
            if (!underlay.isEmpty()) {
                UnderlayAccess.set(wearer, slot, ItemStack.EMPTY);
                UnderlayNetworking.sync(wearer, slot);
                ((Inventory) (Object) this).setItem(index, underlay);
                ci.cancel();
            }
        }
    }

    @Inject(method = "removeItem(II)Lnet/minecraft/world/item/ItemStack;", at = @At("RETURN"))
    private void chainmailUnderArmor$restoreAfterPartialRemove(int index, int amount,
                                                               org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<ItemStack> cir) {
        chainmailUnderArmor$restoreAfterRemoval(index);
    }

    @Inject(method = "removeItemNoUpdate(I)Lnet/minecraft/world/item/ItemStack;", at = @At("RETURN"))
    private void chainmailUnderArmor$restoreAfterRemove(int index,
                                                         org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<ItemStack> cir) {
        chainmailUnderArmor$restoreAfterRemoval(index);
    }

    private void chainmailUnderArmor$restoreAfterRemoval(int index) {
        EquipmentSlot slot = ArmorSlots.fromPlayerInventoryIndex(index);
        if (slot == null || !((Inventory) (Object) this).getItem(index).isEmpty()) return;
        ItemStack underlay = UnderlayAccess.get(player, slot);
        if (underlay.isEmpty()) return;
        UnderlayAccess.set(player, slot, ItemStack.EMPTY);
        UnderlayNetworking.sync(player, slot);
        ((Inventory) (Object) this).setItem(index, underlay);
    }
}
