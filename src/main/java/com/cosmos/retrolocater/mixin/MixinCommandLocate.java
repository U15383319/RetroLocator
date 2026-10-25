package com.cosmos.retrolocater.mixin;

import com.cosmos.retrolocater.locate.StructureLocateHandler;
import com.cosmos.retrolocater.locate.StructureQuery;
import net.minecraft.command.CommandLocate;
import net.minecraft.command.ICommandSender;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

@Mixin(CommandLocate.class)
public abstract class MixinCommandLocate {

    @Inject(method = "getTabCompletions", at = @At("RETURN"), cancellable = true)
    private void retrolocater$addModdedStructures(MinecraftServer server, ICommandSender sender, String[] args, @Nullable BlockPos targetPos, CallbackInfoReturnable<List<String>> cir) {
        if (args.length != 1) {
            return;
        }
        World world = sender.getEntityWorld();
        if (!(world instanceof WorldServer)) {
            return;
        }
        String typed = StructureQuery.normalize(args[0]);
        List<String> completions = new ArrayList<>(cir.getReturnValue());
        for (String id : StructureLocateHandler.knownIds((WorldServer) world)) {
            if (!completions.contains(id) && retrolocater$startsWithAnyForm(id, typed)) {
                completions.add(id);
            }
        }
        cir.setReturnValue(completions);
    }

    /**
     * Typing "tow" suggests "somemod:tower" and "somemod:castle/tower_top"
     */
    @Unique
    private static boolean retrolocater$startsWithAnyForm(String id, String typed) {
        for (String form : StructureQuery.forms(id)) {
            if (form.startsWith(typed)) {
                return true;
            }
        }
        return false;
    }

}
