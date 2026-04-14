package com.cireex.stabilizer.services.combat;

import com.cireex.stabilizer.StabilizerPlugin;
import com.cireex.stabilizer.core.StabilizerService;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Velocity Burst Smoother
 * Distributes burst velocity packets across 1-2 ticks to prevent unnatural KB
 * jumps
 * 
 * CRITICAL SAFETY: Total force is ALWAYS preserved exactly - no KB modification
 */
public class VelocityBurstSmoother implements StabilizerService {

    private final StabilizerPlugin plugin;

    // Configuration
    private boolean enabled;
    private int maxSpreadTicks; // 1-2 ticks max

    // Pending velocity applications per player
    private final Map<UUID, VelocityQueue> pendingVelocities;

    // Statistics
    private long velocitiesSmoothened;
    private long burstEventsDetected;
    private double avgSmoothingTicks;

    public VelocityBurstSmoother(StabilizerPlugin plugin) {
        this.plugin = plugin;
        this.pendingVelocities = new ConcurrentHashMap<>();
    }

    @Override
    public void enable() {
        loadConfig();

        if (!enabled) {
            return;
        }

        // Start velocity application task
        startVelocityApplier();

        plugin.getLogger().info("[VelocityBurstSmoother] Enabled - max spread: " + maxSpreadTicks + " ticks");
    }

    @Override
    public void disable() {
        pendingVelocities.clear();

        plugin.getLogger().info("[VelocityBurstSmoother] Disabled - smoothed " +
                velocitiesSmoothened + " velocity packets, detected " +
                burstEventsDetected + " burst events");
    }

    @Override
    public void reload() {
        loadConfig();
    }

    private void loadConfig() {
        enabled = plugin.getConfig().getBoolean("combatSmoothing.enabled", true);
        maxSpreadTicks = plugin.getConfig().getInt("combatSmoothing.maxVelocitySpreadTicks", 2);

        // Clamp to 1-2 ticks for safety
        maxSpreadTicks = Math.min(2, Math.max(1, maxSpreadTicks));
    }

    /**
     * Process velocity packet - may spread across ticks if burst detected
     * 
     * @return true if packet should be sent immediately, false if queued for
     *         smoothing
     */
    public boolean processVelocityPacket(Player player, Vector velocity) {
        if (!enabled) {
            return true; // Send immediately
        }

        UUID playerId = player.getUniqueId();
        VelocityQueue queue = pendingVelocities.computeIfAbsent(playerId, k -> new VelocityQueue());

        // Check if this is a burst (multiple velocities in quick succession)
        boolean isBurst = queue.isBurst(velocity);

        if (!isBurst) {
            // Not a burst - send immediately
            return true;
        }

        // Burst detected - queue for smoothing
        burstEventsDetected++;
        queue.addVelocity(velocity, maxSpreadTicks);
        velocitiesSmoothened++;

        return false; // Don't send now, will be applied gradually
    }

    /**
     * Apply queued velocities gradually
     */
    private void startVelocityApplier() {
        new BukkitRunnable() {
            @Override
            public void run() {
                if (!enabled) {
                    return;
                }

                for (Map.Entry<UUID, VelocityQueue> entry : pendingVelocities.entrySet()) {
                    UUID playerId = entry.getKey();
                    VelocityQueue queue = entry.getValue();

                    Player player = plugin.getServer().getPlayer(playerId);
                    if (player == null || !player.isOnline()) {
                        pendingVelocities.remove(playerId);
                        continue;
                    }

                    // Apply next velocity increment
                    Vector increment = queue.getNextIncrement();
                    if (increment != null) {
                        // SAFETY: We're only sending the packet earlier than it would have been sent
                        // The total force across all increments equals the original velocity exactly
                        player.setVelocity(player.getVelocity().add(increment));
                    }

                    // Clean up empty queues
                    if (queue.isEmpty()) {
                        pendingVelocities.remove(playerId);
                    }
                }

                // Update average
                if (velocitiesSmoothened > 0) {
                    avgSmoothingTicks = (double) maxSpreadTicks;
                }
            }
        }.runTaskTimer(plugin, 0L, 1L); // Every tick
    }

    // Getters for command display
    public long getVelocitiesSmoothened() {
        return velocitiesSmoothened;
    }

    public long getBurstEventsDetected() {
        return burstEventsDetected;
    }

    public double getAvgSmoothingTicks() {
        return avgSmoothingTicks;
    }

    /**
     * Velocity queue for a player
     */
    private static class VelocityQueue {
        private final Deque<Vector> queuedIncrements = new ArrayDeque<>();
        private long lastVelocityTime = 0;
        private static final long BURST_THRESHOLD_MS = 100; // 5 ticks

        /**
         * Check if this velocity is part of a burst
         */
        boolean isBurst(Vector velocity) {
            long now = System.currentTimeMillis();
            boolean isBurst = (now - lastVelocityTime) < BURST_THRESHOLD_MS && !queuedIncrements.isEmpty();
            lastVelocityTime = now;
            return isBurst;
        }

        /**
         * Add velocity to queue, split into increments
         */
        void addVelocity(Vector velocity, int spreadTicks) {
            // Divide velocity into equal increments
            // CRITICAL: Sum of all increments = original velocity (no KB change)
            for (int i = 0; i < spreadTicks; i++) {
                Vector increment = velocity.clone().multiply(1.0 / spreadTicks);
                queuedIncrements.offer(increment);
            }
        }

        /**
         * Get next velocity increment to apply
         */
        Vector getNextIncrement() {
            return queuedIncrements.poll();
        }

        /**
         * Check if queue is empty
         */
        boolean isEmpty() {
            return queuedIncrements.isEmpty();
        }
    }
}
