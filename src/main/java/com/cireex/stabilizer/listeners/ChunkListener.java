package com.cireex.stabilizer.listeners;

import com.cireex.stabilizer.StabilizerPlugin;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.event.world.ChunkUnloadEvent;

/**
 * Chunk event listener
 * Tracks chunk load/unload for optimization
 */
public class ChunkListener implements Listener {

    private final StabilizerPlugin plugin;

    public ChunkListener(StabilizerPlugin plugin) {
        this.plugin = plugin;
    }

    /**
     * Mark chunk as accessed when loaded
     */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onChunkLoad(ChunkLoadEvent event) {
        if (plugin.getConfigManager().isChunkAutoUnloadEnabled()) {
            plugin.getChunkOptimizer().markAccessed(event.getChunk());
        }
    }

    /**
     * Log chunk unload if debug enabled
     */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onChunkUnload(ChunkUnloadEvent event) {
        if (plugin.getConfigManager().isDebugEnabled() &&
                plugin.getConfigManager().shouldLogAllActions()) {
            plugin.getLogger().info("Chunk unloaded: " +
                    event.getChunk().getX() + ", " + event.getChunk().getZ());
        }
    }
}
