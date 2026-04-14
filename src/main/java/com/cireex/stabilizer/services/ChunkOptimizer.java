package com.cireex.stabilizer.services;

import com.cireex.stabilizer.StabilizerPlugin;
import com.cireex.stabilizer.core.StabilizerService;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.Map;

/**
 * unloads inactive chunks to save ram
 */
public class ChunkOptimizer implements StabilizerService {

    private final StabilizerPlugin plugin;
    private BukkitTask unloadTask;

    private final Map<ChunkKey, Long> chunkAccessTime = new HashMap<>();

    public ChunkOptimizer(StabilizerPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public void enable() {
        if (!plugin.getConfigManager().isChunkAutoUnloadEnabled()) {
            plugin.getLogger().info("Chunk auto-unload is disabled in config");
            return;
        }

        plugin.getLogger().info("Starting chunk optimization...");

        int interval = plugin.getConfigManager().getChunkCheckInterval();
        unloadTask = Bukkit.getScheduler().runTaskTimer(plugin, this::checkInactiveChunks,
                interval, interval);
    }

    @Override
    public void disable() {
        if (unloadTask != null) {
            unloadTask.cancel();
        }
        chunkAccessTime.clear();
    }

    @Override
    public void reload() {
        disable();
        enable();
    }

    private void checkInactiveChunks() {
        int unloadedCount = 0;
        long currentTime = System.currentTimeMillis();
        int minInactiveMs = plugin.getConfigManager().getMinInactiveTime() * 1000;

        for (World world : Bukkit.getWorlds()) {
            if (plugin.getConfigManager().isWorldProtected(world.getName())) {
                continue;
            }

            for (Chunk chunk : world.getLoadedChunks()) {
                ChunkKey key = new ChunkKey(world, chunk);

                if (hasNearbyPlayers(chunk)) {
                    chunkAccessTime.put(key, currentTime);
                    continue;
                }

                Long lastAccess = chunkAccessTime.get(key);
                if (lastAccess == null) {
                    chunkAccessTime.put(key, currentTime);
                    continue;
                }

                if (currentTime - lastAccess > minInactiveMs) {
                    if (chunk.unload(true, false)) {
                        chunkAccessTime.remove(key);
                        unloadedCount++;
                    }
                }
            }
        }

        if (unloadedCount > 0 && plugin.getConfigManager().shouldLogAllActions()) {
            plugin.getLogger().info("Unloaded " + unloadedCount + " inactive chunks");
        }
    }

    private boolean hasNearbyPlayers(Chunk chunk) {
        int radius = plugin.getConfigManager().getInactiveRadius();
        int chunkRadius = radius / 16; // blocks to chunks

        int chunkX = chunk.getX();
        int chunkZ = chunk.getZ();
        World world = chunk.getWorld();

        for (Player player : world.getPlayers()) {
            Chunk playerChunk = player.getLocation().getChunk();

            int diffX = Math.abs(playerChunk.getX() - chunkX);
            int diffZ = Math.abs(playerChunk.getZ() - chunkZ);

            if (diffX <= chunkRadius && diffZ <= chunkRadius) {
                return true;
            }
        }

        return false;
    }

    public void markAccessed(Chunk chunk) {
        ChunkKey key = new ChunkKey(chunk.getWorld(), chunk);
        chunkAccessTime.put(key, System.currentTimeMillis());
    }

    private static class ChunkKey {
        private final String worldName;
        private final int x;
        private final int z;

        public ChunkKey(World world, Chunk chunk) {
            this.worldName = world.getName();
            this.x = chunk.getX();
            this.z = chunk.getZ();
        }

        @Override
        public boolean equals(Object obj) {
            if (!(obj instanceof ChunkKey))
                return false;
            ChunkKey other = (ChunkKey) obj;
            return worldName.equals(other.worldName) && x == other.x && z == other.z;
        }

        @Override
        public int hashCode() {
            return worldName.hashCode() ^ (x * 31) ^ (z * 17);
        }
    }
}
