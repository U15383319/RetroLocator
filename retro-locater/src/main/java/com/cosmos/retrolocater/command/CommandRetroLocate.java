package com.cosmos.retrolocater.command;

import com.cosmos.retrolocater.RetroLocaterConfig;
import com.cosmos.retrolocater.compat.prediction.Prediction;
import com.cosmos.retrolocater.compat.prediction.Predictions;
import com.cosmos.retrolocater.locate.BiomeLocator;
import com.cosmos.retrolocater.locate.StructureLocateHandler;
import com.cosmos.retrolocater.locate.StructureQuery;
import com.cosmos.retrolocater.record.StructureRecordData;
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
 * /retrolocate structure verify &lt;id&gt; [radius]       compares a structure's predictions with where it really generated
 * </pre>
 */
public class CommandRetroLocate extends CommandBase {

    private static final String STRUCTURE = "structure";
    private static final String BIOME = "biome";
    private static final String LIST = "list";
    private static final String VERIFY = "verify";
    private static final int VERIFY_TOLERANCE = Predictions.MATCH_DISTANCE;
    private static final int VERIFY_EXAMPLES = 5;

    @Override
    public String getName() {
        return "retrolocate";
    }

    @Override
    public String getUsage(ICommandSender sender) {
        return "/retrolocate <structure|biome> list [filter] [dimension] | /retrolocate structure verify <id> [radius]";
    }

    @Override
    public int getRequiredPermissionLevel() {
        // Same as /locate
        return 2;
    }

    @Override
    public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
        String mode = args.length > 0 ? args[0].toLowerCase(Locale.ROOT) : "";
        if (args.length >= 3 && args.length <= 4 && STRUCTURE.equals(mode) && VERIFY.equalsIgnoreCase(args[1])) {
            verifyStructure(sender, worldOf(sender), args[2], args.length > 3 ? parseInt(args[3], 16, 16000) : 2048);
            return;
        }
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

    /**
     * Checks a predicted structure against reality where it already generated: every generated chunk within the
     * radius is predicted, and the predictions are matched with the instances recorded while generating.
     */
    private static void verifyStructure(ICommandSender sender, WorldServer world, String id, int radius) throws CommandException {
        if (Predictions.get(id) == null) {
            throw new CommandException("No prediction for " + id);
        }
        BlockPos origin = sender.getPosition();
        long start = System.nanoTime();
        List<BlockPos> predicted = new ArrayList<>();
        int generated = 0;
        int unknown = 0;
        int chunkRadius = radius >> 4;
        for (int cx = (origin.getX() >> 4) - chunkRadius; cx <= (origin.getX() >> 4) + chunkRadius; cx++) {
            for (int cz = (origin.getZ() >> 4) - chunkRadius; cz <= (origin.getZ() >> 4) + chunkRadius; cz++) {
                if (!world.isChunkGeneratedAt(cx, cz)) {
                    continue;
                }
                generated++;
                Prediction prediction = Predictions.predict(id, world, cx, cz);
                if (prediction.isUnknown()) {
                    unknown++;
                } else if (prediction.getPosition() != null) {
                    predicted.add(prediction.getPosition());
                }
            }
        }
        List<BlockPos> recorded = new ArrayList<>();
        for (BlockPos center : StructureRecordData.get(world).centersOf(id)) {
            if (Math.abs(center.getX() - origin.getX()) <= radius && Math.abs(center.getZ() - origin.getZ()) <= radius
                    && world.isChunkGeneratedAt(center.getX() >> 4, center.getZ() >> 4)) {
                recorded.add(center);
            }
        }
        List<BlockPos> falsePositives = unmatched(predicted, recorded);
        List<BlockPos> misses = unmatched(recorded, predicted);
        int skipped = 0;
        for (BlockPos position : falsePositives) {
            if (StructureRecordData.get(world).isWatched(position.getX() >> 4, position.getZ() >> 4)) {
                skipped++;
            }
        }
        long millis = (System.nanoTime() - start) / 1_000_000;
        sender.sendMessage(new TextComponentString(id + " within " + radius + " blocks: " + generated + " generated chunks checked in " + millis + " ms"));
        sender.sendMessage(new TextComponentString("  predicted " + predicted.size() + ", recorded " + recorded.size()
                + ", matched " + (predicted.size() - falsePositives.size()) + ", unknown chunks " + unknown));
        sender.sendMessage(new TextComponentString("  predicted but not there: " + falsePositives.size() + " (" + skipped
                + " in chunks watched while generating, which /locate skips)" + describe(falsePositives)));
        sender.sendMessage(new TextComponentString("  there but not predicted: " + misses.size() + describe(misses)));
    }

    private static List<BlockPos> unmatched(List<BlockPos> positions, List<BlockPos> others) {
        List<BlockPos> unmatched = new ArrayList<>();
        for (BlockPos position : positions) {
            boolean matched = false;
            for (BlockPos other : others) {
                if (Math.abs(position.getX() - other.getX()) <= VERIFY_TOLERANCE && Math.abs(position.getZ() - other.getZ()) <= VERIFY_TOLERANCE) {
                    matched = true;
                    break;
                }
            }
            if (!matched) {
                unmatched.add(position);
            }
        }
        return unmatched;
    }

    private static String describe(List<BlockPos> positions) {
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < Math.min(VERIFY_EXAMPLES, positions.size()); i++) {
            text.append(i == 0 ? "  e.g. " : ", ").append('(').append(positions.get(i).getX()).append(", ").append(positions.get(i).getZ()).append(')');
        }
        return text.toString();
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
            return STRUCTURE.equals(args[0].toLowerCase(Locale.ROOT)) ? getListOfStringsMatchingLastWord(args, LIST, VERIFY) : getListOfStringsMatchingLastWord(args, LIST);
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
