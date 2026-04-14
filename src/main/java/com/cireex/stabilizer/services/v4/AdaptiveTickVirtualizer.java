package com.cireex.stabilizer.services.v4;

import com.cireex.stabilizer.StabilizerPlugin;
import com.cireex.stabilizer.core.StabilizerService;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * adjusts system tick rates based on server load to save cpu
 */
public class AdaptiveTickVirtualizer implements StabilizerService {

    private final StabilizerPlugin plugin;

    private boolean enabled;
    private double highTpsThreshold;
    private double lowTpsThreshold;

    private final Map<String, VirtualizedSystem> systems;
    private final Map<String, BukkitTask> activeTasks;

    private long totalTicksSaved;
    private long totalTicksExecuted;
    private double avgCpuSavings;

    public AdaptiveTickVirtualizer(StabilizerPlugin plugin) {
        this.plugin = plugin;
        this.systems = new ConcurrentHashMap<>();
        this.activeTasks = new ConcurrentHashMap<>();
    }

    @Override
    public void enable() {
        loadConfig();

        if (!enabled) {
            return;
        }

        registerDefaultSystems();
        startAdaptiveScheduler();

        plugin.getLogger()
                .info("[AdaptiveTickVirtualizer] Enabled - managing " + systems.size() + " virtualized systems");
    }

    @Override
    public void disable() {
        activeTasks.values().forEach(BukkitTask::cancel);
        activeTasks.clear();
        systems.clear();

        plugin.getLogger().info("[AdaptiveTickVirtualizer] Disabled - saved " + totalTicksSaved + " ticks (" +
                String.format("%.1f", avgCpuSavings) + "% CPU reduction)");
    }

    @Override
    public void reload() {
        disable();
        enable();
    }

    private void loadConfig() {
        enabled = plugin.getConfig().getBoolean("tickVirtualization.enabled", true);
        highTpsThreshold = plugin.getConfig().getDouble("tickVirtualization.high-tps-threshold", 19.8);
        lowTpsThreshold = plugin.getConfig().getDouble("tickVirtualization.low-tps-threshold", 19.0);
    }

    private void registerDefaultSystems() {
        registerSystem("chunk-optimizer", SystemPriority.LOW, 20, 60);
        registerSystem("gc-monitor", SystemPriority.LOW, 100, 200);
        registerSystem("entity-cleanup", SystemPriority.LOW, 1200, 2400);
        registerSystem("world-optimizer", SystemPriority.LOW, 600, 1200);

        registerSystem("lag-profiler", SystemPriority.MEDIUM, 100, 150);
        registerSystem("performance-scan", SystemPriority.MEDIUM, 100, 200);

        registerSystem("performance-monitor", SystemPriority.CRITICAL, 20, 20);
        registerSystem("failsafe-monitor", SystemPriority.CRITICAL, 20, 20);
        registerSystem("spike-detector", SystemPriority.CRITICAL, 1, 1);
    }

    public void registerSystem(String systemId, SystemPriority priority, long normalInterval, long relaxedInterval) {
        VirtualizedSystem system = new VirtualizedSystem(
                systemId,
                priority,
                normalInterval,
                relaxedInterval);
        systems.put(systemId, system);
    }

    public void scheduleVirtualized(String systemId, Runnable task) {
        VirtualizedSystem system = systems.get(systemId);
        if (system == null) {
            plugin.getLogger().warning("[TickVirtualizer] Unknown system: " + systemId);
            return;
        }

        BukkitTask existing = activeTasks.get(systemId);
        if (existing != null) {
            existing.cancel();
        }

        BukkitTask newTask = new BukkitRunnable() {
            private long lastExecutionTime = System.currentTimeMillis();

            @Override
            public void run() {
                if (plugin.getFailSafeMonitor() != null &&
                        plugin.getFailSafeMonitor().isFailSafeTriggered()) {
                    return;
                }

                long startTime = System.currentTimeMillis();
                task.run();
                long executionTime = System.currentTimeMillis() - startTime;

                system.lastExecutionTime = executionTime;
                system.totalExecutions++;
                totalTicksExecuted++;

                lastExecutionTime = System.currentTimeMillis();
            }
        }.runTaskTimer(plugin, system.getCurrentInterval(), system.getCurrentInterval());

        activeTasks.put(systemId, newTask);
    }

    private void startAdaptiveScheduler() {
        new BukkitRunnable() {
            @Override
            public void run() {
                if (!enabled) {
                    return;
                }

                double currentTPS = plugin.getPerformanceMonitor().getCurrentTPS();

                for (VirtualizedSystem system : systems.values()) {
                    long oldInterval = system.currentInterval;

                    if (currentTPS >= highTpsThreshold) {
                        system.currentInterval = system.relaxedInterval;
                    } else if (currentTPS <= lowTpsThreshold) {
                        system.currentInterval = system.normalInterval;
                    } else {
                        double ratio = (currentTPS - lowTpsThreshold) / (highTpsThreshold - lowTpsThreshold);
                        system.currentInterval = (long) (system.normalInterval +
                                (system.relaxedInterval - system.normalInterval) * ratio);
                    }

                    if (oldInterval != system.currentInterval && system.currentInterval > oldInterval) {
                        long ticksSavedPerCycle = (system.currentInterval - oldInterval);
                        totalTicksSaved += ticksSavedPerCycle;
                    }

                    if (oldInterval != system.currentInterval) {
                        BukkitTask task = activeTasks.get(system.systemId);
                        if (task != null) {
                            task.cancel();
                        }
                    }
                }

                if (totalTicksExecuted > 0) {
                    avgCpuSavings = (totalTicksSaved * 100.0) / (totalTicksExecuted + totalTicksSaved);
                }
            }
        }.runTaskTimer(plugin, 0L, 100L);
    }

    public long getCurrentInterval(String systemId) {
        VirtualizedSystem system = systems.get(systemId);
        return system != null ? system.currentInterval : 20L;
    }

    public Map<String, VirtualizedSystem> getSystems() {
        return new HashMap<>(systems);
    }

    public long getTotalTicksSaved() {
        return totalTicksSaved;
    }

    public long getTotalTicksExecuted() {
        return totalTicksExecuted;
    }

    public double getAvgCpuSavings() {
        return avgCpuSavings;
    }

    public static class VirtualizedSystem {
        public final String systemId;
        public final SystemPriority priority;
        public final long normalInterval;
        public final long relaxedInterval;

        public long currentInterval;
        public long lastExecutionTime;
        public long totalExecutions;

        public VirtualizedSystem(String systemId, SystemPriority priority, long normalInterval, long relaxedInterval) {
            this.systemId = systemId;
            this.priority = priority;
            this.normalInterval = normalInterval;
            this.relaxedInterval = relaxedInterval;
            this.currentInterval = normalInterval;
        }

        public long getCurrentInterval() {
            return currentInterval;
        }
    }

    public enum SystemPriority {
        CRITICAL,
        MEDIUM,
        LOW
    }
}
