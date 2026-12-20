package com.daldon.northernbiomes;

import net.minecraft.commands.Commands;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid="northern_biomes")
public final class AlpineCommands {
    private AlpineCommands() {}
    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("nordiclocate").requires(s -> s.hasPermission(2))
                .then(Commands.literal("mine").executes(c -> LargeLandformFeature.locate(c.getSource(),false,true)))
                .then(Commands.literal("cave").executes(c -> LargeLandformFeature.locate(c.getSource(),true)))
                .then(Commands.literal("trail").executes(c -> LargeLandformFeature.locate(c.getSource(),false))));
    }
}
