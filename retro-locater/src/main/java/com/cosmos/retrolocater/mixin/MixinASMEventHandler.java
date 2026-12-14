package com.cosmos.retrolocater.mixin;

import com.cosmos.retrolocater.record.WorldGenCapture;
import com.cosmos.retrolocater.util.ModOwnerLookup;
import cpw.mods.fml.common.ModContainer;
import cpw.mods.fml.common.eventhandler.ASMEventHandler;
import cpw.mods.fml.common.eventhandler.Event;
import net.minecraft.world.World;
import net.minecraftforge.event.terraingen.DecorateBiomeEvent;
import net.minecraftforge.event.terraingen.OreGenEvent;
import net.minecraftforge.event.terraingen.PopulateChunkEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.reflect.Method;

@Mixin(value = ASMEventHandler.class, remap = false)
public abstract class MixinASMEventHandler {

    @Shadow
    private ModContainer owner;

    @Unique
    private Class<?> retrolocater$listenerClass;

    @Inject(method = "<init>(Ljava/lang/Object;Ljava/lang/reflect/Method;Lcpw/mods/fml/common/ModContainer;)V", at = @At("RETURN"))
    private void retrolocater$rememberListener(Object target, Method method, ModContainer owner, CallbackInfo ci) {
        retrolocater$listenerClass = method.getDeclaringClass();
    }

    @Inject(method = "invoke", at = @At("HEAD"))
    private void retrolocater$beginListener(Event event, CallbackInfo ci) {
        World world = retrolocater$worldOf(event);
        if (world != null && retrolocater$listenerClass != null) {
            String modId = owner != null ? owner.getModId() : ModOwnerLookup.ownerOf(retrolocater$listenerClass);
            WorldGenCapture.beginListener(modId, retrolocater$listenerClass, world);
        }
    }

    @Inject(method = "invoke", at = @At("RETURN"))
    private void retrolocater$endListener(Event event, CallbackInfo ci) {
        if (retrolocater$worldOf(event) != null && retrolocater$listenerClass != null) {
            WorldGenCapture.endListener();
        }
    }

    @Unique
    private static World retrolocater$worldOf(Event event) {
        if (event instanceof PopulateChunkEvent) {
            return ((PopulateChunkEvent) event).world;
        }
        if (event instanceof DecorateBiomeEvent) {
            return ((DecorateBiomeEvent) event).world;
        }
        if (event instanceof OreGenEvent) {
            return ((OreGenEvent) event).world;
        }
        return null;
    }

}
