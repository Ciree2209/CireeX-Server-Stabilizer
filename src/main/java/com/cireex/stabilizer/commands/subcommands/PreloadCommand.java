package com.cireex.stabilizer.commands.subcommands;

import com.cireex.stabilizer.StabilizerPlugin;
import com.cireex.stabilizer.services.elite.PredictiveArenaPreloader;
import com.cireex.stabilizer.util.MessageUtil;
import org.bukkit.command.CommandSender;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

// /stabilizer preload
public class PreloadCommand {

    private final StabilizerPlugin plugin;

    public PreloadCommand(StabilizerPlugin plugin) {
        this.plugin = plugin;
    }

    public void execute(CommandSender sender, String[] args) {
        PredictiveArenaPreloader service = plugin.getPredictiveArenaPreloader();
        if (service == null) {
            MessageUtil.sendError(sender, "PredictiveArenaPreloader is not initialized");
            return;
        }

        MessageUtil.sendHeader(sender, "Arena Predictive Preloader");

        // Show currentoperations
        sender.sendMessage(MessageUtil.colorize(MessageUtil.PRIMARY + "Active Preloading:"));
        sender.sendMessage(MessageUtil.colorize("  §7Active Countdowns: §b" + service.getActivePreloads()));
        sender.sendMessage(MessageUtil.colorize("  §7Preloaded Chunks: §b" + service.getPreloadedChunkCount()));

        sender.sendMessage("");
        sender.sendMessage(MessageUtil.colorize(MessageUtil.PRIMARY + "Performance:"));
        sender.sendMessage(MessageUtil.colorize("  §7Successful Preloads: §a" + service.getSuccessfulPreloads()));
        sender.sendMessage(MessageUtil.colorize("  §7Aborted (Low TPS): §c" + service.getAbortedPreloads()));

        double successRate = 0;
        long total = service.getSuccessfulPreloads() + service.getAbortedPreloads();
        if (total > 0) {
            successRate = (service.getSuccessfulPreloads() * 100.0) / total;
        }
        sender.sendMessage(MessageUtil.colorize("  §7Success Rate: §b" + String.format("%.1f%%", successRate)));

        // List active countdowns
        Map<String, PredictiveArenaPreloader.MatchCountdown> countdowns = service.getActiveCountdowns();
        if (!countdowns.isEmpty()) {
            sender.sendMessage("");
            sender.sendMessage(MessageUtil.colorize(MessageUtil.PRIMARY + "Upcoming Matches:"));

            int count = 0;
            for (Map.Entry<String, PredictiveArenaPreloader.MatchCountdown> entry : countdowns.entrySet()) {
                if (count++ >= 5) {
                    sender.sendMessage("  §7... and " + (countdowns.size() - 5) + " more");
                    break;
                }

                PredictiveArenaPreloader.MatchCountdown countdown = entry.getValue();
                sender.sendMessage(MessageUtil
                        .colorize("  §7" + countdown.world.getName() + " §8- §7" + countdown.countdownSeconds + "s"));
            }
        }

        MessageUtil.sendDivider(sender);
    }

    public List<String> tabComplete(CommandSender sender, String[] args) {
        return new ArrayList<>();
    }
}
