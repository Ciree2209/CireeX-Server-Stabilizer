package com.cireex.stabilizer.services.advanced;

import com.cireex.stabilizer.StabilizerPlugin;
import com.cireex.stabilizer.core.StabilizerService;
import org.bukkit.Bukkit;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerMoveEvent;

import java.util.concurrent.ConcurrentHashMap;

/**
 * manages client-side visual optimizations to reduce render lag
 */
public class ClientSmoothingController implements StabilizerService, Listener {

    private final StabilizerPlugin plugin;

    private final ConcurrentHashMap<String, PlayerDistanceTracker> playerTrackers = new ConcurrentHashMap<>();

    private boolean enabled;
    private boolean entityDistanceCulling;
    private boolean cosmeticThrottling;
    private int maxEntityDistance;
    private int cullCheckInterval;

    public ClientSmoothingController(StabilizerPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public void enable() {
        enabled = plugin.getConfig().getBoolean("smoothing.enabled", true);

        if (!enabled) {
            plugin.getLogger().info("Client smoothing disabled in config");
            return;
        }

        entityDistanceCulling = plugin.getConfig().getBoolean("smoothing.entity-distance-culling", true);
        cosmeticThrottling = plugin.getConfig().getBoolean("smoothing.cosmetic-throttling", true);
        maxEntityDistance = plugin.getConfig().getInt("smoothing.max-entity-distance", 64);
        cullCheckInterval = plugin.getConfig().getInt("smoothing.cull-check-interval", 100);

        plugin.getLogger().info("Starting client smoothing controller...");
        plugin.getLogger().info("  Distance culling: " + entityDistanceCulling);
        plugin.getLogger().info("  Cosmetic throttling: " + cosmeticThrottling);

        Bukkit.getPluginManager().registerEvents(this, plugin);

        Bukkit.getScheduler().runTaskTimer(plugin, this::updatePlayerDistances,
                cullCheckInterval, cullCheckInterval);
    }

    @Override
    public void disable() {
        playerTrackers.clear();
    }

    @Override
    public void reload() {
        entityDistanceCulling = plugin.getConfig().getBoolean("smoothing.entity-distance-culling", true);
        cosmeticThrottling = plugin.getConfig().getBoolean("smoothing.cosmetic-throttling", true);
        maxEntityDistance = plugin.getConfig().getInt("smoothing.max-entity-distance", 64);
        cullCheckInterval = plugin.getConfig().getInt("smoothing.cull-check-interval", 100);
    }

    private void updatePlayerDistances() {
        if (!enabled || !entityDistanceCulling) {
            return;
        }

        for (Player player : Bukkit.getOnlinePlayers()) {
            PlayerDistanceTracker tracker = playerTrackers.computeIfAbsent(
                    player.getName(), k -> new PlayerDistanceTracker(player.getName()));

            tracker.updateLocation(player.getLocation().getX(),
                    player.getLocation().getZ());
        }
    }

    public boolean shouldShowEntity(Player player, Entity entity) {
        if (!enabled || !entityDistanceCulling) {
            return true;
        }

        if (entity instanceof Projectile) {
            return true;
        }

        if (entity instanceof Player) {
            return true;
        }

        if (com.cireex.stabilizer.util.SafetyValidator.isInCombat(entity)) {
            return true;
        }

        double distance = player.getLocation().distance(entity.getLocation());

        if (distance <= maxEntityDistance) {
            return true;
        }

        return isCriticalEntity(entity);
    }

    private boolean isCriticalEntity(Entity entity) {
        switch (entity.getType()) {
            case ZOMBIE:
            case SKELETON:
            case CREEPER:
            case SPIDER:
            case ENDERMAN:
            case WITCH:
            case BLAZE:
            case GHAST:
                return true;

            case DROPPED_ITEM:
                return true;

            case ARMOR_STAND:
                return false;

            case EXPERIENCE_ORB:
                return false;

            default:
                return true;
        }
    }

    public boolean shouldThrottleCosmetics(Player player) {
        if (!enabled || !cosmeticThrottling) {
            return false;
        }

        double currentTPS = plugin.getPerformanceMonitor().getCurrentTPS();

        if (currentTPS >= 19.8) {
            return false;
        } else if (currentTPS >= 19.5) {
            return true;
        } else {
            return true;
        }
    }

    public double getParticleMultiplier() {
        if (!enabled || !cosmeticThrottling) {
            return 1.0;
        }

        double currentTPS = plugin.getPerformanceMonitor().getCurrentTPS();

        if (currentTPS >= 19.8) {
            return 1.0;
        } else if (currentTPS >= 19.5) {
            return 0.5;
        } else if (currentTPS >= 19.0) {
            return 0.25;
        } else {
            return 0.1;
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerMove(PlayerMoveEvent event) {
        if (!enabled || !entityDistanceCulling) {
            return;
        }

        if (event.getFrom().distanceSquared(event.getTo()) < 1.0) {
            return;
        }

        PlayerDistanceTracker tracker = playerTrackers.computeIfAbsent(
                event.getPlayer().getName(),
                k -> new PlayerDistanceTracker(event.getPlayer().getName()));

        tracker.updateLocation(event.getTo().getX(), event.getTo().getZ());
    }

    public String getSettingsSummary() {
        return String.format("Distance Culling: %s, Cosmetic Throttling: %s, Max Distance: %d blocks",
                entityDistanceCulling ? "ON" : "OFF",
                cosmeticThrottling ? "ON" : "OFF",
                maxEntityDistance);
    }

    private static class PlayerDistanceTracker {
        private final String playerName;
        private double lastX;
        private double lastZ;
        private long lastUpdate;

        public PlayerDistanceTracker(String playerName) {
            this.playerName = playerName;
            this.lastUpdate = System.currentTimeMillis();
        }

        public void updateLocation(double x, double z) {
            this.lastX = x;
            this.lastZ = z;
            this.lastUpdate = System.currentTimeMillis();
        }

        public double getDistanceTo(double x, double z) {
            double dx = lastX - x;
            double dz = lastZ - z;
            return Math.sqrt(dx * dx + dz * dz);
        }
    }
}
