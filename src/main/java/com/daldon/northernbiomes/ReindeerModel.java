package com.daldon.northernbiomes;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.util.Mth;

/** Original articulated, long-legged Rangifer model. A winter mane, split hooves and branching antlers. */
public final class ReindeerModel extends EntityModel<ReindeerEntity>{
    public static final ModelLayerLocation LAYER=new ModelLayerLocation(NorthernBiomes.id("reindeer"),"main");
    private final ModelPart root,neck,head,tail,earL,earR,antlerL,antlerR;
    private final ModelPart[] legs=new ModelPart[4],lower=new ModelPart[4];
    public ReindeerModel(ModelPart root){
        this.root=root;neck=root.getChild("neck");head=neck.getChild("head");tail=root.getChild("tail");
        earL=head.getChild("ear_l");earR=head.getChild("ear_r");antlerL=head.getChild("antler_l");antlerR=head.getChild("antler_r");
        for(int i=0;i<4;i++){legs[i]=root.getChild("leg_"+i);lower[i]=legs[i].getChild("lower");}
    }
    public static LayerDefinition createLayer(){
        MeshDefinition mesh=new MeshDefinition();PartDefinition root=mesh.getRoot();
        root.addOrReplaceChild("body",CubeListBuilder.create().texOffs(0,0).addBox(-5,-5,-9,10,9,19),PartPose.offset(0,10,1));
        root.addOrReplaceChild("rump",CubeListBuilder.create().texOffs(0,30).addBox(-4.5F,-3,-3,9,7,6),PartPose.offset(0,10,8));
        PartDefinition neck=root.addOrReplaceChild("neck",CubeListBuilder.create().texOffs(60,0).addBox(-3,-8,-3,6,11,6).texOffs(60,20).addBox(-3.9F,-4,-1,8,7,7),PartPose.offsetAndRotation(0,8,-7,-.31F,0,0));
        PartDefinition head=neck.addOrReplaceChild("head",CubeListBuilder.create().texOffs(0,49).addBox(-3,-2,-4,6,5,7).texOffs(28,49).addBox(-2.5F,0,-8,5,3,4).texOffs(48,49).addBox(-2.4F,.2F,-8.7F,5,2,1),PartPose.offsetAndRotation(0,-7,-2.5F,.31F,0,0));
        head.addOrReplaceChild("ear_l",CubeListBuilder.create().texOffs(44,65).addBox(-1,-5,-1,2,5,2),PartPose.offsetAndRotation(2.4F,-1,1,-.28F,0,.68F));
        head.addOrReplaceChild("ear_r",CubeListBuilder.create().texOffs(44,65).mirror().addBox(-1,-5,-1,2,5,2),PartPose.offsetAndRotation(-2.4F,-1,1,-.28F,0,-.68F));
        antler(head,"antler_l",1);antler(head,"antler_r",-1);
        for(int i=0;i<4;i++){
            float x=(i%2==0?3.5F:-3.5F),z=i<2?-5.7F:7.8F;
            PartDefinition leg=root.addOrReplaceChild("leg_"+i,CubeListBuilder.create().texOffs(0,65).addBox(-1.5F,0,-1.5F,3,7,3),PartPose.offset(x,11,z));
            PartDefinition shin=leg.addOrReplaceChild("lower",CubeListBuilder.create().texOffs(14,65).addBox(-1,0,-1,2,5,2).texOffs(24,65).addBox(-1.45F,4,-1.5F,3,2,3),PartPose.offset(0,7,0));
        }
        root.addOrReplaceChild("tail",CubeListBuilder.create().texOffs(94,0).addBox(-1.5F,0,-1.6F,3,4,3),PartPose.offsetAndRotation(0,8.5F,10.4F,.52F,0,0));
        return LayerDefinition.create(mesh,128,128);
    }
    private static void antler(PartDefinition head,String name,int side){
        // Independent somewhat swept-back beams with multiple forward/outward tines.
        PartDefinition base=head.addOrReplaceChild(name,CubeListBuilder.create().texOffs(66,51).addBox(-.6F,-5,-.6F,1,6,1),PartPose.offsetAndRotation(2.0F*side,-1.5F,.1F,.13F,0,.35F*side));
        PartDefinition beam=base.addOrReplaceChild("beam",CubeListBuilder.create().texOffs(71,51).addBox(-.5F,-6,-.5F,1,6,1),PartPose.offsetAndRotation(0,-4.7F,0,.35F,0,.46F*side));
        PartDefinition crown=beam.addOrReplaceChild("crown",CubeListBuilder.create().texOffs(76,51).addBox(-.45F,-5,-.45F,1,5,1),PartPose.offsetAndRotation(0,-5.7F,0,-.26F,0,-.22F*side));
        beam.addOrReplaceChild("tine_out",CubeListBuilder.create().texOffs(81,51).addBox(-.45F,-4.4F,-.45F,1,4,1),PartPose.offsetAndRotation(0,-2.8F,0,-.32F,0,.9F*side));
        beam.addOrReplaceChild("tine_front",CubeListBuilder.create().texOffs(86,51).addBox(-.45F,-4.2F,-.45F,1,4,1),PartPose.offsetAndRotation(0,-3.3F,0,.93F,0,-.2F*side));
        crown.addOrReplaceChild("tip",CubeListBuilder.create().texOffs(91,51).addBox(-.4F,-3,-.4F,1,3,1),PartPose.offsetAndRotation(0,-2.7F,0,-.5F,0,.68F*side));
        base.addOrReplaceChild("brow",CubeListBuilder.create().texOffs(96,51).addBox(-.45F,-3.5F,-.45F,1,4,1),PartPose.offsetAndRotation(0,-1.8F,-.3F,1.12F,0,-.15F*side));
    }
    @Override public void setupAnim(ReindeerEntity mob,float limbSwing,float limbSwingAmount,float ageInTicks,float netHeadYaw,float headPitch){
        float graze=mob.getGrazeProgress(ageInTicks-mob.tickCount);
        neck.xRot=-.31F+2.48F*graze;neck.yRot=netHeadYaw*Mth.DEG_TO_RAD*.23F*(1-graze);
        head.xRot=.31F+headPitch*Mth.DEG_TO_RAD*(1-graze)-1.12F*graze;head.yRot=netHeadYaw*Mth.DEG_TO_RAD*.77F*(1-graze);
        float a=Mth.cos(limbSwing*.72F)*1.1F*limbSwingAmount;
        for(int i=0;i<4;i++){
            legs[i].xRot=i==0||i==3?a:-a;
            lower[i].xRot=Math.max(0,-legs[i].xRot)*.35F;
        }
        earL.zRot=.68F+Mth.sin(ageInTicks*.095F)*.05F;earR.zRot=-.68F+Mth.sin(ageInTicks*.091F+1.1F)*.05F;
        tail.xRot=.52F+Mth.sin(ageInTicks*.10F)*.11F;tail.yRot=Mth.sin(ageInTicks*.11F)*.08F;
        antlerL.visible=antlerR.visible=!mob.isBaby();
        float scale=mob.getCoat()==1?.81F:1F;
        antlerL.xScale=antlerR.xScale=scale;antlerL.yScale=antlerR.yScale=scale;antlerL.zScale=antlerR.zScale=scale;
    }
    @Override public void renderToBuffer(PoseStack pose,VertexConsumer out,int light,int overlay,float r,float g,float b,float a){
        pose.pushPose();if(young){pose.scale(.60F,.60F,.60F);pose.translate(0,1.0,0);}
        root.render(pose,out,light,overlay,r,g,b,a);pose.popPose();
    }
}
