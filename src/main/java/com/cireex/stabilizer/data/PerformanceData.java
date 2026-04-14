package com.cireex.stabilizer.data;

/**
 * Performance metrics data holder
 * Thread-safe immutable snapshot of current performance
 */
public class PerformanceData {

    private final double tps;
    private final double mspt;
    private final long usedMemory;
    private final long maxMemory;
    private final int loadedChunks;
    private final int totalEntities;
    private final long timestamp;

    public PerformanceData(double tps, double mspt, long usedMemory, long maxMemory,
            int loadedChunks, int totalEntities) {
        this.tps = tps;
        this.mspt = mspt;
        this.usedMemory = usedMemory;
        this.maxMemory = maxMemory;
        this.loadedChunks = loadedChunks;
        this.totalEntities = totalEntities;
        this.timestamp = System.currentTimeMillis();
    }

    public double getTps() {
        return tps;
    }

    public double getMspt() {
        return mspt;
    }

    public long getUsedMemory() {
        return usedMemory;
    }

    public long getMaxMemory() {
        return maxMemory;
    }

    public long getFreeMemory() {
        return maxMemory - usedMemory;
    }

    public int getMemoryPercent() {
        if (maxMemory == 0)
            return 0;
        return (int) ((usedMemory * 100) / maxMemory);
    }

    public int getLoadedChunks() {
        return loadedChunks;
    }

    public int getTotalEntities() {
        return totalEntities;
    }

    public long getTimestamp() {
        return timestamp;
    }

    /**
     * Check if performance is healthy
     */
    public boolean isHealthy() {
        return tps >= 19.8 && mspt <= 45 && getMemoryPercent() < 85;
    }

    /**
     * Get performance severity level
     * 0 = healthy, 1 = warning, 2 = critical
     */
    public int getSeverity() {
        if (tps >= 19.8 && mspt <= 45) {
            return 0; // Healthy
        } else if (tps >= 19.0 && mspt <= 50) {
            return 1; // Warning
        } else {
            return 2; // Critical
        }
    }

    @Override
    public String toString() {
        return String.format("TPS: %.2f | MSPT: %.2fms | Memory: %d%% | Chunks: %d | Entities: %d",
                tps, mspt, getMemoryPercent(), loadedChunks, totalEntities);
    }
}
