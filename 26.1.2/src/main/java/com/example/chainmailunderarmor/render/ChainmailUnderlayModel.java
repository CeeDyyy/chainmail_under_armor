package com.example.chainmailunderarmor.render;

import com.example.chainmailunderarmor.mixin.ModelPartAccessor;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.world.entity.EquipmentSlot;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;

/** A private model copy so deferred render submissions keep the underlay transforms. */
public final class ChainmailUnderlayModel<S extends HumanoidRenderState> extends HumanoidModel<S> {
    private final EquipmentSlot slot;

    private ChainmailUnderlayModel(ModelPart root, EquipmentSlot slot) {
        super(root);
        this.slot = slot;
    }

    public static <S extends HumanoidRenderState> ChainmailUnderlayModel<S> copyOf(
            HumanoidModel<S> source, EquipmentSlot slot) {
        return new ChainmailUnderlayModel<>(copyPart(source.root()), slot);
    }

    @Override
    public void setupAnim(S state) {
        super.setupAnim(state);
        applyPeekTransforms(this, slot);
    }

    private static ModelPart copyPart(ModelPart source) {
        ModelPartAccessor accessor = (ModelPartAccessor) (Object) source;
        Map<String, ModelPart> children = new LinkedHashMap<>();
        for (Map.Entry<String, ModelPart> entry : accessor.chainmailUnderArmor$getChildren().entrySet()) {
            children.put(entry.getKey(), copyPart(entry.getValue()));
        }
        ModelPart copy = new ModelPart(new ArrayList<>(accessor.chainmailUnderArmor$getCubes()), children);
        copy.setInitialPose(source.getInitialPose());
        copy.resetPose();
        copy.visible = source.visible;
        copy.skipDraw = source.skipDraw;
        return copy;
    }

    private static void applyPeekTransforms(HumanoidModel<?> model, EquipmentSlot slot) {
        ModelPart[] parts = switch (slot) {
            case HEAD -> new ModelPart[]{model.head, model.hat};
            case CHEST -> new ModelPart[]{model.body, model.rightArm, model.leftArm};
            case LEGS -> new ModelPart[]{model.body, model.rightLeg, model.leftLeg};
            case FEET -> new ModelPart[]{model.rightLeg, model.leftLeg};
            default -> new ModelPart[0];
        };

        for (ModelPart part : parts) {
            part.xScale *= 0.90F;
            part.zScale *= 0.90F;
            if (slot == EquipmentSlot.CHEST) {
                part.yScale *= part == model.body ? 1.35F : 1.08F;
            } else if (slot == EquipmentSlot.LEGS) {
                part.yScale *= part == model.body ? 1.06F : 1.20F;
            } else {
                part.yScale *= 0.90F;
            }
        }

        if (slot == EquipmentSlot.CHEST) {
            model.body.y -= 0.5F;
            model.rightArm.y += 0.25F;
            model.leftArm.y += 0.25F;
        } else if (slot == EquipmentSlot.LEGS) {
            model.body.y -= 0.25F;
            model.rightLeg.y += 0.5F;
            model.leftLeg.y += 0.5F;
        }
    }
}

