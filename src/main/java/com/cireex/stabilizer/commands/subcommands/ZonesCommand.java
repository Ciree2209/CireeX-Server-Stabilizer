package com.cireex.stabilizer.commands.subcommands;

import com.cireex.stabilizer.StabilizerPlugin;
import com.cireex.stabilizer.services.advanced.ArenaZoneManager;
import com.cireex.stabilizer.util.MessageUtil;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.command.CommandSender;

import java.util.ArrayList;
import java.util.List;

// /stabilizer zones
public class ZonesCommand {

    private final StabilizerPlugin plugin;

    public ZonesCommand(StabilizerPlugin plugin) {
        this.plugin = plugin;
    }

    public boolean execute(CommandSender sender, String[] args) {
        ArenaZoneManager zoneManager = plugin.getArenaZoneManager();

        if (zoneManager == null) {
            sender.sendMessage(MessageUtil.error("Arena zone manager is not enabled"));
            return true;
        }

        sender.sendMessage(MessageUtil.success("═══ Zone Classifications ═══"));
        sender.sendMessage("");

        for (World world : Bukkit.getWorlds()) {
            String worldName = world.getName();
            ArenaZoneManager.WorldType worldType = zoneManager.getWorldType(worldName);
            ArenaZoneManager.OptimizationLevel optLevel = zoneManager.getOptimizationLevel(worldName);

            String typeColor = getTypeColor(worldType);
            String optColor = getOptColor(optLevel);

            sender.sendMessage(String.format("%s%s%s:", MessageUtil.PRIMARY, worldName, MessageUtil.RESET));
            sender.sendMessage(String.format("  Type: %s%s%s", typeColor, worldType, MessageUtil.RESET));
            sender.sendMessage(String.format("  Optimization: %s%s%s", optColor, optLevel, MessageUtil.RESET));
            sender.sendMessage("");
        }

        // Show active arena count
        int activeArenas = 0;
        for (World world : Bukkit.getWorlds()) {
            if (zoneManager.getOptimizationLevel(world.getName()) == ArenaZoneManager.OptimizationLevel.NONE) {
                activeArenas++;
            }
        }

        sender.sendMessage(MessageUtil.info("Active Arenas: " + activeArenas));

        return true;
    }

    private String getTypeColor(ArenaZoneManager.WorldType type) {
        switch (type) {
            case ARENA:
                return "§c";
            case LOBBY:
                return "§a";
            case RESOURCE:
                return "§e";
            default:
                return "§7";
        }
    }

    private String getOptColor(ArenaZoneManager.OptimizationLevel level) {
        switch (level) {
            case NONE:
                return "§c";
            case LIGHT:
                return "§e";
            case NORMAL:
                return "§a";
            case AGGRESSIVE:
                return "§2";
            default:
                return "§7";
        }
    }

    public List<String> tabComplete(CommandSender sender, String[] args) {
        return new ArrayList<>();
    }
}
