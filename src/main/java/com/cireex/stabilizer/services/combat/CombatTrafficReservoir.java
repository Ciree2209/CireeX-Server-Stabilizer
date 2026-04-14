package com.cireex.stabilizer.services.combat;

import com.cireex.stabilizer.StabilizerPlugin;
import com.cireex.stabilizer.core.StabilizerService;

/**
 * Combat Traffic Reservoir
 * Reserves CPU and bandwidth budget specifically for combat packets
 * Ensures hits always process on time even under extreme load
 * 
 * Integrates with existing PluginBudgetManager and tick virtualization
 */
public class CombatTrafficReservoir implements StabilizerService {

    private final StabilizerPlugin plugin;

    // Configuration
    private boolean enabled;
    private double combatReservePercent; // % of total budget reserved for combat

    // Reserved resources
    private double reservedCpuBudgetMs;
    private double reservedBandwidthKbps;

    // Usage tracking
    private double cpuUsedMs;
    private double bandwidthUsedKbps;
    private long combatPacketsProcessed;

    public CombatTrafficReservoir(StabilizerPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public void enable() {
        loadConfig();

        if (!enabled) {
            return;
        }

        // Calculate reserved budgets
        calculateReservedBudgets();

        plugin.getLogger().info("[CombatTrafficReservoir] Enabled - reserved " +
                String.format("%.1f", combatReservePercent) + "% for combat");
    }

    @Override
    public void disable() {
        plugin.getLogger().info("[CombatTrafficReservoir] Disabled - processed " +
                combatPacketsProcessed + " combat packets, CPU: " +
                String.format("%.2f", cpuUsedMs) + "ms, BW: " +
                String.format("%.2f", bandwidthUsedKbps) + " Kbps");
    }

    @Override
    public void reload() {
        loadConfig();
        calculateReservedBudgets();
    }

    private void loadConfig() {
        enabled = plugin.getConfig().getBoolean("combatSmoothing.enabled", true);
        combatReservePercent = plugin.getConfig().getDouble("combatSmoothing.combatPacketReservePercent", 25.0);

        // Clamp to 10-40%
        combatReservePercent = Math.min(40.0, Math.max(10.0, combatReservePercent));
    }

    /**
     * Calculate reserved budgets based on total available resources
     */
    private void calculateReservedBudgets() {
        // Reserve portion of tick time for combat
        // 1 tick = 50ms, reserve percentage of that
        double tickTimeMs = 50.0;
        reservedCpuBudgetMs = (tickTimeMs * combatReservePercent) / 100.0;

        // Reserve bandwidth (estimated based on typical server)
        // Assume 1000 Kbps per 20 players as baseline
        int playerCount = plugin.getServer().getMaxPlayers();
        double baseBandwidth = (playerCount / 20.0) * 1000.0;
        reservedBandwidthKbps = (baseBandwidth * combatReservePercent) / 100.0;

        plugin.getLogger().info("[CombatTrafficReservoir] Reserved budgets: CPU=" +
                String.format("%.2f", reservedCpuBudgetMs) + "ms/tick, BW=" +
                String.format("%.2f", reservedBandwidthKbps) + " Kbps");
    }

    /**
     * Check if combat packet can use reserved budget
     * 
     * @return true if budget is available
     */
    public boolean canUseCombatBudget(double estimatedCpuMs, double estimatedBandwidthKb) {
        if (!enabled) {
            return true;
        }

        // Check if we're within reserved limits
        boolean cpuAvailable = (cpuUsedMs + estimatedCpuMs) <= reservedCpuBudgetMs;
        boolean bandwidthAvailable = (bandwidthUsedKbps + estimatedBandwidthKb) <= reservedBandwidthKbps;

        return cpuAvailable && bandwidthAvailable;
    }

    /**
     * Reserve budget for combat packet
     */
    public void reserveBudget(double cpuMs, double bandwidthKb) {
        if (!enabled) {
            return;
        }

        cpuUsedMs += cpuMs;
        bandwidthUsedKbps += bandwidthKb;
        combatPacketsProcessed++;
    }

    /**
     * Reset usage counters (called every tick)
     */
    public void resetTickUsage() {
        cpuUsedMs = 0;
        bandwidthUsedKbps = 0;
    }

    /**
     * Get remaining CPU budget for combat this tick
     */
    public double getRemainingCpuBudget() {
        return Math.max(0, reservedCpuBudgetMs - cpuUsedMs);
    }

    /**
     * Get remaining bandwidth budget for combat
     */
    public double getRemainingBandwidthBudget() {
        return Math.max(0, reservedBandwidthKbps - bandwidthUsedKbps);
    }

    // Getters for command display
    public double getReservedCpuBudgetMs() {
        return reservedCpuBudgetMs;
    }

    public double getReservedBandwidthKbps() {
        return reservedBandwidthKbps;
    }

    public double getCpuUsagePercent() {
        return (cpuUsedMs / reservedCpuBudgetMs) * 100.0;
    }

    public double getBandwidthUsagePercent() {
        return (bandwidthUsedKbps / reservedBandwidthKbps) * 100.0;
    }

    public long getCombatPacketsProcessed() {
        return combatPacketsProcessed;
    }
}
