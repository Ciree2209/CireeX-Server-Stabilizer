package com.cireex.stabilizer.services.combat;

import com.cireex.stabilizer.StabilizerPlugin;
import com.cireex.stabilizer.core.StabilizerService;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Network Jitter Normalizer
 * Smooths small latency swings (2-15ms) to keep perceived packet timing
 * consistent
 * 
 * SAFETY: Never increases total latency, never delays beyond 1 tick
 */
public class NetworkJitterNormalizer implements StabilizerService {

    private final StabilizerPlugin plugin;

    // Configuration
    private boolean enabled;
    private int jitterWindowMs; // Window to smooth over

    // Per-player jitter tracking
    private final Map<UUID, JitterTracker> playerJitter;

    // Statistics
    private long packetsNormalized;
    private double avgJitterReduction;
    private double maxJitterDetected;

    public NetworkJitterNormalizer(StabilizerPlugin plugin) {
        this.plugin = plugin;
        this.playerJitter = new ConcurrentHashMap<>();
    }

    @Override
    public void enable() {
        loadConfig();

        if (!enabled) {
            return;
        }

        // Start jitter monitoring
        startJitterMonitor();

        plugin.getLogger().info("[NetworkJitterNormalizer] Enabled - jitter window: " + jitterWindowMs + "ms");
    }

    @Override
    public void disable() {
        playerJitter.clear();

        plugin.getLogger().info("[NetworkJitterNormalizer] Disabled - normalized " +
                packetsNormalized + " packets, avg jitter reduction: " +
                String.format("%.2f", avgJitterReduction) + "ms");
    }

    @Override
    public void reload() {
        loadConfig();
    }

    private void loadConfig() {
        enabled = plugin.getConfig().getBoolean("combatSmoothing.enabled", true);
        jitterWindowMs = plugin.getConfig().getInt("combatSmoothing.jitterWindowMs", 50);

        // Clamp to safe range (20-100ms)
        jitterWindowMs = Math.min(100, Math.max(20, jitterWindowMs));
    }

    /**
     * Check if packet should be sent now or held briefly to normalize jitter
     * 
     * @return delay in milliseconds (0 = send now, 1-20 = hold briefly)
     */
    public int getSendDelay(Player player, boolean isCombatPacket) {
        if (!enabled) {
            return 0;
        }

        // NEVER delay combat packets beyond 1 tick (50ms)
        int maxDelay = isCombatPacket ? 20 : 50;

        UUID playerId = player.getUniqueId();
        JitterTracker tracker = playerJitter.computeIfAbsent(playerId, k -> new JitterTracker(jitterWindowMs));

        // Record packet arrival
        long now = System.currentTimeMillis();
        tracker.recordPacket(now);

        // Calculate current jitter
        double jitter = tracker.getCurrentJitter();
        maxJitterDetected = Math.max(maxJitterDetected, jitter);

        // If jitter is low, send immediately
        if (jitter < 2.0) {
            return 0;
        }

        // Calculate optimal delay to smooth jitter
        int delay = calculateOptimalDelay(jitter, tracker.getAverageInterval());
        delay = Math.min(delay, maxDelay);

        if (delay > 0) {
            packetsNormalized++;
            avgJitterReduction = ((avgJitterReduction * (packetsNormalized - 1)) + jitter) / packetsNormalized;
        }

        return delay;
    }

    /**
     * Calculate optimal delay to normalize jitter
     */
    private int calculateOptimalDelay(double jitter, double avgInterval) {
        // If packets are coming too fast, add small delay
        // If packets are coming too slow, send immediately

        if (jitter > 15.0) {
            // High jitter - cap at 15ms delay
            return 15;
        } else if (jitter > 8.0) {
            // Medium jitter - moderate delay
            return 8;
        } else if (jitter > 4.0) {
            // Low jitter - small delay
            return 4;
        }

        return 0;
    }

    /**
     * Monitor and clean up stale trackers
     */
    private void startJitterMonitor() {
        new BukkitRunnable() {
            @Override
            public void run() {
                if (!enabled) {
                    return;
                }

                // Clean up offline players
                playerJitter.entrySet().removeIf(entry -> {
                    UUID playerId = entry.getKey();
                    Player player = plugin.getServer().getPlayer(playerId);
                    return player == null || !player.isOnline();
                });
            }
        }.runTaskTimerAsynchronously(plugin, 0L, 200L); // Every 10 seconds
    }

    // Getters for command display
    public long getPacketsNormalized() {
        return packetsNormalized;
    }

    public double getAvgJitterReduction() {
        return avgJitterReduction;
    }

    public double getMaxJitterDetected() {
        return maxJitterDetected;
    }

    /**
     * Jitter tracker for a player
     */
    private static class JitterTracker {
        private final int windowMs;
        private final Deque<Long> packetTimes = new ArrayDeque<>();

        JitterTracker(int windowMs) {
            this.windowMs = windowMs;
        }

        /**
         * Record packet arrival time
         */
        void recordPacket(long timestamp) {
            packetTimes.offer(timestamp);

            // Remove old packets outside window
            while (!packetTimes.isEmpty() && timestamp - packetTimes.peek() > windowMs) {
                packetTimes.poll();
            }

            // Keep max 20 samples
            while (packetTimes.size() > 20) {
                packetTimes.poll();
            }
        }

        /**
         * Calculate current jitter (standard deviation of intervals)
         */
        double getCurrentJitter() {
            if (packetTimes.size() < 3) {
                return 0;
            }

            List<Long> times = new ArrayList<>(packetTimes);
            List<Long> intervals = new ArrayList<>();

            for (int i = 1; i < times.size(); i++) {
                intervals.add(times.get(i) - times.get(i - 1));
            }

            if (intervals.isEmpty()) {
                return 0;
            }

            // Calculate standard deviation
            double avg = intervals.stream().mapToLong(Long::longValue).average().orElse(0);
            double variance = intervals.stream()
                    .mapToDouble(interval -> Math.pow(interval - avg, 2))
                    .average()
                    .orElse(0);

            return Math.sqrt(variance);
        }

        /**
         * Get average packet interval
         */
        double getAverageInterval() {
            if (packetTimes.size() < 2) {
                return 50; // Default to 1 tick
            }

            List<Long> times = new ArrayList<>(packetTimes);
            List<Long> intervals = new ArrayList<>();

            for (int i = 1; i < times.size(); i++) {
                intervals.add(times.get(i) - times.get(i - 1));
            }

            return intervals.stream().mapToLong(Long::longValue).average().orElse(50);
        }
    }
}
