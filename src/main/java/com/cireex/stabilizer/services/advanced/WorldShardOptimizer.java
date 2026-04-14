package com.cireex.stabilizer.services.advanced;

import com.cireex.stabilizer.StabilizerPlugin;
import com.cireex.stabilizer.core.StabilizerService;
import org.bukkit.Bukkit;
import org.bukkit.World;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * applies different optimization strategies per world type
 */
public class WorldShardOptimizer implements StabilizerService {

    private final StabilizerPlugin plugin;

    private final Map<String, WorldOptimizationProfile> worldProfiles = new ConcurrentHashMap<>();

    public WorldShardOptimizer(StabilizerPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public void enable() {
        plugin.getLogger().info("Starting world shard optimizer...");

        for (World world : Bukkit.getWorlds()) {
            initializeWorldProfile(world);
        }

        Bukkit.getScheduler().runTaskTimer(plugin, this::adjustWorldOptimizations, 1200L, 1200L);
    }

    @Override
    public void disable() {
        worldProfiles.clear();
    }

    @Override
    public void reload() {
        worldProfiles.clear();
        for (World world : Bukkit.getWorlds()) {
            initializeWorldProfile(world);
        }
    }

    private void initializeWorldProfile(World world) {
        ArenaZoneManager zoneManager = plugin.getServiceRegistry().getService(ArenaZoneManager.class);

        if (zoneManager == null) {
            return;
        }

        ArenaZoneManager.WorldType worldType = zoneManager.getWorldType(world.getName());
        ArenaZoneManager.OptimizationLevel level = zoneManager.getOptimizationLevel(world.getName());

        WorldOptimizationProfile profile = new WorldOptimizationProfile(world.getName(), worldType, level);
        worldProfiles.put(world.getName(), profile);

        plugin.getLogger().info(String.format("World %s: Type=%s, Optimization=%s",
                world.getName(), worldType, level));
    }

    private void adjustWorldOptimizations() {
        for (World world : Bukkit.getWorlds()) {
            WorldOptimizationProfile profile = worldProfiles.get(world.getName());

            if (profile == null) {
                continue;
            }

            applyOptimizationLevel(world, profile);
        }
    }

    private void applyOptimizationLevel(World world, WorldOptimizationProfile profile) {
        switch (profile.optimizationLevel) {
            case NONE:
                break;

            case LIGHT:
                break;

            case NORMAL:
                // Standard optimization
                applyNormalOptimization(world);
                break;

            case AGGRESSIVE:
                // Heavy optimization - lobbies, resource worlds
                applyAggressiveOptimization(world);
                break;
        }
    }

    private void applyNormalOptimization(World world) {
    }

    private void applyAggressiveOptimization(World world) {
    }

    public double getEntityCapMultiplier(String worldName) {
        WorldOptimizationProfile profile = worldProfiles.get(worldName);

        if (profile == null) {
            return 1.0;
        }

        switch (profile.optimizationLevel) {
            case NONE:
                return 2.0;
            case LIGHT:
                return 1.2;
            case NORMAL:
                return 1.0;
            case AGGRESSIVE:
                return 0.7;
            default:
                return 1.0;
        }
    }

    public double getCleanupMultiplier(String worldName) {
        WorldOptimizationProfile profile = worldProfiles.get(worldName);

        if (profile == null) {
            return 1.0;
        }

        switch (profile.optimizationLevel) {
            case NONE:
                return 0.0;
            case LIGHT:
                return 0.5;
            case NORMAL:
                return 1.0;
            case AGGRESSIVE:
                return 1.5;
            default:
                return 1.0;
        }
    }

    public Map<String, WorldOptimizationProfile> getWorldProfiles() {
        return new ConcurrentHashMap<>(worldProfiles);
    }

    public static class WorldOptimizationProfile {
        private final String worldName;
        private final ArenaZoneManager.WorldType worldType;
        private final ArenaZoneManager.OptimizationLevel optimizationLevel;

        public WorldOptimizationProfile(String worldName, ArenaZoneManager.WorldType worldType,
                ArenaZoneManager.OptimizationLevel optimizationLevel) {
            this.worldName = worldName;
            this.worldType = worldType;
            this.optimizationLevel = optimizationLevel;
        }

        public String getWorldName() {
            return worldName;
        }

        public ArenaZoneManager.WorldType getWorldType() {
            return worldType;
        }

        public ArenaZoneManager.OptimizationLevel getOptimizationLevel() {
            return optimizationLevel;
        }
    }
}
