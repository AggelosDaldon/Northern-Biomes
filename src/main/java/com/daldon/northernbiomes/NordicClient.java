package com.daldon.northernbiomes;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.event.RegisterColorHandlersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid=NorthernBiomes.ID, bus=Mod.EventBusSubscriber.Bus.MOD, value=Dist.CLIENT)
public final class NordicClient {
    private static net.minecraft.world.level.block.Block[] plankBlocks(){
        return new net.minecraft.world.level.block.Block[]{
            NorthernBiomes.PLANKS.get(),NorthernBiomes.STAIRS.get(),NorthernBiomes.SLAB.get(),
            NorthernBiomes.FENCE.get(),NorthernBiomes.FENCE_GATE.get(),NorthernBiomes.BUTTON.get(),
            NorthernBiomes.PRESSURE_PLATE.get()
        };
    }
    @SubscribeEvent public static void tintBlocks(RegisterColorHandlersEvent.Block event){
        event.register((s,l,p,i)->0xD6BFC5,NorthernBiomes.DOOR.get(),NorthernBiomes.TRAPDOOR.get());
        event.register((s,l,p,i)->0xFFE6C5,ChestnutWood.DOOR.get(),ChestnutWood.TRAPDOOR.get());
        event.register((state,level,pos,index)->NordicTintModel.color(NordicTintModel.PLANK),plankBlocks());
        event.register((state,level,pos,index)->NordicTintModel.color(NordicTintModel.LEAF),NorthernBiomes.LEAVES.get(),NorthernBiomes.FROZEN_LEAVES.get(),NorthernBiomes.SHRUB.get());
        event.register((state,level,pos,index)->NordicTintModel.color(NordicTintModel.STRIPPED),NorthernBiomes.STRIPPED_LOG.get(),NorthernBiomes.STRIPPED_WOOD.get());
        event.register((state,level,pos,index)->NordicTintModel.color(index),ChestnutWood.LOG.get(),ChestnutWood.WOOD.get(),ChestnutWood.STRIP_LOG.get(),ChestnutWood.STRIP_WOOD.get(),ChestnutWood.LEAVES.get());
    }
    @SubscribeEvent public static void tintItems(RegisterColorHandlersEvent.Item event){
        event.register((s,i)->0xD6BFC5,NorthernBiomes.DOOR.get(),NorthernBiomes.TRAPDOOR.get());
        event.register((s,i)->0xFFE6C5,ChestnutWood.DOOR.get(),ChestnutWood.TRAPDOOR.get());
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
}
