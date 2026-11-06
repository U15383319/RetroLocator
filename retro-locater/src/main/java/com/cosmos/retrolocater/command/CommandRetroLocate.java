package com.cosmos.retrolocater.command;

import com.cosmos.retrolocater.RetroLocaterConfig;
import com.cosmos.retrolocater.compat.prediction.Prediction;
import com.cosmos.retrolocater.api.PredictionReliability;
import com.cosmos.retrolocater.api.PredictionStatus;
import com.cosmos.retrolocater.api.RetroLocaterAPI;
import com.cosmos.retrolocater.api.SearchMode;
import com.cosmos.retrolocater.api.StructureEntry;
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
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.Biome;
import net.minecraftforge.common.DimensionManager;

import javax.annotation.Nullable;
import java.io.File;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Lists what /locate can find, mostly for the server console, which has no tab completion:
 * <pre>
 * /retrolocate structure list [filter] [dimension]   structure ids /locate structure can answer
 * /retrolocate biome list [filter] [dimension]       biomes found around you, nearest first
 * /retrolocate structure verify &lt;id&gt; [radius] [dimension]   compares a structure's predictions with where it really generated
 * /retrolocate structure predictions &lt;id&gt; [count] [dimension]   the nearest predictions and whether they turned out to be there
 * </pre>
 */
public class CommandRetroLocate extends CommandBase {

    private static final String STRUCTURE = "structure";
    private static final String BIOME = "biome";
    private static final String LIST = "list";
    private static final String VERIFY = "verify";
    private static final String PREDICTIONS = "predictions";
    /**
     * How far /retrolocate structure predictions looks, in blocks
     */
    private static final int PREDICTIONS_RADIUS = 16000;
    private static final int VERIFY_EXAMPLES = 5;

    @Override
    public String getName() {
        return "retrolocate";
    }

    @Override
    public String getUsage(ICommandSender sender) {
        return "/retrolocate <structure|biome> list [filter] [dimension] | /retrolocate structure verify <id> [radius] [dimension]"
                + " | /retrolocate structure predictions <id> [count] [dimension]";
    }

    @Override
    public int getRequiredPermissionLevel() {
        // Same as /locate
        return 2;
    }

    @Override
    public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
        String mode = args.length > 0 ? args[0].toLowerCase(Locale.ROOT) : "";
        if (args.length >= 3 && args.length <= 5 && STRUCTURE.equals(mode) && VERIFY.equalsIgnoreCase(args[1])) {
            WorldServer world = args.length > 4 ? worldOf(server, parseInt(args[4])) : worldOf(sender);
            verifyStructure(sender, world, args[2], args.length > 3 ? parseInt(args[3], 16, 16000) : 2048);
            return;
        }
        if (args.length >= 3 && args.length <= 5 && STRUCTURE.equals(mode) && PREDICTIONS.equalsIgnoreCase(args[1])) {
            WorldServer world = args.length > 4 ? worldOf(server, parseInt(args[4])) : worldOf(sender);
            listPredictions(sender, world, args[2], args.length > 3 ? parseInt(args[3], 1, 200) : 20);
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
        List<StructureEntry> shown = new ArrayList<>();
        for (StructureEntry entry : RetroLocaterAPI.listStructures(world)) {
            if (matches(filter, entry.getId())) {
                shown.add(entry);
            }
        }
        sender.sendMessage(new TextComponentString(shown.size() + " structure ids known to Retro Locator Almanac in " + describe(world) + filtered(filter) + ":"));
        for (StructureEntry entry : shown) {
            PredictionReliability reliability = entry.getReliability();
            String detail = String.join(", ", entry.getSources());
            if (reliability != null) {
                detail += " (" + ReliabilityText.describe(reliability, false) + ")";
                if (!entry.canFindUnexplored(SearchMode.DEFAULT)) {
                    detail += ", searches as the server is set up only find the generated ones";
                }
            }
            sender.sendMessage(line(entry.getId(), detail));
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
     * The predictions nearest to the sender and what became of them: generating the area around each one and
     * listing them again tells how many predictions of the structure are really there
     */
    private static void listPredictions(ICommandSender sender, WorldServer world, String id, int count) throws CommandException {
        PredictionReliability reliability = Predictions.reliability(id);
        if (reliability == null) {
            throw new CommandException("No prediction for " + id);
        }
        BlockPos origin = sender.getPosition();
        long start = System.nanoTime();
        List<Predictions.Listed> listed = Predictions.nearest(id, world, origin, count, PREDICTIONS_RADIUS);
        int confirmed = 0;
        int contradicted = 0;
        for (Predictions.Listed prediction : listed) {
            if (prediction.getStatus() == PredictionStatus.CONFIRMED) {
                confirmed++;
            } else if (prediction.getStatus() == PredictionStatus.CONTRADICTED) {
                contradicted++;
            }
        }
        long millis = (System.nanoTime() - start) / 1_000_000;
        sender.sendMessage(new TextComponentString(id + " (" + ReliabilityText.describe(reliability, false) + "): " + listed.size()
                + " nearest predictions from (" + origin.getX() + ", " + origin.getZ() + ") in " + describe(world) + ", found in " + millis + " ms"));
        sender.sendMessage(new TextComponentString("  there: " + confirmed + ", not there: " + contradicted + ", not generated yet: "
                + (listed.size() - confirmed - contradicted) + "; logic fingerprint " + Predictions.get(id).getFingerprint()));
        for (Predictions.Listed prediction : listed) {
            BlockPos position = prediction.getPosition();
            String status = prediction.getStatus() == PredictionStatus.CONFIRMED ? "there"
                    : prediction.getStatus() == PredictionStatus.CONTRADICTED ? "not there" : "not generated yet";
            sender.sendMessage(line(position.getX() + " " + position.getZ(), status));
        }
    }

    /**
     * Checks a predicted structure against reality where it already generated: every generated chunk within the
     * radius is predicted, and the predictions are matched with the instances recorded while generating.
     */
    private static void verifyStructure(ICommandSender sender, WorldServer world, String id, int radius) throws CommandException {
        Predictions.Registration registration = Predictions.get(id);
        if (registration == null) {
            throw new CommandException("No prediction for " + id);
        }
        BlockPos origin = sender.getPosition();
        long start = System.nanoTime();
        List<BlockPos> predicted = new ArrayList<>();
        Map<BlockPos, Prediction> predictions = new HashMap<>();
        List<BlockPos> unknownChunks = new ArrayList<>();
        int generated = 0;
        int chunkRadius = radius >> 4;
        Map<Long, Boolean> regions = new HashMap<>();
        for (int cx = (origin.getX() >> 4) - chunkRadius; cx <= (origin.getX() >> 4) + chunkRadius; cx++) {
            for (int cz = (origin.getZ() >> 4) - chunkRadius; cz <= (origin.getZ() >> 4) + chunkRadius; cz++) {
                if (!isGenerated(world, cx, cz, regions)) {
                    continue;
                }
                generated++;
                Prediction prediction = Predictions.predict(id, world, cx, cz);
                if (prediction.isUnknown()) {
                    unknownChunks.add(new BlockPos(cx * 16 + 8, 0, cz * 16 + 8));
                } else if (prediction.getAnchor() != null) {
                    predicted.add(prediction.getAnchor());
                    predictions.put(prediction.getAnchor(), prediction);
                }
            }
        }
        List<BlockPos> recorded = new ArrayList<>();
        StructureRecordData records = StructureRecordData.get(world);
        for (BlockPos center : records.centersOf(registration.getRecordedId())) {
            if (Math.abs(center.getX() - origin.getX()) <= radius && Math.abs(center.getZ() - origin.getZ()) <= radius
                    && world.isChunkGeneratedAt(center.getX() >> 4, center.getZ() >> 4)) {
                recorded.add(center);
            }
        }
        int tolerance = registration.getMatchDistance();
        List<BlockPos> falsePositives = unmatched(predicted, recorded, tolerance);
        List<BlockPos> misses = unmatched(recorded, predicted, tolerance);
        int skipped = 0;
        for (BlockPos position : falsePositives) {
            if (Predictions.isSettled(registration, records, predictions.get(position))) {
                skipped++;
            }
        }
        long millis = (System.nanoTime() - start) / 1_000_000;
        String recordedAs = registration.getRecordedId().equals(id) ? "" : " (recorded as " + registration.getRecordedId() + ")";
        sender.sendMessage(new TextComponentString(id + recordedAs + " within " + radius + " blocks, matching within " + tolerance + ": " + generated + " generated chunks checked in " + millis + " ms"));
        sender.sendMessage(new TextComponentString("  predicted " + predicted.size() + ", recorded " + recorded.size()
                + ", matched " + (predicted.size() - falsePositives.size()) + ", unknown chunks " + unknownChunks.size()));
        sender.sendMessage(new TextComponentString("  predicted but not there: " + falsePositives.size() + " (" + skipped
                + " in chunks watched while generating, which /locate skips)" + describe(falsePositives)));
        int nearUnknown = misses.size() - unmatched(misses, unknownChunks, tolerance + 8).size();
        sender.sendMessage(new TextComponentString("  there but not predicted: " + misses.size() + " (" + nearUnknown + " next to unknown chunks)" + describe(misses)));
    }

    /**
     * World#isChunkGeneratedAt looks for the region file on disk every time, which adds up over a large radius:
     * chunks whose region has no file and that aren't loaded were never generated
     */
    private static boolean isGenerated(WorldServer world, int chunkX, int chunkZ, Map<Long, Boolean> regions) {
        if (world.getChunkProvider().getLoadedChunk(chunkX, chunkZ) != null) {
            return true;
        }
        boolean regionExists = regions.computeIfAbsent(ChunkPos.asLong(chunkX >> 5, chunkZ >> 5),
                k -> new File(new File(world.getChunkSaveLocation(), "region"), "r." + (chunkX >> 5) + "." + (chunkZ >> 5) + ".mca").exists());
        return regionExists && world.isChunkGeneratedAt(chunkX, chunkZ);
    }

    private static List<BlockPos> unmatched(List<BlockPos> positions, List<BlockPos> others, int tolerance) {
        List<BlockPos> unmatched = new ArrayList<>();
        for (BlockPos position : positions) {
            boolean matched = false;
            for (BlockPos other : others) {
                if (Math.abs(position.getX() - other.getX()) <= tolerance && Math.abs(position.getZ() - other.getZ()) <= tolerance) {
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
            return STRUCTURE.equals(args[0].toLowerCase(Locale.ROOT)) ? getListOfStringsMatchingLastWord(args, LIST, VERIFY, PREDICTIONS)
                    : getListOfStringsMatchingLastWord(args, LIST);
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
