package com.example.chainmailunderarmor.mixin;

import com.example.chainmailunderarmor.ChainmailUnderArmor;
import com.example.chainmailunderarmor.UnderlayAccess;
import com.example.chainmailunderarmor.render.ChainmailUnderlayModel;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(HumanoidArmorLayer.class)
public abstract class ArmorFeatureRendererMixin<
        S extends HumanoidRenderState,
        M extends HumanoidModel<S>,
        A extends HumanoidModel<S>> {
    @Unique private boolean chainmailUnderArmor$renderingUnderlay;
    @Unique private HumanoidModel<?> chainmailUnderArmor$underlayModel;

    @Invoker("getArmorModel")
    protected abstract A chainmailUnderArmor$getArmorModel(S state, EquipmentSlot slot);

    @Invoker("renderArmorPiece")
    protected abstract void chainmailUnderArmor$renderArmorPiece(
            PoseStack poseStack, SubmitNodeCollector submitNodeCollector, ItemStack itemStack,
            EquipmentSlot slot, int light, S state);

    @Inject(method = "getArmorModel", at = @At("RETURN"), cancellable = true)
    private void chainmailUnderArmor$useIndependentUnderlayModel(
            S state, EquipmentSlot slot, CallbackInfoReturnable<A> cir) {
        if (chainmailUnderArmor$renderingUnderlay && chainmailUnderArmor$underlayModel != null) {
            @SuppressWarnings("unchecked") A model = (A) chainmailUnderArmor$underlayModel;
            cir.setReturnValue(model);
        }
    }

    @Inject(method = "renderArmorPiece", at = @At("HEAD"))
    private void chainmailUnderArmor$renderPeekingChainmail(
            PoseStack poseStack, SubmitNodeCollector submitNodeCollector, ItemStack outerStack,
            EquipmentSlot slot, int light, HumanoidRenderState state, CallbackInfo ci) {
        if (chainmailUnderArmor$renderingUnderlay || !(state instanceof AvatarRenderState avatarState)) return;
        Minecraft client = Minecraft.getInstance();
        if (client.level == null || !(client.level.getEntity(avatarState.id) instanceof Player player)) return;

        ItemStack equippedOuter = player.getItemBySlot(slot);
        if (!ItemStack.isSameItemSameComponents(equippedOuter, outerStack)) return;
        ItemStack underlay = UnderlayAccess.get(player, slot);
        if (underlay.isEmpty() || !ChainmailUnderArmor.isChainmailForSlot(underlay, slot)) return;

        @SuppressWarnings("unchecked") S typedState = (S) state;
        HumanoidModel<S> sourceModel = chainmailUnderArmor$getArmorModel(typedState, slot);
        chainmailUnderArmor$underlayModel = ChainmailUnderlayModel.copyOf(sourceModel, slot);
        chainmailUnderArmor$renderingUnderlay = true;
        try {
            chainmailUnderArmor$renderArmorPiece(poseStack, submitNodeCollector, underlay, slot, light, typedState);
        } finally {
            chainmailUnderArmor$renderingUnderlay = false;
            chainmailUnderArmor$underlayModel = null;
        }
    }
}
