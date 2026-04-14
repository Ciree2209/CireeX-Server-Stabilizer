package com.cireex.stabilizer.commands.subcommands;

import com.cireex.stabilizer.StabilizerPlugin;
import com.cireex.stabilizer.services.elite.PerformanceHeatMapEngine;
import com.cireex.stabilizer.util.MessageUtil;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

// /stabilizer heatmap
public class HeatMapCommand {

    private final StabilizerPlugin plugin;

    public HeatMapCommand(StabilizerPlugin plugin) {
        this.plugin = plugin;
    }

    public void execute(CommandSender sender, String[] args) {
        PerformanceHeatMapEngine service = plugin.getPerformanceHeatMapEngine();
        if (service == null) {
            MessageUtil.sendError(sender, "PerformanceHeatMapEngine is not initialized");
            return;
        }

        // Determine which world to show
        String worldName;
        if (args.length > 0) {
            worldName = args[0];
        } else if (sender instanceof Player) {
            worldName = ((Player) sender).getWorld().getName();
        } else {
            // Default to first world
            if (plugin.getServer().getWorlds().isEmpty()) {
                MessageUtil.sendError(sender, "No worlds found");
                return;
            }
            worldName = plugin.getServer().getWorlds().get(0).getName();
        }

        MessageUtil.sendHeader(sender, "Performance Heat Map");

        // Show global statistics
        sender.sendMessage(MessageUtil.colorize(MessageUtil.PRIMARY + "Global Statistics:"));
        sender.sendMessage(MessageUtil.colorize("  §7Active Hotspots: §c" + service.getActiveHotspots()));
        sender.sendMessage(MessageUtil.colorize("  §7Total Updates: §b" + formatNumber(service.getTotalHeatUpdates())));

        sender.sendMessage("");
        sender.sendMessage(MessageUtil.colorize(MessageUtil.PRIMARY + "World Heat Maps:"));

        Map<String, PerformanceHeatMapEngine.WorldHeatMap> heatMaps = service.getWorldHeatMaps();
        if (heatMaps.isEmpty()) {
            sender.sendMessage("  §7No heat maps available");
        } else {
            for (String world : heatMaps.keySet()) {
                String marker = world.equals(worldName) ? "§a> " : "  §7";
                sender.sendMessage(MessageUtil.colorize(marker + world));
            }
        }

        // Show specific world details if available
        PerformanceHeatMapEngine.WorldHeatMap heatMap = heatMaps.get(worldName);
        if (heatMap != null) {
            sender.sendMessage("");
            sender.sendMessage(MessageUtil.colorize(MessageUtil.PRIMARY + "Heat Map for §b" + worldName + "§3:"));
            sender.sendMessage(MessageUtil.colorize("  §7Use this data to identify lag sources"));
            sender.sendMessage(MessageUtil.colorize("  §7HOT zones get aggressive optimization"));
            sender.sendMessage(MessageUtil.colorize("  §7COLD zones get minimal optimization"));
        }

        MessageUtil.sendDivider(sender);
    }

    public List<String> tabComplete(CommandSender sender, String[] args) {
        List<String> completions = new ArrayList<>();

        if (args.length == 1) {
            String partial = args[0].toLowerCase();
            for (World world : plugin.getServer().getWorlds()) {
                if (world.getName().toLowerCase().startsWith(partial)) {
                    completions.add(world.getName());
                }
            }
        }

        return completions;
    }

    private String formatNumber(long number) {
        if (number >= 1000000) {
            return String.format("%.1fM", number / 1000000.0);
        } else if (number >= 1000) {
            return String.format("%.1fK", number / 1000.0);
        }
        return String.valueOf(number);
    }
}
