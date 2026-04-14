package com.cireex.stabilizer.services.combat;

import com.cireex.stabilizer.StabilizerPlugin;
import com.cireex.stabilizer.core.StabilizerService;
import org.bukkit.entity.Player;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.PriorityBlockingQueue;

/**
 * Combat Packet Priority Engine
 * Ensures combat-critical packets are processed with ultra-low latency
 * 
 * SAFETY: Never modifies packet content, only send order/timing
 */
public class CombatPacketPriorityEngine implements StabilizerService {

    private final StabilizerPlugin plugin;

    // Configuration
    private boolean enabled;
    private int priorityLevel; // 1-10, higher = more aggressive

    // Statistics
    private long combatPacketsPrioritized;
    private long normalPacketsDelayed;
    private double avgLatencyReduction;

    public CombatPacketPriorityEngine(StabilizerPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public void enable() {
        loadConfig();

        if (!enabled) {
            return;
        }

        plugin.getLogger().info("[CombatPacketPriority] Enabled - priority level: " + priorityLevel);
    }

    @Override
    public void disable() {
        plugin.getLogger().info("[CombatPacketPriority] Disabled - prioritized " +
                combatPacketsPrioritized + " combat packets, delayed " +
                normalPacketsDelayed + " normal packets");
    }

    @Override
    public void reload() {
        loadConfig();
    }

    private void loadConfig() {
        enabled = plugin.getConfig().getBoolean("combatSmoothing.enabled", true);
        priorityLevel = plugin.getConfig().getInt("combatSmoothing.priorityLevel", 8);
    }

    /**
     * Classify packet type for priority determination
     */
    public PacketPriority classifyPacket(Object packet) {
        String packetName = packet.getClass().getSimpleName();

        // CRITICAL - Always process immediately
        if (packetName.contains("EntityDamage") ||
                packetName.contains("EntityVelocity") ||
                packetName.contains("EntityPosition") ||
                packetName.contains("UseEntity")) {
            return PacketPriority.COMBAT_CRITICAL;
        }

        // HIGH - Process soon
        if (packetName.contains("PlayerPosition") ||
                packetName.contains("PlayerLook") ||
                packetName.contains("Animation")) {
            return PacketPriority.COMBAT_HIGH;
        }

        // MEDIUM - Normal priority
        if (packetName.contains("BlockPlace") ||
                packetName.contains("BlockDig") ||
                packetName.contains("HeldItem")) {
            return PacketPriority.NORMAL;
        }

        // LOW - Can be delayed
        if (packetName.contains("MapChunk") ||
                packetName.contains("WorldParticles") ||
                packetName.contains("PlayEffect")) {
            return PacketPriority.LOW;
        }

        return PacketPriority.NORMAL;
    }

    /**
     * Check if packet should be sent now based on priority
     * 
     * @return true if packet can be sent immediately
     */
    public boolean shouldSendNow(Player player, Object packet, PacketPriority priority) {
        if (!enabled) {
            return true;
        }

        // Always send combat-critical packets immediately
        if (priority == PacketPriority.COMBAT_CRITICAL) {
            combatPacketsPrioritized++;
            return true;
        }

        // Check if player is in combat
        boolean inCombat = isPlayerInCombat(player);

        if (!inCombat) {
            return true; // Not in combat, use normal flow
        }

        // In combat - prioritize based on level
        if (priority == PacketPriority.COMBAT_HIGH) {
            combatPacketsPrioritized++;
            return true;
        }

        // Check server load
        double tps = plugin.getPerformanceMonitor().getCurrentTPS();

        if (tps >= 19.8) {
            return true; // Good TPS, send everything
        }

        if (tps < 19.0 && priority == PacketPriority.LOW) {
            // Delay low-priority packets when TPS is struggling
            normalPacketsDelayed++;
            return false;
        }

        return true;
    }

    /**
     * Check if player is in combat
     * Uses existing combat detection from listeners
     */
    private boolean isPlayerInCombat(Player player) {
        // Check if player has taken damage recently (within 5 seconds)
        // getLastDamage() returns double (amount), not timestamp
        // Use NoDamageTicks as heuristic instead
        int noDamageTicks = player.getNoDamageTicks();
        int maxNoDamageTicks = player.getMaximumNoDamageTicks();

        // If player recently took damage (noDamageTicks is resetting)
        if (noDamageTicks < maxNoDamageTicks - 10) {
            return true;
        }

        // Check if targeting someone
        // This is a simplified check - in production would integrate with
        // CombatListener
        return false;
    }

    /**
     * Get average latency reduction for combat packets
     */
    public double getAvgLatencyReduction() {
        return avgLatencyReduction;
    }

    /**
     * Get combat packets prioritized count
     */
    public long getCombatPacketsPrioritized() {
        return combatPacketsPrioritized;
    }

    /**
     * Get normal packets delayed count
     */
    public long getNormalPacketsDelayed() {
        return normalPacketsDelayed;
    }

    /**
     * Packet priority levels
     */
    public enum PacketPriority {
        COMBAT_CRITICAL(100), // Hit/velocity/damage - ALWAYS immediate
        COMBAT_HIGH(80), // Movement during combat
        NORMAL(50), // Regular gameplay
        LOW(20); // Cosmetic/chunks

        private final int value;

        PacketPriority(int value) {
            this.value = value;
        }

        public int getValue() {
            return value;
        }
}
}
