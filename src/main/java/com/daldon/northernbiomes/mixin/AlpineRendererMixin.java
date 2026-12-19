package com.daldon.northernbiomes.mixin;

import com.daldon.northernbiomes.AlpineCoats;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Optional hook in the exact provided Forge port; the original renderer and model remain installed there. */
@Pseudo
@Mixin(targets="net.satisfy.alpinewhispers.client.renderer.entity.ReindeerRenderer", remap=false)
public abstract class AlpineRendererMixin {
    @Inject(method="getTextureLocation(Lnet/satisfy/alpinewhispers/core/entity/ReindeerEntity;)Lnet/minecraft/resources/ResourceLocation;",
        at=@At("HEAD"), cancellable=true, remap=false, require=0)
    private void northernBiomes$coat(@Coerce Entity animal, CallbackInfoReturnable<ResourceLocation> cir){
        cir.setReturnValue(AlpineCoats.texture(animal));
    }
}
