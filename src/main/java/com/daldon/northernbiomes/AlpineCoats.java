package com.daldon.northernbiomes;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.SimpleTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.entity.Entity;

/** Generates distinct coats at runtime from the user's installed Alpine Whispers texture.
 * No Alpine assets bundled; the host mod supplies all UVs, geometry, animations, audio and gameplay. */
public final class AlpineCoats {
    private static final ResourceLocation SOURCE = new ResourceLocation("alpinewhispers", "textures/entity/reindeer.png");
    private static final ResourceLocation[] VARIANTS = {
        NorthernBiomes.id("alpine_coat/chestnut"),NorthernBiomes.id("alpine_coat/ash"),
        NorthernBiomes.id("alpine_coat/charcoal"),NorthernBiomes.id("alpine_coat/winter"),
        NorthernBiomes.id("alpine_coat/honey")
    };
    public static ResourceLocation texture(Entity animal){
        int index=Math.floorMod(animal.getUUID().hashCode(),VARIANTS.length);
        var manager=Minecraft.getInstance().getTextureManager();
        var key=VARIANTS[index];
        if(!(manager.getTexture(key,null) instanceof CoatTexture)) manager.register(key,new CoatTexture(index));
        return key;
    }
    private static final class CoatTexture extends SimpleTexture {
        private final int variant;
        CoatTexture(int variant){ super(SOURCE); this.variant=variant; }
        @Override protected TextureImage getTextureImage(ResourceManager rm){
            TextureImage source=super.getTextureImage(rm);
            try {
                NativeImage img=source.getImage();
                for(int y=0;y<img.getHeight();y++)for(int x=0;x<img.getWidth();x++){
                    int p=img.getPixelRGBA(x,y);
                    int a=p>>>24, r=p&255,g=(p>>>8)&255,b=(p>>>16)&255;
                    // Preserve alpha, pupils, nearly black outlines and saturated equipment.
                    if(a==0||Math.max(r,Math.max(g,b))<38||r<g*.85||b>r*1.12||r-g>85&&g<50)continue;
                    float l=(r*.30F+g*.59F+b*.11F)/255F;
                    float chroma=(Math.max(r,Math.max(g,b))-Math.min(r,Math.min(g,b)))/255F;
                    float mix=Math.min(.55F,Math.max(0F,(chroma-.045F)*2F));
                    int[] dark,light;
                    switch(variant){
                        case 0 -> {dark=new int[]{58,32,23};light=new int[]{214,143,97};}
                        case 1 -> {dark=new int[]{51,47,44};light=new int[]{185,173,157};}
                        case 2 -> {dark=new int[]{27,24,23};light=new int[]{133,117,99};}
                        case 3 -> {dark=new int[]{95,79,64};light=new int[]{249,241,222};mix=Math.max(mix,.62F);}
                        default -> {dark=new int[]{66,39,23};light=new int[]{232,191,126};}
                    }
                    float t=(float)Math.pow(l,variant==3?.54:.88);
                    int rr=blend(r,dark[0]+(light[0]-dark[0])*t,mix);
                    int gg=blend(g,dark[1]+(light[1]-dark[1])*t,mix);
                    int bb=blend(b,dark[2]+(light[2]-dark[2])*t,mix);
                    img.setPixelRGBA(x,y,a<<24|bb<<16|gg<<8|rr);
                }
                return source;
            }catch(java.io.IOException e){return source;}
        }
        private static int blend(int base,float next,float amount){return Math.max(0,Math.min(255,Math.round(base+(next-base)*amount)));}
    }
}
