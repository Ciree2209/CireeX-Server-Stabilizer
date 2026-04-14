package com.cireex.stabilizer.services.v4;

import com.cireex.stabilizer.StabilizerPlugin;
import com.cireex.stabilizer.core.StabilizerService;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.util.Vector;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * reuses common objects to lower GC pressure
 */
public class GlobalObjectPool implements StabilizerService {

    private final StabilizerPlugin plugin;

    private boolean enabled;
    private int maxPoolSize;
    private boolean autoExpand;

    private final ConcurrentLinkedQueue<EntityWrapper> entityWrapperPool;
    private final ConcurrentLinkedQueue<TaskWrapper> taskWrapperPool;
    private final ConcurrentLinkedQueue<byte[]> smallBufferPool;
    private final ConcurrentLinkedQueue<byte[]> mediumBufferPool;
    private final ConcurrentLinkedQueue<byte[]> largeBufferPool;
    private final ConcurrentLinkedQueue<Vector> vectorPool;
    private final ConcurrentLinkedQueue<Location> locationPool;
    private final ConcurrentLinkedQueue<List<Object>> listPool;
    private final ConcurrentLinkedQueue<Map<Object, Object>> mapPool;

    private final Map<String, PoolStats> stats;
    private long totalReuses;
    private long totalAllocations;
    private long estimatedGcReductionMB;

    public GlobalObjectPool(StabilizerPlugin plugin) {
        this.plugin = plugin;
        this.entityWrapperPool = new ConcurrentLinkedQueue<>();
        this.taskWrapperPool = new ConcurrentLinkedQueue<>();
        this.smallBufferPool = new ConcurrentLinkedQueue<>();
        this.mediumBufferPool = new ConcurrentLinkedQueue<>();
        this.largeBufferPool = new ConcurrentLinkedQueue<>();
        this.vectorPool = new ConcurrentLinkedQueue<>();
        this.locationPool = new ConcurrentLinkedQueue<>();
        this.listPool = new ConcurrentLinkedQueue<>();
        this.mapPool = new ConcurrentLinkedQueue<>();
        this.stats = new ConcurrentHashMap<>();
    }

    @Override
    public void enable() {
        loadConfig();

        if (!enabled) {
            return;
        }

        prewarmPools();

        plugin.getLogger().info("[GlobalObjectPool] Enabled - " + getTotalPooledObjects() + " objects pre-warmed");
    }

    @Override
    public void disable() {
        entityWrapperPool.clear();
        taskWrapperPool.clear();
        smallBufferPool.clear();
        mediumBufferPool.clear();
        largeBufferPool.clear();
        vectorPool.clear();
        locationPool.clear();
        listPool.clear();
        mapPool.clear();

        plugin.getLogger().info("[GlobalObjectPool] Disabled - reused " + totalReuses + " objects, " +
                "reduced GC by ~" + estimatedGcReductionMB + "MB");
    }

    @Override
    public void reload() {
        loadConfig();
    }

    private void loadConfig() {
        enabled = plugin.getConfig().getBoolean("objectPooling.enabled", true);
        maxPoolSize = plugin.getConfig().getInt("objectPooling.max-pool-size", 1000);
        autoExpand = plugin.getConfig().getBoolean("objectPooling.auto-expand", true);
    }

    private void prewarmPools() {
        int initialSize = Math.min(100, maxPoolSize / 10);

        for (int i = 0; i < initialSize; i++) {
            entityWrapperPool.offer(new EntityWrapper());
        }

        for (int i = 0; i < initialSize; i++) {
            taskWrapperPool.offer(new TaskWrapper());
        }

        for (int i = 0; i < initialSize / 2; i++) {
            smallBufferPool.offer(new byte[1024]);
            mediumBufferPool.offer(new byte[4096]);
            largeBufferPool.offer(new byte[16384]);
        }

        for (int i = 0; i < initialSize; i++) {
            vectorPool.offer(new Vector());
        }

        // Locations (can't pool easily, World reference changes)

        for (int i = 0; i < initialSize; i++) {
            listPool.offer(new ArrayList<>());
            mapPool.offer(new HashMap<>());
        }
    }


    public EntityWrapper acquireEntityWrapper(Entity entity) {
        EntityWrapper wrapper = entityWrapperPool.poll();
        if (wrapper == null) {
            wrapper = new EntityWrapper();
            recordStats("EntityWrapper", false);
        } else {
            recordStats("EntityWrapper", true);
        }
        wrapper.setEntity(entity);
        return wrapper;
    }

    public void releaseEntityWrapper(EntityWrapper wrapper) {
        wrapper.reset();
        if (entityWrapperPool.size() < maxPoolSize) {
            entityWrapperPool.offer(wrapper);
        }
    }


    public TaskWrapper acquireTaskWrapper(Runnable task) {
        TaskWrapper wrapper = taskWrapperPool.poll();
        if (wrapper == null) {
            wrapper = new TaskWrapper();
            recordStats("TaskWrapper", false);
        } else {
            recordStats("TaskWrapper", true);
        }
        wrapper.setTask(task);
        return wrapper;
    }

    public void releaseTaskWrapper(TaskWrapper wrapper) {
        wrapper.reset();
        if (taskWrapperPool.size() < maxPoolSize) {
            taskWrapperPool.offer(wrapper);
        }
    }


    public byte[] acquireSmallBuffer() {
        byte[] buffer = smallBufferPool.poll();
        if (buffer == null) {
            buffer = new byte[1024];
            recordStats("SmallBuffer", false);
        } else {
            recordStats("SmallBuffer", true);
        }
        return buffer;
    }

    public void releaseSmallBuffer(byte[] buffer) {
        Arrays.fill(buffer, (byte) 0); // Clear for security
        if (smallBufferPool.size() < maxPoolSize) {
            smallBufferPool.offer(buffer);
        }
    }

    public byte[] acquireMediumBuffer() {
        byte[] buffer = mediumBufferPool.poll();
        if (buffer == null) {
            buffer = new byte[4096];
            recordStats("MediumBuffer", false);
        } else {
            recordStats("MediumBuffer", true);
        }
        return buffer;
    }

    public void releaseMediumBuffer(byte[] buffer) {
        Arrays.fill(buffer, (byte) 0);
        if (mediumBufferPool.size() < maxPoolSize) {
            mediumBufferPool.offer(buffer);
        }
    }

    public byte[] acquireLargeBuffer() {
        byte[] buffer = largeBufferPool.poll();
        if (buffer == null) {
            buffer = new byte[16384];
            recordStats("LargeBuffer", false);
        } else {
            recordStats("LargeBuffer", true);
        }
        return buffer;
    }

    public void releaseLargeBuffer(byte[] buffer) {
        Arrays.fill(buffer, (byte) 0);
        if (largeBufferPool.size() < maxPoolSize) {
            largeBufferPool.offer(buffer);
        }
    }


    public Vector acquireVector() {
        Vector vector = vectorPool.poll();
        if (vector == null) {
            vector = new Vector();
            recordStats("Vector", false);
        } else {
            recordStats("Vector", true);
        }
        return vector;
    }

    public void releaseVector(Vector vector) {
        vector.setX(0).setY(0).setZ(0);
        if (vectorPool.size() < maxPoolSize) {
            vectorPool.offer(vector);
        }
    }


    @SuppressWarnings("unchecked")
    public <T> List<T> acquireList() {
        List<Object> list = listPool.poll();
        if (list == null) {
            recordStats("List", false);
            return new ArrayList<>();
        } else {
            recordStats("List", true);
            list.clear();
            return (List<T>) list;
        }
    }

    public void releaseList(List<?> list) {
        list.clear();
        if (listPool.size() < maxPoolSize) {
            listPool.offer((List<Object>) list);
        }
    }

    @SuppressWarnings("unchecked")
    public <K, V> Map<K, V> acquireMap() {
        Map<Object, Object> map = mapPool.poll();
        if (map == null) {
            recordStats("Map", false);
            return new HashMap<>();
        } else {
            recordStats("Map", true);
            map.clear();
            return (Map<K, V>) map;
        }
    }

    public void releaseMap(Map<?, ?> map) {
        map.clear();
        if (mapPool.size() < maxPoolSize) {
            mapPool.offer((Map<Object, Object>) map);
        }
    }


    private void recordStats(String poolName, boolean reused) {
        PoolStats poolStats = stats.computeIfAbsent(poolName, k -> new PoolStats());

        if (reused) {
            poolStats.reuses++;
            totalReuses++;

            estimatedGcReductionMB += getObjectSizeKB(poolName) / 1024;
        } else {
            poolStats.allocations++;
            totalAllocations++;
        }
    }

    private int getObjectSizeKB(String poolName) {
        switch (poolName) {
            case "SmallBuffer":
                return 1;
            case "MediumBuffer":
                return 4;
            case "LargeBuffer":
                return 16;
            case "EntityWrapper":
                return 1;
            case "TaskWrapper":
                return 1;
            case "Vector":
                return 1;
            case "List":
                return 2;
            case "Map":
                return 4;
            default:
                return 1;
        }
    }

    private int getTotalPooledObjects() {
        return entityWrapperPool.size() +
                taskWrapperPool.size() +
                smallBufferPool.size() +
                mediumBufferPool.size() +
                largeBufferPool.size() +
                vectorPool.size() +
                locationPool.size() +
                listPool.size() +
                mapPool.size();
    }

    public Map<String, PoolStats> getStats() {
        return new HashMap<>(stats);
    }

    public long getTotalReuses() {
        return totalReuses;
    }

    public long getTotalAllocations() {
        return totalAllocations;
    }

    public double getReuseRate() {
        long total = totalReuses + totalAllocations;
        return total > 0 ? (totalReuses * 100.0) / total : 0.0;
    }

    public long getEstimatedGcReductionMB() {
        return estimatedGcReductionMB;
    }

    public int getPoolSize(String poolName) {
        switch (poolName) {
            case "EntityWrapper":
                return entityWrapperPool.size();
            case "TaskWrapper":
                return taskWrapperPool.size();
            case "SmallBuffer":
                return smallBufferPool.size();
            case "MediumBuffer":
                return mediumBufferPool.size();
            case "LargeBuffer":
                return largeBufferPool.size();
            case "Vector":
                return vectorPool.size();
            case "List":
                return listPool.size();
            case "Map":
                return mapPool.size();
            default:
                return 0;
        }
    }

    public static class EntityWrapper {
        private Entity entity;
        private long timestamp;

        public void setEntity(Entity entity) {
            this.entity = entity;
            this.timestamp = System.currentTimeMillis();
        }

        public Entity getEntity() {
            return entity;
        }

        public long getTimestamp() {
            return timestamp;
        }

        public void reset() {
            this.entity = null;
            this.timestamp = 0;
        }
    }

    public static class TaskWrapper {
        private Runnable task;

        public void setTask(Runnable task) {
            this.task = task;
        }

        public void execute() {
            if (task != null) {
                task.run();
            }
        }

        public void reset() {
            this.task = null;
        }
    }

    public static class PoolStats {
        public long reuses = 0;
        public long allocations = 0;

        public double getReuseRate() {
            long total = reuses + allocations;
            return total > 0 ? (reuses * 100.0) / total : 0.0;
        }
    }
}
