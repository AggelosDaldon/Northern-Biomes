package com.daldon.northernbiomes;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.*;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.DyeColor;

public final class NordicSledRenderer extends EntityRenderer<NordicSled>{
    public static final ModelLayerLocation LAYER=new ModelLayerLocation(NorthernBiomes.id("nordic_sled"),"main");
    private static final ResourceLocation WOOD=tex("wood"),IRON=tex("iron"),CLOTH=tex("cloth"),CARGO=tex("cargo"),WHEEL=tex("wheel"),LANTERN=tex("lantern"),GLOW=tex("glow"),UNLIT=tex("unlit");
    private static ResourceLocation tex(String s){return NorthernBiomes.id("textures/entity/sled/"+s+".png");}
    private final ModelPart wood,iron,runners,wheels,blanket,chest,lantern,glass;
    public NordicSledRenderer(EntityRendererProvider.Context ctx){
        super(ctx);shadowRadius=.85F;
        var root=ctx.bakeLayer(LAYER);
        wood=root.getChild("wood");iron=root.getChild("iron");runners=root.getChild("runners");wheels=root.getChild("wheels");
        blanket=root.getChild("blanket");chest=root.getChild("chest");lantern=root.getChild("lantern");glass=root.getChild("glass");
    }
    private static CubeListBuilder box(CubeListBuilder b,float x,float y,float z,float w,float h,float d){return b.texOffs(0,0).addBox(x,y,z,w,h,d);}
    public static LayerDefinition layer(){
        MeshDefinition mesh=new MeshDefinition();var root=mesh.getRoot();
        CubeListBuilder wood=CubeListBuilder.create();
        // Open Scandinavian timber sledge: individual floor boards, side rails and rear bench.
        for(int x=-11;x<11;x+=4) box(wood,x,13,-16,Math.min(4,11-x),2,35);
        for(int side:new int[]{-1,1}){
            float x=side<0?-13:11;
            box(wood,x,7,-16,2,2,35);box(wood,x,9,-14,2,4,2);box(wood,x,9,0,2,4,2);box(wood,x,9,17,2,4,2);
            box(wood,x,11,-16,2,2,35);
            box(wood,side<0?-9:7,14,-30,2,2,14); // drawbars project towards animal
        }
        box(wood,-11,9,17,22,4,2);box(wood,-11,9,-16,22,3,2);
        // Seat with a shallow wooden back; cargo is behind it.
        box(wood,-10,11,-3,20,2,10);box(wood,-10,6,7,20,5,2);
        box(wood,-11,17,-12,22,2,3);box(wood,-11,17,11,22,2,3);
        root.addOrReplaceChild("wood",wood,PartPose.ZERO);
        CubeListBuilder steel=CubeListBuilder.create();box(steel,-10,15,-30,20,2,2);
        for(int side:new int[]{-1,1})for(int z:new int[]{-13,13})box(steel,side<0?-12:10,8,z,2,2,2);
        root.addOrReplaceChild("iron",steel,PartPose.ZERO);
        CubeListBuilder runners=CubeListBuilder.create();
        for(int side:new int[]{-1,1}){
            float x=side<0?-11:8;
            box(runners,x,22,-16,3,2,37);box(runners,x,20,-21,3,2,5);box(runners,x,18,-23,3,2,2);
            box(runners,x,16,-24,3,2,1);box(runners,x,19,-12,3,3,3);box(runners,x,19,12,3,3,3);
        }
        root.addOrReplaceChild("runners",runners,PartPose.ZERO);
        var wheelRoot=root.addOrReplaceChild("wheels",CubeListBuilder.create(),PartPose.ZERO);
        for(int i=0;i<4;i++){
            int side=i%2==0?1:-1;float z=i<2?-11:12;
            CubeListBuilder w=CubeListBuilder.create();
            box(w,-1.5F,-3.5F,-4.5F,3,7,9);box(w,-1.5F,-4.5F,-2.5F,3,1,5);box(w,-1.5F,3.5F,-2.5F,3,1,5);
            box(w,side<0?-2.5F:1.5F,-1.5F,-1.5F,1,3,3);
            wheelRoot.addOrReplaceChild("wheel"+i,w,PartPose.offset(side*12.5F,19.5F,z));
        }
        var cloth=CubeListBuilder.create();box(cloth,-9.5F,10,-3,19,1,10);box(cloth,-9.5F,11,-4,19,4,1);box(cloth,-9.5F,7,6,19,3,1);
        root.addOrReplaceChild("blanket",cloth,PartPose.ZERO);
        var cargo=CubeListBuilder.create();box(cargo,-9,4,9,18,8,9);box(cargo,-9,2,9,18,2,9);
        root.addOrReplaceChild("chest",cargo,PartPose.ZERO);
        var l=CubeListBuilder.create();box(l,10,3,-12,5,1,5);box(l,10,9,-12,5,1,5);
        for(int x:new int[]{10,14})for(int z:new int[]{-12,-8})box(l,x,4,z,1,5,1);
        box(l,11,1,-11,3,2,3);
        root.addOrReplaceChild("lantern",l,PartPose.ZERO);
        root.addOrReplaceChild("glass",box(CubeListBuilder.create(),11,4,-11,3,5,3),PartPose.ZERO);
        return LayerDefinition.create(mesh,128,128);
    }
    private static void draw(ModelPart p,PoseStack pose,MultiBufferSource buf,ResourceLocation tex,int light,float r,float g,float b){
        p.render(pose,buf.getBuffer(RenderType.entityCutoutNoCull(tex)),light,OverlayTexture.NO_OVERLAY,r,g,b,1);
    }
    @Override public ResourceLocation getTextureLocation(NordicSled sled){return WOOD;}
    @Override public void render(NordicSled sled,float yaw,float partial,PoseStack pose,MultiBufferSource buffer,int light){
        pose.pushPose();pose.mulPose(Axis.YP.rotationDegrees(180-yaw));pose.translate(0,1.5,0);pose.scale(-1,-1,1);
        draw(wood,pose,buffer,WOOD,light,1,1,1);draw(iron,pose,buffer,IRON,light,1,1,1);
        if(sled.hasWheels()){
            for(var p:wheels.getAllParts().toList())if(p!=wheels)p.xRot=sled.wheelAngle(partial);
            draw(wheels,pose,buffer,WHEEL,light,1,1,1);
        }else draw(runners,pose,buffer,IRON,light,1,1,1);
        if(sled.blanketColor()>=0){float[] c=DyeColor.byId(sled.blanketColor()).getTextureDiffuseColors();draw(blanket,pose,buffer,CLOTH,light,c[0],c[1],c[2]);}
        if(sled.hasChest())draw(chest,pose,buffer,CARGO,light,1,1,1);
        if(sled.hasLantern()){draw(lantern,pose,buffer,LANTERN,light,1,1,1);draw(glass,pose,buffer,sled.isLit()?GLOW:UNLIT,sled.isLit()?15728880:light,1,1,1);}
        pose.popPose();super.render(sled,yaw,partial,pose,buffer,light);
    }
}
