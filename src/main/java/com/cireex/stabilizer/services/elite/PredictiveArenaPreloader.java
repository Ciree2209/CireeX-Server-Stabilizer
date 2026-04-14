package com.cireex.stabilizer.services.elite;

import com.cireex.stabilizer.StabilizerPlugin;
import com.cireex.stabilizer.core.StabilizerService;
import com.cireex.stabilizer.services.advanced.ArenaZoneManager;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/**
 * preloads arena resources based on chat messages or teleports to avoid match-start lag
 */
public class PredictiveArenaPreloader implements StabilizerService, Listener {

    private final StabilizerPlugin plugin;

    private boolean enabled;
    private int preloadRadius;
    private long warmupDelay;
    private double minTpsThreshold;
    private List<Pattern> countdownPatterns;

    private final Map<String, MatchCountdown> activeCountdowns;
    private final Set<Chunk> preloadedChunks;
    private final Map<World, MemoryPool> preallocatedPools;

    private final Set<String> knownArenaWorlds;

    private long totalPreloads;
    private long successfulPreloads;
    private long abortedPreloads;

    public PredictiveArenaPreloader(StabilizerPlugin plugin) {
        this.plugin = plugin;
        this.activeCountdowns = new ConcurrentHashMap<>();
        this.preloadedChunks = ConcurrentHashMap.newKeySet();
        this.preallocatedPools = new ConcurrentHashMap<>();
        this.knownArenaWorlds = ConcurrentHashMap.newKeySet();
    }

    @Override
    public void enable() {
        loadConfig();

        if (!enabled) {
            return;
        }

        plugin.getServer().getPluginManager().registerEvents(this, plugin);

        detectArenaWorlds();
        startCleanupTask();

        plugin.getLogger().info("[PredictiveArenaPreloader] Enabled with " + preloadRadius + " chunk radius");
    }

    @Override
    public void disable() {
        activeCountdowns.clear();
        unloadPreloadedChunks();
        preallocatedPools.clear();
        enabled = false;

        plugin.getLogger().info("[PredictiveArenaPreloader] Disabled - " + successfulPreloads +
                "/" + totalPreloads + " successful preloads");
    }

    @Override
    public void reload() {
        disable();
        enable();
    }

    private void loadConfig() {
        enabled = plugin.getConfig().getBoolean("preloader.enabled", true);
        preloadRadius = plugin.getConfig().getInt("preloader.preload-radius", 5);
        warmupDelay = plugin.getConfig().getLong("preloader.warmup-delay", 100);
        minTpsThreshold = plugin.getConfig().getDouble("preloader.min-tps-threshold", 19.5);

        countdownPatterns = new ArrayList<>();
        List<String> patterns = plugin.getConfig().getStringList("preloader.countdown-patterns");
        if (patterns.isEmpty()) {
            patterns = Arrays.asList("Match starting in", "Game begins in", "Arena opening in");
        }

        for (String pattern : patterns) {
            countdownPatterns.add(Pattern.compile(".*" + Pattern.quote(pattern) + ".*", Pattern.CASE_INSENSITIVE));
        }
    }

    private void detectArenaWorlds() {
        ArenaZoneManager arenaManager = plugin.getArenaZoneManager();
        if (arenaManager != null) {
            for (World world : plugin.getServer().getWorlds()) {
                if (arenaManager.getWorldType(world.getName()).name().equals("ARENA")) {
                    knownArenaWorlds.add(world.getName());
                }
            }
            plugin.getLogger().info("[Preloader] Detected " + knownArenaWorlds.size() + " arena worlds");
        }
    }

    @EventHandler
    public void onChat(AsyncPlayerChatEvent event) {
        if (!enabled) {
            return;
        }

        String message = event.getMessage();

        for (Pattern pattern : countdownPatterns) {
            if (pattern.matcher(message).matches()) {
                int seconds = extractCountdownTime(message);

                schedulePreload(event.getPlayer().getWorld(), event.getPlayer().getLocation(), seconds);
                break;
            }
        }
    }

    @EventHandler
    public void onTeleport(PlayerTeleportEvent event) {
        if (!enabled) {
            return;
        }

        World toWorld = event.getTo().getWorld();

        if (knownArenaWorlds.contains(toWorld.getName())) {
            schedulePreload(toWorld, event.getTo(), 5);
        }
    }

    private int extractCountdownTime(String message) {
        String[] words = message.split("\\s+");
        for (String word : words) {
            try {
                int time = Integer.parseInt(word);
                if (time > 0 && time <= 300) {
                    return time;
                }
            } catch (NumberFormatException ignored) {
            }
        }
        return 10;
    }

    private void schedulePreload(World world, Location center, int countdownSeconds) {
        double tps = plugin.getPerformanceMonitor().getCurrentTPS();
        if (tps < minTpsThreshold) {
            plugin.getLogger().info("[Preloader] Skipping preload - TPS too low: " + String.format("%.2f", tps));
            return;
        }

        if (plugin.getFailSafeMonitor() != null &&
                plugin.getFailSafeMonitor().isFailSafeTriggered()) {
            return;
        }

        String key = world.getName() + ":" + center.getBlockX() + "," + center.getBlockZ();

        if (activeCountdowns.containsKey(key)) {
            return;
        }

        MatchCountdown countdown = new MatchCountdown(world, center, countdownSeconds);
        activeCountdowns.put(key, countdown);

        long preloadTicks = Math.max(0, (countdownSeconds * 20L) - warmupDelay);

        totalPreloads++;

        new BukkitRunnable() {
            @Override
            public void run() {
                executePreload(key, countdown);
            }
        }.runTaskLater(plugin, preloadTicks);
    }

    private void executePreload(String key, MatchCountdown countdown) {
        double tps = plugin.getPerformanceMonitor().getCurrentTPS();
        if (tps < minTpsThreshold) {
            plugin.getLogger().info("[Preloader] Aborting preload - TPS dropped: " + String.format("%.2f", tps));
            activeCountdowns.remove(key);
            abortedPreloads++;
            return;
        }

        plugin.getLogger().info("[Preloader] Starting preload for " + countdown.world.getName() +
                " at " + countdown.center.getBlockX() + "," + countdown.center.getBlockZ());

        List<Chunk> chunks = preloadChunks(countdown.world, countdown.center);
        preloadedChunks.addAll(chunks);

        preallocateMemory(countdown.world);

        successfulPreloads++;

        new BukkitRunnable() {
            @Override
            public void run() {
                cleanupPreload(key, chunks);
            }
        }.runTaskLater(plugin, countdown.countdownSeconds * 20L + 6000L);
    }

    private List<Chunk> preloadChunks(World world, Location center) {
        List<Chunk> chunks = new ArrayList<>();
        int centerChunkX = center.getBlockX() >> 4;
        int centerChunkZ = center.getBlockZ() >> 4;

        for (int dx = -preloadRadius; dx <= preloadRadius; dx++) {
            for (int dz = -preloadRadius; dz <= preloadRadius; dz++) {
                int chunkX = centerChunkX + dx;
                int chunkZ = centerChunkZ + dz;

                Chunk chunk = world.getChunkAt(chunkX, chunkZ);
                if (!chunk.isLoaded()) {
                    chunk.load(true);
                    chunks.add(chunk);
                }
            }
        }

        plugin.getLogger().info("[Preloader] Preloaded " + chunks.size() + " chunks");
        return chunks;
    }

    private void preallocateMemory(World world) {
        MemoryPool pool = preallocatedPools.computeIfAbsent(world, w -> new MemoryPool());
        pool.allocate();
    }

    private void cleanupPreload(String key, List<Chunk> chunks) {
        activeCountdowns.remove(key);

        for (Chunk chunk : chunks) {
            if (isChunkSafeToUnload(chunk)) {
                chunk.unload(true);
                preloadedChunks.remove(chunk);
            }
        }
    }

    private boolean isChunkSafeToUnload(Chunk chunk) {
        for (Player player : chunk.getWorld().getPlayers()) {
            Chunk playerChunk = player.getLocation().getChunk();
            if (Math.abs(playerChunk.getX() - chunk.getX()) <= 2 &&
                    Math.abs(playerChunk.getZ() - chunk.getZ()) <= 2) {
                return false;
            }
        }
        return true;
    }

    private void unloadPreloadedChunks() {
        for (Chunk chunk : preloadedChunks) {
            if (isChunkSafeToUnload(chunk)) {
                chunk.unload(true);
            }
        }
        preloadedChunks.clear();
    }

    private void startCleanupTask() {
        new BukkitRunnable() {
            @Override
            public void run() {
                if (!enabled) {
                    return;
                }

                long currentTime = System.currentTimeMillis();
                activeCountdowns.entrySet().removeIf(entry -> currentTime - entry.getValue().createdAt > 600000);
            }
        }.runTaskTimer(plugin, 0L, 1200L);
    }

    public int getActivePreloads() {
        return activeCountdowns.size();
    }

    public int getPreloadedChunkCount() {
        return preloadedChunks.size();
    }

    public long getSuccessfulPreloads() {
        return successfulPreloads;
    }

    public long getAbortedPreloads() {
        return abortedPreloads;
    }

    public Map<String, MatchCountdown> getActiveCountdowns() {
        return new HashMap<>(activeCountdowns);
    }

    public static class MatchCountdown {
        public final World world;
        public final Location center;
        public final int countdownSeconds;
        public final long createdAt;

        public MatchCountdown(World world, Location center, int countdownSeconds) {
            this.world = world;
            this.center = center;
            this.countdownSeconds = countdownSeconds;
            this.createdAt = System.currentTimeMillis();
        }
    }

    private static class MemoryPool {
        private List<Object> pool;

        public void allocate() {
            pool = new ArrayList<>(1000);
            for (int i = 0; i < 1000; i++) {
                pool.add(new HashMap<String, Object>());
            }
        }

        public void release() {
            if (pool != null) {
                pool.clear();
                pool = null;
            }
        }
    }
}
