package com.sweetboy.client;

import com.sweetboy.entity.SweetBoyEntity;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/** Модель игрока (тонкие руки) + позы: сидит, гладят, обнимает, целует. */
public class SweetBoyModel extends PlayerModel<SweetBoyEntity> {

    public SweetBoyModel(ModelPart root, boolean slim) {
        super(root, slim);
    }

    @Override
    public void setupAnim(SweetBoyEntity e, float limbSwing, float limbSwingAmount,
                          float ageInTicks, float netHeadYaw, float headPitch) {
        super.setupAnim(e, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);

        if (e.isSitting()) {
            this.rightArm.xRot += -0.62831855F;
            this.leftArm.xRot += -0.62831855F;
            this.rightLeg.xRot = -1.4137167F;
            this.rightLeg.yRot = 0.31415927F;
            this.rightLeg.zRot = 0.07853982F;
            this.leftLeg.xRot = -1.4137167F;
            this.leftLeg.yRot = -0.31415927F;
            this.leftLeg.zRot = -0.07853982F;
        }

        switch (e.getAnim()) {
            case SweetBoyEntity.ANIM_PAT:
                // довольно прижимает голову и покачивается
                this.head.xRot += 0.25F;
                this.head.zRot = Mth.sin(ageInTicks * 0.5F) * 0.08F;
                break;
            case SweetBoyEntity.ANIM_HUG:
                this.rightArm.xRot = -1.35F;
                this.leftArm.xRot = -1.35F;
                this.rightArm.yRot = -0.45F;
                this.leftArm.yRot = 0.45F;
                break;
            case SweetBoyEntity.ANIM_KISS:
                // смущённо опускает голову и прижимает руки к груди
                this.head.xRot += 0.35F;
                this.rightArm.xRot = -0.9F;
                this.leftArm.xRot = -0.9F;
                this.rightArm.yRot = -0.6F;
                this.leftArm.yRot = 0.6F;
                break;
            default:
                break;
        }

        // второй слой одежды должен повторять позу основных частей
        this.leftPants.copyFrom(this.leftLeg);
        this.rightPants.copyFrom(this.rightLeg);
        this.leftSleeve.copyFrom(this.leftArm);
        this.rightSleeve.copyFrom(this.rightArm);
        this.jacket.copyFrom(this.body);
        this.hat.copyFrom(this.head);
    }
}
