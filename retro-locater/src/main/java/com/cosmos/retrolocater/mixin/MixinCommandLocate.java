package com.cosmos.retrolocater.mixin;

import com.cosmos.retrolocater.command.LocateCommand;
import net.minecraft.command.CommandException;
import net.minecraft.command.CommandLocate;
import net.minecraft.command.ICommandSender;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import javax.annotation.Nullable;
import java.util.List;

/**
 * Hands /locate to LocateCommand, which adds the "structure" and "biome" forms of later versions.
 */
@Mixin(CommandLocate.class)
public abstract class MixinCommandLocate {

    @Inject(method = "execute", at = @At("HEAD"), cancellable = true)
    private void retrolocater$execute(MinecraftServer server, ICommandSender sender, String[] args, CallbackInfo ci) throws CommandException {
        LocateCommand.execute(sender, args);
        ci.cancel();
    }

    @Inject(method = "getUsage", at = @At("HEAD"), cancellable = true)
    private void retrolocater$usage(ICommandSender sender, CallbackInfoReturnable<String> cir) {
        cir.setReturnValue(LocateCommand.USAGE);
    }

    @Inject(method = "getTabCompletions", at = @At("HEAD"), cancellable = true)
    private void retrolocater$tabCompletions(MinecraftServer server, ICommandSender sender, String[] args, @Nullable BlockPos targetPos, CallbackInfoReturnable<List<String>> cir) {
        cir.setReturnValue(LocateCommand.tabCompletions(sender, args));
    }

}
