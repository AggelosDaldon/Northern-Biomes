package com.daldon.northernbiomes;

import com.mojang.datafixers.util.Pair;
import net.minecraft.client.model.ListModel;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.entity.BoatRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.event.RegisterColorHandlersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(modid=NorthernBiomes.ID, bus=Mod.EventBusSubscriber.Bus.MOD, value=Dist.CLIENT)
public final class NordicClient {
    @SubscribeEvent public static void setup(FMLClientSetupEvent event) { event.enqueueWork(() -> Sheets.addWoodType(NorthernBiomes.WOOD_TYPE)); }
    private static net.minecraft.world.level.block.Block[] plankBlocks(){
        return new net.minecraft.world.level.block.Block[]{
            NorthernBiomes.PLANKS.get(),NorthernBiomes.STAIRS.get(),NorthernBiomes.SLAB.get(),
            NorthernBiomes.FENCE.get(),NorthernBiomes.FENCE_GATE.get(),NorthernBiomes.BUTTON.get(),
            NorthernBiomes.PRESSURE_PLATE.get()
        };
    }
    @SubscribeEvent public static void tintBlocks(RegisterColorHandlersEvent.Block event){
        event.register((state,level,pos,index)->NordicTintModel.color(NordicTintModel.PLANK),plankBlocks());
        event.register((state,level,pos,index)->NordicTintModel.color(NordicTintModel.LEAF),NorthernBiomes.LEAVES.get(),NorthernBiomes.SHRUB.get());
        event.register((state,level,pos,index)->NordicTintModel.color(NordicTintModel.STRIPPED),NorthernBiomes.STRIPPED_LOG.get(),NorthernBiomes.STRIPPED_WOOD.get());
    }
    @SubscribeEvent public static void tintItems(RegisterColorHandlersEvent.Item event){
        event.register((stack,index)->NordicTintModel.color(NordicTintModel.PLANK),plankBlocks());
        event.register((stack,index)->NordicTintModel.color(NordicTintModel.LEAF),NorthernBiomes.LEAVES.get(),NorthernBiomes.SHRUB.get());
        event.register((stack,index)->NordicTintModel.color(NordicTintModel.STRIPPED),NorthernBiomes.STRIPPED_LOG.get(),NorthernBiomes.STRIPPED_WOOD.get());
    }
    @SubscribeEvent public static void tintModels(ModelEvent.ModifyBakingResult event){
        var cache=new java.util.concurrent.ConcurrentHashMap<net.minecraft.client.renderer.block.model.BakedQuad,net.minecraft.client.renderer.block.model.BakedQuad>();
        event.getModels().replaceAll((id,model)->{
            if(!id.getNamespace().equals(NorthernBiomes.ID))return model;
            String name=id.getPath();
            if(name.startsWith("nordic_spruce_")||name.startsWith("stripped_nordic_spruce_")||name.equals("nordic_shrub"))
                return new NordicTintModel(model,cache);
            return model;
        });
    }
    @SubscribeEvent public static void layers(EntityRenderersEvent.RegisterLayerDefinitions event){event.registerLayerDefinition(ReindeerModel.LAYER,ReindeerModel::createLayer);event.registerLayerDefinition(NordicSledRenderer.LAYER,NordicSledRenderer::layer);}
    @SubscribeEvent public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(NorthernBiomes.REINDEER.get(),ReindeerRenderer::new);
        event.registerEntityRenderer(NorthernBiomes.SLED_ENTITY.get(),NordicSledRenderer::new);
        event.registerEntityRenderer(NorthernBiomes.CART_ENTITY.get(),NordicSledRenderer::new);
        event.registerEntityRenderer(NorthernBiomes.BOAT_ENTITY.get(), ctx -> new Renderer(ctx, false));
        event.registerEntityRenderer(NorthernBiomes.CHEST_BOAT_ENTITY.get(), ctx -> new Renderer(ctx, true));
    }
    private static final class ReindeerRenderer extends MobRenderer<ReindeerEntity,ReindeerModel>{
        private static final String[] NAMES={"reindeer","reindeer_gray","reindeer_chestnut","reindeer_dark","reindeer_white"};
        private static final ResourceLocation[] COATS=java.util.Arrays.stream(NAMES).map(n->NorthernBiomes.id("textures/entity/reindeer/"+n+".png")).toArray(ResourceLocation[]::new);
        private static final ResourceLocation[] FAWNS=java.util.Arrays.stream(NAMES).map(n->NorthernBiomes.id("textures/entity/reindeer/"+n+"_fawn.png")).toArray(ResourceLocation[]::new);
        ReindeerRenderer(EntityRendererProvider.Context ctx){super(ctx,new ReindeerModel(ctx.bakeLayer(ReindeerModel.LAYER)),.68F);}
        @Override public ResourceLocation getTextureLocation(ReindeerEntity animal){return (animal.isBaby()?FAWNS:COATS)[animal.getCoat()];}
    }
    private static final class Renderer extends BoatRenderer {
        private final ResourceLocation texture;
        Renderer(EntityRendererProvider.Context ctx, boolean chest) { super(ctx, chest); texture = NorthernBiomes.id("textures/entity/" + (chest ? "chest_boat" : "boat") + "/nordic_spruce.png"); }
        @Override public Pair<ResourceLocation, ListModel<Boat>> getModelWithLocation(Boat boat) { return Pair.of(texture, super.getModelWithLocation(boat).getSecond()); }
    }
}
