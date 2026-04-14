package com.cireex.stabilizer.commands.subcommands;

import com.cireex.stabilizer.StabilizerPlugin;
import com.cireex.stabilizer.services.v4.GlobalObjectPool;
import com.cireex.stabilizer.util.MessageUtil;
import org.bukkit.command.CommandSender;

import java.util.*;

// /stabilizer pool
public class PoolCommand {

    private final StabilizerPlugin plugin;

    public PoolCommand(StabilizerPlugin plugin) {
        this.plugin = plugin;
    }

    public void execute(CommandSender sender, String[] args) {
        GlobalObjectPool pool = plugin.getGlobalObjectPool();

        if (pool == null) {
            MessageUtil.sendError(sender, "Global Object Pool is not enabled!");
            return;
        }

        MessageUtil.sendHeader(sender, "Global Object Pool");

        // Overall statistics
        MessageUtil.send(sender, "&b&l» &3Overall Statistics:");
        MessageUtil.send(sender, "  &7Total Reuses: &e" + pool.getTotalReuses());
        MessageUtil.send(sender, "  &7Total Allocations: &e" + pool.getTotalAllocations());
        MessageUtil.send(sender, "  &7Reuse Rate: &a" + String.format("%.1f", pool.getReuseRate()) + "%");
        MessageUtil.send(sender, "  &7GC Reduction: &a~" + pool.getEstimatedGcReductionMB() + " MB");

        MessageUtil.send(sender, "");
        MessageUtil.send(sender, "&b&l» &3Pool Status:");

        // Pool sizes
        String[] poolNames = { "EntityWrapper", "TaskWrapper", "SmallBuffer", "MediumBuffer",
                "LargeBuffer", "Vector", "List", "Map" };

        for (String poolName : poolNames) {
            int size = pool.getPoolSize(poolName);
            GlobalObjectPool.PoolStats stats = pool.getStats().get(poolName);

            if (stats != null) {
                MessageUtil.send(sender, "  &7" + poolName + ": &e" + size + " pooled &7| " +
                        "Reuses: &e" + stats.reuses + " &7| Rate: &a" +
                        String.format("%.1f", stats.getReuseRate()) + "%");
            }
        }

        MessageUtil.sendDivider(sender);
    }

    public List<String> tabComplete(CommandSender sender, String[] args) {
        return new ArrayList<>();
    }
}
