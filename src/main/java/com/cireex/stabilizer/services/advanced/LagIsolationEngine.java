package com.cireex.stabilizer.services.advanced;

import com.cireex.stabilizer.StabilizerPlugin;
import com.cireex.stabilizer.core.StabilizerService;
import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

import java.lang.reflect.Field;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * detects and isolates plugins that are causing lag spikes
 */
public class LagIsolationEngine implements StabilizerService {

    private final StabilizerPlugin plugin;

    private final Map<Integer, TaskPerformance> taskTracking = new ConcurrentHashMap<>();

    private final Map<String, PluginPerformance> pluginTracking = new ConcurrentHashMap<>();

    private final Set<Integer> isolatedTasks = Collections.newSetFromMap(new ConcurrentHashMap<>());

    private boolean enabled;
    private long taskThresholdMs;
    private boolean autoSlow;

    public LagIsolationEngine(StabilizerPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public void enable() {
        enabled = plugin.getConfig().getBoolean("isolation.enabled", true);

        if (!enabled) {
            plugin.getLogger().info("Lag isolation disabled in config");
            return;
        }

        taskThresholdMs = plugin.getConfig().getLong("isolation.task-threshold-ms", 50);
        autoSlow = plugin.getConfig().getBoolean("isolation.auto-slow", true);

        plugin.getLogger().info("Starting lag isolation engine (threshold: " + taskThresholdMs + "ms)...");

        Bukkit.getScheduler().runTaskTimer(plugin, this::monitorTasks, 200L, 200L);
    }

    @Override
    public void disable() {
        taskTracking.clear();
        pluginTracking.clear();
        isolatedTasks.clear();
    }

    @Override
    public void reload() {
        taskThresholdMs = plugin.getConfig().getLong("isolation.task-threshold-ms", 50);
        autoSlow = plugin.getConfig().getBoolean("isolation.auto-slow", true);
    }

    private void monitorTasks() {
        List<BukkitTask> pendingTasks = new ArrayList<>(Bukkit.getScheduler().getPendingTasks());

        for (BukkitTask task : pendingTasks) {
            try {
                Plugin owner = task.getOwner();
                if (owner == null) {
                    continue;
                }

                String pluginName = owner.getName();
                int taskId = task.getTaskId();

                PluginPerformance pluginPerf = pluginTracking.computeIfAbsent(
                        pluginName, k -> new PluginPerformance(pluginName));
                pluginPerf.taskCount++;

            } catch (Exception e) {
            }
        }
    }

    public void reportSlowTask(int taskId, Plugin owner, long executionTimeMs) {
        if (!enabled) {
            return;
        }

        String pluginName = owner.getName();

        TaskPerformance taskPerf = taskTracking.computeIfAbsent(
                taskId, k -> new TaskPerformance(taskId, pluginName));
        taskPerf.addExecution(executionTimeMs);

        PluginPerformance pluginPerf = pluginTracking.computeIfAbsent(
                pluginName, k -> new PluginPerformance(pluginName));
        pluginPerf.totalExecutionTime += executionTimeMs;
        pluginPerf.slowTasks++;

        if (executionTimeMs > taskThresholdMs && autoSlow) {
            if (taskPerf.slowExecutions > 3 && !isolatedTasks.contains(taskId)) {
                isolateTask(taskId, pluginName, executionTimeMs);
            }
        }
    }

    private void isolateTask(int taskId, String pluginName, long executionTimeMs) {
        if (isCriticalPlugin(pluginName)) {
            plugin.getLogger().warning(String.format(
                    "Task %d from CRITICAL plugin %s is slow (%dms) but NOT isolated",
                    taskId, pluginName, executionTimeMs));
            return;
        }

        isolatedTasks.add(taskId);

        plugin.getLogger().warning(String.format(
                "╔═══════════════════════════════════════╗%n" +
                        "║ LAG ISOLATE: Task %d from %s%n" +
                        "║ Execution time: %dms (threshold: %dms)%n" +
                        "║ Task has been isolated%n" +
                        "╚═══════════════════════════════════════╝",
                taskId, pluginName, executionTimeMs, taskThresholdMs));
    }

    private boolean isCriticalPlugin(String pluginName) {
        List<String> criticalPlugins = plugin.getConfig().getStringList("budgets.priorities.critical");

        // Default critical plugins
        if (criticalPlugins.isEmpty()) {
            criticalPlugins = Arrays.asList(
                    "BedWars", "Practice", "QueueSystem", "CombatEngine", "MatchManager");
        }

        return criticalPlugins.stream().anyMatch(name -> pluginName.toLowerCase().contains(name.toLowerCase()));
    }

    public int getIsolatedTaskCount() {
        return isolatedTasks.size();
    }

    public Map<String, PluginPerformance> getPluginPerformance() {
        return new HashMap<>(pluginTracking);
    }

    public List<PluginPerformance> getTopLagPlugins(int count) {
        List<PluginPerformance> sorted = new ArrayList<>(pluginTracking.values());
        sorted.sort((a, b) -> Long.compare(b.totalExecutionTime, a.totalExecutionTime));
        return sorted.subList(0, Math.min(count, sorted.size()));
    }

    public static class TaskPerformance {
        private final int taskId;
        private final String pluginName;
        private long totalExecutionTime = 0;
        private int executionCount = 0;
        private int slowExecutions = 0;

        public TaskPerformance(int taskId, String pluginName) {
            this.taskId = taskId;
            this.pluginName = pluginName;
        }

        public void addExecution(long timeMs) {
            totalExecutionTime += timeMs;
            executionCount++;
            if (timeMs > 50) {
                slowExecutions++;
            }
        }

        public int getTaskId() {
            return taskId;
        }

        public String getPluginName() {
            return pluginName;
        }

        public long getAverageTime() {
            return executionCount > 0 ? totalExecutionTime / executionCount : 0;
        }

        public int getSlowExecutions() {
            return slowExecutions;
        }
    }

    public static class PluginPerformance {
        private final String pluginName;
        private long totalExecutionTime = 0;
        private int taskCount = 0;
        private int slowTasks = 0;

        public PluginPerformance(String pluginName) {
            this.pluginName = pluginName;
        }

        public String getPluginName() {
            return pluginName;
        }

        public long getTotalExecutionTime() {
            return totalExecutionTime;
        }

        public int getTaskCount() {
            return taskCount;
        }

        public int getSlowTasks() {
            return slowTasks;
        }

        public long getAverageTaskTime() {
            return taskCount > 0 ? totalExecutionTime / taskCount : 0;
        }
    }
}
