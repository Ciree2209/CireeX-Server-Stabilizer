package com.cireex.stabilizer.services;

import com.cireex.stabilizer.StabilizerPlugin;
import com.cireex.stabilizer.core.StabilizerService;

import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryPoolMXBean;
import java.lang.management.MemoryUsage;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * monitors gc pauses and memory pools
 */
public class GCMonitor implements StabilizerService {

    private final StabilizerPlugin plugin;
    private final Map<String, Long> lastGCCount = new HashMap<>();
    private final Map<String, Long> lastGCTime = new HashMap<>();

    private long totalGCPauses = 0;
    private long longestGCPause = 0;
    private long totalGCTime = 0;

    public GCMonitor(StabilizerPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public void enable() {
        plugin.getLogger().info("Starting GC monitoring...");

        updateGCStats();
    }

    @Override
    public void disable() {
    }

    @Override
    public void reload() {
    }

    public void updateGCStats() {
        List<GarbageCollectorMXBean> gcBeans = ManagementFactory.getGarbageCollectorMXBeans();

        for (GarbageCollectorMXBean gcBean : gcBeans) {
            String name = gcBean.getName();
            long count = gcBean.getCollectionCount();
            long time = gcBean.getCollectionTime();

            if (lastGCCount.containsKey(name)) {
                long countDiff = count - lastGCCount.get(name);
                long timeDiff = time - lastGCTime.get(name);

                if (countDiff > 0) {
                    totalGCPauses += countDiff;
                    totalGCTime += timeDiff;

                    long avgPause = timeDiff / countDiff;

                    if (avgPause > longestGCPause) {
                        longestGCPause = avgPause;
                    }

                    int warningThreshold = plugin.getConfigManager().getGCPauseWarningMs();
                    if (avgPause > warningThreshold) {
                        plugin.getLogger().warning(String.format(
                                "Long GC pause detected: %dms (%s)", avgPause, name));
                    }
                }
            }

            lastGCCount.put(name, count);
            lastGCTime.put(name, time);
        }
    }

    public Map<String, MemoryUsage> getMemoryPoolUsage() {
        Map<String, MemoryUsage> usage = new HashMap<>();
        List<MemoryPoolMXBean> pools = ManagementFactory.getMemoryPoolMXBeans();

        for (MemoryPoolMXBean pool : pools) {
            usage.put(pool.getName(), pool.getUsage());
        }

        return usage;
    }

    public boolean isMemoryCritical() {
        int memoryPercent = plugin.getPerformanceMonitor().getMemoryPercent();
        return memoryPercent >= plugin.getConfigManager().getMemoryCriticalPercent();
    }

    public boolean isMemoryWarning() {
        int memoryPercent = plugin.getPerformanceMonitor().getMemoryPercent();
        return memoryPercent >= plugin.getConfigManager().getMemoryWarningPercent();
    }


    public long getTotalGCPauses() {
        return totalGCPauses;
    }

    public long getLongestGCPause() {
        return longestGCPause;
    }

    public long getTotalGCTime() {
        return totalGCTime;
    }

    public long getAverageGCPause() {
        if (totalGCPauses == 0)
            return 0;
        return totalGCTime / totalGCPauses;
    }
}
