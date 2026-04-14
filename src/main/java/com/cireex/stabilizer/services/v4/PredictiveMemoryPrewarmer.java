package com.cireex.stabilizer.services.v4;

import com.cireex.stabilizer.StabilizerPlugin;
import com.cireex.stabilizer.core.StabilizerService;
import org.bukkit.scheduler.BukkitRunnable;

import java.lang.reflect.Constructor;
import java.util.*;
import java.util.concurrent.*;

/**
 * pre-allocates memory and warms threads before peak hours to prevent spikes
 */
public class PredictiveMemoryPrewarmer implements StabilizerService {

    private final StabilizerPlugin plugin;

    private boolean enabled;
    private int prewarmDurationMinutes;
    private boolean autoDetectPeakHours;
    private List<Integer> manualPeakHours;

    private ExecutorService warmThreadPool;
    private int warmPoolSize;

    private final List<byte[]> preallocatedBuffers;
    private final List<Object> preallocatedObjects;

    private final Map<Integer, Integer> hourlyPlayerCounts; // hour -> avg players
    private final Set<Integer> detectedPeakHours;

    private long lastPrewarmTime;
    private int prewarmCycles;
    private boolean isPrewarmed;

    public PredictiveMemoryPrewarmer(StabilizerPlugin plugin) {
        this.plugin = plugin;
        this.preallocatedBuffers = new CopyOnWriteArrayList<>();
        this.preallocatedObjects = new CopyOnWriteArrayList<>();
        this.hourlyPlayerCounts = new ConcurrentHashMap<>();
        this.detectedPeakHours = ConcurrentHashMap.newKeySet();
    }

    @Override
    public void enable() {
        loadConfig();

        if (!enabled) {
            return;
        }

        if (autoDetectPeakHours) {
            startPeakHourDetector();
        } else {
            detectedPeakHours.addAll(manualPeakHours);
        }

        startPrewarmScheduler();
        warmThreadPool();

        plugin.getLogger().info("[MemoryPrewarmer] Enabled - peak hours: " + detectedPeakHours);
    }

    @Override
    public void disable() {
        if (warmThreadPool != null && !warmThreadPool.isShutdown()) {
            warmThreadPool.shutdown();
            try {
                warmThreadPool.awaitTermination(5, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }

        preallocatedBuffers.clear();
        preallocatedObjects.clear();

        plugin.getLogger().info("[MemoryPrewarmer] Disabled - completed " + prewarmCycles + " prewarm cycles");
    }

    @Override
    public void reload() {
        loadConfig();
    }

    private void loadConfig() {
        enabled = plugin.getConfig().getBoolean("memoryPrewarm.enabled", true);
        prewarmDurationMinutes = plugin.getConfig().getInt("memoryPrewarm.prewarm-duration-minutes", 5);
        autoDetectPeakHours = plugin.getConfig().getBoolean("memoryPrewarm.auto-detect-peak-hours", true);
        manualPeakHours = plugin.getConfig().getIntegerList("memoryPrewarm.manual-peak-hours");
        warmPoolSize = plugin.getConfig().getInt("memoryPrewarm.warm-pool-size", 10);
    }

    private void startPeakHourDetector() {
        new BukkitRunnable() {
            @Override
            public void run() {
                if (!enabled) {
                    return;
                }

                int currentHour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
                int playerCount = plugin.getServer().getOnlinePlayers().size();

                Integer existing = hourlyPlayerCounts.get(currentHour);
                if (existing == null) {
                    hourlyPlayerCounts.put(currentHour, playerCount);
                } else {
                    int newAvg = (existing + playerCount) / 2;
                    hourlyPlayerCounts.put(currentHour, newAvg);
                }

                if (hourlyPlayerCounts.size() >= 12) {
                    int maxPlayers = hourlyPlayerCounts.values().stream()
                            .max(Integer::compareTo)
                            .orElse(0);

                    int peakThreshold = (int) (maxPlayers * 0.75);

                    detectedPeakHours.clear();
                    for (Map.Entry<Integer, Integer> entry : hourlyPlayerCounts.entrySet()) {
                        if (entry.getValue() >= peakThreshold) {
                            detectedPeakHours.add(entry.getKey());
                        }
                    }
                }
            }
        }.runTaskTimer(plugin, 0L, 1200L);
    }

    private void startPrewarmScheduler() {
        new BukkitRunnable() {
            @Override
            public void run() {
                if (!enabled) {
                    return;
                }

                int currentHour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
                int nextHour = (currentHour + 1) % 24;

                if (detectedPeakHours.contains(nextHour) && !isPrewarmed) {
                    plugin.getLogger()
                            .info("[MemoryPrewarmer] Peak hour approaching (" + nextHour + ":00), starting prewarm...");
                    performPrewarm();
                } else if (!detectedPeakHours.contains(currentHour) && isPrewarmed) {
                    isPrewarmed = false;
                }
            }
        }.runTaskTimer(plugin, 0L, 1200L);
    }

    public void performPrewarm() {
        long startTime = System.currentTimeMillis();

        preallocateMemory();
        warmThreadPool();
        preloadHotClasses();
        suggestGC();

        lastPrewarmTime = System.currentTimeMillis();
        prewarmCycles++;
        isPrewarmed = true;

        long duration = System.currentTimeMillis() - startTime;
        plugin.getLogger().info("[MemoryPrewarmer] Prewarm complete in " + duration + "ms");
    }

    private void preallocateMemory() {
        preallocatedBuffers.clear();

        for (int i = 0; i < 100; i++) {
            preallocatedBuffers.add(new byte[1024]);
        }

        for (int i = 0; i < 50; i++) {
            preallocatedBuffers.add(new byte[4096]);
        }

        for (int i = 0; i < 20; i++) {
            preallocatedBuffers.add(new byte[16384]);
        }

        preallocatedObjects.clear();
        for (int i = 0; i < 100; i++) {
            preallocatedObjects.add(new ArrayList<>());
            preallocatedObjects.add(new HashMap<>());
            preallocatedObjects.add(new HashSet<>());
        }
    }

    private void warmThreadPool() {
        if (warmThreadPool != null && !warmThreadPool.isShutdown()) {
            warmThreadPool.shutdown();
        }

        warmThreadPool = Executors.newFixedThreadPool(warmPoolSize);

        for (int i = 0; i < warmPoolSize * 2; i++) {
            warmThreadPool.submit(() -> {
                long sum = 0;
                for (int j = 0; j < 1000; j++) {
                    sum += j;
                }
                return sum;
            });
        }
    }

    private void preloadHotClasses() {
        try {
            Class.forName("org.bukkit.entity.Player");
            Class.forName("org.bukkit.Location");
            Class.forName("org.bukkit.util.Vector");
            Class.forName("org.bukkit.inventory.ItemStack");
            Class.forName("org.bukkit.Material");

            Class.forName("java.util.ArrayList");
            Class.forName("java.util.HashMap");
            Class.forName("java.util.HashSet");
            Class.forName("java.util.concurrent.ConcurrentHashMap");

            Constructor<?> arrayListConstructor = ArrayList.class.getConstructor();
            arrayListConstructor.newInstance();

        } catch (Exception e) {
        }
    }

    private void suggestGC() {
        System.gc();
    }

    public void triggerManualPrewarm() {
        plugin.getServer().getScheduler().runTaskAsynchronously(plugin, this::performPrewarm);
    }

    public boolean isPrewarmed() {
        return isPrewarmed;
    }

    public Set<Integer> getDetectedPeakHours() {
        return new HashSet<>(detectedPeakHours);
    }

    public int getPrewarmCycles() {
        return prewarmCycles;
    }

    public long getLastPrewarmTime() {
        return lastPrewarmTime;
    }

    public int getPreallocatedBufferCount() {
        return preallocatedBuffers.size();
    }

    public int getPreallocatedObjectCount() {
        return preallocatedObjects.size();
    }

    public long getTimeSinceLastPrewarm() {
        return System.currentTimeMillis() - lastPrewarmTime;
    }
}
