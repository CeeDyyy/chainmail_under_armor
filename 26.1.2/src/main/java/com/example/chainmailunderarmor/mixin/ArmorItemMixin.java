package com.example.chainmailunderarmor.mixin;

import com.example.chainmailunderarmor.ChainmailUnderArmor;
import com.example.chainmailunderarmor.UnderlayAccess;
import com.example.chainmailunderarmor.UnderlayNetworking;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Item.class)
public abstract class ArmorItemMixin {
    @Inject(method = "use", at = @At("HEAD"), cancellable = true)
    private void chainmailUnderArmor$layerOnUse(Level world, Player player, InteractionHand hand,
                                                CallbackInfoReturnable<InteractionResult> cir) {
        ItemStack held = player.getItemInHand(hand);
        Equippable equippable = held.get(DataComponents.EQUIPPABLE);
        if (equippable == null) return;
        EquipmentSlot slot = equippable.slot();
        ItemStack worn = player.getItemBySlot(slot);
        if (worn.isEmpty()) UnderlayAccess.clearIfOrphaned(player, slot);

        if (ChainmailUnderArmor.isChainmailForSlot(worn, slot)
                && ChainmailUnderArmor.isArmorForSlot(held, slot)
                && UnderlayAccess.get(player, slot).isEmpty()) {
            UnderlayAccess.set(player, slot, worn);
            UnderlayNetworking.sync(player, slot);
            player.setItemSlot(slot, held.copyWithCount(1));
            ChainmailUnderArmor.playEquipSoundIfSuppressed(player, worn, held);
            held.shrink(1);
            cir.setReturnValue(InteractionResult.SUCCESS);
        }
    }
}
