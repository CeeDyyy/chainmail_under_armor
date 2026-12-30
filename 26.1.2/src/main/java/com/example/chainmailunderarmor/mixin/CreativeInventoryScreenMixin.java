package com.example.chainmailunderarmor.mixin;

import com.example.chainmailunderarmor.ArmorSlots;
import com.example.chainmailunderarmor.ChainmailUnderArmor;
import com.example.chainmailunderarmor.UnderlayAccess;
import com.example.chainmailunderarmor.UnderlayNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CreativeModeInventoryScreen.class)
public abstract class CreativeInventoryScreenMixin {
    @Unique private EquipmentSlot chainmailUnderArmor$pendingArmorSlot;
    @Unique private ItemStack chainmailUnderArmor$pendingUnderlay = ItemStack.EMPTY;

    @Inject(method = "slotClicked", at = @At("HEAD"))
    private void chainmailUnderArmor$clearUnderlaysForCreativeDeleteAll(Slot slot, int button, int action,
                                                                         ContainerInput actionType, CallbackInfo ci) {
        if (slot == null || actionType != ContainerInput.QUICK_MOVE
                || slot != ((CreativeInventoryScreenAccessor) this).chainmailUnderArmor$getDeleteItemSlot()) return;

        Minecraft client = Minecraft.getInstance();
        if (client.player == null) return;
        for (var equipmentSlot : ArmorSlots.ORDER) {
            UnderlayAccess.set(client.player, equipmentSlot, ItemStack.EMPTY);
        }
        ClientPlayNetworking.send(new UnderlayNetworking.ClearPayload());
    }

    @Inject(method = "slotClicked", at = @At("HEAD"))
    private void chainmailUnderArmor$syncCreativeCursorToPlayerHandler(Slot slot, int button, int action,
                                                                        ContainerInput actionType, CallbackInfo ci) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || !((CreativeModeInventoryScreen) (Object) this).isInventoryOpen()) return;
        AbstractContainerMenu creativeHandler = ((HandledScreenHandlerAccessor) this).chainmailUnderArmor$getHandler();
        client.player.inventoryMenu.setCarried(creativeHandler.getCarried().copy());

        chainmailUnderArmor$pendingArmorSlot = chainmailUnderArmor$getClickedArmorSlot(slot, client.player, actionType);
        chainmailUnderArmor$pendingUnderlay = chainmailUnderArmor$pendingArmorSlot == null
                ? ItemStack.EMPTY
                : UnderlayAccess.get(client.player, chainmailUnderArmor$pendingArmorSlot).copy();
    }

    @Inject(method = "slotClicked", at = @At("TAIL"))
    private void chainmailUnderArmor$syncPlayerCursorToCreativeHandler(Slot slot, int button, int action,
                                                                        ContainerInput actionType, CallbackInfo ci) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || !((CreativeModeInventoryScreen) (Object) this).isInventoryOpen()) return;
        AbstractContainerMenu creativeHandler = ((HandledScreenHandlerAccessor) this).chainmailUnderArmor$getHandler();
        creativeHandler.setCarried(client.player.inventoryMenu.getCarried().copy());
    }

    @Inject(method = "slotClicked", at = @At("TAIL"))
    private void chainmailUnderArmor$syncClickedArmorUnderlay(Slot slot, int button, int action,
                                                               ContainerInput actionType, CallbackInfo ci) {
        Minecraft client = Minecraft.getInstance();
        EquipmentSlot clickedSlot = client.player == null || slot == null
                || !((CreativeModeInventoryScreen) (Object) this).isInventoryOpen() ? null
                : chainmailUnderArmor$getClickedArmorSlot(slot, client.player, actionType);
        if (clickedSlot != null && clickedSlot == chainmailUnderArmor$pendingArmorSlot) {
            ItemStack updatedUnderlay = UnderlayAccess.get(client.player, clickedSlot);
            if (!ItemStack.matches(chainmailUnderArmor$pendingUnderlay, updatedUnderlay)) {
                ClientPlayNetworking.send(new UnderlayNetworking.UpdatePayload(clickedSlot, updatedUnderlay.copy()));
            }
        }
        chainmailUnderArmor$pendingArmorSlot = null;
        chainmailUnderArmor$pendingUnderlay = ItemStack.EMPTY;
    }

    @Unique
    private EquipmentSlot chainmailUnderArmor$getClickedArmorSlot(Slot slot, Player player,
                                                                  ContainerInput actionType) {
        if (slot == null) return null;
        Slot inventorySlot = slot instanceof CreativeSlotAccessor creativeSlot
                ? creativeSlot.chainmailUnderArmor$getSlot() : slot;
        if (!(inventorySlot.container instanceof Inventory inventory) || inventory.player != player) return null;
        EquipmentSlot armorSlot = ArmorSlots.fromPlayerInventoryIndex(inventorySlot.getContainerSlot());
        if (armorSlot != null) return armorSlot;
        if (actionType == ContainerInput.QUICK_MOVE) {
            ItemStack stack = inventorySlot.getItem();
            for (EquipmentSlot candidate : ArmorSlots.ORDER) {
                if (ChainmailUnderArmor.isArmorForSlot(stack, candidate)) return candidate;
            }
        }
        return null;
    }
}
