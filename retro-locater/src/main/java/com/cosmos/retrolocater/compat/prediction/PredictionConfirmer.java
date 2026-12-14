package com.cosmos.retrolocater.compat.prediction;

import com.cosmos.retrolocater.RetroLocater;
import com.cosmos.retrolocater.RetroLocaterConfig;
import com.cosmos.retrolocater.api.BlockPos;
import com.cosmos.retrolocater.api.ConfirmCallback;
import com.cosmos.retrolocater.api.PredictionReliability;
import com.cosmos.retrolocater.api.PredictionStatus;
import com.cosmos.retrolocater.api.SearchMode;
import com.cosmos.retrolocater.locate.SearchPolicy;
import com.cosmos.retrolocater.locate.StructureLocateHandler;
import com.cosmos.retrolocater.util.ChunkStatus;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import net.minecraft.command.ICommandSender;
import net.minecraft.world.ChunkCoordIntPair;
import net.minecraft.world.WorldServer;
import net.minecraft.world.gen.ChunkProviderServer;

import javax.annotation.Nullable;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/**
 * Generates chunks incrementally on the server tick to confirm medium/low-reliability predictions when CONFIRM mode is used.
 */
public final class PredictionConfirmer {

    public static final PredictionConfirmer INSTANCE = new PredictionConfirmer();

    private static final Map<Object, Job> JOBS = new LinkedHashMap<>();
    private static long averageStepNanos;

    private PredictionConfirmer() {
    }

    public static boolean locate(WorldServer world, String query, BlockPos origin, Object owner, SearchMode mode, ConfirmCallback callback) {
        return locate(world, query, origin, owner, mode, null, callback);
    }

    public static boolean locate(WorldServer world, String query, BlockPos origin, Object owner, SearchMode mode,
                                 @Nullable Predicate<BlockPos> excluded, ConfirmCallback callback) {
        JOBS.remove(owner);
        Job job = new Job(world, query, origin, mode, excluded, callback);
        if (job.start()) {
            return false;
        }
        JOBS.put(owner, job);
        return true;
    }

    public static SearchMode effectiveMode(@Nullable ICommandSender requester, SearchMode requested) {
        return canChoose(requester) ? requested : SearchMode.DEFAULT;
    }

    public static boolean canChoose(@Nullable ICommandSender requester) {
        return RetroLocaterConfig.compat.playerChoice && requester != null
                && (!RetroLocaterConfig.compat.choiceOperatorsOnly || requester.canCommandSenderUseCommand(2, "locate"));
    }

    public static boolean wouldConfirm(@Nullable PredictionReliability reliability, SearchMode mode) {
        return reliability != null && SearchPolicy.forTier(mode, reliability.getReliability()) == SearchMode.CONFIRM;
    }

    public static boolean isRunning(Object owner) {
        return JOBS.containsKey(owner);
    }

    public static void clear() {
        JOBS.clear();
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || JOBS.isEmpty()) {
            return;
        }
        long deadline = System.nanoTime() + RetroLocaterConfig.compat.confirmMillisPerTick * 1_000_000L;
        boolean generated = false;
        while (!JOBS.isEmpty()) {
            for (Job job : new ArrayList<>(JOBS.values())) {
                long now = System.nanoTime();
                if (generated && now + averageStepNanos > deadline) {
                    JOBS.values().removeIf(done -> done.done);
                    return;
                }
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
        @Nullable
        final Predicate<BlockPos> excluded;
        final ConfirmCallback callback;
        final Deque<ChunkCoordIntPair> pending = new ArrayDeque<>();
        final List<ChunkCoordIntPair> loadedByUs = new ArrayList<>();
        final long started = System.nanoTime();
        BlockPos position;
        int candidates;
        int ruledOut;
        boolean done;

        Job(WorldServer world, String query, BlockPos origin, SearchMode mode, @Nullable Predicate<BlockPos> excluded, ConfirmCallback callback) {
            this.world = world;
            this.query = query;
            this.origin = origin;
            this.mode = mode;
            this.excluded = excluded;
            this.callback = callback;
        }

        boolean start() {
            BlockPos previous = position;
            position = SearchPolicy.during(mode, excluded, () -> StructureLocateHandler.locate(world, query, origin, false));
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
            if (position.equals(previous) || candidates >= RetroLocaterConfig.compat.confirmMaxCandidates
                    || System.nanoTime() - started >= RetroLocaterConfig.compat.confirmMaxSeconds * 1_000_000_000L) {
                finish(position, PredictionStatus.UNCONFIRMED);
                return true;
            }
            List<ChunkCoordIntPair> chunks = Predictions.chunksToSettle(world, query, position);
            if (chunks == null) {
                finish(position, status);
                return true;
            }
            candidates++;
            pending.addAll(chunks);
            return false;
        }

        void step() {
            ChunkProviderServer provider = world.theChunkProviderServer;
            ChunkCoordIntPair chunk = pending.poll();
            if (chunk != null) {
                if (!ChunkStatus.isChunkLoaded(world, chunk.chunkXPos, chunk.chunkZPos)) {
                    loadedByUs.add(chunk);
                }
                provider.provideChunk(chunk.chunkXPos, chunk.chunkZPos);
            }
            if (pending.isEmpty()) {
                PredictionStatus status = Predictions.status(world, query, position);
                releaseChunks();
                if (status == PredictionStatus.CONFIRMED) {
                    BlockPos recorded = SearchPolicy.during(mode, excluded, () -> StructureLocateHandler.locate(world, query, position, false));
                    finish(recorded != null ? recorded : position, PredictionStatus.CONFIRMED);
                } else {
                    ruledOut++;
                    start();
                }
            }
        }

        void releaseChunks() {
            ChunkProviderServer provider = world.theChunkProviderServer;
            for (ChunkCoordIntPair chunk : loadedByUs) {
                if (ChunkStatus.isChunkLoaded(world, chunk.chunkXPos, chunk.chunkZPos)
                        && !world.getPlayerManager().func_152621_a(chunk.chunkXPos, chunk.chunkZPos)) {
                    provider.unloadChunksIfNotNearSpawn(chunk.chunkXPos, chunk.chunkZPos);
                }
            }
            loadedByUs.clear();
        }

        void finish(@Nullable BlockPos result, PredictionStatus status) {
            if (!done) {
                done = true;
                releaseChunks();
                callback.onResult(result, status, ruledOut);
            }
        }

    }

}
