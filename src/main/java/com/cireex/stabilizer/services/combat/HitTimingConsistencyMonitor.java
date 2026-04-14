package com.cireex.stabilizer.services.combat;

import com.cireex.stabilizer.StabilizerPlugin;
import com.cireex.stabilizer.core.StabilizerService;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Hit Timing Consistency Monitor
 * Tracks hit packet intervals and detects irregular bursts or delays
 * Feeds data into smoothing engines for adaptive correction
 */
public class HitTimingConsistencyMonitor implements StabilizerService {

    private final StabilizerPlugin plugin;

    // Configuration
    private boolean enabled;
    private int monitorIntervalTicks;
    private double anomalyThreshold; // Standard deviations
    private boolean adaptiveCorrection;

    // Per-player hit tracking
    private final Map<UUID, HitTracker> playerHits;

    // Global statistics
    private long totalHitsMonitored;
    private long anomaliesDetected;
    private double avgHitInterval;
    private double maxBurstDetected;

    public HitTimingConsistencyMonitor(StabilizerPlugin plugin) {
        this.plugin = plugin;
        this.playerHits = new ConcurrentHashMap<>();
    }

    @Override
    public void enable() {
        loadConfig();

        if (!enabled) {
            return;
        }

        // Start monitoring task
        startMonitoring();

        plugin.getLogger().info("[HitTimingMonitor] Enabled - interval: " +
                monitorIntervalTicks + " ticks, anomaly threshold: " + anomalyThreshold + " σ");
    }

    @Override
    public void disable() {
        playerHits.clear();

        plugin.getLogger().info("[HitTimingMonitor] Disabled - monitored " +
                totalHitsMonitored + " hits, detected " + anomaliesDetected + " anomalies");
    }

    @Override
    public void reload() {
        loadConfig();
    }

    private void loadConfig() {
        enabled = plugin.getConfig().getBoolean("hitConsistency.enabled", true);
        monitorIntervalTicks = plugin.getConfig().getInt("hitConsistency.monitorInterval", 20);
        anomalyThreshold = plugin.getConfig().getDouble("hitConsistency.anomalyThreshold", 2.0);
        adaptiveCorrection = plugin.getConfig().getBoolean("hitConsistency.adaptiveCorrection", true);
    }

    /**
     * Record a hit packet
     */
    public void recordHit(Player attacker, Player victim) {
        if (!enabled) {
            return;
        }

        UUID attackerId = attacker.getUniqueId();
        HitTracker tracker = playerHits.computeIfAbsent(attackerId, k -> new HitTracker());

        long now = System.currentTimeMillis();
        tracker.recordHit(now);
        totalHitsMonitored++;

        // Check for anomaly
        if (tracker.isAnomaly(anomalyThreshold)) {
            anomaliesDetected++;

            // Feed to smoothing engines if adaptive correction enabled
            if (adaptiveCorrection) {
                notifySmoothingEngines(attacker, tracker.getLastInterval());
            }
        }

        // Update global average
        avgHitInterval = tracker.getAverageInterval();
    }

    /**
     * Notify smoothing engines of detected anomaly
     */
    private void notifySmoothingEngines(Player player, double interval) {
        // Integrate with velocity smoother
        if (plugin.getVelocityBurstSmoother() != null) {
            // Velocity smoother can adjust based on hit timing
            // (Implementation would add a feedback method to VelocityBurstSmoother)
        }

        // Integrate with jitter normalizer
        if (plugin.getNetworkJitterNormalizer() != null) {
            // Jitter normalizer can adjust window based on hit consistency
            // (Implementation would add a feedback method to NetworkJitterNormalizer)
        }
    }

    /**
     * Start monitoring and analysis task
     */
    private void startMonitoring() {
        new BukkitRunnable() {
            @Override
            public void run() {
                if (!enabled) {
                    return;
                }

                // Analyze all trackers
                for (Map.Entry<UUID, HitTracker> entry : playerHits.entrySet()) {
                    UUID playerId = entry.getKey();
                    HitTracker tracker = entry.getValue();

                    Player player = plugin.getServer().getPlayer(playerId);
                    if (player == null || !player.isOnline()) {
                        playerHits.remove(playerId);
                        continue;
                    }

                    // Detect bursts
                    double burstLevel = tracker.getBurstLevel();
                    if (burstLevel > maxBurstDetected) {
                        maxBurstDetected = burstLevel;
                    }
                }
            }
        }.runTaskTimerAsynchronously(plugin, 0L, monitorIntervalTicks);
    }

    /**
     * Get hit consistency for a player (0-100, higher = more consistent)
     */
    public double getPlayerConsistency(Player player) {
        HitTracker tracker = playerHits.get(player.getUniqueId());
        if (tracker == null) {
            return 100.0; // No data = assume consistent
        }

        double variance = tracker.getVariance();
        // Convert variance to consistency score
        return Math.max(0, 100.0 - (variance * 10));
    }

    // Getters for command display
    public long getTotalHitsMonitored() {
        return totalHitsMonitored;
    }

    public long getAnomaliesDetected() {
        return anomaliesDetected;
    }

    public double getAvgHitInterval() {
        return avgHitInterval;
    }

    public double getMaxBurstDetected() {
        return maxBurstDetected;
    }

    public double getAnomalyRate() {
        return totalHitsMonitored > 0 ? (anomaliesDetected * 100.0) / totalHitsMonitored : 0.0;
    }

    /**
     * Hit tracker for a player
     */
    private static class HitTracker {
        private final Deque<Long> hitTimes = new ArrayDeque<>();
        private static final int MAX_SAMPLES = 50;

        /**
         * Record hit time
         */
        void recordHit(long timestamp) {
            hitTimes.offer(timestamp);

            // Keep only recent hits
            while (hitTimes.size() > MAX_SAMPLES) {
                hitTimes.poll();
            }
        }

        /**
         * Check if current interval is an anomaly
         */
        boolean isAnomaly(double threshold) {
            if (hitTimes.size() < 3) {
                return false;
            }

            double avg = getAverageInterval();
            double stdDev = getStdDeviation();
            double lastInterval = getLastInterval();

            // Check if last interval is beyond threshold standard deviations
            return Math.abs(lastInterval - avg) > (threshold * stdDev);
        }

        /**
         * Get last hit interval
         */
        double getLastInterval() {
            if (hitTimes.size() < 2) {
                return 0;
            }

            List<Long> times = new ArrayList<>(hitTimes);
            return times.get(times.size() - 1) - times.get(times.size() - 2);
        }

        /**
         * Get average interval between hits
         */
        double getAverageInterval() {
            if (hitTimes.size() < 2) {
                return 0;
            }

            List<Long> times = new ArrayList<>(hitTimes);
            List<Long> intervals = new ArrayList<>();

            for (int i = 1; i < times.size(); i++) {
                intervals.add(times.get(i) - times.get(i - 1));
            }

            return intervals.stream().mapToLong(Long::longValue).average().orElse(0);
        }

        /**
         * Get standard deviation of intervals
         */
        double getStdDeviation() {
            return Math.sqrt(getVariance());
        }

        /**
         * Get variance of intervals
         */
        double getVariance() {
            if (hitTimes.size() < 3) {
                return 0;
            }

            List<Long> times = new ArrayList<>(hitTimes);
            List<Long> intervals = new ArrayList<>();

            for (int i = 1; i < times.size(); i++) {
                intervals.add(times.get(i) - times.get(i - 1));
            }

            double avg = intervals.stream().mapToLong(Long::longValue).average().orElse(0);

            return intervals.stream()
                    .mapToDouble(interval -> Math.pow(interval - avg, 2))
                    .average()
                    .orElse(0);
        }

        /**
         * Get burst level (how clustered hits are)
         */
        double getBurstLevel() {
            if (hitTimes.size() < 3) {
                return 0;
            }

            // Count hits in last 100ms
            long now = System.currentTimeMillis();
            long recentHits = hitTimes.stream()
                    .filter(time -> (now - time) < 100)
                    .count();

            // Burst level = hits per 100ms
            return recentHits;
        }
    }
}
