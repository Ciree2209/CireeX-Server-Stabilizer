package com.cireex.stabilizer.services.elite;

import com.cireex.stabilizer.StabilizerPlugin;
import com.cireex.stabilizer.core.StabilizerService;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.*;
import java.util.concurrent.*;

/**
 * tracks entity density, chunk activity, and player clusters to find lag hotspots
 */
public class PerformanceHeatMapEngine implements StabilizerService {

    private final StabilizerPlugin plugin;

    private boolean enabled;
    private int resolution; // blocks per cell
    private double decayRate;
    private int updateInterval;
    private Map<String, Double> hotspotThresholds;

    private final Map<String, WorldHeatMap> worldHeatMaps;

    private ExecutorService heatCalculator;
    private final Object heatLock = new Object();

    private long totalHeatUpdates;
    private int activeHotspots;

    public PerformanceHeatMapEngine(StabilizerPlugin plugin) {
        this.plugin = plugin;
        this.worldHeatMaps = new ConcurrentHashMap<>();
    }

    @Override
    public void enable() {
        loadConfig();

        if (!enabled) {
            return;
        }

        for (World world : plugin.getServer().getWorlds()) {
            worldHeatMaps.put(world.getName(), new WorldHeatMap(world.getName(), resolution));
        }

        heatCalculator = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "HeatMap-Calculator");
            t.setDaemon(true);
            return t;
        });

        startHeatUpdater();
        startDecayTask();

        plugin.getLogger()
                .info("[PerformanceHeatMapEngine] Enabled with " + resolution + "x" + resolution + " block resolution");
    }

    @Override
    public void disable() {
        if (heatCalculator != null) {
            heatCalculator.shutdown();
            try {
                heatCalculator.awaitTermination(5, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                heatCalculator.shutdownNow();
            }
        }

        worldHeatMaps.clear();

        plugin.getLogger()
                .info("[PerformanceHeatMapEngine] Disabled - processed " + totalHeatUpdates + " heat updates");
    }

    @Override
    public void reload() {
        disable();
        enable();
    }

    private void loadConfig() {
        enabled = plugin.getConfig().getBoolean("heatmap.enabled", true);
        resolution = plugin.getConfig().getInt("heatmap.resolution", 16);
        decayRate = plugin.getConfig().getDouble("heatmap.decay-rate", 0.95);
        updateInterval = plugin.getConfig().getInt("heatmap.update-interval", 20);

        hotspotThresholds = new HashMap<>();
        hotspotThresholds.put("entity-density",
                plugin.getConfig().getDouble("heatmap.hotspot-thresholds.entity-density", 50.0));
        hotspotThresholds.put("chunk-activity",
                plugin.getConfig().getDouble("heatmap.hotspot-thresholds.chunk-activity", 100.0));
        hotspotThresholds.put("player-cluster",
                plugin.getConfig().getDouble("heatmap.hotspot-thresholds.player-cluster", 10.0));
        hotspotThresholds.put("tick-cost", plugin.getConfig().getDouble("heatmap.hotspot-thresholds.tick-cost", 15.0));
    }

    private void startHeatUpdater() {
        new BukkitRunnable() {
            @Override
            public void run() {
                if (!enabled) {
                    return;
                }

                if (plugin.getFailSafeMonitor() != null &&
                        plugin.getFailSafeMonitor().isFailSafeTriggered()) {
                    return;
                }

                heatCalculator.submit(() -> {
                    try {
                        updateAllHeatMaps();
                    } catch (Exception e) {
                        plugin.getLogger().warning("[HeatMap] Error updating heat maps: " + e.getMessage());
                    }
                });
            }
        }.runTaskTimer(plugin, 0L, updateInterval);
    }

    private void updateAllHeatMaps() {
        for (World world : plugin.getServer().getWorlds()) {
            WorldHeatMap heatMap = worldHeatMaps.get(world.getName());
            if (heatMap == null) {
                continue;
            }

            updateEntityDensityHeat(world, heatMap);
            updateChunkActivityHeat(world, heatMap);
            updatePlayerClusteringHeat(world, heatMap);
            updateTickCostHeat(world, heatMap);

            totalHeatUpdates++;
        }

        countHotspots();
    }

    private void updateEntityDensityHeat(World world, WorldHeatMap heatMap) {
        Map<HeatCell, Integer> densityMap = new HashMap<>();

        for (Entity entity : world.getEntities()) {
            if (entity instanceof Player) {
                continue;
            }

            Location loc = entity.getLocation();
            HeatCell cell = getCell(loc, resolution);
            densityMap.put(cell, densityMap.getOrDefault(cell, 0) + 1);
        }

        synchronized (heatLock) {
            for (Map.Entry<HeatCell, Integer> entry : densityMap.entrySet()) {
                heatMap.updateEntityDensity(entry.getKey(), entry.getValue());
            }
        }
    }

    private void updateChunkActivityHeat(World world, WorldHeatMap heatMap) {
        Map<HeatCell, Integer> activityMap = new HashMap<>();

        for (Chunk chunk : world.getLoadedChunks()) {
            HeatCell cell = getCell(chunk.getX() * 16, chunk.getZ() * 16, resolution);

            int activity = chunk.getEntities().length;
            activityMap.put(cell, activity);
        }

        synchronized (heatLock) {
            for (Map.Entry<HeatCell, Integer> entry : activityMap.entrySet()) {
                heatMap.updateChunkActivity(entry.getKey(), entry.getValue());
            }
        }
    }

    private void updatePlayerClusteringHeat(World world, WorldHeatMap heatMap) {
        Map<HeatCell, Integer> clusterMap = new HashMap<>();

        for (Player player : world.getPlayers()) {
            Location loc = player.getLocation();
            HeatCell cell = getCell(loc, resolution);
            clusterMap.put(cell, clusterMap.getOrDefault(cell, 0) + 1);
        }

        synchronized (heatLock) {
            for (Map.Entry<HeatCell, Integer> entry : clusterMap.entrySet()) {
                heatMap.updatePlayerClustering(entry.getKey(), entry.getValue());
            }
        }
    }

    private void updateTickCostHeat(World world, WorldHeatMap heatMap) {
        synchronized (heatLock) {
            for (HeatCell cell : heatMap.getAllCells()) {
                RegionMetrics metrics = heatMap.getMetrics(cell);
                if (metrics != null) {
                    double tickCost = (metrics.entityDensity * 0.1) + (metrics.chunkActivity * 0.05);
                    heatMap.updateTickCost(cell, tickCost);
                }
            }
        }
    }

    private void startDecayTask() {
        new BukkitRunnable() {
            @Override
            public void run() {
                if (!enabled) {
                    return;
                }

                synchronized (heatLock) {
                    for (WorldHeatMap heatMap : worldHeatMaps.values()) {
                        heatMap.decay(decayRate);
                    }
                }
            }
        }.runTaskTimer(plugin, 0L, 20L);
    }

    private void countHotspots() {
        int count = 0;

        synchronized (heatLock) {
            for (WorldHeatMap heatMap : worldHeatMaps.values()) {
                count += heatMap.getHotspotCount(
                        hotspotThresholds.get("entity-density"),
                        hotspotThresholds.get("chunk-activity"),
                        hotspotThresholds.get("player-cluster"),
                        hotspotThresholds.get("tick-cost"));
            }
        }

        activeHotspots = count;
    }

    public HeatZone getHeatZone(Location location) {
        WorldHeatMap heatMap = worldHeatMaps.get(location.getWorld().getName());
        if (heatMap == null) {
            return HeatZone.COLD;
        }

        HeatCell cell = getCell(location, resolution);

        synchronized (heatLock) {
            return heatMap.getZone(cell, hotspotThresholds);
        }
    }

    public double getOptimizationMultiplier(Location location) {
        HeatZone zone = getHeatZone(location);

        switch (zone) {
            case HOT:
                return 1.5;
            case WARM:
                return 1.2;
            case COOL:
                return 0.8;
            case COLD:
                return 0.5;
            default:
                return 1.0;
        }
    }

    private HeatCell getCell(Location loc, int resolution) {
        return getCell(loc.getBlockX(), loc.getBlockZ(), resolution);
    }

    private HeatCell getCell(int x, int z, int resolution) {
        int cellX = Math.floorDiv(x, resolution);
        int cellZ = Math.floorDiv(z, resolution);
        return new HeatCell(cellX, cellZ);
    }

    public Map<String, WorldHeatMap> getWorldHeatMaps() {
        return new HashMap<>(worldHeatMaps);
    }

    public int getActiveHotspots() {
        return activeHotspots;
    }

    public long getTotalHeatUpdates() {
        return totalHeatUpdates;
    }

    public static class HeatCell {
        public final int x;
        public final int z;

        public HeatCell(int x, int z) {
            this.x = x;
            this.z = z;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o)
                return true;
            if (!(o instanceof HeatCell))
                return false;
            HeatCell cell = (HeatCell) o;
            return x == cell.x && z == cell.z;
        }

        @Override
        public int hashCode() {
            return Objects.hash(x, z);
        }
    }

    public static class RegionMetrics {
        public int entityDensity;
        public int chunkActivity;
        public int playerCount;
        public double tickCost;
        public double heatScore;

        public void calculateHeatScore() {
            heatScore = (entityDensity * 0.3) +
                    (chunkActivity * 0.2) +
                    (playerCount * 0.3) +
                    (tickCost * 0.2);
        }
    }

    public enum HeatZone {
        HOT,
        WARM,
        COOL,
        COLD
    }

    public static class WorldHeatMap {
        private final String worldName;
        private final int resolution;
        private final Map<HeatCell, RegionMetrics> metrics;

        public WorldHeatMap(String worldName, int resolution) {
            this.worldName = worldName;
            this.resolution = resolution;
            this.metrics = new ConcurrentHashMap<>();
        }

        public void updateEntityDensity(HeatCell cell, int density) {
            RegionMetrics m = metrics.computeIfAbsent(cell, k -> new RegionMetrics());
            m.entityDensity = density;
            m.calculateHeatScore();
        }

        public void updateChunkActivity(HeatCell cell, int activity) {
            RegionMetrics m = metrics.computeIfAbsent(cell, k -> new RegionMetrics());
            m.chunkActivity = activity;
            m.calculateHeatScore();
        }

        public void updatePlayerClustering(HeatCell cell, int players) {
            RegionMetrics m = metrics.computeIfAbsent(cell, k -> new RegionMetrics());
            m.playerCount = players;
            m.calculateHeatScore();
        }

        public void updateTickCost(HeatCell cell, double cost) {
            RegionMetrics m = metrics.computeIfAbsent(cell, k -> new RegionMetrics());
            m.tickCost = cost;
            m.calculateHeatScore();
        }

        public void decay(double rate) {
            for (RegionMetrics m : metrics.values()) {
                m.entityDensity = (int) (m.entityDensity * rate);
                m.chunkActivity = (int) (m.chunkActivity * rate);
                m.playerCount = (int) (m.playerCount * rate);
                m.tickCost *= rate;
                m.calculateHeatScore();
            }
        }

        public HeatZone getZone(HeatCell cell, Map<String, Double> thresholds) {
            RegionMetrics m = metrics.get(cell);
            if (m == null) {
                return HeatZone.COLD;
            }

            if (m.heatScore > 100)
                return HeatZone.HOT;
            if (m.heatScore > 50)
                return HeatZone.WARM;
            if (m.heatScore > 20)
                return HeatZone.COOL;
            return HeatZone.COLD;
        }

        public int getHotspotCount(double entityThreshold, double chunkThreshold,
                double playerThreshold, double tickThreshold) {
            int count = 0;
            for (RegionMetrics m : metrics.values()) {
                if (m.entityDensity > entityThreshold ||
                        m.chunkActivity > chunkThreshold ||
                        m.playerCount > playerThreshold ||
                        m.tickCost > tickThreshold) {
                    count++;
                }
            }
            return count;
        }

        public Set<HeatCell> getAllCells() {
            return new HashSet<>(metrics.keySet());
        }

        public RegionMetrics getMetrics(HeatCell cell) {
            return metrics.get(cell);
        }

        public String getWorldName() {
            return worldName;
        }
    }
}
