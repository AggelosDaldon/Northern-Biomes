package com.daldon.northernbiomes;

import com.mojang.datafixers.util.Pair;
import net.minecraft.client.model.ListModel;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.entity.BoatRenderer;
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
    @SubscribeEvent public static void setup(FMLClientSetupEvent event) { event.enqueueWork(() -> {Sheets.addWoodType(NorthernBiomes.WOOD_TYPE);Sheets.addWoodType(ChestnutWood.TYPE);}); }
    private static net.minecraft.world.level.block.Block[] plankBlocks(){
        return new net.minecraft.world.level.block.Block[]{
            NorthernBiomes.PLANKS.get(),NorthernBiomes.STAIRS.get(),NorthernBiomes.SLAB.get(),
            NorthernBiomes.FENCE.get(),NorthernBiomes.FENCE_GATE.get(),NorthernBiomes.BUTTON.get(),
            NorthernBiomes.PRESSURE_PLATE.get()
        };
    }
    @SubscribeEvent public static void tintBlocks(RegisterColorHandlersEvent.Block event){
        event.register((state,level,pos,index)->NordicTintModel.color(NordicTintModel.PLANK),plankBlocks());
        event.register((state,level,pos,index)->NordicTintModel.color(NordicTintModel.LEAF),NorthernBiomes.LEAVES.get(),NorthernBiomes.FROZEN_LEAVES.get(),NorthernBiomes.SHRUB.get());
        event.register((state,level,pos,index)->NordicTintModel.color(NordicTintModel.STRIPPED),NorthernBiomes.STRIPPED_LOG.get(),NorthernBiomes.STRIPPED_WOOD.get());
        event.register((state,level,pos,index)->NordicTintModel.color(index),ChestnutWood.LOG.get(),ChestnutWood.WOOD.get(),ChestnutWood.STRIP_LOG.get(),ChestnutWood.STRIP_WOOD.get(),ChestnutWood.LEAVES.get());
    }
    @SubscribeEvent public static void tintItems(RegisterColorHandlersEvent.Item event){
        event.register((stack,index)->NordicTintModel.color(NordicTintModel.PLANK),plankBlocks());
        event.register((stack,index)->NordicTintModel.color(NordicTintModel.LEAF),NorthernBiomes.LEAVES.get(),NorthernBiomes.FROZEN_LEAVES.get(),NorthernBiomes.SHRUB.get());
        event.register((stack,index)->NordicTintModel.color(NordicTintModel.STRIPPED),NorthernBiomes.STRIPPED_LOG.get(),NorthernBiomes.STRIPPED_WOOD.get());
        event.register((stack,index)->NordicTintModel.color(index),ChestnutWood.LOG.get(),ChestnutWood.WOOD.get(),ChestnutWood.STRIP_LOG.get(),ChestnutWood.STRIP_WOOD.get(),ChestnutWood.LEAVES.get());
    }
    @SubscribeEvent public static void tintModels(ModelEvent.ModifyBakingResult event){
        var cache=new java.util.concurrent.ConcurrentHashMap<net.minecraft.client.renderer.block.model.BakedQuad,net.minecraft.client.renderer.block.model.BakedQuad>();
        event.getModels().replaceAll((id,model)->{
            if(!id.getNamespace().equals(NorthernBiomes.ID))return model;
            String name=id.getPath();
            if(name.startsWith("frozen_nordic_spruce_")||name.startsWith("nordic_spruce_")||name.startsWith("stripped_nordic_spruce_")||name.equals("nordic_shrub")||name.startsWith("chestnut_")||name.startsWith("stripped_chestnut_"))
                return new NordicTintModel(model,cache);
            return model;
        });
    }
    @SubscribeEvent public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(NorthernBiomes.BOAT_ENTITY.get(), ctx -> new Renderer(ctx, false,"nordic_spruce"));
        event.registerEntityRenderer(NorthernBiomes.CHEST_BOAT_ENTITY.get(), ctx -> new Renderer(ctx, true,"nordic_spruce"));
        event.registerEntityRenderer(ChestnutWood.BOAT_ENTITY.get(),ctx->new Renderer(ctx,false,"chestnut"));
        event.registerEntityRenderer(ChestnutWood.CHEST_BOAT_ENTITY.get(),ctx->new Renderer(ctx,true,"chestnut"));
    }
    private static final class Renderer extends BoatRenderer {
        private final ResourceLocation texture;
        Renderer(EntityRendererProvider.Context ctx, boolean chest,String wood) { super(ctx, chest); texture = NorthernBiomes.id("textures/entity/" + (chest ? "chest_boat" : "boat") + "/" + wood + ".png"); }
        @Override public Pair<ResourceLocation, ListModel<Boat>> getModelWithLocation(Boat boat) { return Pair.of(texture, super.getModelWithLocation(boat).getSecond()); }
    }
}
