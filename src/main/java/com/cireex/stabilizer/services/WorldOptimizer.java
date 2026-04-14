package com.cireex.stabilizer.services;

import com.cireex.stabilizer.StabilizerPlugin;
import com.cireex.stabilizer.core.StabilizerService;
import org.bukkit.Bukkit;
import org.bukkit.World;

// handles world settings like randomTicks based on lag
public class WorldOptimizer implements StabilizerService {

    private final StabilizerPlugin plugin;
    private boolean isOptimized = false;

    public WorldOptimizer(StabilizerPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public void enable() {
        plugin.getLogger().info("World optimizer ready");
    }

    @Override
    public void disable() {
        if (isOptimized) {
            restoreNormalSettings();
        }
    }

    @Override
    public void reload() {
        // Nothing to reload
    }

    public void optimizeWorlds() {
        if (isOptimized) {
            return;
        }

        for (World world : Bukkit.getWorlds()) {
            if (plugin.getConfigManager().isWorldProtected(world.getName())) {
                continue;
            }

            try {
                world.setGameRuleValue("randomTickSpeed",
                        String.valueOf(getThrottledRandomTicks()));
            } catch (Exception e) {
                plugin.getLogger().warning("Could not set random tick speed: " + e.getMessage());
            }
        }

        isOptimized = true;

        if (plugin.getConfigManager().shouldLogAllActions()) {
            plugin.getLogger().info("Applied world optimizations");
        }
    }

    public void restoreNormalSettings() {
        if (!isOptimized) {
            return;
        }

        for (World world : Bukkit.getWorlds()) {
            if (plugin.getConfigManager().isWorldProtected(world.getName())) {
                continue;
            }

            try {
                world.setGameRuleValue("randomTickSpeed",
                        String.valueOf(getNormalRandomTicks()));
            } catch (Exception e) {
                plugin.getLogger().warning("Could not restore random tick speed: " + e.getMessage());
            }
        }

        isOptimized = false;

        if (plugin.getConfigManager().shouldLogAllActions()) {
            plugin.getLogger().info("Restored normal world settings");
        }
    }

    private int getNormalRandomTicks() {
        return 3; // mc default
    }

    private int getThrottledRandomTicks() {
        return 1; // throttled for perf
    }

    public boolean isOptimized() {
        return isOptimized;
    }
}
