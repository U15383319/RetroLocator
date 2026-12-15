package com.cosmos.retrolocater.command;

import com.cosmos.retrolocater.RetroLocaterConfig;
import com.cosmos.retrolocater.api.BlockPos;
import com.cosmos.retrolocater.api.PredictionReliability;
import com.cosmos.retrolocater.api.PredictionStatus;
import com.cosmos.retrolocater.api.RetroLocaterAPI;
import com.cosmos.retrolocater.api.SearchMode;
import com.cosmos.retrolocater.api.StructureEntry;
import com.cosmos.retrolocater.compat.prediction.Prediction;
import com.cosmos.retrolocater.compat.prediction.Predictions;
import com.cosmos.retrolocater.locate.BiomeLocator;
import com.cosmos.retrolocater.locate.StructureQuery;
import com.cosmos.retrolocater.record.StructureRecordData;
import com.cosmos.retrolocater.util.ChunkStatus;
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
import java.util.Collections;
import java.util.HashMap;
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
    private static final String VERIFY = "verify";
    private static final String PREDICTIONS = "predictions";
    private static final String GEN = "gen";
    private static final String SPOTCHECK = "spotcheck";
    private static final int PREDICTIONS_RADIUS = 16000;
    private static final int VERIFY_EXAMPLES = 5;

    @Override
    public String getCommandName() {
        return "retrolocate";
    }

    @Override
    public String getCommandUsage(ICommandSender sender) {
        return "/retrolocate <structure|biome> list [filter] [dimension] | /retrolocate structure verify <id> [radius] [dimension]"
                + " | /retrolocate structure predictions <id> [count] [dimension]"
                + " | /retrolocate structure gen <chunkRadius> [dimension]"
                + " | /retrolocate structure spotcheck <id> [count] [dimension]";
    }

    @Override
    public int getRequiredPermissionLevel() {
        return 2;
    }

    @Override
    public void processCommand(ICommandSender sender, String[] args) {
        String mode = args.length > 0 ? args[0].toLowerCase(Locale.ROOT) : "";
        if (args.length >= 3 && args.length <= 5 && STRUCTURE.equals(mode) && VERIFY.equalsIgnoreCase(args[1])) {
            WorldServer world = args.length > 4 ? worldOf(parseInt(sender, args[4])) : worldOf(sender);
            verifyStructure(sender, world, args[2], args.length > 3 ? parseIntBounded(sender, args[3], 16, 16000) : 2048);
            return;
        }
        if (args.length >= 3 && args.length <= 5 && STRUCTURE.equals(mode) && PREDICTIONS.equalsIgnoreCase(args[1])) {
            WorldServer world = args.length > 4 ? worldOf(parseInt(sender, args[4])) : worldOf(sender);
            listPredictions(sender, world, args[2], args.length > 3 ? parseIntBounded(sender, args[3], 1, 200) : 20);
            return;
        }
        if (args.length >= 3 && args.length <= 4 && STRUCTURE.equals(mode) && GEN.equalsIgnoreCase(args[1])) {
            WorldServer world = args.length > 3 ? worldOf(parseInt(sender, args[3])) : worldOf(sender);
            generateArea(sender, world, parseIntBounded(sender, args[2], 1, 128));
            return;
        }
        if (args.length >= 3 && args.length <= 5 && STRUCTURE.equals(mode) && SPOTCHECK.equalsIgnoreCase(args[1])) {
            WorldServer world = args.length > 4 ? worldOf(parseInt(sender, args[4])) : worldOf(sender);
            spotCheck(sender, world, args[2], args.length > 3 ? parseIntBounded(sender, args[3], 1, 50) : 15);
            return;
        }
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

    private static void listPredictions(ICommandSender sender, WorldServer world, String id, int count) {
        PredictionReliability reliability = Predictions.reliability(id);
        if (reliability == null) {
            throw new CommandException("No prediction for " + id);
        }
        BlockPos origin = BlockPos.from(sender.getPlayerCoordinates());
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
        sender.addChatMessage(new ChatComponentText(id + " (" + ReliabilityText.describe(reliability, false) + "): " + listed.size()
                + " nearest predictions from (" + origin.getX() + ", " + origin.getZ() + ") in " + describe(world) + ", found in " + millis + " ms"));
        sender.addChatMessage(new ChatComponentText("  there: " + confirmed + ", not there: " + contradicted + ", not generated yet: "
                + (listed.size() - confirmed - contradicted) + "; logic fingerprint " + Predictions.get(id).getFingerprint()));
        for (Predictions.Listed prediction : listed) {
            BlockPos position = prediction.getPosition();
            String status = prediction.getStatus() == PredictionStatus.CONFIRMED ? "there"
                    : prediction.getStatus() == PredictionStatus.CONTRADICTED ? "not there" : "not generated yet";
            sender.addChatMessage(line(position.getX() + " " + position.getZ(), status));
        }
    }

    private static void verifyStructure(ICommandSender sender, WorldServer world, String id, int radius) {
        Predictions.Registration registration = Predictions.get(id);
        if (registration == null) {
            throw new CommandException("No prediction for " + id);
        }
        BlockPos origin = BlockPos.from(sender.getPlayerCoordinates());
        long start = System.nanoTime();
        List<BlockPos> predicted = new ArrayList<>();
        Map<BlockPos, Prediction> predictions = new HashMap<>();
        List<BlockPos> unknownChunks = new ArrayList<>();
        int generated = 0;
        int chunkRadius = radius >> 4;
        for (int cx = (origin.getX() >> 4) - chunkRadius; cx <= (origin.getX() >> 4) + chunkRadius; cx++) {
            for (int cz = (origin.getZ() >> 4) - chunkRadius; cz <= (origin.getZ() >> 4) + chunkRadius; cz++) {
                if (!ChunkStatus.isChunkGenerated(world, cx, cz)) {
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
                    && ChunkStatus.isChunkGenerated(world, center.getX() >> 4, center.getZ() >> 4)) {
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
        sender.addChatMessage(new ChatComponentText(id + recordedAs + " within " + radius + " blocks, matching within " + tolerance + ": " + generated + " generated chunks checked in " + millis + " ms"));
        sender.addChatMessage(new ChatComponentText("  predicted " + predicted.size() + ", recorded " + recorded.size()
                + ", matched " + (predicted.size() - falsePositives.size()) + ", unknown chunks " + unknownChunks.size()));
        sender.addChatMessage(new ChatComponentText("  predicted but not there: " + falsePositives.size() + " (" + skipped
                + " in chunks watched while generating, which /locate skips)" + describePositions(falsePositives)));
        int nearUnknown = misses.size() - unmatched(misses, unknownChunks, tolerance + 8).size();
        sender.addChatMessage(new ChatComponentText("  there but not predicted: " + misses.size() + " (" + nearUnknown + " next to unknown chunks)" + describePositions(misses)));
    }

    private static void generateArea(ICommandSender sender, WorldServer world, int chunkRadius) {
        BlockPos origin = BlockPos.from(sender.getPlayerCoordinates());
        int ox = origin.getX() >> 4;
        int oz = origin.getZ() >> 4;
        long start = System.nanoTime();
        int generated = 0;
        net.minecraft.world.gen.ChunkProviderServer provider = world.theChunkProviderServer;
        for (int cx = ox - chunkRadius; cx <= ox + chunkRadius; cx++) {
            for (int cz = oz - chunkRadius; cz <= oz + chunkRadius; cz++) {
                boolean wasLoaded = ChunkStatus.isChunkLoaded(world, cx, cz);
                provider.provideChunk(cx, cz);
                generated++;
                if (!wasLoaded && !world.getPlayerManager().func_152621_a(cx, cz)) {
                    provider.unloadChunksIfNotNearSpawn(cx, cz);
                }
            }
            if ((cx - (ox - chunkRadius)) % 8 == 0) {
                provider.unloadQueuedChunks();
            }
        }
        provider.unloadQueuedChunks();
        long millis = (System.nanoTime() - start) / 1_000_000;
        sender.addChatMessage(new ChatComponentText("Generated " + generated + " chunks (radius " + chunkRadius + " chunks = +/-"
                + (chunkRadius * 16) + " blocks) in " + describe(world) + " in " + millis + " ms"));
    }

    private static void spotCheck(ICommandSender sender, WorldServer world, String id, int count) {
        Predictions.Registration registration = Predictions.get(id);
        if (registration == null) {
            throw new CommandException("No prediction for " + id);
        }
        BlockPos origin = BlockPos.from(sender.getPlayerCoordinates());
        List<Predictions.Listed> listed = Predictions.nearest(id, world, origin, count, PREDICTIONS_RADIUS);
        net.minecraft.world.gen.ChunkProviderServer provider = world.theChunkProviderServer;
        long start = System.nanoTime();
        int confirmed = 0;
        int contradicted = 0;
        int unconfirmed = 0;
        int maxOffset = 0;
        StructureRecordData records = StructureRecordData.get(world);
        for (Predictions.Listed item : listed) {
            BlockPos pos = item.getPosition();
            List<net.minecraft.world.ChunkCoordIntPair> toSettle = Predictions.chunksToSettle(world, id, pos);
            java.util.LinkedHashSet<Long> chunks = new java.util.LinkedHashSet<>();
            // Load the predicted target neighborhood before the trigger chunks so anti-cascading generators
            // (e.g. Roguelike Dungeons Continuation's WorldEditor.isChunkLoaded check) can populate at pos.
            int baseCx = pos.getX() >> 4;
            int baseCz = pos.getZ() >> 4;
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    chunks.add(com.cosmos.retrolocater.util.ChunkKey.asLong(baseCx + dx, baseCz + dz));
                }
            }
            if (toSettle != null) {
                for (net.minecraft.world.ChunkCoordIntPair c : toSettle) {
                    for (int dx = -1; dx <= 1; dx++) {
                        for (int dz = -1; dz <= 1; dz++) {
                            chunks.add(com.cosmos.retrolocater.util.ChunkKey.asLong(c.chunkXPos + dx, c.chunkZPos + dz));
                        }
                    }
                }
            }
            List<long[]> loadedByUs = new ArrayList<>();
            for (long key : chunks) {
                int cx = com.cosmos.retrolocater.util.ChunkKey.x(key);
                int cz = com.cosmos.retrolocater.util.ChunkKey.z(key);
                if (!ChunkStatus.isChunkLoaded(world, cx, cz)) {
                    loadedByUs.add(new long[]{cx, cz});
                }
                provider.provideChunk(cx, cz);
            }
            PredictionStatus status = Predictions.status(world, id, pos);
            if (status == PredictionStatus.CONFIRMED) {
                confirmed++;
                int nearestOffset = Integer.MAX_VALUE;
                for (BlockPos c : records.centersOf(registration.getRecordedId())) {
                    int off = Math.max(Math.abs(c.getX() - pos.getX()), Math.abs(c.getZ() - pos.getZ()));
                    if (off < nearestOffset) {
                        nearestOffset = off;
                    }
                }
                if (nearestOffset < Integer.MAX_VALUE && nearestOffset > maxOffset) {
                    maxOffset = nearestOffset;
                }
            } else if (status == PredictionStatus.CONTRADICTED) {
                contradicted++;
            } else {
                unconfirmed++;
            }
            for (long[] c : loadedByUs) {
                if (!world.getPlayerManager().func_152621_a((int) c[0], (int) c[1])) {
                    provider.unloadChunksIfNotNearSpawn((int) c[0], (int) c[1]);
                }
            }
            provider.unloadQueuedChunks();
        }
        long millis = (System.nanoTime() - start) / 1_000_000;
        sender.addChatMessage(new ChatComponentText("Spotcheck " + id + " (" + listed.size() + " spots, +/-2 chunk neighborhood) in "
                + describe(world) + " took " + millis + " ms: confirmed=" + confirmed + "/" + listed.size()
                + ", contradicted=" + contradicted + ", unconfirmed=" + unconfirmed
                + ", maxOffset=" + maxOffset + ", fingerprint=" + registration.getFingerprint()));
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

    private static String describePositions(List<BlockPos> positions) {
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < Math.min(VERIFY_EXAMPLES, positions.size()); i++) {
            text.append(i == 0 ? "  e.g. " : ", ").append('(').append(positions.get(i).getX()).append(", ").append(positions.get(i).getZ()).append(')');
        }
        return text.toString();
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
            if (STRUCTURE.equalsIgnoreCase(args[0])) {
                return getListOfStringsMatchingLastWord(args, LIST, VERIFY, PREDICTIONS);
            }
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
