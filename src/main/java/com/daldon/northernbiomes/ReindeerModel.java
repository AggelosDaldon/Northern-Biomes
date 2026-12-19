package com.daldon.northernbiomes;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.util.Mth;

/** Original angular deer with an upright cream throat, long legs, broad branching antlers and a short tail. */
public final class ReindeerModel extends EntityModel<ReindeerEntity>{
    public static final ModelLayerLocation LAYER=new ModelLayerLocation(NorthernBiomes.id("reindeer"),"main");
    private final ModelPart root,body,neck,head,tail,earL,earR,antlerL,antlerR,collar;
    private final ModelPart[] legs=new ModelPart[4],lower=new ModelPart[4];
    private boolean doe;
    public ReindeerModel(ModelPart root){
        this.root=root;body=root.getChild("body");neck=root.getChild("neck");head=neck.getChild("head");tail=root.getChild("tail");
        collar=neck.getChild("collar");
        earL=head.getChild("ear_l");earR=head.getChild("ear_r");antlerL=head.getChild("antler_l");antlerR=head.getChild("antler_r");
        for(int i=0;i<4;i++){legs[i]=root.getChild("leg_"+i);lower[i]=legs[i].getChild("lower");}
    }
    public static LayerDefinition createLayer(){
        MeshDefinition mesh=new MeshDefinition();PartDefinition root=mesh.getRoot();
        // One solid torso, with a separate neck joint and no coplanar decorative plates.
        root.addOrReplaceChild("body",CubeListBuilder.create().texOffs(0,0).addBox(-4.5F,-4,-4,9,7,13)
            .texOffs(30,44).addBox(-4.75F,-4.5F,-9,9.5F,8,5),PartPose.offset(0,8.5F,0));
        PartDefinition neck=root.addOrReplaceChild("neck",CubeListBuilder.create().texOffs(56,0).addBox(-3,-11,-3,6,12,6),PartPose.offsetAndRotation(0,8.4F,-6.8F,.23F,0,0));
        PartDefinition head=neck.addOrReplaceChild("head",CubeListBuilder.create().texOffs(82,0).addBox(-3,-3,-5,6,6,7)
            .texOffs(82,15).addBox(-2.5F,-.1F,-9,5,3,4),PartPose.offsetAndRotation(0,-10.3F,-.3F,-.23F,0,0));
        head.addOrReplaceChild("ear_l",CubeListBuilder.create().texOffs(104,15).addBox(-1,-4,-1.5F,2,4,3),PartPose.offsetAndRotation(2.65F,-1,1.3F,-.17F,0,1.03F));
        head.addOrReplaceChild("ear_r",CubeListBuilder.create().texOffs(104,15).mirror().addBox(-1,-4,-1.5F,2,4,3),PartPose.offsetAndRotation(-2.65F,-1,1.3F,-.17F,0,-1.03F));
        antler(head,"antler_l",1);antler(head,"antler_r",-1);
        // Slightly raised red band is intentionally visible only on a tamed animal.
        neck.addOrReplaceChild("collar",CubeListBuilder.create().texOffs(0,44).addBox(-3,-8.5F,-3,6,2,6,new CubeDeformation(.15F)),PartPose.ZERO);
        for(int i=0;i<4;i++){
            boolean front=i<2;
            float x=i%2==0?2.8F:-2.8F,z=front?-6.0F:6.25F;
            PartDefinition leg=root.addOrReplaceChild("leg_"+i,
                CubeListBuilder.create().texOffs(front?0:16,29).addBox(-1.5F,0,-1.5F,3,7,front?3:4),PartPose.offsetAndRotation(x,10,z,front?0:.18F,0,0));
            // Narrow lower legs, feet meet adjacent surfaces rather than crossing them.
            leg.addOrReplaceChild("lower",CubeListBuilder.create().texOffs(34,29).addBox(-1,0,-1,2,6,2)
                .texOffs(44,29).addBox(-1.5F,6,-1.5F,3,1,3),PartPose.offsetAndRotation(0,7,0,front?0:-.32F,0,0));
        }
        root.addOrReplaceChild("tail",CubeListBuilder.create().texOffs(110,0).addBox(-1.5F,0,-1,3,4,2),PartPose.offsetAndRotation(0,6.7F,8.6F,.62F,0,0));
        return LayerDefinition.create(mesh,128,64);
    }
    private static void antler(PartDefinition head,String name,int side){
        // Widely swept branches: roots, almost horizontal beams, and spaced upward tines.
        PartDefinition base=head.addOrReplaceChild(name,CubeListBuilder.create().texOffs(58,29).addBox(-1,-3,-1,2,3,2),
            PartPose.offsetAndRotation(1.65F*side,-2.8F,.45F,-.10F,0,.24F*side));
        PartDefinition beam=base.addOrReplaceChild("beam",CubeListBuilder.create().texOffs(68,29).addBox(-.75F,-5,-.75F,1.5F,5,1.5F),
            PartPose.offsetAndRotation(0,-2.85F,0,-.17F,0,1.02F*side));
        PartDefinition extension=beam.addOrReplaceChild("extension",CubeListBuilder.create().texOffs(76,29).addBox(-.65F,-4,-.65F,1.3F,4,1.3F),
            PartPose.offsetAndRotation(0,-4.75F,0,-.12F,0,-.32F*side));
        extension.addOrReplaceChild("terminal",CubeListBuilder.create().texOffs(84,29).addBox(-.5F,-4,-.5F,1,4,1),PartPose.offsetAndRotation(0,-3.85F,0,.04F,0,-.86F*side));
        extension.addOrReplaceChild("outer_tine",CubeListBuilder.create().texOffs(90,29).addBox(-.5F,-3.5F,-.5F,1,3.5F,1),PartPose.offsetAndRotation(0,-2.05F,.25F,.40F,0,-.85F*side));
        beam.addOrReplaceChild("middle_tine",CubeListBuilder.create().texOffs(96,29).addBox(-.55F,-5,-.55F,1.1F,5,1.1F),PartPose.offsetAndRotation(0,-3.2F,0,.03F,0,-1.19F*side));
        beam.addOrReplaceChild("forward_tine",CubeListBuilder.create().texOffs(102,29).addBox(-.5F,-3.5F,-.5F,1,3.5F,1),PartPose.offsetAndRotation(0,-.9F,-.3F,.8F,0,-1.1F*side));
        base.addOrReplaceChild("brow",CubeListBuilder.create().texOffs(108,29).addBox(-.5F,-3,-.5F,1,3,1),PartPose.offsetAndRotation(0,-1.5F,-.4F,.95F,0,-.12F*side));
    }
    private static void antlerStyle(ModelPart part,int variation,boolean hidden){
        part.visible=!hidden;
        float scale=variation==0?1F:variation==1?.76F:.57F;
        part.xScale=part.yScale=part.zScale=scale;
        ModelPart beam=part.getChild("beam"),extension=beam.getChild("extension");
        extension.visible=variation!=2;
        extension.getChild("outer_tine").visible=variation==0;
        beam.getChild("middle_tine").visible=variation!=2;
        beam.getChild("forward_tine").visible=variation==0;
        part.getChild("brow").visible=variation!=2;
    }
    @Override public void setupAnim(ReindeerEntity mob,float limbSwing,float limbSwingAmount,float ageInTicks,float netHeadYaw,float headPitch){
        float partial=Mth.clamp(ageInTicks-mob.tickCount,0F,1F);
        float sit=mob.getSitProgress(partial),graze=mob.getGrazeProgress(partial)*(1-sit);
        doe=mob.isDoe();collar.visible=mob.isTame();
        root.y=10.6F*sit;
        float moving=Mth.clamp(limbSwingAmount,0F,1F);
        float run=Mth.clamp((moving-.48F)*2F,0F,1F);
        float idle=(1-moving)*(1-sit)*(1-graze);
        neck.xRot=.23F+2.26F*graze+Mth.sin(ageInTicks*.075F)*.025F*idle-.12F*run;
        neck.yRot=netHeadYaw*Mth.DEG_TO_RAD*.22F*(1-graze);
        head.xRot=-.23F+headPitch*Mth.DEG_TO_RAD*(1-graze)-.86F*graze+.12F*run;
        head.yRot=netHeadYaw*Mth.DEG_TO_RAD*.78F*(1-graze);
        float a=Mth.cos(limbSwing*.72F)*Mth.lerp(run,1.0F,1.26F)*moving;
        for(int i=0;i<4;i++){
            float walk=i==0||i==3?a:-a;
            float folded=i<2?1.42F:-1.42F;
            legs[i].xRot=Mth.lerp(sit,walk+(i<2?0:.18F),folded);
            lower[i].xRot=Mth.lerp(sit,Math.max(0,-walk)*Mth.lerp(run,.35F,.56F)+(i<2?0:-.32F),-2F*folded);
        }
        earL.zRot=1.03F+Mth.sin(ageInTicks*.095F)*.065F;earR.zRot=-1.03F-Mth.sin(ageInTicks*.091F+1.1F)*.065F;
        tail.xRot=.62F+Mth.sin(ageInTicks*.10F)*.10F;tail.yRot=Mth.sin(ageInTicks*.11F)*.08F;
        antlerStyle(antlerL,mob.getAntlers(),mob.isBaby()||doe);antlerStyle(antlerR,mob.getAntlers(),mob.isBaby()||doe);
    }
    @Override public void renderToBuffer(PoseStack pose,VertexConsumer out,int light,int overlay,float r,float g,float b,float a){
        pose.pushPose();
        // Ground anchoring: scaling around the world-space feet keeps every variant on the floor.
        float scale=young?.60F:doe?.91F:1F;
        if(scale!=1F){pose.translate(0,1.5F*(1-scale),0);pose.scale(scale,scale,scale);}
        root.render(pose,out,light,overlay,r,g,b,a);pose.popPose();
    }
}
