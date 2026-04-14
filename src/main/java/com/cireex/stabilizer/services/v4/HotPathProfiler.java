package com.cireex.stabilizer.services.v4;

import com.cireex.stabilizer.StabilizerPlugin;
import com.cireex.stabilizer.core.StabilizerService;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * tracks frequently called methods and loops to find optimization targets
 */
public class HotPathProfiler implements StabilizerService {

    private final StabilizerPlugin plugin;

    private boolean enabled;
    private int profilingInterval;
    private int hotPathThreshold;

    private final Map<String, ExecutionProfile> executionProfiles;
    private final Map<String, AtomicLong> methodCallCounts;

    private final Set<String> detectedHotPaths;

    private long totalProfiledCalls;
    private int optimizationsSuggested;

    public HotPathProfiler(StabilizerPlugin plugin) {
        this.plugin = plugin;
        this.executionProfiles = new ConcurrentHashMap<>();
        this.methodCallCounts = new ConcurrentHashMap<>();
        this.detectedHotPaths = ConcurrentHashMap.newKeySet();
    }

    @Override
    public void enable() {
        loadConfig();

        if (!enabled) {
            return;
        }

        startProfiler();

        plugin.getLogger().info("[HotPathProfiler] Enabled - profiling interval: " + profilingInterval + "ms");
    }

    @Override
    public void disable() {
        executionProfiles.clear();
        methodCallCounts.clear();
        detectedHotPaths.clear();

        plugin.getLogger().info("[HotPathProfiler] Disabled - detected " + detectedHotPaths.size() +
                " hot paths, suggested " + optimizationsSuggested + " optimizations");
    }

    @Override
    public void reload() {
        loadConfig();
    }

    private void loadConfig() {
        enabled = plugin.getConfig().getBoolean("hotPathOptimization.enabled", true);
        profilingInterval = plugin.getConfig().getInt("hotPathOptimization.profiling-interval-ms", 5000);
        hotPathThreshold = plugin.getConfig().getInt("hotPathOptimization.hot-path-threshold", 1000);
    }

    private void startProfiler() {
        new BukkitRunnable() {
            @Override
            public void run() {
                if (!enabled) {
                    return;
                }

                analyzeProfiles();
                detectHotPaths();
            }
        }.runTaskTimerAsynchronously(plugin, 0L, profilingInterval / 50);
    }

    public void profileMethodCall(String methodName) {
        if (!enabled) {
            return;
        }

        methodCallCounts.computeIfAbsent(methodName, k -> new AtomicLong()).incrementAndGet();
        totalProfiledCalls++;
    }

    public void profileMethodExecution(String methodName, long executionTimeNs) {
        if (!enabled) {
            return;
        }

        ExecutionProfile profile = executionProfiles.computeIfAbsent(methodName, k -> new ExecutionProfile());
        profile.recordExecution(executionTimeNs);

        profileMethodCall(methodName);
    }

    private void analyzeProfiles() {
        for (Map.Entry<String, ExecutionProfile> entry : executionProfiles.entrySet()) {
            ExecutionProfile profile = entry.getValue();

            if (profile.callCount > hotPathThreshold) {
                suggestOptimizations(entry.getKey(), profile);
            }
        }
    }

    private void detectHotPaths() {
        detectedHotPaths.clear();

        for (Map.Entry<String, AtomicLong> entry : methodCallCounts.entrySet()) {
            if (entry.getValue().get() > hotPathThreshold) {
                detectedHotPaths.add(entry.getKey());
            }
        }
    }

    private void suggestOptimizations(String methodName, ExecutionProfile profile) {
        double avgTimeMs = profile.getAverageTimeMs();

        if (profile.callCount > hotPathThreshold * 10 && avgTimeMs > 1.0) {
            plugin.getLogger().info("[HotPath] CRITICAL: " + methodName +
                    " called " + profile.callCount + " times, avg " +
                    String.format("%.2f", avgTimeMs) + "ms - consider caching or async");
            optimizationsSuggested++;
        }
        else if (profile.callCount > hotPathThreshold * 5 && avgTimeMs < 0.1) {
            plugin.getLogger().info("[HotPath] SUGGESTION: " + methodName +
                    " called " + profile.callCount + " times - consider inlining");
            optimizationsSuggested++;
        }
    }

    public List<HotPathInfo> getTopHotPaths(int limit) {
        List<HotPathInfo> hotPaths = new ArrayList<>();

        for (Map.Entry<String, ExecutionProfile> entry : executionProfiles.entrySet()) {
            if (entry.getValue().callCount > hotPathThreshold) {
                hotPaths.add(new HotPathInfo(
                        entry.getKey(),
                        entry.getValue().callCount,
                        entry.getValue().getAverageTimeMs(),
                        entry.getValue().getTotalTimeMs()));
            }
        }

        // impact sort
        hotPaths.sort((a, b) -> Double.compare(b.totalTimeMs, a.totalTimeMs));

        return hotPaths.subList(0, Math.min(limit, hotPaths.size()));
    }

    public Set<String> getDetectedHotPaths() {
        return new HashSet<>(detectedHotPaths);
    }

    public long getTotalProfiledCalls() {
        return totalProfiledCalls;
    }

    public int getOptimizationsSuggested() {
        return optimizationsSuggested;
    }

    private static class ExecutionProfile {
        long callCount = 0;
        long totalTimeNs = 0;
        long minTimeNs = Long.MAX_VALUE;
        long maxTimeNs = 0;

        void recordExecution(long timeNs) {
            callCount++;
            totalTimeNs += timeNs;
            minTimeNs = Math.min(minTimeNs, timeNs);
            maxTimeNs = Math.max(maxTimeNs, timeNs);
        }

        double getAverageTimeMs() {
            return callCount > 0 ? (totalTimeNs / callCount) / 1_000_000.0 : 0.0;
        }

        double getTotalTimeMs() {
            return totalTimeNs / 1_000_000.0;
        }
    }

    public static class HotPathInfo {
        public final String methodName;
        public final long callCount;
        public final double avgTimeMs;
        public final double totalTimeMs;

        public HotPathInfo(String methodName, long callCount, double avgTimeMs, double totalTimeMs) {
            this.methodName = methodName;
            this.callCount = callCount;
            this.avgTimeMs = avgTimeMs;
            this.totalTimeMs = totalTimeMs;
        }
    }
}
