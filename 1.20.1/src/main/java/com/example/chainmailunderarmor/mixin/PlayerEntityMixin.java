package com.example.chainmailunderarmor.mixin;

import com.example.chainmailunderarmor.ArmorSlots;
import com.example.chainmailunderarmor.UnderlayNetworking;
import com.example.chainmailunderarmor.UnderlayAccess;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtElement;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.EnumMap;
import java.util.Map;

@Mixin(PlayerEntity.class)
public abstract class PlayerEntityMixin implements UnderlayAccess {
    @Unique private final Map<EquipmentSlot, ItemStack> chainmailUnderArmor$underlays = new EnumMap<>(EquipmentSlot.class);
    @Unique private static final String chainmailUnderArmor$NBT_KEY = "ChainmailUnderArmor";

    @Override
    public ItemStack chainmailUnderArmor$get(EquipmentSlot slot) {
        return chainmailUnderArmor$underlays.getOrDefault(slot, ItemStack.EMPTY);
    }

    @Override
    public void chainmailUnderArmor$set(EquipmentSlot slot, ItemStack stack) {
        if (stack.isEmpty()) chainmailUnderArmor$underlays.remove(slot);
        else chainmailUnderArmor$underlays.put(slot, stack.copy());
    }

    @Inject(method = "damageArmor", at = @At("HEAD"))
    private void chainmailUnderArmor$damageHiddenChainmail(DamageSource source, float amount, CallbackInfo ci) {
        PlayerEntity player = (PlayerEntity) (Object) this;
        if (player.getWorld().isClient || amount <= 0) return;

        int wear = Math.max(1, (int) (amount / 4.0F));
        for (EquipmentSlot slot : ArmorSlots.ORDER) {
            ItemStack underlay = chainmailUnderArmor$get(slot);
            if (underlay.isEmpty()) continue;

            int oldDamage = underlay.getDamage();
            underlay.damage(wear, player, broken -> chainmailUnderArmor$set(slot, ItemStack.EMPTY));
            if (underlay.getDamage() != oldDamage || underlay.isEmpty()) {
                UnderlayNetworking.sync(player, slot);
            }
        }
    }

    @Inject(method = "writeCustomDataToNbt", at = @At("TAIL"))
    private void chainmailUnderArmor$write(NbtCompound nbt, CallbackInfo ci) {
        NbtList list = new NbtList();
        for (EquipmentSlot slot : ArmorSlots.ORDER) {
            ItemStack stack = chainmailUnderArmor$get(slot);
            if (stack.isEmpty()) continue;
            NbtCompound entry = new NbtCompound();
            entry.putString("Slot", slot.getName());
            list.add(stack.writeNbt(entry));
        }
        if (!list.isEmpty()) nbt.put(chainmailUnderArmor$NBT_KEY, list);
    }

    @Inject(method = "readCustomDataFromNbt", at = @At("TAIL"))
    private void chainmailUnderArmor$read(NbtCompound nbt, CallbackInfo ci) {
        chainmailUnderArmor$underlays.clear();
        NbtList list = nbt.getList(chainmailUnderArmor$NBT_KEY, NbtElement.COMPOUND_TYPE);
        for (int i = 0; i < list.size(); i++) {
            NbtCompound entry = list.getCompound(i);
            EquipmentSlot slot = EquipmentSlot.byName(entry.getString("Slot"));
            ItemStack stack = ItemStack.fromNbt(entry);
            if (ArmorSlots.ORDER.contains(slot) && !stack.isEmpty()) {
                chainmailUnderArmor$underlays.put(slot, stack);
            }
        }
    }
}
