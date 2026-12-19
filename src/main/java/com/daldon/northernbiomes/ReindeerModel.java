package com.daldon.northernbiomes;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.util.Mth;

/** Original forest caribou. Compact rump, broad winter chest, tapered face and
 * sweeping, articulated antlers. Each limb and facial feature has its own UV island. */
public final class ReindeerModel extends EntityModel<ReindeerEntity> {
    public static final ModelLayerLocation LAYER=new ModelLayerLocation(NorthernBiomes.id("reindeer"),"main");
    private final ModelPart root,body,neck,head,tail,earL,earR,antlerL,antlerR,collar;
    private final ModelPart[] upper=new ModelPart[4],lower=new ModelPart[4];
    private boolean doe;
    public ReindeerModel(ModelPart root){
        this.root=root;body=root.getChild("body");neck=root.getChild("neck");head=neck.getChild("head");
        tail=root.getChild("tail");collar=neck.getChild("collar");
        earL=head.getChild("ear_l");earR=head.getChild("ear_r");
        antlerL=head.getChild("antler_l");antlerR=head.getChild("antler_r");
        for(int i=0;i<4;i++){upper[i]=root.getChild("leg_"+i);lower[i]=upper[i].getChild("shin");}
    }
    private static CubeListBuilder cube(int u,int v,float x,float y,float z,int w,int h,int d){
        return CubeListBuilder.create().texOffs(u,v).addBox(x,y,z,w,h,d);
    }
    public static LayerDefinition createLayer(){
        MeshDefinition mesh=new MeshDefinition();PartDefinition r=mesh.getRoot();
        // Slightly raised withers, compact barrel and sloping rear. Overlap is internal only.
        r.addOrReplaceChild("body",cube(0,0,-4.5F,-4.5F,-7,9,9,17),PartPose.offset(0,8.5F,0));
        r.addOrReplaceChild("shoulder",cube(54,0,-4,-4.5F,-3,8,10,7),PartPose.offsetAndRotation(0,8,-6,.12F,0,0));
        PartDefinition neck=r.addOrReplaceChild("neck",cube(0,30,-3,-9,-3.5F,6,11,7),PartPose.offsetAndRotation(0,7,-8,.33F,0,0));
        // A short, tapered muzzle, mild forehead and inset eyes painted on the face.
        PartDefinition head=neck.addOrReplaceChild("head",cube(30,30,-2.5F,-3,-4.5F,5,6,7)
            .texOffs(56,30).addBox(-2,-.5F,-8.5F,4,4,4),PartPose.offsetAndRotation(0,-8.5F,-.2F,-.33F,0,0));
        head.addOrReplaceChild("ear_l",cube(80,30,-1.25F,-4,-1.5F,3,4,3),PartPose.offsetAndRotation(2.1F,-1.1F,1.1F,-.35F,.18F,1.18F));
        head.addOrReplaceChild("ear_r",CubeListBuilder.create().texOffs(80,30).mirror().addBox(-1.75F,-4,-1.5F,3,4,3),PartPose.offsetAndRotation(-2.1F,-1.1F,1.1F,-.35F,-.18F,-1.18F));
        buildAntler(head,"antler_l",1);buildAntler(head,"antler_r",-1);
        // Keep the collar just outside the fur.
        neck.addOrReplaceChild("collar",CubeListBuilder.create().texOffs(74,54)
            .addBox(-3,-6,-3.5F,6,2,7,new CubeDeformation(.16F)),PartPose.ZERO);
        for(int i=0;i<4;i++){
            boolean front=i<2;
            float x=i%2==0?2.75F:-2.75F,z=front?-6.65F:6.7F;
            float y=front?11:10;
            PartDefinition leg=r.addOrReplaceChild("leg_"+i,
                front?cube(0,54,-1.5F,0,-1.5F,3,6,3):cube(15,54,-1.75F,0,-2.5F,4,7,5),
                PartPose.offsetAndRotation(x,y,z,front?-.07F:.30F,0,0));
            leg.addOrReplaceChild("shin",cube(36,54,-1,0,-1,2,5,2)
                .texOffs(46,54).addBox(-1.5F,5,-1.5F,3,2,3),
                PartPose.offsetAndRotation(0,front?6:7,0,front?.07F:-.49F,0,0));
        }
        r.addOrReplaceChild("tail",cube(60,54,-1.5F,0,-1.5F,3,4,3),PartPose.offsetAndRotation(0,6.4F,9.7F,.62F,0,0));
        return LayerDefinition.create(mesh,128,80);
    }
    private static void buildAntler(PartDefinition head,String name,int side){
        // Pairs of upward sweeping main beams. Opposite antlers mirror the poses,
        // with broad forward brow tines and three spaced tips on the outer beam.
        PartDefinition base=head.addOrReplaceChild(name,cube(86,0,-1,-3,-1,2,3,2),
            PartPose.offsetAndRotation(side*1.65F,-2.7F,.55F,-.35F,0,side*.37F));
        PartDefinition sweep=base.addOrReplaceChild("sweep",cube(96,0,-.8F,-6,-.8F,2,6,2),
            PartPose.offsetAndRotation(0,-2.7F,0,-.38F,0,side*.80F));
        PartDefinition tip=sweep.addOrReplaceChild("tip",cube(106,0,-.55F,-5,-.55F,1,5,1),
            PartPose.offsetAndRotation(0,-5.7F,0,.12F,0,-side*.58F));
        tip.addOrReplaceChild("crown",cube(112,0,-.5F,-4,-.5F,1,4,1),
            PartPose.offsetAndRotation(0,-4.65F,0,-.27F,0,-side*.53F));
        tip.addOrReplaceChild("fork",cube(118,0,-.5F,-4,-.5F,1,4,1),
            PartPose.offsetAndRotation(0,-2.5F,.15F,.65F,0,side*.12F));
        sweep.addOrReplaceChild("mid",cube(86,12,-.5F,-5,-.5F,1,5,1),
            PartPose.offsetAndRotation(0,-3.3F,0,.24F,0,-side*1.02F));
        base.addOrReplaceChild("brow",cube(92,12,-.65F,-4,-.65F,1,4,1),
            PartPose.offsetAndRotation(0,-1.5F,-.45F,1.02F,0,-side*.35F))
            .addOrReplaceChild("brow_tip",cube(98,12,-.5F,-2,-.5F,1,2,1),
            PartPose.offsetAndRotation(0,-3.8F,0,-.75F,0,0));
    }
    private static void antlerStyle(ModelPart part,int variation,boolean hidden){
        part.visible=!hidden;
        float scale=variation==0?1F:variation==1?.86F:.72F;
        part.xScale=part.yScale=part.zScale=scale;
        ModelPart sweep=part.getChild("sweep"),tip=sweep.getChild("tip");
        tip.getChild("fork").visible=variation==0;
        sweep.getChild("mid").visible=variation!=2;
        part.getChild("brow").getChild("brow_tip").visible=variation!=2;
    }
    @Override public void setupAnim(ReindeerEntity mob,float limbSwing,float limbSwingAmount,float age,float yaw,float pitch){
        float partial=Mth.clamp(age-mob.tickCount,0F,1F);
        float sit=mob.getSitProgress(partial),graze=mob.getGrazeProgress(partial)*(1-sit);
        doe=mob.isDoe();collar.visible=mob.isTame();
        root.y=8.6F*sit;
        float moving=Mth.clamp(limbSwingAmount,0F,1F);
        float fast=Mth.clamp((moving-.5F)*2F,0F,1F);
        float idle=(1-moving)*(1-sit)*(1-graze);
        neck.xRot=.33F+2.10F*graze+Mth.sin(age*.066F)*.022F*idle-.10F*fast;
        neck.yRot=yaw*Mth.DEG_TO_RAD*.23F*(1-graze);
        head.xRot=-.33F+pitch*Mth.DEG_TO_RAD*(1-graze)-.58F*graze+.10F*fast;
        head.yRot=yaw*Mth.DEG_TO_RAD*.77F*(1-graze);
        // Opposite diagonal stride. The hocks bend under the rump when sitting.
        float stride=Mth.cos(limbSwing*.72F)*Mth.lerp(fast,.91F,1.17F)*moving*(1-sit);
        for(int i=0;i<4;i++){
            boolean front=i<2;float walking=i==0||i==3?stride:-stride;
            upper[i].xRot=Mth.lerp(sit,walking+(front?-.07F:.30F),front?-1.28F:1.28F);
            lower[i].xRot=Mth.lerp(sit,Math.max(0,-walking)*.42F+(front?.07F:-.49F),front?2.20F:-2.22F);
        }
        earL.zRot=1.18F+Mth.sin(age*.088F)*.08F;
        earR.zRot=-1.18F-Mth.sin(age*.083F+1.6F)*.08F;
        tail.xRot=.62F+Mth.sin(age*.115F)*.12F;tail.yRot=Mth.sin(age*.125F)*.13F;
        antlerStyle(antlerL,mob.getAntlers(),mob.isBaby()||doe);
        antlerStyle(antlerR,mob.getAntlers(),mob.isBaby()||doe);
    }
    @Override public void renderToBuffer(PoseStack pose,VertexConsumer out,int light,int overlay,float r,float g,float b,float a){
        pose.pushPose();
        float scale=young?.61F:doe?.93F:1F;
        if(scale!=1F){pose.translate(0,1.5F*(1-scale),0);pose.scale(scale,scale,scale);}
        root.render(pose,out,light,overlay,r,g,b,a);pose.popPose();
    }
}
