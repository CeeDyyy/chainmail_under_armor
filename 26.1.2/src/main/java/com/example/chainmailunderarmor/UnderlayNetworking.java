package com.example.chainmailunderarmor;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

public final class UnderlayNetworking {
    private UnderlayNetworking() {}

    public record SyncPayload(EquipmentSlot slot, ItemStack stack) implements CustomPacketPayload {
        public static final Type<SyncPayload> TYPE = new Type<>(ChainmailUnderArmor.id("sync_underlay"));
        public static final StreamCodec<RegistryFriendlyByteBuf, SyncPayload> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT.map(index -> EquipmentSlot.values()[index], EquipmentSlot::ordinal),
                SyncPayload::slot, ItemStack.OPTIONAL_STREAM_CODEC, SyncPayload::stack, SyncPayload::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record UpdatePayload(EquipmentSlot slot, ItemStack stack) implements CustomPacketPayload {
        public static final Type<UpdatePayload> TYPE = new Type<>(ChainmailUnderArmor.id("update_underlay"));
        public static final StreamCodec<RegistryFriendlyByteBuf, UpdatePayload> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT.map(index -> EquipmentSlot.values()[index], EquipmentSlot::ordinal),
                UpdatePayload::slot, ItemStack.OPTIONAL_STREAM_CODEC, UpdatePayload::stack, UpdatePayload::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record ClearPayload() implements CustomPacketPayload {
        public static final Type<ClearPayload> TYPE = new Type<>(ChainmailUnderArmor.id("clear_underlays"));
        public static final StreamCodec<RegistryFriendlyByteBuf, ClearPayload> CODEC = StreamCodec.unit(new ClearPayload());
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public static void registerPayloads() {
        PayloadTypeRegistry.clientboundPlay().register(SyncPayload.TYPE, SyncPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(UpdatePayload.TYPE, UpdatePayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(ClearPayload.TYPE, ClearPayload.CODEC);
    }

    public static void sync(Player player, EquipmentSlot slot) {
        if (player instanceof ServerPlayer serverPlayer) {
            ServerPlayNetworking.send(serverPlayer, new SyncPayload(slot, UnderlayAccess.get(player, slot).copy()));
        }
    }

    public static void syncAll(Player player) {
        for (EquipmentSlot slot : ArmorSlots.ORDER) sync(player, slot);
    }

    public static void registerServerReceivers() {
        ServerPlayNetworking.registerGlobalReceiver(UpdatePayload.TYPE, (payload, context) -> {
            Player player = context.player();
            EquipmentSlot slot = payload.slot();
            ItemStack underlay = payload.stack();
            if (!ArmorSlots.ORDER.contains(slot)) return;
            if (underlay.isEmpty() || ChainmailUnderArmor.isChainmailForSlot(underlay, slot)) {
                ItemStack previousUnderlay = UnderlayAccess.get(player, slot);
                ItemStack equipped = player.getItemBySlot(slot);
                boolean identicalChainmailLayerAdded = previousUnderlay.isEmpty()
                        && ChainmailUnderArmor.isChainmailForSlot(underlay, slot)
                        && ChainmailUnderArmor.isChainmailForSlot(equipped, slot);
                boolean identicalChainmailLayerRevealed = !previousUnderlay.isEmpty() && underlay.isEmpty()
                        && ChainmailUnderArmor.isChainmailForSlot(previousUnderlay, slot)
                        && ChainmailUnderArmor.isChainmailForSlot(equipped, slot);
                UnderlayAccess.set(player, slot, underlay.copy());
                if (identicalChainmailLayerAdded) {
                    ChainmailUnderArmor.playEquipSoundIfSuppressed(player, equipped, equipped);
                } else if (identicalChainmailLayerRevealed) {
                    ChainmailUnderArmor.playEquipSoundIfSuppressed(player, previousUnderlay, equipped);
                }
                sync(player, slot);
            }
        });
        ServerPlayNetworking.registerGlobalReceiver(ClearPayload.TYPE, (payload, context) -> {
            Player player = context.player();
            for (EquipmentSlot slot : ArmorSlots.ORDER) UnderlayAccess.set(player, slot, ItemStack.EMPTY);
            syncAll(player);
        });
    }
}