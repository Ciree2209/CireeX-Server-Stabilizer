package com.cireex.stabilizer.services.advanced;

import com.cireex.stabilizer.StabilizerPlugin;
import com.cireex.stabilizer.core.StabilizerService;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * protects active arena zones from optimization interference
 */
public class ArenaZoneManager implements StabilizerService {

    private final StabilizerPlugin plugin;

    private final Map<String, ArenaZone> activeZones = new ConcurrentHashMap<>();

    private final Map<String, WorldType> worldTypes = new ConcurrentHashMap<>();

    private final Map<Location, Long> combatLocations = new ConcurrentHashMap<>();
    private static final long COMBAT_ZONE_DURATION = 60000; // 1 minute

    public ArenaZoneManager(StabilizerPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public void enable() {
        if (!plugin.getConfig().getBoolean("zones.enabled", true)) {
            plugin.getLogger().info("Arena-aware zones disabled in config");
            return;
        }

        plugin.getLogger().info("Starting arena-aware zone management...");

        loadWorldTypes();

        Bukkit.getScheduler().runTaskTimer(plugin, this::detectArenaZones, 100L, 100L);
        Bukkit.getScheduler().runTaskTimer(plugin, this::cleanupExpiredZones, 600L, 600L);
    }

    @Override
    public void disable() {
        activeZones.clear();
        combatLocations.clear();
        worldTypes.clear();
    }

    @Override
    public void reload() {
        worldTypes.clear();
        loadWorldTypes();
    }

    private void loadWorldTypes() {
        if (!plugin.getConfig().contains("zones.world-profiles")) {
            for (World world : Bukkit.getWorlds()) {
                String name = world.getName().toLowerCase();

                if (name.contains("lobby") || name.contains("hub")) {
                    worldTypes.put(world.getName(), WorldType.LOBBY);
                } else if (name.contains("arena") || name.contains("practice") || name.contains("bedwars")) {
                    worldTypes.put(world.getName(), WorldType.ARENA);
                } else if (name.contains("resource") || name.contains("mine")) {
                    worldTypes.put(world.getName(), WorldType.RESOURCE);
                } else {
                    worldTypes.put(world.getName(), WorldType.CUSTOM);
                }
            }
        } else {
            for (String worldName : plugin.getConfig().getConfigurationSection("zones.world-profiles").getKeys(false)) {
                String typeStr = plugin.getConfig().getString("zones.world-profiles." + worldName + ".type", "CUSTOM");
                try {
                    WorldType type = WorldType.valueOf(typeStr.toUpperCase());
                    worldTypes.put(worldName, type);
                } catch (IllegalArgumentException e) {
                    plugin.getLogger().warning("Invalid world type for " + worldName + ": " + typeStr);
                    worldTypes.put(worldName, WorldType.CUSTOM);
                }
            }
        }
    }

    private void detectArenaZones() {
        if (!plugin.getConfig().getBoolean("zones.arena-detection.auto-detect", true)) {
            return;
        }

        int combatRadius = plugin.getConfig().getInt("zones.arena-detection.combat-radius", 50);
        int minPlayers = plugin.getConfig().getInt("zones.arena-detection.min-players", 2);

        activeZones.clear();

        for (World world : Bukkit.getWorlds()) {
            WorldType type = getWorldType(world.getName());

            if (type != WorldType.ARENA) {
                continue;
            }

            List<Player> players = world.getPlayers();
            if (players.size() < minPlayers) {
                continue;
            }

            Map<Location, List<Player>> clusters = findPlayerClusters(players, combatRadius);

            for (Map.Entry<Location, List<Player>> entry : clusters.entrySet()) {
                if (entry.getValue().size() >= minPlayers) {
                    Location center = entry.getKey();
                    String zoneId = world.getName() + "_" + center.getBlockX() + "_" + center.getBlockZ();

                    ArenaZone zone = new ArenaZone(
                            zoneId,
                            center,
                            combatRadius,
                            entry.getValue().size());

                    activeZones.put(zoneId, zone);
                }
            }
        }
    }

    private Map<Location, List<Player>> findPlayerClusters(List<Player> players, int radius) {
        Map<Location, List<Player>> clusters = new HashMap<>();
        Set<Player> processed = new HashSet<>();

        for (Player player : players) {
            if (processed.contains(player)) {
                continue;
            }

            Location center = player.getLocation();
            List<Player> nearbyPlayers = new ArrayList<>();

            for (Player other : players) {
                if (other.getLocation().distance(center) <= radius) {
                    nearbyPlayers.add(other);
                    processed.add(other);
                }
            }

            if (nearbyPlayers.size() >= 2) {
                clusters.put(center, nearbyPlayers);
            }
        }

        return clusters;
    }

    private void cleanupExpiredZones() {
        long now = System.currentTimeMillis();
        combatLocations.entrySet().removeIf(entry -> now - entry.getValue() > COMBAT_ZONE_DURATION);
    }

    public boolean isProtectedZone(Location location) {
        if (location == null) {
            return false;
        }

        WorldType worldType = getWorldType(location.getWorld().getName());

        if (worldType == WorldType.ARENA) {
            for (ArenaZone zone : activeZones.values()) {
                if (zone.contains(location)) {
                    return true;
                }
            }
        }

        for (Location combatLoc : combatLocations.keySet()) {
            if (combatLoc.getWorld().equals(location.getWorld()) &&
                    combatLoc.distance(location) < 20) {
                return true;
            }
        }

        return false;
    }

    public void markCombatLocation(Location location) {
        combatLocations.put(location.clone(), System.currentTimeMillis());
    }

    public WorldType getWorldType(String worldName) {
        return worldTypes.getOrDefault(worldName, WorldType.CUSTOM);
    }

    public OptimizationLevel getOptimizationLevel(String worldName) {
        OptimizationLevel level = OptimizationLevel.NORMAL;
        String configPath = "zones.world-profiles." + worldName + ".optimization-level";
        if (plugin.getConfig().contains(configPath)) {
            String levelStr = plugin.getConfig().getString(configPath, "NORMAL");
            try {
                return OptimizationLevel.valueOf(levelStr.toUpperCase());
            } catch (IllegalArgumentException e) {
                plugin.getLogger().warning("Invalid optimization level: " + levelStr);
            }
        }

        switch (getWorldType(worldName)) {
            case LOBBY:
                return OptimizationLevel.AGGRESSIVE;
            case ARENA:
                return OptimizationLevel.NONE;
            case RESOURCE:
                return OptimizationLevel.AGGRESSIVE;
            default:
                return OptimizationLevel.NORMAL;
        }
    }

    public Collection<ArenaZone> getActiveZones() {
        return new ArrayList<>(activeZones.values());
    }

    public int getActiveZoneCount() {
        return activeZones.size();
    }

    public static class ArenaZone {
        private final String id;
        private final Location center;
        private final int radius;
        private final int playerCount;
        private final long createdAt;

        public ArenaZone(String id, Location center, int radius, int playerCount) {
            this.id = id;
            this.center = center;
            this.radius = radius;
            this.playerCount = playerCount;
            this.createdAt = System.currentTimeMillis();
        }

        public boolean contains(Location location) {
            if (!location.getWorld().equals(center.getWorld())) {
                return false;
            }
            return location.distance(center) <= radius;
        }

        public String getId() {
            return id;
        }

        public Location getCenter() {
            return center;
        }

        public int getRadius() {
            return radius;
        }

        public int getPlayerCount() {
            return playerCount;
        }

        public long getCreatedAt() {
            return createdAt;
        }
    }

    public enum WorldType {
        LOBBY,
        ARENA,
        RESOURCE,
        CUSTOM
    }

    public enum OptimizationLevel {
        NONE,
        LIGHT,
        NORMAL,
        AGGRESSIVE
    }
}
