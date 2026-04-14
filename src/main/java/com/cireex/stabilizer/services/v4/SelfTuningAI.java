package com.cireex.stabilizer.services.v4;

import com.cireex.stabilizer.StabilizerPlugin;
import com.cireex.stabilizer.core.StabilizerService;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * autonomous system that learns and adapts server settings based on live tps
 */
public class SelfTuningAI implements StabilizerService {

    private final StabilizerPlugin plugin;

    private boolean enabled;
    private double targetTPS;
    private int tuningCycleTicks;
    private double improvementThreshold;

    private final Map<String, TuneableParameter> parameters;

    private final Map<Integer, HourlyPattern> hourlyPatterns; // hour -> pattern
    private final Deque<PerformanceSnapshot> recentSnapshots;

    private TuningState currentState;
    private String currentlyTuning;
    private Object baselineValue;
    private double baselineTPS;

    private int successfulTunings;
    private int failedTunings;
    private int totalTuningCycles;
    private double avgImprovementPercent;

    public SelfTuningAI(StabilizerPlugin plugin) {
        this.plugin = plugin;
        this.parameters = new ConcurrentHashMap<>();
        this.hourlyPatterns = new ConcurrentHashMap<>();
        this.recentSnapshots = new ArrayDeque<>(100);
        this.currentState = TuningState.OBSERVING;
    }

    @Override
    public void enable() {
        loadConfig();

        if (!enabled) {
            return;
        }

        registerTuneableParameters();
        startAutonomousTuner();
        startPatternLearner();

        plugin.getLogger().info("[SelfTuningAI] Enabled - managing " + parameters.size() + " parameters");
    }

    @Override
    public void disable() {
        parameters.clear();
        hourlyPatterns.clear();
        recentSnapshots.clear();

        plugin.getLogger().info("[SelfTuningAI] Disabled - " + successfulTunings + " successful tunings, " +
                failedTunings + " rollbacks, avg improvement: " +
                String.format("%.2f", avgImprovementPercent) + "%");
    }

    @Override
    public void reload() {
        loadConfig();
    }

    private void loadConfig() {
        enabled = plugin.getConfig().getBoolean("selfTuningAI.enabled", true);
        targetTPS = plugin.getConfig().getDouble("selfTuningAI.target-tps", 19.95);
        tuningCycleTicks = plugin.getConfig().getInt("selfTuningAI.tuning-cycle-ticks", 6000); // 5 minutes
        improvementThreshold = plugin.getConfig().getDouble("selfTuningAI.improvement-threshold", 0.01); // 0.01 TPS
    }

    private void registerTuneableParameters() {
        registerParameter("entity.limit.living", 25, 35, 5);
        registerParameter("entity.limit.items", 35, 50, 5);

        registerParameter("throttle.stage1.tps", 19.7, 19.9, 0.05);
        registerParameter("throttle.stage2.tps", 19.3, 19.7, 0.05);

        registerParameter("chunks.auto-unload.inactive-radius", 96, 160, 16);

        registerParameter("microtick.max-heavy-ops-per-tick", 3, 10, 1);

        registerParameter("batching.max-operations-per-tick", 5, 15, 2);
    }

    private void registerParameter(String name, Object minValue, Object maxValue, Object stepSize) {
        parameters.put(name, new TuneableParameter(name, minValue, maxValue, stepSize));
    }

    private void startAutonomousTuner() {
        new BukkitRunnable() {
            @Override
            public void run() {
                if (!enabled) {
                    return;
                }

                if (plugin.getFailSafeMonitor() != null &&
                        plugin.getFailSafeMonitor().isFailSafeTriggered()) {
                    if (currentState == TuningState.TESTING) {
                        rollbackCurrentTuning();
                    }
                    return;
                }

                executeTuningCycle();
            }
        }.runTaskTimer(plugin, 0L, tuningCycleTicks);
    }

    private void executeTuningCycle() {
        double currentTPS = plugin.getPerformanceMonitor().getCurrentTPS();

        totalTuningCycles++;

        switch (currentState) {
            case OBSERVING:
                capturePerformanceSnapshot();

                if (recentSnapshots.size() >= 10) {
                    currentState = TuningState.SELECTING;
                }
                break;

            case SELECTING:
                selectNextParameter();

                if (currentlyTuning != null) {
                    baselineValue = getCurrentParameterValue(currentlyTuning);
                    baselineTPS = calculateAverageTPS();

                    applyTestValue();

                    currentState = TuningState.TESTING;

                    plugin.getLogger().info("[SelfTuningAI] Testing " + currentlyTuning +
                            " (baseline TPS: " + String.format("%.2f", baselineTPS) + ")");
                }
                break;

            case TESTING:
                double testTPS = calculateAverageTPS();
                double improvement = testTPS - baselineTPS;

                if (improvement >= improvementThreshold) {
                    commitCurrentTuning();
                    successfulTunings++;

                    avgImprovementPercent = ((avgImprovementPercent * (successfulTunings - 1)) +
                            (improvement / baselineTPS * 100)) / successfulTunings;

                    plugin.getLogger().info("[SelfTuningAI] SUCCESS: " + currentlyTuning +
                            " improved TPS by " + String.format("%.3f", improvement));
                } else if (improvement < -improvementThreshold) {
                    rollbackCurrentTuning();
                    failedTunings++;

                    plugin.getLogger().warning("[SelfTuningAI] ROLLBACK: " + currentlyTuning +
                            " decreased TPS by " + String.format("%.3f", Math.abs(improvement)));
                } else {
                    rollbackCurrentTuning();
                }

                currentState = TuningState.SELECTING;
                currentlyTuning = null;
                break;
        }
    }

    private void selectNextParameter() {
        List<String> paramNames = new ArrayList<>(parameters.keySet());
        if (!paramNames.isEmpty()) {
            int index = totalTuningCycles % paramNames.size();
            currentlyTuning = paramNames.get(index);
        }
    }

    private void applyTestValue() {
        TuneableParameter param = parameters.get(currentlyTuning);
        if (param == null) {
            return;
        }

        Object testValue = param.getNextTestValue(baselineValue);
        setParameterValue(currentlyTuning, testValue);
    }

    private void commitCurrentTuning() {
        TuneableParameter param = parameters.get(currentlyTuning);
        if (param != null) {
            param.successfulTunings++;
        }
    }

    private void rollbackCurrentTuning() {
        if (currentlyTuning != null && baselineValue != null) {
            setParameterValue(currentlyTuning, baselineValue);

            TuneableParameter param = parameters.get(currentlyTuning);
            if (param != null) {
                param.failedTunings++;
            }
        }
    }

    private Object getCurrentParameterValue(String paramName) {
        return plugin.getConfig().get(paramName, 0);
    }

    private void setParameterValue(String paramName, Object value) {
        plugin.getConfig().set(paramName, value);
    }

    private double calculateAverageTPS() {
        if (recentSnapshots.isEmpty()) {
            return plugin.getPerformanceMonitor().getCurrentTPS();
        }

        return recentSnapshots.stream()
                .mapToDouble(s -> s.tps)
                .average()
                .orElse(20.0);
    }

    private void capturePerformanceSnapshot() {
        PerformanceSnapshot snapshot = new PerformanceSnapshot(
                plugin.getPerformanceMonitor().getCurrentTPS(),
                plugin.getPerformanceMonitor().getAverageMSPT(),
                plugin.getServer().getOnlinePlayers().size());

        recentSnapshots.offer(snapshot);
        if (recentSnapshots.size() > 100) {
            recentSnapshots.poll();
        }
    }

    private void startPatternLearner() {
        new BukkitRunnable() {
            @Override
            public void run() {
                if (!enabled) {
                    return;
                }

                int currentHour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
                int playerCount = plugin.getServer().getOnlinePlayers().size();
                double tps = plugin.getPerformanceMonitor().getCurrentTPS();

                HourlyPattern pattern = hourlyPatterns.computeIfAbsent(currentHour, k -> new HourlyPattern());
                pattern.recordObservation(playerCount, tps);
            }
        }.runTaskTimer(plugin, 0L, 1200L);
    }

    public void triggerManualTuning() {
        plugin.getServer().getScheduler().runTask(plugin, this::executeTuningCycle);
    }

    public Map<String, TuneableParameter> getParameters() {
        return new HashMap<>(parameters);
    }

    public TuningState getCurrentState() {
        return currentState;
    }

    public String getCurrentlyTuning() {
        return currentlyTuning;
    }

    public int getSuccessfulTunings() {
        return successfulTunings;
    }

    public int getFailedTunings() {
        return failedTunings;
    }

    public double getAvgImprovementPercent() {
        return avgImprovementPercent;
    }

    public Map<Integer, HourlyPattern> getHourlyPatterns() {
        return new HashMap<>(hourlyPatterns);
    }

    public static class TuneableParameter {
        public final String name;
        public final Object minValue;
        public final Object maxValue;
        public final Object stepSize;

        public int successfulTunings = 0;
        public int failedTunings = 0;

        public TuneableParameter(String name, Object minValue, Object maxValue, Object stepSize) {
            this.name = name;
            this.minValue = minValue;
            this.maxValue = maxValue;
            this.stepSize = stepSize;
        }

        public Object getNextTestValue(Object currentValue) {
            // Simple increment for now
            if (currentValue instanceof Integer) {
                int current = (Integer) currentValue;
                int step = (Integer) stepSize;
                int max = (Integer) maxValue;
                return Math.min(current + step, max);
            } else if (currentValue instanceof Double) {
                double current = (Double) currentValue;
                double step = (Double) stepSize;
                double max = (Double) maxValue;
                return Math.min(current + step, max);
            }
            return currentValue;
        }
    }

    private static class PerformanceSnapshot {
        final double tps;
        final double mspt;
        final int playerCount;
        final long timestamp;

        PerformanceSnapshot(double tps, double mspt, int playerCount) {
            this.tps = tps;
            this.mspt = mspt;
            this.playerCount = playerCount;
            this.timestamp = System.currentTimeMillis();
        }
    }

    public static class HourlyPattern {
        private int totalObservations = 0;
        private double avgPlayerCount = 0;
        private double avgTPS = 0;

        void recordObservation(int playerCount, double tps) {
            totalObservations++;
            avgPlayerCount = ((avgPlayerCount * (totalObservations - 1)) + playerCount) / totalObservations;
            avgTPS = ((avgTPS * (totalObservations - 1)) + tps) / totalObservations;
        }

        public double getAvgPlayerCount() {
            return avgPlayerCount;
        }

        public double getAvgTPS() {
            return avgTPS;
        }
    }

    public enum TuningState {
        OBSERVING,
        SELECTING,
        TESTING
    }
}
