package com.example.chainmailunderarmor;

import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;

public final class UnderlayNetworking {
    public static final Identifier SYNC_UNDERLAY = ChainmailUnderArmor.id("sync_underlay");
    public static final Identifier CLEAR_UNDERLAYS = ChainmailUnderArmor.id("clear_underlays");
    public static final Identifier UPDATE_UNDERLAY = ChainmailUnderArmor.id("update_underlay");

    private UnderlayNetworking() {}

    public static void sync(PlayerEntity player, EquipmentSlot slot) {
        if (!(player instanceof ServerPlayerEntity serverPlayer)) return;
        PacketByteBuf buffer = PacketByteBufs.create();
        buffer.writeEnumConstant(slot);
        buffer.writeItemStack(UnderlayAccess.get(player, slot));
        ServerPlayNetworking.send(serverPlayer, SYNC_UNDERLAY, buffer);
    }

    public static void syncAll(PlayerEntity player) {
        for (EquipmentSlot slot : ArmorSlots.ORDER) {
            sync(player, slot);
        }
    }

    public static void registerServerReceivers() {
        ServerPlayNetworking.registerGlobalReceiver(UPDATE_UNDERLAY,
                (server, player, handler, buffer, responseSender) -> {
                    EquipmentSlot slot = buffer.readEnumConstant(EquipmentSlot.class);
                    ItemStack underlay = buffer.readItemStack();
                    server.execute(() -> {
                        if (underlay.isEmpty() || ChainmailUnderArmor.isChainmailForSlot(underlay, slot)) {
                            ItemStack previousUnderlay = UnderlayAccess.get(player, slot);
                            ItemStack equipped = player.getEquippedStack(slot);
                            boolean identicalChainmailLayerAdded = previousUnderlay.isEmpty()
                                    && ChainmailUnderArmor.isChainmailForSlot(underlay, slot)
                                    && ChainmailUnderArmor.isChainmailForSlot(equipped, slot);
                            boolean identicalChainmailLayerRevealed = !previousUnderlay.isEmpty()
                                    && underlay.isEmpty()
                                    && ChainmailUnderArmor.isChainmailForSlot(previousUnderlay, slot)
                                    && ChainmailUnderArmor.isChainmailForSlot(equipped, slot);
                            UnderlayAccess.set(player, slot, underlay);
                            if (identicalChainmailLayerAdded) {
                                ChainmailUnderArmor.playEquipSoundIfSuppressed(player, equipped, equipped);
                            } else if (identicalChainmailLayerRevealed) {
                                ChainmailUnderArmor.playEquipSoundIfSuppressed(player, previousUnderlay, equipped);
                            }
                            sync(player, slot);
                        }
                    });
                });
        ServerPlayNetworking.registerGlobalReceiver(CLEAR_UNDERLAYS,
                (server, player, handler, buffer, responseSender) -> server.execute(() -> {
                    for (EquipmentSlot slot : ArmorSlots.ORDER) {
                        UnderlayAccess.set(player, slot, ItemStack.EMPTY);
                    }
                    syncAll(player);
                }));
    }
}
