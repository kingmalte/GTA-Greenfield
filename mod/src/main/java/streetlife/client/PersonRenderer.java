package streetlife.client;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;
import streetlife.Streetlife;
import streetlife.person.PersonEntity;

final class PersonRenderer extends HumanoidMobRenderer<PersonEntity, PlayerModel<PersonEntity>> {
    PersonRenderer(EntityRendererProvider.Context c) {
        super(c, new Model(c.bakeLayer(ModelLayers.PLAYER)), 0.5F);
    }

    @Override
    public ResourceLocation getTextureLocation(PersonEntity p) {
        return Streetlife.id("textures/entity/person/" + p.skin() + ".png");
    }

    private static final class Model extends PlayerModel<PersonEntity> {
        Model(ModelPart root) {
            super(root, false);
        }

        @Override
        public void setupAnim(PersonEntity p, float swing, float amount, float age, float yaw, float pitch) {
            super.setupAnim(p, swing, amount, age, yaw, pitch);
            float x = pitch * ((float) Math.PI / 180), y = yaw * ((float) Math.PI / 180);
            if (p.handsUp()) {
                rightArm.xRot = leftArm.xRot = -2.9F + (float) Math.sin(age * 0.5F) * 0.05F;
                rightArm.zRot = -0.25F;
                leftArm.zRot = 0.25F;
            } else if (p.aiming()) {
                rightArm.xRot = -1.5F + x;
                rightArm.yRot = -0.1F + y;
                leftArm.xRot = -1.45F + x;
                leftArm.yRot = 0.55F + y;
                rightArm.zRot = leftArm.zRot = 0;
            } else return;
            rightSleeve.copyFrom(rightArm);
            leftSleeve.copyFrom(leftArm);
        }
    }
}
