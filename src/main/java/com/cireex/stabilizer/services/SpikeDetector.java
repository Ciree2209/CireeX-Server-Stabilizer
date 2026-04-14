package com.cireex.stabilizer.services;

import com.cireex.stabilizer.StabilizerPlugin;
import com.cireex.stabilizer.core.StabilizerService;
import org.bukkit.Bukkit;
import org.bukkit.scheduler.BukkitTask;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.LinkedList;
import java.util.Queue;

/**
 * detects mspt spikes and generates lag reports
 */
public class SpikeDetector implements StabilizerService {

    private final StabilizerPlugin plugin;
    private BukkitTask detectorTask;

    private final Queue<SpikeEvent> recentSpikes = new LinkedList<>();
    private static final int MAX_SPIKE_HISTORY = 100;

    private int consecutiveSpikeCount = 0;
    private long totalSpikes = 0;

    public SpikeDetector(StabilizerPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public void enable() {
        if (!plugin.getConfigManager().isSpikeProtectionEnabled()) {
            plugin.getLogger().info("Spike protection is disabled in config");
            return;
        }

        plugin.getLogger().info("Starting spike detector...");

        detectorTask = Bukkit.getScheduler().runTaskTimer(plugin, this::checkForSpikes,
                20L, 20L);
    }

    @Override
    public void disable() {
        if (detectorTask != null) {
            detectorTask.cancel();
        }
        recentSpikes.clear();
    }

    @Override
    public void reload() {
        disable();
        enable();
    }

    private void checkForSpikes() {
        double currentMSPT = plugin.getPerformanceMonitor().getCurrentMSPT();
        int spikeThreshold = plugin.getConfigManager().getSpikeMSPT();

        if (currentMSPT > spikeThreshold) {
            handleSpike(currentMSPT);
        } else {
            consecutiveSpikeCount = 0;
        }
    }

    private void handleSpike(double mspt) {
        consecutiveSpikeCount++;
        totalSpikes++;

        double tps = plugin.getPerformanceMonitor().getCurrentTPS();
        SpikeEvent event = new SpikeEvent(mspt, tps);
        recentSpikes.add(event);

        if (recentSpikes.size() > MAX_SPIKE_HISTORY) {
            recentSpikes.poll();
        }

        if (plugin.getConfigManager().shouldLogSpikes()) {
            plugin.getLogger().warning(String.format(
                    "Lag spike detected: %.2fms (TPS: %.2f) [Consecutive: %d]",
                    mspt, tps, consecutiveSpikeCount));
        }

        int requiredConsecutive = plugin.getConfigManager().getConsecutiveSpikes();
        if (consecutiveSpikeCount >= requiredConsecutive) {
            handleCriticalSpike(event);
        }
    }

    private void handleCriticalSpike(SpikeEvent event) {
        plugin.getLogger().severe(String.format(
                "CRITICAL: %d consecutive lag spikes detected! MSPT: %.2fms, TPS: %.2f",
                consecutiveSpikeCount, event.getMspt(), event.getTps()));

        if (plugin.getConfigManager().shouldGenerateReport()) {
            generateSpikeReport(event);
        }

        if (plugin.getConfigManager().shouldAutoThrottle()) {
            plugin.getLogger().warning("Auto-throttle triggered due to consecutive spikes");
        }

        plugin.getLagProfiler().recordLagEvent(
                "Spike Detector",
                (long) event.getMspt(),
                event.getTps());
    }

    private void generateSpikeReport(SpikeEvent triggerEvent) {
        try {
            File reportsDir = new File(plugin.getConfigManager().getReportsDirectory());
            if (!reportsDir.exists()) {
                reportsDir.mkdirs();
            }

            SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd_HH-mm-ss");
            String fileName = "spike-report-" + dateFormat.format(new Date()) + ".txt";
            File reportFile = new File(reportsDir, fileName);

            FileWriter writer = new FileWriter(reportFile);

            writer.write("========================================\n");
            writer.write("CireeX Server Stabilizer - Spike Report\n");
            writer.write("========================================\n");
            writer.write("Generated: " + new Date() + "\n");
            writer.write("Trigger: " + consecutiveSpikeCount + " consecutive spikes\n\n");

            writer.write("Performance Snapshot:\n");
            writer.write(
                    "  Current TPS: " + String.format("%.2f", plugin.getPerformanceMonitor().getCurrentTPS()) + "\n");
            writer.write("  Current MSPT: " + String.format("%.2f", plugin.getPerformanceMonitor().getCurrentMSPT())
                    + "ms\n");
            writer.write(
                    "  Average TPS: " + String.format("%.2f", plugin.getPerformanceMonitor().getAverageTPS()) + "\n");
            writer.write("  Average MSPT: " + String.format("%.2f", plugin.getPerformanceMonitor().getAverageMSPT())
                    + "ms\n");
            writer.write("  Memory: " + plugin.getPerformanceMonitor().getMemoryPercent() + "%\n");
            writer.write(
                    "  Total Entities: " + plugin.getPerformanceMonitor().getLatestData().getTotalEntities() + "\n");
            writer.write(
                    "  Loaded Chunks: " + plugin.getPerformanceMonitor().getLatestData().getLoadedChunks() + "\n\n");

            writer.write("Recent Spikes (last " + recentSpikes.size() + "):\n");
            for (SpikeEvent spike : recentSpikes) {
                writer.write(String.format("  %.2fms (TPS: %.2f) at %s\n",
                        spike.getMspt(), spike.getTps(), new Date(spike.getTimestamp())));
            }
            writer.write("\n");

            writer.write("Top Lag Sources:\n");
            for (LagProfiler.TaskTiming timing : plugin.getLagProfiler().getTopLagSources(10)) {
                writer.write(String.format("  %s: %dms total, %dms avg, %d executions\n",
                        timing.getSource(), timing.getTotalTime(), timing.getAverageTime(),
                        timing.getExecutionCount()));
            }

            writer.write("\n========================================\n");
            writer.close();

            plugin.getLogger().info("Spike report generated: " + fileName);

        } catch (IOException e) {
            plugin.getLogger().severe("Failed to generate spike report: " + e.getMessage());
        }
    }

    public void generateManualReport() {
        SpikeEvent fakeEvent = new SpikeEvent(
                plugin.getPerformanceMonitor().getCurrentMSPT(),
                plugin.getPerformanceMonitor().getCurrentTPS());
        generateSpikeReport(fakeEvent);
    }


    public int getConsecutiveSpikeCount() {
        return consecutiveSpikeCount;
    }

    public long getTotalSpikes() {
        return totalSpikes;
    }

    public Queue<SpikeEvent> getRecentSpikes() {
        return new LinkedList<>(recentSpikes);
    }

    public static class SpikeEvent {
        private final double mspt;
        private final double tps;
        private final long timestamp;

        public SpikeEvent(double mspt, double tps) {
            this.mspt = mspt;
            this.tps = tps;
            this.timestamp = System.currentTimeMillis();
        }

        public double getMspt() {
            return mspt;
        }

        public double getTps() {
            return tps;
        }

        public long getTimestamp() {
            return timestamp;
        }
    }
}
