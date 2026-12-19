package com.daldon.northernbiomes;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.util.Mth;

/** Single-shell articulated cuboids: no redundant rump, chest, nose or overlapping hoof shells. */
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
        root.addOrReplaceChild("body",CubeListBuilder.create().texOffs(0,0).addBox(-5,-4,-9,10,9,18),PartPose.offset(0,10,0));
        PartDefinition neck=root.addOrReplaceChild("neck",CubeListBuilder.create().texOffs(58,0).addBox(-3,-10,-3,6,10,6),PartPose.offsetAndRotation(0,9,-7,.28F,0,0));
        PartDefinition head=neck.addOrReplaceChild("head",CubeListBuilder.create().texOffs(84,0).addBox(-3,-2,-4,6,5,6).texOffs(84,13).addBox(-2.5F,0,-8,5,3,4),PartPose.offsetAndRotation(0,-9,-.6F,-.28F,0,0));
        head.addOrReplaceChild("ear_l",CubeListBuilder.create().texOffs(104,13).addBox(-1,-4,-1,2,4,2),PartPose.offsetAndRotation(2.7F,-.7F,1.3F,-.2F,0,.92F));
        head.addOrReplaceChild("ear_r",CubeListBuilder.create().texOffs(104,13).mirror().addBox(-1,-4,-1,2,4,2),PartPose.offsetAndRotation(-2.7F,-.7F,1.3F,-.2F,0,-.92F));
        antler(head,"antler_l",1);antler(head,"antler_r",-1);
        for(int i=0;i<4;i++){
            float x=i%2==0?3.2F:-3.2F,z=i<2?-6F:6.5F;
            PartDefinition leg=root.addOrReplaceChild("leg_"+i,CubeListBuilder.create().texOffs(0,30).addBox(-1.5F,0,-1.5F,3,6,3),PartPose.offset(x,12,z));
            // Shin and hoof meet at y=5; neither duplicates the other.
            leg.addOrReplaceChild("lower",CubeListBuilder.create().texOffs(14,30).addBox(-1,0,-1,2,5,2).texOffs(24,30).addBox(-1.5F,5,-1.5F,3,1,3),PartPose.offset(0,6,0));
        }
        root.addOrReplaceChild("tail",CubeListBuilder.create().texOffs(110,0).addBox(-1.5F,0,-1.5F,3,4,3),PartPose.offsetAndRotation(0,8,8.7F,.62F,0,0));
        return LayerDefinition.create(mesh,128,64);
    }
    private static void antler(PartDefinition head,String name,int side){
        // Narrow, spaced branches, each with a separate non-overlapping UV island.
        PartDefinition base=head.addOrReplaceChild(name,CubeListBuilder.create().texOffs(40,30).addBox(-.5F,-5,-.5F,1,5,1),PartPose.offsetAndRotation(1.75F*side,-2F,.2F,.20F,0,.35F*side));
        PartDefinition beam=base.addOrReplaceChild("beam",CubeListBuilder.create().texOffs(46,30).addBox(-.5F,-5,-.5F,1,5,1),PartPose.offsetAndRotation(0,-5,0,.40F,0,.45F*side));
        beam.addOrReplaceChild("crown",CubeListBuilder.create().texOffs(52,30).addBox(-.5F,-4,-.5F,1,4,1),PartPose.offsetAndRotation(0,-5,0,-.25F,0,-.20F*side));
        beam.addOrReplaceChild("tine_out",CubeListBuilder.create().texOffs(58,30).addBox(-.5F,-4,-.5F,1,4,1),PartPose.offsetAndRotation(0,-3,0,-.22F,0,1.00F*side));
        beam.addOrReplaceChild("tine_front",CubeListBuilder.create().texOffs(64,30).addBox(-.5F,-3,-.5F,1,3,1),PartPose.offsetAndRotation(0,-2.4F,0,1.05F,0,-.15F*side));
        base.addOrReplaceChild("brow",CubeListBuilder.create().texOffs(70,30).addBox(-.5F,-3,-.5F,1,3,1),PartPose.offsetAndRotation(0,-2.4F,0,1.05F,0,-.15F*side));
    }
    private static void antlerStyle(ModelPart part,int variation,boolean baby){
        part.visible=!baby;
        float scale=variation==0?1F:variation==1?.76F:.57F;
        part.xScale=part.yScale=part.zScale=scale;
        ModelPart beam=part.getChild("beam");
        beam.getChild("crown").visible=variation!=2;
        beam.getChild("tine_out").visible=variation==0;
        beam.getChild("tine_front").visible=variation!=2;
        part.getChild("brow").visible=variation!=2;
    }
    @Override public void setupAnim(ReindeerEntity mob,float limbSwing,float limbSwingAmount,float ageInTicks,float netHeadYaw,float headPitch){
        float partial=Mth.clamp(ageInTicks-mob.tickCount,0F,1F);
        float sit=mob.getSitProgress(partial),graze=mob.getGrazeProgress(partial)*(1-sit);
        root.y=8.2F*sit;
        neck.xRot=.28F+2.10F*graze;neck.yRot=netHeadYaw*Mth.DEG_TO_RAD*.23F*(1-graze);
        head.xRot=-.28F+headPitch*Mth.DEG_TO_RAD*(1-graze)-.86F*graze;head.yRot=netHeadYaw*Mth.DEG_TO_RAD*.77F*(1-graze);
        float a=Mth.cos(limbSwing*.72F)*1.0F*limbSwingAmount;
        for(int i=0;i<4;i++){
            float walk=i==0||i==3?a:-a;
            float folded=i<2?1.42F:-1.42F;
            legs[i].xRot=Mth.lerp(sit,walk,folded);
            lower[i].xRot=Mth.lerp(sit,Math.max(0,-walk)*.35F,-2F*folded);
        }
        earL.zRot=.92F+Mth.sin(ageInTicks*.095F)*.05F;earR.zRot=-.92F-Mth.sin(ageInTicks*.091F+1.1F)*.05F;
        tail.xRot=.62F+Mth.sin(ageInTicks*.10F)*.10F;tail.yRot=Mth.sin(ageInTicks*.11F)*.08F;
        antlerStyle(antlerL,mob.getAntlers(),mob.isBaby());antlerStyle(antlerR,mob.getAntlers(),mob.isBaby());
    }
    @Override public void renderToBuffer(PoseStack pose,VertexConsumer out,int light,int overlay,float r,float g,float b,float a){
        pose.pushPose();if(young){pose.scale(.60F,.60F,.60F);pose.translate(0,1.0,0);}
        root.render(pose,out,light,overlay,r,g,b,a);pose.popPose();
    }
}
