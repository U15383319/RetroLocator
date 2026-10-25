package com.cosmos.retrolocater.command;

import com.cosmos.retrolocater.locate.StructureLocateHandler;
import com.cosmos.retrolocater.locate.StructureQuery;
import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.DimensionManager;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * /retrolocate list [filter] [dimension]: the structure ids /locate can answer. Mostly for the server console,
 * which has no tab completion.
 */
public class CommandRetroLocate extends CommandBase {

    @Override
    public String getName() {
        return "retrolocate";
    }

    @Override
    public String getUsage(ICommandSender sender) {
        return "/retrolocate list [filter] [dimension]";
    }

    @Override
    public int getRequiredPermissionLevel() {
        // Same as /locate
        return 2;
    }

    @Override
    public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
        if (args.length < 1 || args.length > 3 || !"list".equalsIgnoreCase(args[0])) {
            throw new WrongUsageException(getUsage(sender));
        }
        String filter = args.length > 1 ? args[1] : "*";
        WorldServer world = args.length > 2 ? worldOf(server, parseInt(args[2])) : worldOf(sender);

        List<Map.Entry<String, List<String>>> shown = new ArrayList<>();
        for (Map.Entry<String, List<String>> entry : StructureLocateHandler.describeIds(world).entrySet()) {
            if (matches(filter, entry.getKey())) {
                shown.add(entry);
            }
        }
        String dimension = world.provider.getDimensionType().getName() + " (" + world.provider.getDimension() + ")";
        String filtered = "*".equals(filter) ? "" : " matching \"" + filter + "\"";
        sender.sendMessage(new TextComponentString(shown.size() + " structure ids known to Retro Locater in " + dimension + filtered + ":"));
        for (Map.Entry<String, List<String>> entry : shown) {
            ITextComponent line = new TextComponentString("  " + entry.getKey());
            ITextComponent sources = new TextComponentString("  " + String.join(", ", entry.getValue()));
            sources.getStyle().setColor(TextFormatting.GRAY);
            sender.sendMessage(line.appendSibling(sources));
        }
    }

    /**
     * With '*' the filter works like a /locate query, without it any id containing the filter matches, which
     * suits browsing better. Like in /locate, the mod id only counts when the filter has a ':'.
     */
    private static boolean matches(String filter, String id) {
        if (filter.contains("*")) {
            return StructureQuery.parse(filter).matches(id);
        }
        String normalized = StructureQuery.normalize(id);
        if (!StructureQuery.hasNamespace(filter)) {
            normalized = normalized.substring(normalized.indexOf(':') + 1);
        }
        return normalized.contains(StructureQuery.normalize(filter));
    }

    private static WorldServer worldOf(ICommandSender sender) throws CommandException {
        World world = sender.getEntityWorld();
        if (!(world instanceof WorldServer)) {
            throw new CommandException("This command only works on the server");
        }
        return (WorldServer) world;
    }

    private static WorldServer worldOf(MinecraftServer server, int dimension) throws CommandException {
        if (!DimensionManager.isDimensionRegistered(dimension)) {
            throw new CommandException("No dimension with id " + dimension);
        }
        // Loads the dimension if nobody is in it
        return server.getWorld(dimension);
    }

    @Override
    public List<String> getTabCompletions(MinecraftServer server, ICommandSender sender, String[] args, @Nullable BlockPos targetPos) {
        if (args.length == 1) {
            return getListOfStringsMatchingLastWord(args, "list");
        }
        if (args.length == 2 && sender.getEntityWorld() instanceof WorldServer) {
            String typed = StructureQuery.normalize(args[1]);
            List<String> ids = new ArrayList<>();
            for (String id : StructureLocateHandler.knownIds((WorldServer) sender.getEntityWorld())) {
                if (StructureQuery.normalize(id).contains(typed)) {
                    ids.add(id);
                }
            }
            return ids;
        }
        if (args.length == 3) {
            List<String> dimensions = new ArrayList<>();
            for (Integer dimension : DimensionManager.getStaticDimensionIDs()) {
                dimensions.add(String.valueOf(dimension));
            }
            return getListOfStringsMatchingLastWord(args, dimensions);
        }
        return Collections.emptyList();
    }

}
