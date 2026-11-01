package com.cosmos.retrolocater.compat.prediction;

import com.cosmos.retrolocater.RetroLocater;
import com.cosmos.retrolocater.RetroLocaterConfig;
import com.cosmos.retrolocater.api.PredictionReliability;
import com.cosmos.retrolocater.api.ConfirmCallback;
import com.cosmos.retrolocater.api.PredictionStatus;
import com.cosmos.retrolocater.api.SearchMode;
import net.minecraft.command.ICommandSender;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.gen.ChunkProviderServer;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import javax.annotation.Nullable;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Optional (compat.confirmMode): settles predictions by really generating the chunks they are decided in, before
 * pointing anyone there. The nearest prediction's chunks are generated, as many per tick as fit in
 * compat.confirmMillisPerTick; if the structure didn't appear the next nearest is tried, until compat.confirmMaxSeconds
 * or compat.confirmMaxCandidates. This generates the world just like a player flying there would, permanently.
 */
public final class PredictionConfirmer {

    private static final Map<Object, Job> JOBS = new LinkedHashMap<>();
    /**
     * How long generating one chunk (and checking the candidate) has been taking, a running average
     */
    private static long averageStepNanos;

    private PredictionConfirmer() {
    }

    /**
     * Locates the structure like /locate structure and calls back on the server thread with the position and how
     * sure it is, right away or after generating chunks. Without the option, or for structures whose predictions
     * are reliable enough, the callback runs before this returns.
     *
     * @param owner a later request with the same owner replaces this one, e.g. one per player and hand
     * @return whether chunks are being generated, so the callback comes later
     */
    public static boolean locate(WorldServer world, String query, BlockPos origin, Object owner, SearchMode mode, ConfirmCallback callback) {
        JOBS.remove(owner);
        Job job = new Job(world, query, origin, mode, callback);
        if (job.start()) {
            return false;
        }
        JOBS.put(owner, job);
        return true;
    }

    /**
     * The mode a search really uses: the server's setting, or what the requester chose when they may choose
     *
     * @param requester who searches, null for other mods searching on their own
     */
    public static SearchMode effectiveMode(@Nullable ICommandSender requester, SearchMode requested) {
        switch (RetroLocaterConfig.compat.confirmMode) {
            case CONFIGURED:
                return SearchMode.DEFAULT;
            case PLAYER_CHOICE:
                return canChoose(requester) ? requested : SearchMode.DEFAULT;
            default:
                return SearchMode.PREDICT;
        }
    }

    /**
     * Whether the requester may choose how their searches treat predictions
     */
    public static boolean canChoose(@Nullable ICommandSender requester) {
        return RetroLocaterConfig.compat.confirmMode == RetroLocaterConfig.ConfirmMode.PLAYER_CHOICE && requester != null
                && (!RetroLocaterConfig.compat.confirmChoiceOperatorsOnly || requester.canUseCommand(2, "locate"));
    }

    /**
     * Whether a prediction with this reliability is settled by generating before it is handed out
     */
    public static boolean wouldConfirm(@Nullable PredictionReliability reliability, SearchMode mode) {
        if (reliability == null || mode == SearchMode.PREDICT) {
            return false;
        }
        if (mode == SearchMode.CONFIRM) {
            return true;
        }
        String tier = reliability.getReliability().name().toLowerCase(Locale.ROOT);
        for (String confirmed : RetroLocaterConfig.compat.confirmReliabilities) {
            if (confirmed.trim().toLowerCase(Locale.ROOT).equals(tier)) {
                return true;
            }
        }
        return false;
    }

    public static boolean isRunning(Object owner) {
        return JOBS.containsKey(owner);
    }

    public static void clear() {
        JOBS.clear();
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || JOBS.isEmpty()) {
            return;
        }
        long deadline = System.nanoTime() + RetroLocaterConfig.compat.confirmMillisPerTick * 1_000_000L;
        boolean generated = false;
        // One chunk per search in turn, so searches share the tick
        while (!JOBS.isEmpty()) {
            for (Job job : new ArrayList<>(JOBS.values())) {
                // Stop before a chunk that would likely run past the budget, not after it
                long now = System.nanoTime();
                if (generated && now + averageStepNanos > deadline) {
                    JOBS.values().removeIf(done -> done.done);
                    return;
                }
                // Finished, or replaced by a newer search of its owner during this tick
                if (job.done || !JOBS.containsValue(job)) {
                    continue;
                }
                try {
                    job.step();
                } catch (RuntimeException e) {
                    RetroLocater.LOGGER.warn("Confirming a prediction of {} failed", job.query, e);
                    job.finish(job.position, PredictionStatus.UNCONFIRMED);
                }
                long took = System.nanoTime() - now;
                averageStepNanos = averageStepNanos == 0 ? took : (averageStepNanos * 7 + took) / 8;
                generated = true;
            }
            JOBS.values().removeIf(job -> job.done);
        }
    }

    private static final class Job {

        final WorldServer world;
        final String query;
        final BlockPos origin;
        final SearchMode mode;
        final ConfirmCallback callback;
        final Deque<ChunkPos> pending = new ArrayDeque<>();
        final List<ChunkPos> loadedByUs = new ArrayList<>();
        final long started = System.nanoTime();
        BlockPos position;
        int candidates;
        /**
         * Candidates whose area was generated without the structure appearing
         */
        int ruledOut;
        boolean done;

        Job(WorldServer world, String query, BlockPos origin, SearchMode mode, ConfirmCallback callback) {
            this.world = world;
            this.query = query;
            this.origin = origin;
            this.mode = mode;
            this.callback = callback;
        }

        /**
         * Locates the next candidate; true if the job is already finished
         */
        boolean start() {
            BlockPos previous = position;
            // Confirming all also uses the predictions only worth trying when they are confirmed
            position = mode == SearchMode.CONFIRM ? Predictions.confirmingAll(() -> world.findNearestStructure(query, origin, false))
                    : world.findNearestStructure(query, origin, false);
            if (position == null) {
                finish(null, PredictionStatus.NOT_PREDICTED);
                return true;
            }
            PredictionStatus status = Predictions.status(world, query, position);
            PredictionReliability reliability = Predictions.reliabilityAt(world, query, position);
            if (status != PredictionStatus.UNCONFIRMED || !wouldConfirm(reliability, mode)) {
                finish(position, status);
                return true;
            }
            // The same candidate again means generating didn't settle it; don't loop on it
            if (position.equals(previous) || candidates >= RetroLocaterConfig.compat.confirmMaxCandidates
                    || System.nanoTime() - started >= RetroLocaterConfig.compat.confirmMaxSeconds * 1_000_000_000L) {
                finish(position, PredictionStatus.UNCONFIRMED);
                return true;
            }
            List<ChunkPos> chunks = Predictions.chunksToSettle(world, query, position);
            if (chunks == null) {
                finish(position, status);
                return true;
            }
            candidates++;
            pending.addAll(chunks);
            return false;
        }

        /**
         * Generates the next chunk, then checks the candidate once all are there
         */
        void step() {
            ChunkProviderServer provider = world.getChunkProvider();
            ChunkPos chunk = pending.poll();
            if (chunk != null) {
                if (provider.getLoadedChunk(chunk.x, chunk.z) == null) {
                    loadedByUs.add(chunk);
                }
                provider.provideChunk(chunk.x, chunk.z);
            }
            if (pending.isEmpty()) {
                PredictionStatus status = Predictions.status(world, query, position);
                releaseChunks();
                if (status == PredictionStatus.CONFIRMED) {
                    // Point at the structure that generated, the nearest one to the prediction
                    BlockPos recorded = world.findNearestStructure(query, position, false);
                    finish(recorded != null ? recorded : position, PredictionStatus.CONFIRMED);
                } else {
                    ruledOut++;
                    start();
                }
            }
        }

        /**
         * Lets the chunks this job loaded unload again unless a player is near them
         */
        void releaseChunks() {
            ChunkProviderServer provider = world.getChunkProvider();
            for (ChunkPos chunk : loadedByUs) {
                Chunk loaded = provider.getLoadedChunk(chunk.x, chunk.z);
                if (loaded != null && !world.getPlayerChunkMap().contains(chunk.x, chunk.z)) {
                    provider.queueUnload(loaded);
                }
            }
            loadedByUs.clear();
        }

        void finish(@Nullable BlockPos result, PredictionStatus status) {
            if (!done) {
                done = true;
                releaseChunks();
                callback.accept(result, status, ruledOut);
            }
        }

    }

}
