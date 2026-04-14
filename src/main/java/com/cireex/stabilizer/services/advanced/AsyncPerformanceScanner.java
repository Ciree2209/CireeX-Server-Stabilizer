package com.cireex.stabilizer.services.advanced;

import com.cireex.stabilizer.StabilizerPlugin;
import com.cireex.stabilizer.core.StabilizerService;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.World;
import org.bukkit.entity.Entity;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * runs heavy monitoring tasks off the main thread to prevent lag
 */
public class AsyncPerformanceScanner implements StabilizerService {

    private final StabilizerPlugin plugin;

    private ExecutorService executorService;
    private ScheduledExecutorService scheduler;

    private final ConcurrentHashMap<String, WorldScanResult> scanResults = new ConcurrentHashMap<>();

    private boolean enabled;
    private int scanInterval;
    private int threadCount;

    public AsyncPerformanceScanner(StabilizerPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public void enable() {
        enabled = plugin.getConfig().getBoolean("async.enabled", true);

        if (!enabled) {
            plugin.getLogger().info("Async performance scanning disabled in config");
            return;
        }

        scanInterval = plugin.getConfig().getInt("async.scan-interval", 100);
        threadCount = plugin.getConfig().getInt("async.scanner-threads", 2);

        plugin.getLogger().info("Starting async performance scanner with " + threadCount + " threads...");

        executorService = Executors.newFixedThreadPool(threadCount, r -> {
            Thread t = new Thread(r, "Stabilizer-AsyncScanner");
            t.setDaemon(true);
            return t;
        });

        scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "Stabilizer-AsyncScheduler");
            t.setDaemon(true);
            return t;
        });

        long intervalMs = scanInterval * 50L;
        scheduler.scheduleAtFixedRate(this::scheduleWorldScans, 1000, intervalMs, TimeUnit.MILLISECONDS);
    }

    @Override
    public void disable() {
        if (scheduler != null) {
            scheduler.shutdown();
            try {
                scheduler.awaitTermination(5, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                scheduler.shutdownNow();
            }
        }

        if (executorService != null) {
            executorService.shutdown();
            try {
                executorService.awaitTermination(5, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                executorService.shutdownNow();
            }
        }

        scanResults.clear();
    }

    @Override
    public void reload() {
        disable();
        enable();
    }

    private void scheduleWorldScans() {
        if (!enabled) {
            return;
        }

        Bukkit.getScheduler().runTask(plugin, () -> {
            for (World world : Bukkit.getWorlds()) {
                if (plugin.getServiceRegistry() != null) {
                    ArenaZoneManager zoneManager = plugin.getServiceRegistry().getService(ArenaZoneManager.class);
                    if (zoneManager != null) {
                        ArenaZoneManager.OptimizationLevel level = zoneManager.getOptimizationLevel(world.getName());
                        if (level == ArenaZoneManager.OptimizationLevel.NONE) {
                            continue;
                        }
                    }
                }

                executorService.submit(() -> scanWorld(world));
            }
        });
    }

    private void scanWorld(World world) {
        try {
            WorldScanResult result = new WorldScanResult(world.getName());

            final List<ChunkSnapshot> snapshots = new ArrayList<>();

            CompletableFuture<Void> mainThreadWork = new CompletableFuture<>();

            Bukkit.getScheduler().runTask(plugin, () -> {
                try {
                    for (Chunk chunk : world.getLoadedChunks()) {
                        ChunkSnapshot snapshot = new ChunkSnapshot();
                        snapshot.x = chunk.getX();
                        snapshot.z = chunk.getZ();
                        snapshot.entityCount = chunk.getEntities().length;

                        for (Entity entity : chunk.getEntities()) {
                            snapshot.entityTypes.merge(entity.getType().name(), 1, Integer::sum);
                        }

                        snapshots.add(snapshot);
                    }
                    mainThreadWork.complete(null);
                } catch (Exception e) {
                    mainThreadWork.completeExceptionally(e);
                }
            });

            mainThreadWork.get(5, TimeUnit.SECONDS);

            analyzeSnapshots(result, snapshots);

            scanResults.put(world.getName(), result);

        } catch (TimeoutException e) {
            plugin.getLogger().warning("Async scan timed out for world " + world.getName());
        } catch (Exception e) {
            plugin.getLogger().warning("Async scan failed for world " + world.getName() + ": " + e.getMessage());
        }
    }

    private void analyzeSnapshots(WorldScanResult result, List<ChunkSnapshot> snapshots) {
        result.totalChunks.set(snapshots.size());
        int totalEnts = 0;

        for (ChunkSnapshot snapshot : snapshots) {
            totalEnts += snapshot.entityCount;
            result.totalEntities.addAndGet(snapshot.entityCount);

            for (String type : snapshot.entityTypes.keySet()) {
                result.entityTypeCount.merge(type, snapshot.entityTypes.get(type), Integer::sum);
            }

            if (snapshot.entityCount > 50) {
                result.overloadedChunks.incrementAndGet();
            }
        }

        result.averageEntitiesPerChunk = result.totalChunks.get() > 0
                ? (double) result.totalEntities.get() / result.totalChunks.get()
                : 0;

        result.scanTimestamp = System.currentTimeMillis();
    }

    public WorldScanResult getScanResult(String worldName) {
        return scanResults.get(worldName);
    }

    public ConcurrentHashMap<String, WorldScanResult> getAllScanResults() {
        return scanResults;
    }

    public boolean isEnabled() {
        return enabled;
    }

    private static class ChunkSnapshot {
        int x;
        int z;
        int entityCount;
        ConcurrentHashMap<String, Integer> entityTypes = new ConcurrentHashMap<>();
    }

    public static class WorldScanResult {
        private final String worldName;
        private final AtomicInteger totalChunks = new AtomicInteger(0);
        private final AtomicInteger totalEntities = new AtomicInteger(0);
        private final AtomicInteger overloadedChunks = new AtomicInteger(0);
        private final ConcurrentHashMap<String, Integer> entityTypeCount = new ConcurrentHashMap<>();
        private volatile double averageEntitiesPerChunk = 0;
        private volatile long scanTimestamp = 0;

        public WorldScanResult(String worldName) {
            this.worldName = worldName;
        }

        public String getWorldName() {
            return worldName;
        }

        public int getTotalChunks() {
            return totalChunks.get();
        }

        public int getTotalEntities() {
            return totalEntities.get();
        }

        public int getOverloadedChunks() {
            return overloadedChunks.get();
        }

        public ConcurrentHashMap<String, Integer> getEntityTypeCount() {
            return entityTypeCount;
        }

        public double getAverageEntitiesPerChunk() {
            return averageEntitiesPerChunk;
        }

        public long getScanTimestamp() {
            return scanTimestamp;
        }

        public long getAgeSeconds() {
            return (System.currentTimeMillis() - scanTimestamp) / 1000;
        }
    }
}
