package com.cireex.stabilizer.services;

import com.cireex.stabilizer.StabilizerPlugin;
import com.cireex.stabilizer.core.StabilizerService;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

// identifies top lag sources by tracking execution times
public class LagProfiler implements StabilizerService {

    private final StabilizerPlugin plugin;

    private final Map<String, TaskTiming> taskTimings = new ConcurrentHashMap<>();
    private final Queue<LagEvent> recentLagEvents = new LinkedList<>();
    private static final int MAX_LAG_EVENTS = 50;

    public LagProfiler(StabilizerPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public void enable() {
        plugin.getLogger().info("Starting lag profiling...");
    }

    @Override
    public void disable() {
        taskTimings.clear();
        recentLagEvents.clear();
    }

    @Override
    public void reload() {
        // Nothing to reload
    }

    public void recordLagEvent(String source, long durationMs, double tps) {
        LagEvent event = new LagEvent(source, durationMs, tps);
        recentLagEvents.add(event);

        if (recentLagEvents.size() > MAX_LAG_EVENTS) {
            recentLagEvents.poll();
        }

        TaskTiming timing = taskTimings.computeIfAbsent(source, k -> new TaskTiming(source));
        timing.addExecution(durationMs);
    }

    public List<TaskTiming> getTopLagSources(int limit) {
        List<TaskTiming> timings = new ArrayList<>(taskTimings.values());
        timings.sort((a, b) -> Long.compare(b.getTotalTime(), a.getTotalTime()));

        return timings.subList(0, Math.min(limit, timings.size()));
    }

    public List<LagEvent> getRecentLagEvents() {
        return new ArrayList<>(recentLagEvents);
    }

    public void clearData() {
        taskTimings.clear();
        recentLagEvents.clear();
    }

    public static class TaskTiming {
        private final String source;
        private long executionCount = 0;
        private long totalTime = 0;
        private long maxTime = 0;

        public TaskTiming(String source) {
            this.source = source;
        }

        public void addExecution(long durationMs) {
            executionCount++;
            totalTime += durationMs;
            if (durationMs > maxTime) {
                maxTime = durationMs;
            }
        }

        public String getSource() {
            return source;
        }

        public long getExecutionCount() {
            return executionCount;
        }

        public long getTotalTime() {
            return totalTime;
        }

        public long getMaxTime() {
            return maxTime;
        }

        public long getAverageTime() {
            if (executionCount == 0)
                return 0;
            return totalTime / executionCount;
        }
    }

    public static class LagEvent {
        private final String source;
        private final long durationMs;
        private final double tps;
        private final long timestamp;

        public LagEvent(String source, long durationMs, double tps) {
            this.source = source;
            this.durationMs = durationMs;
            this.tps = tps;
            this.timestamp = System.currentTimeMillis();
        }

        public String getSource() {
            return source;
        }

        public long getDurationMs() {
            return durationMs;
        }

        public double getTps() {
            return tps;
        }

        public long getTimestamp() {
            return timestamp;
        }
    }
}
