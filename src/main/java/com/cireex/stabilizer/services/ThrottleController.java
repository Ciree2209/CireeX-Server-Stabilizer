package com.cireex.stabilizer.services;

import com.cireex.stabilizer.StabilizerPlugin;
import com.cireex.stabilizer.core.StabilizerService;
import org.bukkit.Bukkit;
import org.bukkit.scheduler.BukkitTask;

// adjust server behavior based on tps
public class ThrottleController implements StabilizerService {

    private final StabilizerPlugin plugin;
    private BukkitTask throttleTask;

    private int currentStage = 0;
    private boolean isThrottling = false;
    private boolean enabled = true;

    public ThrottleController(StabilizerPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public void enable() {
        if (!plugin.getConfigManager().isThrottlingEnabled()) {
            plugin.getLogger().info("Dynamic throttling is disabled in config");
            enabled = false;
            return;
        }

        plugin.getLogger().info("Starting dynamic throttling controller...");

        // check every 5s
        throttleTask = Bukkit.getScheduler().runTaskTimer(plugin, this::checkThrottleStatus,
                100L, 100L);
    }

    @Override
    public void disable() {
        if (throttleTask != null) {
            throttleTask.cancel();
        }

        if (isThrottling) {
            restoreNormal();
        }
    }

    @Override
    public void reload() {
        disable();
        enable();
    }

    private void checkThrottleStatus() {
        if (!enabled) {
            return;
        }

        double currentTPS = plugin.getPerformanceMonitor().getCurrentTPS();
        int targetStage = determineThrottleStage(currentTPS);

        if (targetStage != currentStage) {
            applyThrottle(targetStage);
        }
    }

    private int determineThrottleStage(double tps) {
        double restoreThreshold = plugin.getConfigManager().getRestoreThreshold();

        if (tps >= restoreThreshold) {
            return 0;
        }

        for (int stage = 3; stage >= 1; stage--) {
            double threshold = plugin.getConfigManager().getThrottleStageThreshold(stage);
            if (tps < threshold) {
                return stage;
            }
        }

        return 0;
    }

    private void applyThrottle(int stage) {
        if (stage == 0) {
            restoreNormal();
            return;
        }

        currentStage = stage;
        isThrottling = true;

        currentStage = stage;
        isThrottling = true;

        plugin.getWorldOptimizer().optimizeWorlds();

        plugin.getLogger().warning("Applied throttle stage " + stage +
                " (TPS: " + String.format("%.2f", plugin.getPerformanceMonitor().getCurrentTPS()) + ")");
    }

    private void restoreNormal() {
        if (!isThrottling) {
            return;
        }

        currentStage = 0;
        isThrottling = false;

        currentStage = 0;
        isThrottling = false;

        plugin.getWorldOptimizer().restoreNormalSettings();

        plugin.getLogger().info("Throttling restored to normal (TPS: " +
                String.format("%.2f", plugin.getPerformanceMonitor().getCurrentTPS()) + ")");
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;

        if (!enabled && isThrottling) {
            restoreNormal();
        }

        plugin.getLogger().info("Dynamic throttling " + (enabled ? "enabled" : "disabled"));
    }


    public boolean isEnabled() {
        return enabled;
    }

    public boolean isThrottling() {
        return isThrottling;
    }

    public int getCurrentStage() {
        return currentStage;
    }

    public double getMobSpawnMultiplier() {
        if (!isThrottling) {
            return 1.0;
        }
        return plugin.getConfigManager().getMobSpawnReduction(currentStage);
    }

    public double getHopperMultiplier() {
        if (!isThrottling) {
            return 1.0;
        }
        return plugin.getConfigManager().getHopperFrequency(currentStage);
    }
}
