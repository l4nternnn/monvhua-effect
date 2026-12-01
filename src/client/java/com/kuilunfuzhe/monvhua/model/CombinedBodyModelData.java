package com.kuilunfuzhe.monvhua.model;

import net.minecraft.client.model.geom.PartNames;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

public class CombinedBodyModelData {
    public static final String WAIST = "waist";
    public static final String LEFT_FOREARM = "left_forearm";
    public static final String RIGHT_FOREARM = "right_forearm";
    public static final String LEFT_LOWER_LEG = "left_lower_leg";
    public static final String RIGHT_LOWER_LEG = "right_lower_leg";
    public static final String WAIST_BLEND = "waist_blend";
    public static final String LEFT_ELBOW_BLEND = "left_elbow_blend";
    public static final String RIGHT_ELBOW_BLEND = "right_elbow_blend";
    public static final String LEFT_KNEE_BLEND = "left_knee_blend";
    public static final String RIGHT_KNEE_BLEND = "right_knee_blend";
    public static final String WAIST_JACKET = "waist_jacket";
    public static final String LEFT_FOREARM_SLEEVE = "left_forearm_sleeve";
    public static final String RIGHT_FOREARM_SLEEVE = "right_forearm_sleeve";
    public static final String LEFT_LOWER_PANTS = "left_lower_pants";
    public static final String RIGHT_LOWER_PANTS = "right_lower_pants";

    private CombinedBodyModelData() {
    }

    public static LayerDefinition getDefaultTexturedModelData() {
        return getTexturedModelData(false);
    }

    public static LayerDefinition getSlimTexturedModelData() {
        return getTexturedModelData(true);
    }

    private static LayerDefinition getTexturedModelData(boolean slim) {
        MeshDefinition modelData = new MeshDefinition();
        PartDefinition root = modelData.getRoot();

        PartDefinition head = root.addOrReplaceChild(PartNames.HEAD,
                CubeListBuilder.create().texOffs(0, 0).addBox(-4.0F, -8.0F, -4.0F, 8.0F, 8.0F, 8.0F),
                PartPose.offset(0.0F, 0.0F, 0.0F));
        head.addOrReplaceChild(PartNames.HAT,
                CubeListBuilder.create().texOffs(32, 0).addBox(-4.0F, -8.0F, -4.0F, 8.0F, 8.0F, 8.0F, new CubeDeformation(0.5F)),
                PartPose.offset(0.0F, 0.0F, 0.0F));

        PartDefinition body = root.addOrReplaceChild(PartNames.BODY,
                CubeListBuilder.create().texOffs(16, 16).addBox(-4.0F, 0.0F, -2.0F, 8.0F, 6.0F, 4.0F),
                PartPose.offset(0.0F, 0.0F, 0.0F));
        body.addOrReplaceChild(PartNames.JACKET,
                CubeListBuilder.create().texOffs(16, 32).addBox(-4.0F, 0.0F, -2.0F, 8.0F, 6.0F, 4.0F, new CubeDeformation(0.25F)),
                PartPose.offset(0.0F, 0.0F, 0.0F));
        PartDefinition waist = body.addOrReplaceChild(WAIST,
                CubeListBuilder.create().texOffs(16, 22).addBox(-4.0F, 0.0F, -2.0F, 8.0F, 6.0F, 4.0F),
                PartPose.offset(0.0F, 6.0F, 0.0F));
        body.addOrReplaceChild(WAIST_BLEND,
                CubeListBuilder.create().texOffs(16, 21).addBox(-4.0F, -1.0F, -2.0F, 8.0F, 2.0F, 4.0F, new CubeDeformation(0.01F)),
                PartPose.offset(0.0F, 6.0F, 0.0F));
        waist.addOrReplaceChild(WAIST_JACKET,
                CubeListBuilder.create().texOffs(16, 38).addBox(-4.0F, 0.0F, -2.0F, 8.0F, 6.0F, 4.0F, new CubeDeformation(0.25F)),
                PartPose.offset(0.0F, 0.0F, 0.0F));

        if (slim) {
            addArm(root, PartNames.RIGHT_ARM, RIGHT_FOREARM, RIGHT_ELBOW_BLEND, "right_sleeve", RIGHT_FOREARM_SLEEVE,
                    -5.0F, 2.5F, -2.0F, 3.0F, 40, 16, 40, 32);
            addArm(root, PartNames.LEFT_ARM, LEFT_FOREARM, LEFT_ELBOW_BLEND, "left_sleeve", LEFT_FOREARM_SLEEVE,
                    5.0F, 2.5F, -1.0F, 3.0F, 32, 48, 48, 48);
        } else {
            addArm(root, PartNames.RIGHT_ARM, RIGHT_FOREARM, RIGHT_ELBOW_BLEND, "right_sleeve", RIGHT_FOREARM_SLEEVE,
                    -5.0F, 2.0F, -3.0F, 4.0F, 40, 16, 40, 32);
            addArm(root, PartNames.LEFT_ARM, LEFT_FOREARM, LEFT_ELBOW_BLEND, "left_sleeve", LEFT_FOREARM_SLEEVE,
                    5.0F, 2.0F, -1.0F, 4.0F, 32, 48, 48, 48);
        }

        addLeg(root, PartNames.RIGHT_LEG, RIGHT_LOWER_LEG, RIGHT_KNEE_BLEND, "right_pants", RIGHT_LOWER_PANTS,
                -1.9F, 0, 16, 0, 32);
        addLeg(root, PartNames.LEFT_LEG, LEFT_LOWER_LEG, LEFT_KNEE_BLEND, "left_pants", LEFT_LOWER_PANTS,
                1.9F, 16, 48, 0, 48);

        root.addOrReplaceChild("cloak", CubeListBuilder.create(), PartPose.offset(0.0F, 0.0F, 0.0F));

        return LayerDefinition.create(modelData, 64, 64);
    }

    private static void addArm(PartDefinition root, String armName, String forearmName, String elbowBlendName,
                               String sleeveName, String forearmSleeveName,
                               float originX, float originY, float cubeMinX, float width,
                               int skinU, int skinV, int sleeveU, int sleeveV) {
        PartDefinition arm = root.addOrReplaceChild(armName,
                CubeListBuilder.create().texOffs(skinU, skinV).addBox(cubeMinX, -2.0F, -2.0F, width, 6.0F, 4.0F),
                PartPose.offset(originX, originY, 0.0F));
        arm.addOrReplaceChild(sleeveName,
                CubeListBuilder.create().texOffs(sleeveU, sleeveV).addBox(cubeMinX, -2.0F, -2.0F, width, 6.0F, 4.0F, new CubeDeformation(0.25F)),
                PartPose.offset(0.0F, 0.0F, 0.0F));
        PartDefinition forearm = arm.addOrReplaceChild(forearmName,
                CubeListBuilder.create().texOffs(skinU, skinV + 6).addBox(cubeMinX, 0.0F, -2.0F, width, 6.0F, 4.0F),
                PartPose.offset(0.0F, 4.0F, 0.0F));
        arm.addOrReplaceChild(elbowBlendName,
                CubeListBuilder.create().texOffs(skinU, skinV + 5).addBox(cubeMinX, -1.0F, -2.0F, width, 2.0F, 4.0F, new CubeDeformation(0.01F)),
                PartPose.offset(0.0F, 4.0F, 0.0F));
        forearm.addOrReplaceChild(forearmSleeveName,
                CubeListBuilder.create().texOffs(sleeveU, sleeveV + 6).addBox(cubeMinX, 0.0F, -2.0F, width, 6.0F, 4.0F, new CubeDeformation(0.25F)),
                PartPose.offset(0.0F, 0.0F, 0.0F));
    }

    private static void addLeg(PartDefinition root, String legName, String lowerLegName, String kneeBlendName,
                               String pantsName, String lowerPantsName,
                               float originX, int skinU, int skinV, int pantsU, int pantsV) {
        PartDefinition leg = root.addOrReplaceChild(legName,
                CubeListBuilder.create().texOffs(skinU, skinV).addBox(-2.0F, 0.0F, -2.0F, 4.0F, 6.0F, 4.0F),
                PartPose.offset(originX, 12.0F, 0.0F));
        leg.addOrReplaceChild(pantsName,
                CubeListBuilder.create().texOffs(pantsU, pantsV).addBox(-2.0F, 0.0F, -2.0F, 4.0F, 6.0F, 4.0F, new CubeDeformation(0.25F)),
                PartPose.offset(0.0F, 0.0F, 0.0F));
        PartDefinition lowerLeg = leg.addOrReplaceChild(lowerLegName,
                CubeListBuilder.create().texOffs(skinU, skinV + 6).addBox(-2.0F, 0.0F, -2.0F, 4.0F, 6.0F, 4.0F),
                PartPose.offset(0.0F, 6.0F, 0.0F));
        leg.addOrReplaceChild(kneeBlendName,
                CubeListBuilder.create().texOffs(skinU, skinV + 5).addBox(-2.0F, -1.0F, -2.0F, 4.0F, 2.0F, 4.0F, new CubeDeformation(0.01F)),
                PartPose.offset(0.0F, 6.0F, 0.0F));
        lowerLeg.addOrReplaceChild(lowerPantsName,
                CubeListBuilder.create().texOffs(pantsU, pantsV + 6).addBox(-2.0F, 0.0F, -2.0F, 4.0F, 6.0F, 4.0F, new CubeDeformation(0.25F)),
                PartPose.offset(0.0F, 0.0F, 0.0F));
    }
}
