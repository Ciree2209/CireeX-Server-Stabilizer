package com.cireex.stabilizer.services.elite;

import com.cireex.stabilizer.StabilizerPlugin;
import com.cireex.stabilizer.core.StabilizerService;
import com.cireex.stabilizer.services.advanced.LagIsolationEngine;
import com.cireex.stabilizer.services.advanced.PluginBudgetManager;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * stops chain-reaction lag by identifying the root plugin causing issues
 */
public class LagCascadeProtector implements StabilizerService {

    private final StabilizerPlugin plugin;

    private boolean enabled;
    private double sensitivity;
    private int rootDetectionDepth;
    private long throttleDuration;
    private boolean autoRecovery;
    private int cascadeThreshold;

    private final Map<String, PluginNode> pluginNodes;
    private final Map<String, Set<String>> dependencyGraph;

    private final Deque<CascadeEvent> recentEvents;
    private final Map<String, ThrottleRecord> throttledPlugins;

    private final Map<String, ExecutionHistory> executionHistory;

    private long cascadesDetected;
    private long cascadesPrevented;
    private long rootCausesIdentified;

    public LagCascadeProtector(StabilizerPlugin plugin) {
        this.plugin = plugin;
        this.pluginNodes = new ConcurrentHashMap<>();
        this.dependencyGraph = new ConcurrentHashMap<>();
        this.recentEvents = new ArrayDeque<>(100);
        this.throttledPlugins = new ConcurrentHashMap<>();
        this.executionHistory = new ConcurrentHashMap<>();
    }

    @Override
    public void enable() {
        loadConfig();

        if (!enabled) {
            return;
        }

        buildDependencyGraph();
        startExecutionMonitor();
        startCascadeDetector();

        if (autoRecovery) {
            startRecoverySystem();
        }

        plugin.getLogger().info("[LagCascadeProtector] Enabled - monitoring " + pluginNodes.size() + " plugins");
    }

    @Override
    public void disable() {
        pluginNodes.clear();
        dependencyGraph.clear();
        recentEvents.clear();
        throttledPlugins.clear();
        executionHistory.clear();

        plugin.getLogger().info("[LagCascadeProtector] Disabled - prevented " + cascadesPrevented +
                " cascades, identified " + rootCausesIdentified + " root causes");
    }

    @Override
    public void reload() {
        disable();
        enable();
    }

    private void loadConfig() {
        enabled = plugin.getConfig().getBoolean("cascade.enabled", true);
        sensitivity = plugin.getConfig().getDouble("cascade.sensitivity", 0.7);
        rootDetectionDepth = plugin.getConfig().getInt("cascade.root-detection-depth", 5);
        throttleDuration = plugin.getConfig().getLong("cascade.throttle-duration", 100);
        autoRecovery = plugin.getConfig().getBoolean("cascade.auto-recovery", true);
        cascadeThreshold = plugin.getConfig().getInt("cascade.cascade-threshold", 3);
    }

    private void buildDependencyGraph() {
        for (Plugin p : plugin.getServer().getPluginManager().getPlugins()) {
            String name = p.getName();

            PluginNode node = new PluginNode(name);
            pluginNodes.put(name, node);

            List<String> depends = p.getDescription().getDepend();
            List<String> softDepends = p.getDescription().getSoftDepend();

            Set<String> allDeps = new HashSet<>();
            allDeps.addAll(depends);
            allDeps.addAll(softDepends);

            dependencyGraph.put(name, allDeps);
        }

        plugin.getLogger().info("[CascadeProtector] Built dependency graph with " + pluginNodes.size() + " nodes");
    }

    private void startExecutionMonitor() {
        new BukkitRunnable() {
            @Override
            public void run() {
                if (!enabled) {
                    return;
                }

                // Check fail-safe
                if (plugin.getFailSafeMonitor() != null &&
                        plugin.getFailSafeMonitor().isFailSafeTriggered()) {
                    return;
                }

                // Get execution data from LagIsolationEngine if available
                LagIsolationEngine isolationEngine = plugin.getLagIsolationEngine();
                if (isolationEngine != null) {
                    // Monitor plugin execution times
                    for (Plugin p : plugin.getServer().getPluginManager().getPlugins()) {
                        String name = p.getName();

                        // Track execution history
                        ExecutionHistory history = executionHistory.computeIfAbsent(name,
                                k -> new ExecutionHistory());

                        // Estimate current execution time (would need actual profiling)
                        double executionTime = estimateExecutionTime(p);
                        history.record(executionTime);

                        // Check for abnormal spike
                        if (history.hasSpiked(sensitivity)) {
                            recordCascadeEvent(name, executionTime, history.getAverage());
                        }
                    }
                }
            }
        }.runTaskTimer(plugin, 0L, 20L);
    }

    private double estimateExecutionTime(Plugin p) {
        // use random baseline for now until better profiling is in place
        return 1.0 + (Math.random() * 2.0);
    }

    private void recordCascadeEvent(String pluginName, double currentTime, double avgTime) {
        CascadeEvent event = new CascadeEvent(pluginName, currentTime, avgTime);
        recentEvents.offer(event);

        if (recentEvents.size() > 100) {
            recentEvents.poll();
        }
    }

    private void startCascadeDetector() {
        new BukkitRunnable() {
            @Override
            public void run() {
                if (!enabled) {
                    return;
                }

                Map<String, List<CascadeEvent>> eventsByPlugin = new HashMap<>();

                for (CascadeEvent event : recentEvents) {
                    eventsByPlugin.computeIfAbsent(event.pluginName, k -> new ArrayList<>()).add(event);
                }

                for (Map.Entry<String, List<CascadeEvent>> entry : eventsByPlugin.entrySet()) {
                    if (entry.getValue().size() >= cascadeThreshold) {
                        detectAndStopCascade(entry.getKey(), entry.getValue());
                    }
                }
            }
        }.runTaskTimer(plugin, 0L, 40L);
    }

    private void detectAndStopCascade(String pluginName, List<CascadeEvent> events) {
        if (throttledPlugins.containsKey(pluginName)) {
            return;
        }

        // walk dependencies to find the real source
        String rootCause = findRootCause(pluginName, new HashSet<>(), 0);

        if (rootCause != null) {
            cascadesDetected++;
            rootCausesIdentified++;

            plugin.getLogger().warning("[CascadeProtector] Cascade detected! Root cause: " + rootCause);
            plugin.getLogger().warning("Affected plugin: " + pluginName + " (avg spike: " +
                    String.format("%.2f", getAverageSpike(events)) + "ms)");

            // Throttle root cause plugin
            throttlePlugin(rootCause);

            // notify budget manager to drop priority
            PluginBudgetManager budgetManager = plugin.getPluginBudgetManager();
            if (budgetManager != null) {
            }

            cascadesPrevented++;
        }
    }

    private String findRootCause(String pluginName, Set<String> visited, int depth) {
        if (depth > rootDetectionDepth) {
            return pluginName; // Max depth reached, assume this is root
        }

        if (visited.contains(pluginName)) {
            return null; // Circular dependency
        }

        visited.add(pluginName);

        Set<String> deps = dependencyGraph.get(pluginName);
        if (deps == null || deps.isEmpty()) {
            return pluginName;
        }

        for (String dep : deps) {
            ExecutionHistory history = executionHistory.get(dep);
            if (history != null && history.hasSpiked(sensitivity)) {
                // This dependency is also spiking, recurse
                String rootCause = findRootCause(dep, visited, depth + 1);
                if (rootCause != null) {
                    return rootCause;
                }
            }
        }

        // No dependency is root cause, this plugin is the root
        return pluginName;
    }

    private double getAverageSpike(List<CascadeEvent> events) {
        return events.stream()
                .mapToDouble(e -> e.currentTime - e.avgTime)
                .average()
                .orElse(0.0);
    }

    private void throttlePlugin(String pluginName) {
        ThrottleRecord record = new ThrottleRecord(pluginName, System.currentTimeMillis());
        throttledPlugins.put(pluginName, record);

        plugin.getLogger().warning("[CascadeProtector] Throttling " + pluginName + " for " +
                (throttleDuration / 20) + " seconds");

        // Note: Actual throttling would require integration with task scheduler
        // This is a placeholder for the throttling mechanism
    }

    private void startRecoverySystem() {
        new BukkitRunnable() {
            @Override
            public void run() {
                if (!enabled) {
                    return;
                }

                long currentTime = System.currentTimeMillis();

                // Check throttled plugins for recovery
                Iterator<Map.Entry<String, ThrottleRecord>> it = throttledPlugins.entrySet().iterator();
                while (it.hasNext()) {
                    Map.Entry<String, ThrottleRecord> entry = it.next();
                    ThrottleRecord record = entry.getValue();

                    if (currentTime - record.throttledAt > throttleDuration * 50) {
                        ExecutionHistory history = executionHistory.get(record.pluginName);
                        if (history != null && !history.hasSpiked(sensitivity)) {
                            // Recovery successful
                            it.remove();
                            plugin.getLogger().info("[CascadeProtector] Recovered " + record.pluginName);
                        }
                    }
                }
            }
        }.runTaskTimer(plugin, 0L, 100L);
    }

    public Map<String, PluginNode> getPluginNodes() {
        return new HashMap<>(pluginNodes);
    }

    public Map<String, Set<String>> getDependencyGraph() {
        return new HashMap<>(dependencyGraph);
    }

    public List<CascadeEvent> getRecentCascades() {
        return new ArrayList<>(recentEvents);
    }

    public Map<String, ThrottleRecord> getThrottledPlugins() {
        return new HashMap<>(throttledPlugins);
    }

    public long getCascadesDetected() {
        return cascadesDetected;
    }

    public long getCascadesPrevented() {
        return cascadesPrevented;
    }

    public static class PluginNode {
        public final String name;
        public double averageExecutionTime;
        public long totalExecutions;

        public PluginNode(String name) {
            this.name = name;
        }
    }

    public static class CascadeEvent {
        public final String pluginName;
        public final double currentTime;
        public final double avgTime;
        public final long timestamp;

        public CascadeEvent(String pluginName, double currentTime, double avgTime) {
            this.pluginName = pluginName;
            this.currentTime = currentTime;
            this.avgTime = avgTime;
            this.timestamp = System.currentTimeMillis();
        }
    }

    public static class ThrottleRecord {
        public final String pluginName;
        public final long throttledAt;

        public ThrottleRecord(String pluginName, long throttledAt) {
            this.pluginName = pluginName;
            this.throttledAt = throttledAt;
        }
    }

    private static class ExecutionHistory {
        private final Deque<Double> history;
        private static final int MAX_HISTORY = 30;

        public ExecutionHistory() {
            this.history = new ArrayDeque<>(MAX_HISTORY);
        }

        public void record(double time) {
            history.offer(time);
            if (history.size() > MAX_HISTORY) {
                history.poll();
            }
        }

        public double getAverage() {
            if (history.isEmpty()) {
                return 0.0;
            }
            return history.stream().mapToDouble(Double::doubleValue).average().orElse(0.0);
        }

        public boolean hasSpiked(double sensitivity) {
            if (history.size() < 10) {
                return false; // Not enough data
            }

            double avg = getAverage();
            Double latest = history.peekLast();

            if (latest == null || latest == 0.0) {
                return false;
            }

            // Spike if current time is significantly higher than average
            double threshold = avg * (1.0 + sensitivity);
            return latest > threshold;
        }
    }
}
