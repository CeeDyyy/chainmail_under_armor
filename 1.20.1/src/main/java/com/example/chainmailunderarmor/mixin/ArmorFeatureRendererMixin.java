package com.example.chainmailunderarmor.mixin;

import com.example.chainmailunderarmor.ChainmailUnderArmor;
import com.example.chainmailunderarmor.UnderlayAccess;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.feature.ArmorFeatureRenderer;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ArmorItem;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ArmorFeatureRenderer.class)
public abstract class ArmorFeatureRendererMixin {
    private static final float TUCKED_WIDTH_DEPTH = 0.90F;
    private static final float CHEST_BODY_LENGTH = 1.35F;
    private static final float CHEST_SLEEVE_LENGTH = 1.08F;
    private static final float LEGGING_BODY_LENGTH = 1.06F;
    private static final float LEGGING_LEG_LENGTH = 1.20F;
    @Shadow
    protected abstract void setVisible(BipedEntityModel<?> model, EquipmentSlot slot);

    @Invoker("renderArmorParts")
    protected abstract void chainmailUnderArmor$renderArmorParts(MatrixStack matrices,
                                                                  VertexConsumerProvider vertexConsumers,
                                                                  int light, ArmorItem item,
                                                                  BipedEntityModel<?> model,
                                                                  boolean secondTextureLayer,
                                                                  float red, float green, float blue,
                                                                  String overlay);

    @Inject(method = "renderArmor", at = @At("HEAD"))
    private void chainmailUnderArmor$renderPeekingChainmail(MatrixStack matrices,
                                                             VertexConsumerProvider vertexConsumers,
                                                             LivingEntity entity,
                                                             EquipmentSlot armorSlot,
                                                             int light,
                                                             BipedEntityModel<?> model,
                                                             CallbackInfo ci) {
        if (!(entity instanceof PlayerEntity player)) return;

        ItemStack outer = player.getEquippedStack(armorSlot);
        ItemStack underlay = UnderlayAccess.get(player, armorSlot);
        if (outer.isEmpty() || !ChainmailUnderArmor.isChainmailForSlot(underlay, armorSlot)
                || !(underlay.getItem() instanceof ArmorItem chainmail)) {
            return;
        }

        ModelPart[] parts = getPartsForSlot(model, armorSlot);
        float[] oldXScales = new float[parts.length];
        float[] oldYScales = new float[parts.length];
        float[] oldZScales = new float[parts.length];
        float[] oldPivotYs = new float[parts.length];

        for (int i = 0; i < parts.length; i++) {
            ModelPart part = parts[i];
            oldXScales[i] = part.xScale;
            oldYScales[i] = part.yScale;
            oldZScales[i] = part.zScale;
            oldPivotYs[i] = part.pivotY;

            part.xScale *= TUCKED_WIDTH_DEPTH;
            part.zScale *= TUCKED_WIDTH_DEPTH;
            part.yScale *= getVerticalScale(armorSlot, part, model);
        }

        if (armorSlot == EquipmentSlot.CHEST) {
            // Keep the neckline at the annotated offset while extending the
            // lower hem farther than the earlier stretch version.
            model.body.pivotY -= 0.5F;
            model.rightArm.pivotY += 0.25F;
            model.leftArm.pivotY += 0.25F;
        } else if (armorSlot == EquipmentSlot.LEGS) {
            model.body.pivotY -= 0.25F;
            model.rightLeg.pivotY += 0.5F;
            model.leftLeg.pivotY += 0.5F;
        }

        setVisible(model, armorSlot);
        try {
            chainmailUnderArmor$renderArmorParts(matrices, vertexConsumers, light, chainmail, model,
                    armorSlot == EquipmentSlot.LEGS, 1.0F, 1.0F, 1.0F, null);
        } finally {
            for (int i = 0; i < parts.length; i++) {
                ModelPart part = parts[i];
                part.xScale = oldXScales[i];
                part.yScale = oldYScales[i];
                part.zScale = oldZScales[i];
                part.pivotY = oldPivotYs[i];
            }
        }
    }

    private static ModelPart[] getPartsForSlot(BipedEntityModel<?> model, EquipmentSlot slot) {
        return switch (slot) {
            case HEAD -> new ModelPart[]{model.head, model.hat};
            case CHEST -> new ModelPart[]{model.body, model.rightArm, model.leftArm};
            case LEGS -> new ModelPart[]{model.body, model.rightLeg, model.leftLeg};
            case FEET -> new ModelPart[]{model.rightLeg, model.leftLeg};
            default -> new ModelPart[0];
        };
    }

    private static float getVerticalScale(EquipmentSlot slot, ModelPart part, BipedEntityModel<?> model) {
        if (slot == EquipmentSlot.CHEST) {
            return part == model.body ? CHEST_BODY_LENGTH : CHEST_SLEEVE_LENGTH;
        }
        if (slot == EquipmentSlot.LEGS) {
            return part == model.body ? LEGGING_BODY_LENGTH : LEGGING_LEG_LENGTH;
        }
        return TUCKED_WIDTH_DEPTH;
    }
}
