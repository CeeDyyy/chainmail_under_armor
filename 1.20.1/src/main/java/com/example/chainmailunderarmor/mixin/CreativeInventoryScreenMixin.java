package com.example.chainmailunderarmor.mixin;

import com.example.chainmailunderarmor.ArmorSlots;
import com.example.chainmailunderarmor.ChainmailUnderArmor;
import com.example.chainmailunderarmor.UnderlayAccess;
import com.example.chainmailunderarmor.UnderlayNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.CreativeInventoryScreen;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CreativeInventoryScreen.class)
public abstract class CreativeInventoryScreenMixin {
    @Unique private EquipmentSlot chainmailUnderArmor$pendingArmorSlot;
    @Unique private ItemStack chainmailUnderArmor$pendingUnderlay = ItemStack.EMPTY;

    @Inject(method = "onMouseClick", at = @At("HEAD"))
    private void chainmailUnderArmor$clearUnderlaysForCreativeDeleteAll(Slot slot, int button, int action,
                                                                         SlotActionType actionType, CallbackInfo ci) {
        if (slot == null || actionType != SlotActionType.QUICK_MOVE
                || slot != ((CreativeInventoryScreenAccessor) this).chainmailUnderArmor$getDeleteItemSlot()) return;

        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) return;
        for (var equipmentSlot : ArmorSlots.ORDER) {
            UnderlayAccess.set(client.player, equipmentSlot, ItemStack.EMPTY);
        }
        ClientPlayNetworking.send(UnderlayNetworking.CLEAR_UNDERLAYS, PacketByteBufs.empty());
    }

    @Inject(method = "onMouseClick", at = @At("HEAD"))
    private void chainmailUnderArmor$syncCreativeCursorToPlayerHandler(Slot slot, int button, int action,
                                                                        SlotActionType actionType, CallbackInfo ci) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || !((CreativeInventoryScreen) (Object) this).isInventoryTabSelected()) return;
        ScreenHandler creativeHandler = ((HandledScreenHandlerAccessor) this).chainmailUnderArmor$getHandler();
        client.player.playerScreenHandler.setCursorStack(creativeHandler.getCursorStack().copy());

        chainmailUnderArmor$pendingArmorSlot = chainmailUnderArmor$getClickedArmorSlot(slot, client.player, actionType);
        chainmailUnderArmor$pendingUnderlay = chainmailUnderArmor$pendingArmorSlot == null
                ? ItemStack.EMPTY
                : UnderlayAccess.get(client.player, chainmailUnderArmor$pendingArmorSlot).copy();
    }

    @Inject(method = "onMouseClick", at = @At("TAIL"))
    private void chainmailUnderArmor$syncPlayerCursorToCreativeHandler(Slot slot, int button, int action,
                                                                        SlotActionType actionType, CallbackInfo ci) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || !((CreativeInventoryScreen) (Object) this).isInventoryTabSelected()) return;
        ScreenHandler creativeHandler = ((HandledScreenHandlerAccessor) this).chainmailUnderArmor$getHandler();
        creativeHandler.setCursorStack(client.player.playerScreenHandler.getCursorStack().copy());
    }

    @Inject(method = "onMouseClick", at = @At("TAIL"))
    private void chainmailUnderArmor$syncClickedArmorUnderlay(Slot slot, int button, int action,
                                                               SlotActionType actionType, CallbackInfo ci) {
        MinecraftClient client = MinecraftClient.getInstance();
        EquipmentSlot clickedSlot = client.player == null || slot == null
                || !((CreativeInventoryScreen) (Object) this).isInventoryTabSelected() ? null
                : chainmailUnderArmor$getClickedArmorSlot(slot, client.player, actionType);
        if (clickedSlot != null && clickedSlot == chainmailUnderArmor$pendingArmorSlot) {
            ItemStack updatedUnderlay = UnderlayAccess.get(client.player, clickedSlot);
            if (!ItemStack.areEqual(chainmailUnderArmor$pendingUnderlay, updatedUnderlay)) {
                var buffer = PacketByteBufs.create();
                buffer.writeEnumConstant(clickedSlot);
                buffer.writeItemStack(updatedUnderlay);
                ClientPlayNetworking.send(UnderlayNetworking.UPDATE_UNDERLAY, buffer);
            }
        }
        chainmailUnderArmor$pendingArmorSlot = null;
        chainmailUnderArmor$pendingUnderlay = ItemStack.EMPTY;
    }

    @Unique
    private EquipmentSlot chainmailUnderArmor$getClickedArmorSlot(Slot slot, PlayerEntity player,
                                                                  SlotActionType actionType) {
        if (slot == null) return null;
        Slot inventorySlot = slot instanceof CreativeSlotAccessor creativeSlot
                ? creativeSlot.chainmailUnderArmor$getSlot() : slot;
        if (!(inventorySlot.inventory instanceof PlayerInventory inventory) || inventory.player != player) return null;
        EquipmentSlot armorSlot = ArmorSlots.fromPlayerInventoryIndex(inventorySlot.getIndex());
        if (armorSlot != null) return armorSlot;
        if (actionType == SlotActionType.QUICK_MOVE) {
            ItemStack stack = inventorySlot.getStack();
            for (EquipmentSlot candidate : ArmorSlots.ORDER) {
                if (ChainmailUnderArmor.isArmorForSlot(stack, candidate)) return candidate;
            }
        }
        return null;
    }
}
