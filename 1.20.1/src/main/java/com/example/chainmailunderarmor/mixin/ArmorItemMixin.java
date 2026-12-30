package com.example.chainmailunderarmor.mixin;

import com.example.chainmailunderarmor.ChainmailUnderArmor;
import com.example.chainmailunderarmor.UnderlayAccess;
import com.example.chainmailunderarmor.UnderlayNetworking;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ArmorItem;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ArmorItem.class)
public abstract class ArmorItemMixin {
    @Inject(method = "use", at = @At("HEAD"), cancellable = true)
    private void chainmailUnderArmor$layerOnUse(World world, PlayerEntity player, Hand hand,
                                                CallbackInfoReturnable<TypedActionResult<ItemStack>> cir) {
        ArmorItem thisArmor = (ArmorItem) (Object) this;
        EquipmentSlot slot = thisArmor.getSlotType();
        ItemStack held = player.getStackInHand(hand);
        ItemStack worn = player.getEquippedStack(slot);
        if (worn.isEmpty()) UnderlayAccess.clearIfOrphaned(player, slot);

        if (ChainmailUnderArmor.isChainmailForSlot(worn, slot)
                && ChainmailUnderArmor.isArmorForSlot(held, slot)
                && UnderlayAccess.get(player, slot).isEmpty()) {
            UnderlayAccess.set(player, slot, worn);
            UnderlayNetworking.sync(player, slot);
            player.equipStack(slot, held.copyWithCount(1));
            ChainmailUnderArmor.playEquipSoundIfSuppressed(player, worn, held);
            held.decrement(1);
            cir.setReturnValue(TypedActionResult.success(held, world.isClient));
        }
    }
}
