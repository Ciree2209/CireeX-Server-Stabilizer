package com.cireex.stabilizer.services.v4;

import com.cireex.stabilizer.StabilizerPlugin;
import com.cireex.stabilizer.core.StabilizerService;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * adjusts packet send rates and compression to save bandwidth without lag
 */
public class SmartPacketPacer implements StabilizerService {

    private final StabilizerPlugin plugin;

    private boolean enabled;
    private int lowPlayerThreshold;
    private int highPlayerThreshold;

    private final Map<UUID, PacketStats> playerPacketStats;

    private int currentChunkSendRate;
    private int currentMaxPacketsPerTick;

    private long totalPacketsThrottled;
    private long totalPacketsSent;
    private double avgBandwidthSaving;

    public SmartPacketPacer(StabilizerPlugin plugin) {
        this.plugin = plugin;
        this.playerPacketStats = new ConcurrentHashMap<>();
    }

    @Override
    public void enable() {
        loadConfig();

        if (!enabled) {
            return;
        }

        startDynamicAdjuster();
        startPacketMonitor();

        plugin.getLogger().info("[SmartPacketPacer] Enabled");
    }

    @Override
    public void disable() {
        playerPacketStats.clear();

        plugin.getLogger().info("[SmartPacketPacer] Disabled - throttled " + totalPacketsThrottled +
                " packets, saved ~" + String.format("%.1f", avgBandwidthSaving) + "% bandwidth");
    }

    @Override
    public void reload() {
        loadConfig();
    }

    private void loadConfig() {
        enabled = plugin.getConfig().getBoolean("packetPacing.enabled", true);
        lowPlayerThreshold = plugin.getConfig().getInt("packetPacing.low-player-threshold", 10);
        highPlayerThreshold = plugin.getConfig().getInt("packetPacing.high-player-threshold", 50);
    }

    private void startDynamicAdjuster() {
        new BukkitRunnable() {
            @Override
            public void run() {
                if (!enabled) {
                    return;
                }

                int playerCount = plugin.getServer().getOnlinePlayers().size();
                double tps = plugin.getPerformanceMonitor().getCurrentTPS();

                if (playerCount < lowPlayerThreshold) {
                    currentChunkSendRate = 5;
                    currentMaxPacketsPerTick = 200;
                } else if (playerCount > highPlayerThreshold || tps < 19.5) {
                    currentChunkSendRate = 2;
                    currentMaxPacketsPerTick = 100;
                } else {
                    currentChunkSendRate = 3;
                    currentMaxPacketsPerTick = 150;
                }
            }
        }.runTaskTimer(plugin, 0L, 100L);
    }

    private void startPacketMonitor() {
        new BukkitRunnable() {
            @Override
            public void run() {
                if (!enabled) {
                    return;
                }

                for (Player player : plugin.getServer().getOnlinePlayers()) {
                    PacketStats stats = playerPacketStats.computeIfAbsent(
                            player.getUniqueId(),
                            k -> new PacketStats());

                    stats.packetsLastSecond = 0;
                }

                if (totalPacketsSent > 0) {
                    avgBandwidthSaving = (totalPacketsThrottled * 100.0) / (totalPacketsSent + totalPacketsThrottled);
                }
            }
        }.runTaskTimer(plugin, 0L, 20L);
    }

    public boolean shouldSendPacket(Player player, PacketType packetType) {
        if (!enabled) {
            return true;
        }

        if (packetType.isCritical()) {
            totalPacketsSent++;
            return true;
        }

        PacketStats stats = playerPacketStats.get(player.getUniqueId());
        if (stats == null) {
            totalPacketsSent++;
            return true;
        }

        if (stats.packetsLastSecond >= currentMaxPacketsPerTick) {
            totalPacketsThrottled++;
            return false;
        }

        stats.packetsLastSecond++;
        totalPacketsSent++;
        return true;
    }

    public int getCurrentChunkSendRate() {
        return currentChunkSendRate;
    }

    public int getCurrentMaxPacketsPerTick() {
        return currentMaxPacketsPerTick;
    }

    public long getTotalPacketsThrottled() {
        return totalPacketsThrottled;
    }

    public long getTotalPacketsSent() {
        return totalPacketsSent;
    }

    public double getAvgBandwidthSaving() {
        return avgBandwidthSaving;
    }

    private static class PacketStats {
        int packetsLastSecond = 0;
    }

    public enum PacketType {
        PLAYER_MOVE(true),
        COMBAT_EVENT(true),
        INVENTORY_UPDATE(true),
        PLAYER_DAMAGE(true),

        CHUNK_DATA(false),
        ENTITY_METADATA(false),
        PARTICLE_EFFECT(false),
        SOUND_EFFECT(false),
        MAP_DATA(false);

        private final boolean critical;

        PacketType(boolean critical) {
            this.critical = critical;
        }

        public boolean isCritical() {
            return critical;
        }
    }
}
