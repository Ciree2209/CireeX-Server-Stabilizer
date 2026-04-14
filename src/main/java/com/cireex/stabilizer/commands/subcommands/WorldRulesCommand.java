package com.cireex.stabilizer.commands.subcommands;

import com.cireex.stabilizer.StabilizerPlugin;
import com.cireex.stabilizer.services.advanced.WorldShardOptimizer;
import com.cireex.stabilizer.util.MessageUtil;
import org.bukkit.command.CommandSender;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

// /stabilizer worldrules
public class WorldRulesCommand {

    private final StabilizerPlugin plugin;

    public WorldRulesCommand(StabilizerPlugin plugin) {
        this.plugin = plugin;
    }

    public boolean execute(CommandSender sender, String[] args) {
        WorldShardOptimizer worldOptimizer = plugin.getWorldShardOptimizer();

        if (worldOptimizer == null) {
            sender.sendMessage(MessageUtil.error("World shard optimizer is not enabled"));
            return true;
        }

        sender.sendMessage(MessageUtil.success("═══ World-Specific Rules ═══"));
        sender.sendMessage("");

        Map<String, WorldShardOptimizer.WorldOptimizationProfile> profiles = worldOptimizer.getWorldProfiles();

        if (profiles.isEmpty()) {
            sender.sendMessage(MessageUtil.info("No world profiles configured yet"));
            return true;
        }

        for (WorldShardOptimizer.WorldOptimizationProfile profile : profiles.values()) {
            String worldName = profile.getWorldName();

            double capMultiplier = worldOptimizer.getEntityCapMultiplier(worldName);
            double cleanupMultiplier = worldOptimizer.getCleanupMultiplier(worldName);

            sender.sendMessage(
                    MessageUtil.colorize(String.format("%s%s%s:", MessageUtil.PRIMARY, worldName, MessageUtil.RESET)));
            sender.sendMessage(MessageUtil.colorize(String.format("  Type: %s", profile.getWorldType())));
            sender.sendMessage(
                    MessageUtil.colorize(String.format("  Optimization Level: %s", profile.getOptimizationLevel())));
            sender.sendMessage(MessageUtil.colorize(String.format("  Entity Cap Multiplier: %s%.1fx%s",
                    MessageUtil.PRIMARY, capMultiplier, MessageUtil.RESET)));
            sender.sendMessage(MessageUtil.colorize(String.format("  Cleanup Multiplier: %s%.1fx%s",
                    MessageUtil.PRIMARY, cleanupMultiplier, MessageUtil.RESET)));
            sender.sendMessage("");
        }

        sender.sendMessage(MessageUtil.info("Multipliers: 1.0x = normal, >1.0x = more lenient, <1.0x = stricter"));

        return true;
    }

    public List<String> tabComplete(CommandSender sender, String[] args) {
        return new ArrayList<>();
    }
}
