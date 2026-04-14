package com.cireex.stabilizer.util;

import com.cireex.stabilizer.StabilizerPlugin;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.HashSet;
import java.util.Set;
import java.util.logging.Logger;

/**
 * type-safe config access with validator
 */
public class ConfigManager {

    private final StabilizerPlugin plugin;
    private final FileConfiguration config;
    private final Logger logger;

    public ConfigManager(StabilizerPlugin plugin) {
        this.plugin = plugin;
        this.config = plugin.getConfig();
        this.logger = plugin.getLogger();
    }

    public boolean validate() {
        boolean valid = true;

        if (getTargetTPS() <= 0 || getTargetTPS() > 20) {
            logger.warning("Invalid target-tps: " + getTargetTPS() + " (must be 0-20)");
            valid = false;
        }

        if (getWarningMSPT() <= 0 || getWarningMSPT() > 100) {
            logger.warning("Invalid warning-mspt: " + getWarningMSPT());
            valid = false;
        }

        return valid;
    }


    public double getTargetTPS() {
        return config.getDouble("performance.target-tps", 20.0);
    }

    public double getWarningTPS() {
        return config.getDouble("performance.warning-tps", 19.5);
    }

    public double getCriticalTPS() {
        return config.getDouble("performance.critical-tps", 18.0);
    }

    public int getWarningMSPT() {
        return config.getInt("performance.warning-mspt", 45);
    }

    public int getCriticalMSPT() {
        return config.getInt("performance.critical-mspt", 50);
    }

    public int getSpikeMSPT() {
        return config.getInt("performance.spike-mspt", 60);
    }

    public int getTpsCalculationInterval() {
        return config.getInt("performance.tps-calculation-interval", 20);
    }

    public int getPerformanceCheckInterval() {
        return config.getInt("performance.performance-check-interval", 100);
    }


    public int getMemoryWarningPercent() {
        return config.getInt("performance.memory.warning-threshold-percent", 85);
    }

    public int getMemoryCriticalPercent() {
        return config.getInt("performance.memory.critical-threshold-percent", 95);
    }

    public int getGCPauseWarningMs() {
        return config.getInt("performance.memory.gc-pause-warning-ms", 100);
    }


    public boolean isEntityManagementEnabled() {
        return config.getBoolean("entities.enabled", true);
    }

    public int getEntityLimit(String type, String world) {
        int worldLimit = config.getInt("entities.limits." + type + ".per-world." + world, -1);
        if (worldLimit != -1) {
            return worldLimit;
        }

        return config.getInt("entities.limits." + type + ".default", 30);
    }

    public boolean isMobStackingEnabled() {
        return config.getBoolean("entities.stacking.enabled", true);
    }

    public int getMaxStackSize() {
        return config.getInt("entities.stacking.max-stack-size", 10);
    }

    public double getMergeRadius() {
        return config.getDouble("entities.stacking.merge-radius", 2.0);
    }

    public int getCleanupInterval() {
        return config.getInt("entities.cleanup.interval", 1200);
    }

    public int getMaxAge(String type) {
        return config.getInt("entities.cleanup.max-age." + type, 300);
    }

    public int getCombatProtectionTime() {
        return config.getInt("entities.cleanup.combat-protection-time", 15);
    }

    public double getCombatProtectionRadius() {
        return config.getDouble("entities.cleanup.combat-protection-radius", 8.0);
    }


    public boolean isItemMergingEnabled() {
        return config.getBoolean("items.merging.enabled", true);
    }

    public double getItemMergeRadius() {
        return config.getDouble("items.merging.merge-radius", 1.5);
    }

    public int getItemMergeCheckInterval() {
        return config.getInt("items.merging.check-interval", 100);
    }

    public Set<String> getProtectedItems() {
        return new HashSet<>(config.getStringList("items.protected-items"));
    }


    public boolean isChunkAutoUnloadEnabled() {
        return config.getBoolean("chunks.auto-unload.enabled", true);
    }

    public int getInactiveRadius() {
        return config.getInt("chunks.auto-unload.inactive-radius", 128);
    }

    public int getChunkCheckInterval() {
        return config.getInt("chunks.auto-unload.check-interval", 600);
    }

    public int getMinInactiveTime() {
        return config.getInt("chunks.auto-unload.min-inactive-time", 60);
    }


    public boolean isThrottlingEnabled() {
        return config.getBoolean("throttling.enabled", true);
    }

    public double getThrottleStageThreshold(int stage) {
        return config.getDouble("throttling.stages.stage" + stage + ".tps-threshold", 19.8);
    }

    public double getMobSpawnReduction(int stage) {
        return config.getDouble("throttling.stages.stage" + stage + ".mob-spawn-reduction", 0.8);
    }

    public double getHopperFrequency(int stage) {
        return config.getDouble("throttling.stages.stage" + stage + ".hopper-frequency", 0.9);
    }

    public boolean shouldPauseCosmetics(int stage) {
        return config.getBoolean("throttling.stages.stage" + stage + ".pause-cosmetics", false);
    }

    public double getRestoreThreshold() {
        return config.getDouble("throttling.recovery.restore-threshold", 19.9);
    }

    public int getRestorationTime() {
        return config.getInt("throttling.recovery.restoration-time", 200);
    }


    public boolean isSpikeProtectionEnabled() {
        return config.getBoolean("spike-protection.enabled", true);
    }

    public int getSpikeThreshold() {
        return config.getInt("spike-protection.detection.spike-threshold", 60);
    }

    public int getConsecutiveSpikes() {
        return config.getInt("spike-protection.detection.consecutive-spikes", 3);
    }

    public boolean shouldLogSpikes() {
        return config.getBoolean("spike-protection.actions.log-warning", true);
    }

    public boolean shouldGenerateReport() {
        return config.getBoolean("spike-protection.actions.generate-report", true);
    }

    public boolean shouldAutoThrottle() {
        return config.getBoolean("spike-protection.actions.auto-throttle", true);
    }


    public Set<String> getProtectedWorlds() {
        return new HashSet<>(config.getStringList("safe-zones.protected-worlds"));
    }

    public boolean isWorldProtected(String worldName) {
        return getProtectedWorlds().contains(worldName.toLowerCase());
    }


    public String getReportsDirectory() {
        return config.getString("admin.reports-directory", "plugins/CireeX-Server-Stabilizer/reports");
    }

    public boolean areNotificationsEnabled() {
        return config.getBoolean("admin.notifications.enabled", true);
    }

    public boolean isDebugEnabled() {
        return config.getBoolean("admin.debug.enabled", false);
    }

    public boolean shouldLogAllActions() {
        return config.getBoolean("admin.debug.log-all-actions", false);
    }


    public boolean isAdaptiveLearningEnabled() {
        return config.getBoolean("advanced.adaptive-learning.enabled", true);
    }

    public boolean areAutoProfilesEnabled() {
        return config.getBoolean("advanced.auto-profiles.enabled", true);
    }

    public boolean isNightCleanupEnabled() {
        return config.getBoolean("advanced.night-cleanup.enabled", true);
    }

    public int getNightCleanupTime() {
        return config.getInt("advanced.night-cleanup.cleanup-time", 18000);
    }

    public boolean isPerformanceHistoryEnabled() {
        return config.getBoolean("advanced.history.enabled", true);
    }
}
