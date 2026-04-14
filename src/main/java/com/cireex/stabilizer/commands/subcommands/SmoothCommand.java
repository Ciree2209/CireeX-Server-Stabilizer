package com.cireex.stabilizer.commands.subcommands;

import com.cireex.stabilizer.StabilizerPlugin;
import com.cireex.stabilizer.services.elite.PerceiveSmoothnessLayer;
import com.cireex.stabilizer.util.MessageUtil;
import org.bukkit.command.CommandSender;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

// /stabilizer smooth
public class SmoothCommand {

    private final StabilizerPlugin plugin;

    public SmoothCommand(StabilizerPlugin plugin) {
        this.plugin = plugin;
    }

    public void execute(CommandSender sender, String[] args) {
        PerceiveSmoothnessLayer service = plugin.getPerceiveSmoothnessLayer();
        if (service == null) {
            MessageUtil.sendError(sender, "PerceiveSmoothnessLayer is not initialized");
            return;
        }

        MessageUtil.sendHeader(sender, "Perceived Smoothness Layer");

        // Show global statistics
        sender.sendMessage(MessageUtil.colorize(MessageUtil.PRIMARY + "Client Smoothing:"));
        sender.sendMessage(
                MessageUtil.colorize("  §7Total Chunks Sent: §b" + formatNumber(service.getTotalChunksSent())));
        sender.sendMessage(
                MessageUtil.colorize("  §7Effects Throttled: §b" + formatNumber(service.getTotalEffectsThrottled())));
        sender.sendMessage(
                MessageUtil.colorize("  §7Packets Paced: §b" + formatNumber(service.getTotalPacketsPaced())));

        sender.sendMessage("");
        sender.sendMessage(MessageUtil.colorize(MessageUtil.PRIMARY + "Active Players:"));

        Map<UUID, PerceiveSmoothnessLayer.PlayerSmoothingTracker> trackers = service.getPlayerTrackers();
        sender.sendMessage(MessageUtil.colorize("  §7Players Being Smoothed: §b" + trackers.size()));

        if (trackers.isEmpty()) {
            sender.sendMessage("  §7No players online");
        } else {
            int count = 0;
            for (Map.Entry<UUID, PerceiveSmoothnessLayer.PlayerSmoothingTracker> entry : trackers.entrySet()) {
                if (count++ >= 5) {
                    sender.sendMessage("  §7... and " + (trackers.size() - 5) + " more");
                    break;
                }

                PerceiveSmoothnessLayer.PlayerSmoothingTracker tracker = entry.getValue();
                sender.sendMessage(MessageUtil.colorize("  §7" + tracker.player.getName() +
                        " §8- §7pkts: §b" + tracker.packetsThisSecond +
                        " §7chunks: §b" + tracker.chunksThisSecond));
            }
        }

        sender.sendMessage("");
        sender.sendMessage(MessageUtil.colorize(MessageUtil.PRIMARY + "Safety Guarantee:"));
        sender.sendMessage(MessageUtil.colorize("  §a✓ §7Combat entities: NEVER affected"));
        sender.sendMessage(MessageUtil.colorize("  §a✓ §7Items/loot: NEVER affected"));
        sender.sendMessage(MessageUtil.colorize("  §a✓ §7Projectiles: NEVER affected"));
        sender.sendMessage(MessageUtil.colorize("  §7Only cosmetic effects are optimized"));

        MessageUtil.sendDivider(sender);
    }

    public List<String> tabComplete(CommandSender sender, String[] args) {
        return new ArrayList<>();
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
