package com.cireex.stabilizer.services.elite;

import com.cireex.stabilizer.StabilizerPlugin;
import com.cireex.stabilizer.core.StabilizerService;
import com.cireex.stabilizer.util.SafetyValidator;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * client-side smoothing that doesn't affect gameplay logic
 */
public class PerceiveSmoothnessLayer implements StabilizerService, Listener {

    private final StabilizerPlugin plugin;

    private boolean enabled;
    private int chunkSendRate;
    private Map<String, Integer> cosmeticThrottleLevels;
    private int combatRange;
    private int normalRange;
    private int distantRange;

    private final Map<UUID, PlayerSmoothingTracker> playerTrackers;

    private final Map<UUID, ChunkSendScheduler> chunkSchedulers;

    private final Map<String, Integer> effectCounts;

    private long totalChunksSent;
    private long totalEffectsThrottled;
    private long totalPacketsPaced;

    public PerceiveSmoothnessLayer(StabilizerPlugin plugin) {
        this.plugin = plugin;
        this.playerTrackers = new ConcurrentHashMap<>();
        this.chunkSchedulers = new ConcurrentHashMap<>();
        this.effectCounts = new ConcurrentHashMap<>();
    }

    @Override
    public void enable() {
        if (enabled) {
            return;
        }

        loadConfig();
        startChunkSendProcessor();
        startEffectThrottler();

        plugin.getServer().getPluginManager().registerEvents(this, plugin);

        for (Player player : plugin.getServer().getOnlinePlayers()) {
            initializePlayer(player);
        }

        enabled = true;
        plugin.getLogger().info("[Smoothness] Client smoothing layer enabled with event listeners");
    }

    @Override
    public void disable() {
        playerTrackers.clear();
        chunkSchedulers.clear();
        effectCounts.clear();

        plugin.getLogger().info("[PerceiveSmoothnessLayer] Disabled - paced " + totalPacketsPaced +
                " packets, throttled " + totalEffectsThrottled + " effects");
    }

    @Override
    public void reload() {
        disable();
        enable();
    }

    private void loadConfig() {
        enabled = plugin.getConfig().getBoolean("perceived.enabled", true);
        chunkSendRate = plugin.getConfig().getInt("perceived.chunk-send-rate", 2);

        cosmeticThrottleLevels = new HashMap<>();
        cosmeticThrottleLevels.put("ambient-particles",
                plugin.getConfig().getInt("perceived.cosmetic-throttle-levels.ambient-particles", 50));
        cosmeticThrottleLevels.put("ambient-sounds",
                plugin.getConfig().getInt("perceived.cosmetic-throttle-levels.ambient-sounds", 75));
        cosmeticThrottleLevels.put("distant-mobs",
                plugin.getConfig().getInt("perceived.cosmetic-throttle-levels.distant-mobs", 80));

        combatRange = plugin.getConfig().getInt("perceived.prioritization.combat-range", 32);
        normalRange = plugin.getConfig().getInt("perceived.prioritization.normal-range", 64);
        distantRange = plugin.getConfig().getInt("perceived.prioritization.distant-range", 128);
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        if (!enabled) {
            return;
        }
        initializePlayer(event.getPlayer());
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        UUID uuid = event.getPlayer().getUniqueId();
        playerTrackers.remove(uuid);
        chunkSchedulers.remove(uuid);
    }

    private void initializePlayer(Player player) {
        UUID uuid = player.getUniqueId();
        playerTrackers.put(uuid, new PlayerSmoothingTracker(player));
        chunkSchedulers.put(uuid, new ChunkSendScheduler(player, chunkSendRate));
    }

    private void startChunkSendProcessor() {
        new BukkitRunnable() {
            @Override
            public void run() {
                if (!enabled) {
                    return;
                }

                if (plugin.getFailSafeMonitor() != null &&
                        plugin.getFailSafeMonitor().isFailSafeTriggered()) {
                    return;
                }

                // Process chunk sends for each player
                for (ChunkSendScheduler scheduler : chunkSchedulers.values()) {
                    int sent = scheduler.processQueue();
                    totalChunksSent += sent;
                }
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    private void startEffectThrottler() {
        new BukkitRunnable() {
            @Override
            public void run() {
                if (!enabled) {
                    return;
                }

                // Process effect throttling
                for (Player player : plugin.getServer().getOnlinePlayers()) {
                    throttleNearbyEffects(player);
                }

                // Reset effect counts
                effectCounts.clear();
            }
        }.runTaskTimer(plugin, 0L, 20L);
    }

    private void throttleNearbyEffects(Player player) {
        Location playerLoc = player.getLocation();
        int throttlePercent = cosmeticThrottleLevels.getOrDefault("ambient-particles", 50);

        for (Entity entity : player.getNearbyEntities(distantRange, distantRange, distantRange)) {
            double distance = entity.getLocation().distance(playerLoc);

            // safety: don't touch combat/important stuff
            if (isCombatEntity(entity) || entity instanceof Item || entity instanceof Projectile) {
                continue;
            }

            if (distance < combatRange) {
                continue;
            } else if (distance < normalRange) {
                throttleEntityEffects(entity, 100 - (throttlePercent / 2));
            } else {
                throttleEntityEffects(entity, 100 - throttlePercent);
            }
        }
    }

    private boolean isCombatEntity(Entity entity) {
        if (entity instanceof Player || entity instanceof Monster || SafetyValidator.isInCombat(entity)) {
            return true;
        }

        return false;
    }

    private void throttleEntityEffects(Entity entity, int keepPercent) {
        // simple simulated throttling for now

        String type = entity.getType().name();
        int currentCount = effectCounts.getOrDefault(type, 0);

        if (currentCount > 100 * (keepPercent / 100.0)) {
            totalEffectsThrottled++;
        } else {
            effectCounts.put(type, currentCount + 1);
        }
    }

    public EntityPriority getEntityPriority(Player viewer, Entity entity) {
        double distance = viewer.getLocation().distance(entity.getLocation());

        if (isCombatEntity(entity) || entity instanceof Item) {
            return EntityPriority.CRITICAL;
        }

        if (distance < combatRange) {
            return EntityPriority.HIGH;
        } else if (distance < normalRange) {
            return EntityPriority.NORMAL;
        } else if (distance < distantRange) {
            return EntityPriority.LOW;
        } else {
            return EntityPriority.MINIMAL;
        }
    }

    public Map<UUID, PlayerSmoothingTracker> getPlayerTrackers() {
        return new HashMap<>(playerTrackers);
    }

    public long getTotalChunksSent() {
        return totalChunksSent;
    }

    public long getTotalEffectsThrottled() {
        return totalEffectsThrottled;
    }

    public long getTotalPacketsPaced() {
        return totalPacketsPaced;
    }

    public static class PlayerSmoothingTracker {
        public final Player player;
        public long packetsThisSecond;
        public long chunksThisSecond;
        public long effectsThisSecond;
        private long lastReset;

        public PlayerSmoothingTracker(Player player) {
            this.player = player;
            this.lastReset = System.currentTimeMillis();
        }

        public void tick() {
            long now = System.currentTimeMillis();
            if (now - lastReset > 1000) {
                packetsThisSecond = 0;
                chunksThisSecond = 0;
                effectsThisSecond = 0;
                lastReset = now;
            }
        }
    }

    public static class ChunkSendScheduler {
        private final Player player;
        private final int maxPerTick;
        private final Queue<Chunk> pendingChunks;

        public ChunkSendScheduler(Player player, int maxPerTick) {
            this.player = player;
            this.maxPerTick = maxPerTick;
            this.pendingChunks = new ConcurrentLinkedQueue<>();
        }

        public void queueChunk(Chunk chunk) {
            pendingChunks.offer(chunk);
        }

        public int processQueue() {
            int sent = 0;

            while (sent < maxPerTick && !pendingChunks.isEmpty()) {
                Chunk chunk = pendingChunks.poll();
                if (chunk != null && player.isOnline()) {
                    // Chunk sending would happen via packet manipulation
                    // This is a placeholder
                    sent++;
                }
            }

            return sent;
        }

        public int getQueueSize() {
            return pendingChunks.size();
        }
    }

    public enum EntityPriority {
        CRITICAL,
        HIGH,
        NORMAL,
        LOW,
        MINIMAL
    }
}
