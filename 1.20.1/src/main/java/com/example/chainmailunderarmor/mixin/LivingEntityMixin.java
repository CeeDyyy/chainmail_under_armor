package com.example.chainmailunderarmor.mixin;

import com.example.chainmailunderarmor.ArmorSlots;
import com.example.chainmailunderarmor.ChainmailUnderArmor;
import com.example.chainmailunderarmor.UnderlayAccess;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
    @Inject(method = "modifyAppliedDamage", at = @At("RETURN"), cancellable = true)
    private void chainmailUnderArmor$useBetterProtection(DamageSource source, float amount,
                                                           CallbackInfoReturnable<Float> cir) {
        if (!((Object) this instanceof PlayerEntity player)) return;
        int outerProtection = EnchantmentHelper.getProtectionAmount(player.getArmorItems(), source);
        int selectedProtection = 0;
        for (EquipmentSlot slot : ArmorSlots.ORDER) {
            ItemStack outer = player.getEquippedStack(slot);
            ItemStack under = UnderlayAccess.get(player, slot);
            int outerValue = EnchantmentHelper.getProtectionAmount(List.of(outer), source);
            int underValue = EnchantmentHelper.getProtectionAmount(List.of(under), source);
            selectedProtection += Math.max(outerValue, underValue);
        }

        float baseScale = 1.0F - Math.min(20, outerProtection) / 25.0F;
        float selectedScale = 1.0F - Math.min(20, selectedProtection) / 25.0F;
        if (baseScale > 0 && selectedScale < baseScale) {
            cir.setReturnValue(cir.getReturnValue() * (selectedScale / baseScale));
        }
    }

}
