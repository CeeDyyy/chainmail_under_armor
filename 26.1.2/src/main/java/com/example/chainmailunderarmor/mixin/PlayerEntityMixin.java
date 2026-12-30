package com.example.chainmailunderarmor.mixin;

import com.example.chainmailunderarmor.ArmorSlots;
import com.example.chainmailunderarmor.UnderlayAccess;
import com.example.chainmailunderarmor.UnderlayNetworking;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import java.util.EnumMap;
import java.util.Map;

@Mixin(Player.class)
public abstract class PlayerEntityMixin implements UnderlayAccess {
    @Unique private final Map<EquipmentSlot, ItemStack> chainmailUnderArmor$underlays = new EnumMap<>(EquipmentSlot.class);
    @Unique private static final String chainmailUnderArmor$NBT_KEY = "ChainmailUnderArmor_";

    @Override public ItemStack chainmailUnderArmor$get(EquipmentSlot slot) {
        return chainmailUnderArmor$underlays.getOrDefault(slot, ItemStack.EMPTY);
    }
    @Override public void chainmailUnderArmor$set(EquipmentSlot slot, ItemStack stack) {
        if (stack.isEmpty()) chainmailUnderArmor$underlays.remove(slot);
        else chainmailUnderArmor$underlays.put(slot, stack.copy());
    }

    @Inject(method = "hurtArmor", at = @At("HEAD"))
    private void chainmailUnderArmor$damageHiddenChainmail(DamageSource source, float amount, CallbackInfo ci) {
        Player player = (Player) (Object) this;
        if (player.level().isClientSide() || amount <= 0 || !(player instanceof ServerPlayer serverPlayer)) return;
        ServerLevel level = (ServerLevel) player.level();
        int wear = Math.max(1, (int) (amount / 4.0F));
        for (EquipmentSlot slot : ArmorSlots.ORDER) {
            ItemStack underlay = chainmailUnderArmor$get(slot);
            if (underlay.isEmpty()) continue;
            int oldDamage = underlay.getDamageValue();
            underlay.hurtAndBreak(wear, level, serverPlayer, broken -> chainmailUnderArmor$set(slot, ItemStack.EMPTY));
            if (underlay.getDamageValue() != oldDamage || underlay.isEmpty()) UnderlayNetworking.sync(player, slot);
        }
    }

    @Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
    private void chainmailUnderArmor$write(ValueOutput output, CallbackInfo ci) {
        for (EquipmentSlot slot : ArmorSlots.ORDER) {
            ItemStack stack = chainmailUnderArmor$get(slot);
            if (!stack.isEmpty()) output.store(chainmailUnderArmor$NBT_KEY + slot.getName(), ItemStack.CODEC, stack);
        }
    }

    @Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
    private void chainmailUnderArmor$read(ValueInput input, CallbackInfo ci) {
        chainmailUnderArmor$underlays.clear();
        for (EquipmentSlot slot : ArmorSlots.ORDER) {
            ItemStack stack = input.read(chainmailUnderArmor$NBT_KEY + slot.getName(), ItemStack.CODEC).orElse(ItemStack.EMPTY);
            if (!stack.isEmpty()) chainmailUnderArmor$underlays.put(slot, stack);
        }
    }
}
