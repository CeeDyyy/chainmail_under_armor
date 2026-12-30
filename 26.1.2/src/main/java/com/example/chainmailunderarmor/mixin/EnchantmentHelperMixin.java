package com.example.chainmailunderarmor.mixin;

import com.example.chainmailunderarmor.ArmorSlots;
import com.example.chainmailunderarmor.UnderlayAccess;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import org.apache.commons.lang3.mutable.MutableFloat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EnchantmentHelper.class)
public abstract class EnchantmentHelperMixin {
    @Inject(method = "getDamageProtection", at = @At("HEAD"), cancellable = true)
    private static void chainmailUnderArmor$combineProtection(
            ServerLevel level, LivingEntity entity, DamageSource source, CallbackInfoReturnable<Float> cir) {
        if (!(entity instanceof Player player)) return;

        boolean hasUnderlay = false;
        for (EquipmentSlot slot : ArmorSlots.ORDER) {
            if (!UnderlayAccess.get(player, slot).isEmpty()) {
                hasUnderlay = true;
                break;
            }
        }
        if (!hasUnderlay) return;

        // Follow vanilla's equipment order and enchantment filtering. For each
        // layered slot, evaluate both pieces from the same running value.
        MutableFloat protection = new MutableFloat(0.0F);
        for (EquipmentSlot slot : EquipmentSlot.VALUES) {
            ItemStack outer = player.getItemBySlot(slot);
            ItemStack under = ArmorSlots.ORDER.contains(slot)
                    ? UnderlayAccess.get(player, slot) : ItemStack.EMPTY;
            if (under.isEmpty()) {
                chainmailUnderArmor$applyProtection(level, player, source, slot, outer, protection);
            } else {
                MutableFloat outerProtection = new MutableFloat(protection.floatValue());
                MutableFloat underProtection = new MutableFloat(protection.floatValue());
                chainmailUnderArmor$applyProtection(level, player, source, slot, outer, outerProtection);
                chainmailUnderArmor$applyProtection(level, player, source, slot, under, underProtection);
                protection.setValue(Math.max(outerProtection.floatValue(), underProtection.floatValue()));
            }
        }
        cir.setReturnValue(protection.floatValue());
    }

    @Unique
    private static void chainmailUnderArmor$applyProtection(
            ServerLevel level, Player player, DamageSource source, EquipmentSlot slot,
            ItemStack stack, MutableFloat protection) {
        EnchantmentHelper.runIterationOnItem(stack, slot, player, (enchantment, enchantmentLevel, item) ->
                enchantment.value().modifyDamageProtection(
                        level, enchantmentLevel, item.itemStack(), player, source, protection));
    }
}
