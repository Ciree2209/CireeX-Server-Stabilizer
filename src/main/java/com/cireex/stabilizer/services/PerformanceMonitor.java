package com.cireex.stabilizer.services;

import com.cireex.stabilizer.StabilizerPlugin;
import com.cireex.stabilizer.core.StabilizerService;
import com.cireex.stabilizer.data.PerformanceData;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.scheduler.BukkitTask;

import java.lang.reflect.Field;
import java.util.LinkedList;
import java.util.Queue;

/**
 * tracks tps, mspt, memory etc with rolling averages
 */
public class PerformanceMonitor implements StabilizerService {

    private final StabilizerPlugin plugin;
    private BukkitTask monitorTask;

    private final Queue<Double> tpsHistory = new LinkedList<>();
    private static final int TPS_HISTORY_SIZE = 20;
    private double currentTPS = 20.0;

    private double currentMSPT = 0.0;
    private final Queue<Double> msptHistory = new LinkedList<>();
    private static final int MSPT_HISTORY_SIZE = 20;
    private boolean isPaperServer = false;

    private PerformanceData latestData;

    public PerformanceMonitor(StabilizerPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public void enable() {
        plugin.getLogger().info("Starting performance monitoring...");

        try {
            Class.forName("com.destroystokyo.paper.PaperConfig");
            isPaperServer = true;
            plugin.getLogger().info("Paper server detected - using native MSPT API");
        } catch (ClassNotFoundException e) {
            isPaperServer = false;
            plugin.getLogger().info("Spigot server detected - using TPS-based MSPT calculation");
        }

        int interval = plugin.getConfigManager().getPerformanceCheckInterval();
        monitorTask = Bukkit.getScheduler().runTaskTimer(plugin, this::updateMetrics, 20L, interval);
    }

    @Override
    public void disable() {
        if (monitorTask != null) {
            monitorTask.cancel();
        }
    }

    @Override
    public void reload() {
        disable();
        enable();
    }

    private void updateMetrics() {
        updateTPS();
        updateMSPT();

        long usedMemory = getUsedMemory();
        long maxMemory = getMaxMemory();
        int loadedChunks = getTotalChunks();
        int totalEntities = getTotalEntities();

        latestData = new PerformanceData(
                currentTPS,
                currentMSPT,
                usedMemory,
                maxMemory,
                loadedChunks,
                totalEntities);

        if (plugin.getConfigManager().isDebugEnabled() &&
                plugin.getConfigManager().shouldLogAllActions()) {
            plugin.getLogger().info(latestData.toString());
        }
    }

    private void updateTPS() {
        try {
            Object server = Bukkit.getServer();
            Field tpsField = server.getClass().getDeclaredField("recentTps");
            tpsField.setAccessible(true);
            double[] tpsArray = (double[]) tpsField.get(server);

            if (tpsArray != null && tpsArray.length > 0) {
                currentTPS = Math.min(tpsArray[0], 20.0);

                tpsHistory.add(currentTPS);
                if (tpsHistory.size() > TPS_HISTORY_SIZE) {
                    tpsHistory.poll();
                }
            }
        } catch (Exception e) {
            currentTPS = 20.0;
        }
    }

    private void updateMSPT() {
        double mspt = 0.0;

        if (isPaperServer) {
            try {
                Object server = Bukkit.getServer();
                java.lang.reflect.Method getTickTimeMethod = server.getClass().getMethod("getAverageTickTime");
                mspt = (double) getTickTimeMethod.invoke(server);
            } catch (Exception e) {
                mspt = calculateMSPTFromTPS();
            }
        } else {
            mspt = calculateMSPTFromTPS();
        }

        // clamp 0-1000ms
        if (mspt > 0 && mspt < 1000) {
            currentMSPT = mspt;

            msptHistory.add(currentMSPT);
            if (msptHistory.size() > MSPT_HISTORY_SIZE) {
                msptHistory.poll();
            }
        }
    }

    private double calculateMSPTFromTPS() {
        if (currentTPS <= 0) {
            return 50.0;
        }
        // MSPT = 1000ms / TPS
        // At 20 TPS: 1000/20 = 50ms per tick
        // At 10 TPS: 1000/10 = 100ms per tick
        return 1000.0 / currentTPS;
    }

    private long getUsedMemory() {
        Runtime runtime = Runtime.getRuntime();
        return runtime.totalMemory() - runtime.freeMemory();
    }

    private long getMaxMemory() {
        return Runtime.getRuntime().maxMemory();
    }

    private int getTotalChunks() {
        int total = 0;
        for (World world : Bukkit.getWorlds()) {
            total += world.getLoadedChunks().length;
        }
        return total;
    }

    private int getTotalEntities() {
        int total = 0;
        for (World world : Bukkit.getWorlds()) {
            total += world.getEntities().size();
        }
        return total;
    }

    public int getEntityCount(World world) {
        return world.getEntities().size();
    }

    public int getChunkCount(World world) {
        return world.getLoadedChunks().length;
    }

    public double getCurrentTPS() {
        return currentTPS;
    }

    public double getAverageTPS() {
        if (tpsHistory.isEmpty())
            return 20.0;
        return tpsHistory.stream().mapToDouble(Double::doubleValue).average().orElse(20.0);
    }

    public double getCurrentMSPT() {
        return currentMSPT;
    }

    public double getAverageMSPT() {
        if (msptHistory.isEmpty())
            return 0.0;
        return msptHistory.stream().mapToDouble(Double::doubleValue).average().orElse(0.0);
    }

    public PerformanceData getLatestData() {
        return latestData != null ? latestData : new PerformanceData(20.0, 0.0, 0, 0, 0, 0);
    }

    public long getUsedMemoryMB() {
        return getUsedMemory() / (1024 * 1024);
    }

    public long getMaxMemoryMB() {
        return getMaxMemory() / (1024 * 1024);
    }

    public int getMemoryPercent() {
        long max = getMaxMemory();
        if (max == 0)
            return 0;
        return (int) ((getUsedMemory() * 100) / max);
    }
}
