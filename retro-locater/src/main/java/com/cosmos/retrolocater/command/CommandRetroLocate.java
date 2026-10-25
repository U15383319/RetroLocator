package com.cosmos.retrolocater.command;

import com.cosmos.retrolocater.RetroLocaterConfig;
import com.cosmos.retrolocater.locate.BiomeLocator;
import com.cosmos.retrolocater.locate.StructureLocateHandler;
import com.cosmos.retrolocater.locate.StructureQuery;
import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.Biome;
import net.minecraftforge.common.DimensionManager;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Lists what /locate can find, mostly for the server console, which has no tab completion:
 * <pre>
 * /retrolocate structure list [filter] [dimension]   structure ids /locate structure can answer
 * /retrolocate biome list [filter] [dimension]       biomes found around you, nearest first
 * </pre>
 */
public class CommandRetroLocate extends CommandBase {

    private static final String STRUCTURE = "structure";
    private static final String BIOME = "biome";
    private static final String LIST = "list";

    @Override
    public String getName() {
        return "retrolocate";
    }

    @Override
    public String getUsage(ICommandSender sender) {
        return "/retrolocate <structure|biome> list [filter] [dimension]";
    }

    @Override
    public int getRequiredPermissionLevel() {
        // Same as /locate
        return 2;
    }

    @Override
    public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
        String mode = args.length > 0 ? args[0].toLowerCase(Locale.ROOT) : "";
        if (args.length < 2 || args.length > 4 || !LIST.equalsIgnoreCase(args[1]) || !STRUCTURE.equals(mode) && !BIOME.equals(mode)) {
            throw new WrongUsageException(getUsage(sender));
        }
        String filter = args.length > 2 ? args[2] : "*";
        WorldServer world = args.length > 3 ? worldOf(server, parseInt(args[3])) : worldOf(sender);
        if (STRUCTURE.equals(mode)) {
            listStructures(sender, world, filter);
        } else {
            listBiomes(sender, world, filter);
        }
    }

    private static void listStructures(ICommandSender sender, WorldServer world, String filter) {
        List<Map.Entry<String, List<String>>> shown = new ArrayList<>();
        for (Map.Entry<String, List<String>> entry : StructureLocateHandler.describeIds(world).entrySet()) {
            if (matches(filter, entry.getKey())) {
                shown.add(entry);
            }
        }
        sender.sendMessage(new TextComponentString(shown.size() + " structure ids known to Retro Locater in " + describe(world) + filtered(filter) + ":"));
        for (Map.Entry<String, List<String>> entry : shown) {
            sender.sendMessage(line(entry.getKey(), String.join(", ", entry.getValue())));
        }
    }

    private static void listBiomes(ICommandSender sender, WorldServer world, String filter) {
        int radius = RetroLocaterConfig.biomes.listRadius;
        BlockPos origin = sender.getPosition();
        List<String> lines = new ArrayList<>();
        List<String> details = new ArrayList<>();
        for (Map.Entry<Biome, Integer> entry : BiomeLocator.survey(world, origin, radius).entrySet()) {
            Biome biome = entry.getKey();
            ResourceLocation id = biome.getRegistryName();
            if (id == null) {
                continue;
            }
            String displayName = BiomeLocator.displayName(biome);
            if (!matches(filter, id.toString()) && (displayName == null || !matches(filter, StructureQuery.toId(id.getNamespace(), displayName)))) {
                continue;
            }
            lines.add(id.toString());
            details.add((displayName != null ? displayName + ", " : "") + entry.getValue() + " blocks");
        }
        sender.sendMessage(new TextComponentString(lines.size() + " biomes within " + radius + " blocks of (" + origin.getX() + ", " + origin.getZ() + ") in "
                + describe(world) + filtered(filter) + ", nearest first:"));
        for (int i = 0; i < lines.size(); i++) {
            sender.sendMessage(line(lines.get(i), details.get(i)));
        }
    }

    private static ITextComponent line(String id, String detail) {
        ITextComponent extra = new TextComponentString("  " + detail);
        extra.getStyle().setColor(TextFormatting.GRAY);
        return new TextComponentString("  " + id).appendSibling(extra);
    }

    private static String describe(WorldServer world) {
        return world.provider.getDimensionType().getName() + " (" + world.provider.getDimension() + ")";
    }

    private static String filtered(String filter) {
        return "*".equals(filter) ? "" : " matching \"" + filter + "\"";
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
            return getListOfStringsMatchingLastWord(args, STRUCTURE, BIOME);
        }
        if (args.length == 2) {
            return getListOfStringsMatchingLastWord(args, LIST);
        }
        String mode = args[0].toLowerCase(Locale.ROOT);
        if (args.length == 3) {
            if (STRUCTURE.equals(mode) && sender.getEntityWorld() instanceof WorldServer) {
                return containing(args[2], StructureLocateHandler.knownIds((WorldServer) sender.getEntityWorld()));
            }
            if (BIOME.equals(mode)) {
                return containing(args[2], BiomeLocator.biomeIds());
            }
        }
        if (args.length == 4) {
            List<String> dimensions = new ArrayList<>();
            for (Integer dimension : DimensionManager.getStaticDimensionIDs()) {
                dimensions.add(String.valueOf(dimension));
            }
            return getListOfStringsMatchingLastWord(args, dimensions);
        }
        return Collections.emptyList();
    }

    private static List<String> containing(String typed, Collection<String> ids) {
        String normalized = StructureQuery.normalize(typed);
        List<String> result = new ArrayList<>();
        for (String id : ids) {
            if (StructureQuery.normalize(id).contains(normalized)) {
                result.add(id);
            }
        }
        return result;
    }

}
