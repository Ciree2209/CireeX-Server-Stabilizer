package com.cireex.stabilizer.services.advanced;

import com.cireex.stabilizer.StabilizerPlugin;
import com.cireex.stabilizer.core.StabilizerService;
import org.bukkit.Bukkit;

import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;

// spreads cleanup tasks across multiple ticks to avoid lag spikes
public class BatchScheduler implements StabilizerService {

    private final StabilizerPlugin plugin;

    private final ConcurrentLinkedQueue<BatchOperation> operationQueue = new ConcurrentLinkedQueue<>();

    private final AtomicInteger processedThisTick = new AtomicInteger(0);
    private final AtomicInteger totalProcessed = new AtomicInteger(0);
    private final AtomicInteger totalQueued = new AtomicInteger(0);

    private boolean enabled;
    private int maxOperationsPerTick;
    private boolean tpsScaling;

    public BatchScheduler(StabilizerPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public void enable() {
        enabled = plugin.getConfig().getBoolean("batching.enabled", true);

        if (!enabled) {
            plugin.getLogger().info("Batch scheduling disabled in config");
            return;
        }

        maxOperationsPerTick = plugin.getConfig().getInt("batching.max-operations-per-tick", 10);
        tpsScaling = plugin.getConfig().getBoolean("batching.tps-scaling", true);

        plugin.getLogger().info("Starting batch scheduler (max " + maxOperationsPerTick + " ops/tick)...");

        Bukkit.getScheduler().runTaskTimer(plugin, this::processQueue, 1L, 1L);
    }

    @Override
    public void disable() {
        operationQueue.clear();
    }

    @Override
    public void reload() {
        maxOperationsPerTick = plugin.getConfig().getInt("batching.max-operations-per-tick", 10);
        tpsScaling = plugin.getConfig().getBoolean("batching.tps-scaling", true);
    }

    public void queueOperation(Runnable operation, OperationPriority priority) {
        if (!enabled) {
            operation.run();
            return;
        }

        BatchOperation batchOp = new BatchOperation(operation, priority, System.currentTimeMillis());
        operationQueue.offer(batchOp);
        totalQueued.incrementAndGet();
    }

    public void queueOperation(Runnable operation) {
        queueOperation(operation, OperationPriority.NORMAL);
    }

    private void processQueue() {
        if (operationQueue.isEmpty()) {
            processedThisTick.set(0);
            return;
        }

        int maxOps = calculateMaxOperations();

        int processed = 0;
        processedThisTick.set(0);

        while (processed < maxOps && !operationQueue.isEmpty()) {
            BatchOperation op = operationQueue.poll();

            if (op != null) {
                try {
                    op.operation.run();
                    processed++;
                    processedThisTick.incrementAndGet();
                    totalProcessed.incrementAndGet();
                } catch (Exception e) {
                    plugin.getLogger().warning("Batched operation failed: " + e.getMessage());
                }
            }
        }

        if (plugin.getConfigManager().isDebugEnabled() && processed > 0) {
            plugin.getLogger().info("Batch: Processed " + processed + " ops, " +
                    operationQueue.size() + " remaining");
        }
    }

    private int calculateMaxOperations() {
        if (!tpsScaling) {
            return maxOperationsPerTick;
        }

        double currentTPS = plugin.getPerformanceMonitor().getCurrentTPS();

        if (currentTPS >= 19.8) {
            return maxOperationsPerTick;
        } else if (currentTPS >= 19.5) {
            return maxOperationsPerTick * 3 / 4;
        } else if (currentTPS >= 19.0) {
            return maxOperationsPerTick / 2;
        } else {
            return maxOperationsPerTick / 4;
        }
    }

    public int getQueueSize() {
        return operationQueue.size();
    }

    public int getTotalProcessed() {
        return totalProcessed.get();
    }

    public int getTotalQueued() {
        return totalQueued.get();
    }

    public int getProcessedThisTick() {
        return processedThisTick.get();
    }

    public void clearQueue() {
        operationQueue.clear();
        plugin.getLogger().warning("Batch queue cleared");
    }

    /**
     * Batch operation wrapper
     */
    private static class BatchOperation implements Comparable<BatchOperation> {
        private final Runnable operation;
        private final OperationPriority priority;
        private final long queuedAt;

        public BatchOperation(Runnable operation, OperationPriority priority, long queuedAt) {
            this.operation = operation;
            this.priority = priority;
            this.queuedAt = queuedAt;
        }

        @Override
        public int compareTo(BatchOperation other) {
            int priorityCompare = Integer.compare(other.priority.level, this.priority.level);
            if (priorityCompare != 0) {
                return priorityCompare;
            }
            return Long.compare(this.queuedAt, other.queuedAt);
        }
    }

    public enum OperationPriority {
        CRITICAL(100),
        HIGH(75),
        NORMAL(50),
        LOW(25);

        private final int level;

        OperationPriority(int level) {
            this.level = level;
        }

        public int getLevel() {
            return level;
        }
    }
}
