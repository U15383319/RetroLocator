package com.cosmos.retrolocater.command;

import com.cosmos.retrolocater.RetroLocaterConfig;
import com.cosmos.retrolocater.api.BlockPos;
import com.cosmos.retrolocater.api.PredictionReliability;
import com.cosmos.retrolocater.api.RetroLocaterAPI;
import com.cosmos.retrolocater.api.SearchMode;
import com.cosmos.retrolocater.api.StructureEntry;
import com.cosmos.retrolocater.locate.BiomeLocator;
import com.cosmos.retrolocater.locate.StructureQuery;
import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.IChatComponent;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraftforge.common.DimensionManager;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Lists what /locate can find in 1.7.10:
 * <pre>
 * /retrolocate structure list [filter] [dimension]
 * /retrolocate biome list [filter] [dimension]
 * </pre>
 */
public class CommandRetroLocate extends CommandBase {

    private static final String STRUCTURE = "structure";
    private static final String BIOME = "biome";
    private static final String LIST = "list";

    @Override
    public String getCommandName() {
        return "retrolocate";
    }

    @Override
    public String getCommandUsage(ICommandSender sender) {
        return "/retrolocate <structure|biome> list [filter] [dimension]";
    }

    @Override
    public int getRequiredPermissionLevel() {
        return 2;
    }

    @Override
    public void processCommand(ICommandSender sender, String[] args) {
        String mode = args.length > 0 ? args[0].toLowerCase(Locale.ROOT) : "";
        if (args.length < 2 || args.length > 4 || !LIST.equalsIgnoreCase(args[1]) || !STRUCTURE.equals(mode) && !BIOME.equals(mode)) {
            throw new WrongUsageException(getCommandUsage(sender));
        }
        String filter = args.length > 2 ? args[2] : "*";
        WorldServer world = args.length > 3 ? worldOf(parseInt(sender, args[3])) : worldOf(sender);
        if (STRUCTURE.equals(mode)) {
            listStructures(sender, world, filter);
        } else {
            listBiomes(sender, world, filter);
        }
    }

    private static void listStructures(ICommandSender sender, WorldServer world, String filter) {
        List<StructureEntry> shown = new ArrayList<>();
        for (StructureEntry entry : RetroLocaterAPI.listStructures(world)) {
            if (matches(filter, entry.getId())) {
                shown.add(entry);
            }
        }
        sender.addChatMessage(new ChatComponentText(shown.size() + " structure ids known to Retro Locator Almanac in " + describe(world) + filtered(filter) + ":"));
        for (StructureEntry entry : shown) {
            PredictionReliability reliability = entry.getReliability();
            String detail = String.join(", ", entry.getSources());
            if (reliability != null) {
                detail += " (" + ReliabilityText.describe(reliability, false) + ")";
                if (!entry.canFindUnexplored(SearchMode.DEFAULT)) {
                    detail += ", searches as the server is set up only find the generated ones";
                }
            }
            sender.addChatMessage(line(entry.getId(), detail));
        }
    }

    private static void listBiomes(ICommandSender sender, WorldServer world, String filter) {
        int radius = RetroLocaterConfig.biomes.listRadius;
        BlockPos origin = BlockPos.from(sender.getPlayerCoordinates());
        List<String> lines = new ArrayList<>();
        List<String> details = new ArrayList<>();
        for (Map.Entry<BiomeGenBase, Integer> entry : BiomeLocator.survey(world, origin, radius).entrySet()) {
            BiomeGenBase biome = entry.getKey();
            String id = BiomeLocator.biomeId(biome);
            String displayName = BiomeLocator.displayName(biome);
            if (!matches(filter, id) && (displayName == null || !matches(filter, displayName))) {
                continue;
            }
            lines.add(id);
            details.add((displayName != null ? displayName + ", " : "") + "id=" + biome.biomeID + ", " + entry.getValue() + " blocks");
        }
        sender.addChatMessage(new ChatComponentText(lines.size() + " biomes within " + radius + " blocks of (" + origin.getX() + ", " + origin.getZ() + ") in "
                + describe(world) + filtered(filter) + ", nearest first:"));
        for (int i = 0; i < lines.size(); i++) {
            sender.addChatMessage(line(lines.get(i), details.get(i)));
        }
    }

    private static IChatComponent line(String id, String detail) {
        IChatComponent extra = new ChatComponentText("  " + detail);
        extra.getChatStyle().setColor(EnumChatFormatting.GRAY);
        return new ChatComponentText("  " + id).appendSibling(extra);
    }

    private static String describe(WorldServer world) {
        String name = world.provider.getDimensionName();
        return (name == null ? "dim" : name) + " (" + world.provider.dimensionId + ")";
    }

    private static String filtered(String filter) {
        return "*".equals(filter) ? "" : " matching \"" + filter + "\"";
    }

    private static boolean matches(String filter, String id) {
        if ("*".equals(filter)) {
            return true;
        }
        if (filter.contains("*")) {
            return StructureQuery.parse(filter).matches(id);
        }
        String needle = StructureQuery.normalize(filter);
        String target = StructureQuery.hasNamespace(needle) ? StructureQuery.normalize(id) : StructureQuery.forms(id).get(1);
        return target.contains(needle);
    }

    private static WorldServer worldOf(ICommandSender sender) {
        World world = sender.getEntityWorld();
        if (world instanceof WorldServer) {
            return (WorldServer) world;
        }
        WorldServer overworld = DimensionManager.getWorld(0);
        if (overworld == null) {
            throw new CommandException("No server world available");
        }
        return overworld;
    }

    private static WorldServer worldOf(int dimension) {
        MinecraftServer server = MinecraftServer.getServer();
        WorldServer world = DimensionManager.getWorld(dimension);
        if (world == null && server != null) {
            try {
                world = server.worldServerForDimension(dimension);
            } catch (Exception ignored) {
                world = null;
            }
        }
        if (world == null) {
            throw new CommandException("Dimension " + dimension + " is not loaded");
        }
        return world;
    }

    @Override
    public List addTabCompletionOptions(ICommandSender sender, String[] args) {
        if (args.length == 1) {
            return getListOfStringsMatchingLastWord(args, STRUCTURE, BIOME);
        }
        if (args.length == 2) {
            return getListOfStringsMatchingLastWord(args, LIST);
        }
        if (args.length == 4) {
            List<String> dims = new ArrayList<>();
            for (Integer id : DimensionManager.getIDs()) {
                dims.add(String.valueOf(id));
            }
            return getListOfStringsFromIterableMatchingLastWord(args, dims);
        }
        return Collections.emptyList();
    }

}
