package com.cireex.stabilizer.commands.subcommands;

import com.cireex.stabilizer.StabilizerPlugin;
import com.cireex.stabilizer.services.v4.AdaptiveTickVirtualizer;
import com.cireex.stabilizer.util.MessageUtil;
import org.bukkit.command.CommandSender;

import java.util.*;

// /stabilizer tickvirtual
public class TickVirtualCommand {

    private final StabilizerPlugin plugin;

    public TickVirtualCommand(StabilizerPlugin plugin) {
        this.plugin = plugin;
    }

    public void execute(CommandSender sender, String[] args) {
        AdaptiveTickVirtualizer virtualizer = plugin.getAdaptiveTickVirtualizer();

        if (virtualizer == null) {
            MessageUtil.sendError(sender, "Adaptive Tick Virtualizer is not enabled!");
            return;
        }

        MessageUtil.sendHeader(sender, "Adaptive Tick Virtualization");

        MessageUtil.send(sender, "&b&l» &3Statistics:");
        MessageUtil.send(sender, "  &7Total Ticks Saved: &e" + virtualizer.getTotalTicksSaved());
        MessageUtil.send(sender, "  &7Total Ticks Executed: &e" + virtualizer.getTotalTicksExecuted());
        MessageUtil.send(sender, "  &7CPU Savings: &a" + String.format("%.1f", virtualizer.getAvgCpuSavings()) + "%");

        MessageUtil.send(sender, "");
        MessageUtil.send(sender, "&b&l» &3Virtualized Systems:");

        Map<String, AdaptiveTickVirtualizer.VirtualizedSystem> systems = virtualizer.getSystems();
        for (AdaptiveTickVirtualizer.VirtualizedSystem system : systems.values()) {
            String priority = system.priority.name();
            String color = getColorForPriority(system.priority);

            MessageUtil.send(sender, "  &7" + system.systemId + " " + color + "[" + priority + "]");
            MessageUtil.send(sender, "    &7Normal: &e" + system.normalInterval + "t &7→ Relaxed: &e" +
                    system.relaxedInterval + "t &7| Current: &b" + system.currentInterval + "t");
        }

        MessageUtil.sendDivider(sender);
    }

    private String getColorForPriority(AdaptiveTickVirtualizer.SystemPriority priority) {
        switch (priority) {
            case CRITICAL:
                return "&c";
            case MEDIUM:
                return "&e";
            case LOW:
                return "&a";
            default:
                return "&7";
        }
    }

    public List<String> tabComplete(CommandSender sender, String[] args) {
        return new ArrayList<>();
    }
}
