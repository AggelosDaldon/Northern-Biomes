package com.daldon.northernbiomes;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.client.model.BakedModelWrapper;
import net.minecraftforge.client.model.data.ModelData;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentMap;

/** Adds tint indices only to the mod's own baked models that reference Minecraft's built-in textures. */
final class NordicTintModel extends BakedModelWrapper<BakedModel> {
    static final int LEAF=0, PLANK=1, STRIPPED=2,CHESTNUT_BARK=3,CHESTNUT_END=4,CHESTNUT_LEAF=5,CHESTNUT_STRIPPED=6;
    private static final ResourceLocation LEAVES=new ResourceLocation("minecraft","block/spruce_leaves");
    private static final ResourceLocation PLANKS=new ResourceLocation("minecraft","block/spruce_planks");
    private static final ResourceLocation STRIP_LOG=new ResourceLocation("minecraft","block/stripped_spruce_log");
    private static final ResourceLocation STRIP_TOP=new ResourceLocation("minecraft","block/stripped_spruce_log_top");
    private final ConcurrentMap<BakedQuad,BakedQuad> cache;
    NordicTintModel(BakedModel base,ConcurrentMap<BakedQuad,BakedQuad> cache){super(base);this.cache=cache;}
    static int color(int tint){
        return switch(tint){case LEAF -> 0x4F805A;case PLANK -> 0xE2C3C9;case STRIPPED -> 0xDDC3BA;case CHESTNUT_BARK -> 0xC8A999;case CHESTNUT_END -> 0xD6B38F;case CHESTNUT_LEAF -> 0x67864D;case CHESTNUT_STRIPPED -> 0xE2B991;default -> 0xFFFFFF;};
    }
    private static int tint(BakedQuad quad){
        var sprite=quad.getSprite().contents().name();
        if(sprite.equals(LEAVES))return LEAF;
        if(sprite.getNamespace().equals("minecraft")){
            switch(sprite.getPath()){
                case "block/spruce_door_top":case "block/spruce_door_bottom":case "block/spruce_trapdoor":case "item/spruce_door":return PLANK;
                case "block/oak_log":return CHESTNUT_BARK;
                case "block/oak_log_top":return CHESTNUT_END;
                case "block/stripped_oak_log":case "block/stripped_oak_log_top":return CHESTNUT_STRIPPED;
                case "block/oak_leaves":return CHESTNUT_LEAF;
            }
        }
        if(sprite.equals(PLANKS))return PLANK;
        if(sprite.equals(STRIP_LOG)||sprite.equals(STRIP_TOP))return STRIPPED;
        return -1;
    }
    private List<BakedQuad> tinted(List<BakedQuad> original){
        List<BakedQuad> result=null;
        for(int i=0;i<original.size();i++){
            BakedQuad q=original.get(i);int index=tint(q);
            if(index<0||q.getTintIndex()==index)continue;
            if(result==null)result=new ArrayList<>(original);
            result.set(i,cache.computeIfAbsent(q,key->new BakedQuad(key.getVertices(),index,key.getDirection(),key.getSprite(),key.isShade(),key.hasAmbientOcclusion())));
        }
        return result==null?original:result;
    }
    @Override public List<BakedQuad> getQuads(BlockState state,Direction face,RandomSource random){
        return tinted(originalModel.getQuads(state,face,random));
    }
    @Override public List<BakedQuad> getQuads(BlockState state,Direction face,RandomSource random,ModelData data,RenderType type){
        return tinted(originalModel.getQuads(state,face,random,data,type));
    }
    // Forge may return the base model for item transforms/pass rendering; keep the tint wrapper.
    private BakedModel wrap(BakedModel model){return model==originalModel?this:model instanceof NordicTintModel?model:new NordicTintModel(model,cache);}
    @Override public BakedModel applyTransform(ItemDisplayContext context,PoseStack pose,boolean leftHand){
        return wrap(originalModel.applyTransform(context,pose,leftHand));
    }
    @Override public List<BakedModel> getRenderPasses(ItemStack stack,boolean fabulous){
        return originalModel.getRenderPasses(stack,fabulous).stream().map(this::wrap).toList();
    }
}
