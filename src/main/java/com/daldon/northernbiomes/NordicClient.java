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
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(modid=NorthernBiomes.ID, bus=Mod.EventBusSubscriber.Bus.MOD, value=Dist.CLIENT)
public final class NordicClient {
    @SubscribeEvent public static void setup(FMLClientSetupEvent event) { event.enqueueWork(() -> Sheets.addWoodType(NorthernBiomes.WOOD_TYPE)); }
    @SubscribeEvent public static void layers(EntityRenderersEvent.RegisterLayerDefinitions event){event.registerLayerDefinition(ReindeerModel.LAYER,ReindeerModel::createLayer);}
    @SubscribeEvent public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(NorthernBiomes.REINDEER.get(),ReindeerRenderer::new);
        event.registerEntityRenderer(NorthernBiomes.BOAT_ENTITY.get(), ctx -> new Renderer(ctx, false));
        event.registerEntityRenderer(NorthernBiomes.CHEST_BOAT_ENTITY.get(), ctx -> new Renderer(ctx, true));
    }
    private static final class ReindeerRenderer extends MobRenderer<ReindeerEntity,ReindeerModel>{
        private static final ResourceLocation[] COATS=java.util.stream.Stream.of("reindeer","reindeer_gray","reindeer_chestnut","reindeer_dark","reindeer_white").map(n->NorthernBiomes.id("textures/entity/reindeer/"+n+".png")).toArray(ResourceLocation[]::new);
        ReindeerRenderer(EntityRendererProvider.Context ctx){super(ctx,new ReindeerModel(ctx.bakeLayer(ReindeerModel.LAYER)),.68F);}
        @Override public ResourceLocation getTextureLocation(ReindeerEntity animal){return COATS[animal.getCoat()];}
    }
    private static final class Renderer extends BoatRenderer {
        private final ResourceLocation texture;
        Renderer(EntityRendererProvider.Context ctx, boolean chest) { super(ctx, chest); texture = NorthernBiomes.id("textures/entity/" + (chest ? "chest_boat" : "boat") + "/nordic_spruce.png"); }
        @Override public Pair<ResourceLocation, ListModel<Boat>> getModelWithLocation(Boat boat) { return Pair.of(texture, super.getModelWithLocation(boat).getSecond()); }
    }
}
