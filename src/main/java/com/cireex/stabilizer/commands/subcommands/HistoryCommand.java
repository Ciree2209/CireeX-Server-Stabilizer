package com.cireex.stabilizer.commands.subcommands;

import com.cireex.stabilizer.StabilizerPlugin;
import com.cireex.stabilizer.services.advanced.PredictiveController;
import com.cireex.stabilizer.util.MessageUtil;
import org.bukkit.command.CommandSender;

import java.util.ArrayList;
import java.util.List;

// /stabilizer history
public class HistoryCommand {

    private final StabilizerPlugin plugin;

    public HistoryCommand(StabilizerPlugin plugin) {
        this.plugin = plugin;
    }

    public boolean execute(CommandSender sender, String[] args) {
        PredictiveController predictive = plugin.getPredictiveController();

        if (predictive == null) {
            sender.sendMessage(MessageUtil.error("Predictive controller (history tracker) is not enabled"));
            return true;
        }

        sender.sendMessage(MessageUtil.success("═══ Performance History ═══"));
        sender.sendMessage("");

        List<PredictiveController.PerformanceSnapshot> history = predictive.getRecentHistory();

        if (history.isEmpty()) {
            sender.sendMessage(MessageUtil.info("No performance history available yet"));
            return true;
        }

        sender.sendMessage(MessageUtil.info("Last 10 Data Points (newest first):"));
        sender.sendMessage("");

        // Show last 10 snapshots
        int count = 0;
        for (int i = history.size() - 1; i >= 0 && count < 10; i--, count++) {
            PredictiveController.PerformanceSnapshot snapshot = history.get(i);

            double tps = snapshot.getTps();
            double mspt = snapshot.getMspt();
            int players = snapshot.getPlayerCount();

            String tpsColor = tps >= 19.8 ? "§a" : (tps >= 19.5 ? "§e" : "§c");
            String msptColor = mspt <= 45 ? "§a" : (mspt <= 50 ? "§e" : "§c");

            long minsAgo = (System.currentTimeMillis() - snapshot.getTimestamp()) / 60000;

            sender.sendMessage(String.format("%d min ago: %sTPS %.2f%s | %sMSPT %.1f%s | %d players",
                    minsAgo,
                    tpsColor, tps, MessageUtil.RESET,
                    msptColor, mspt, MessageUtil.RESET,
                    players));
        }

        sender.sendMessage("");
        sender.sendMessage(MessageUtil.info("Total history points: " + history.size()));

        return true;
    }

    public List<String> tabComplete(CommandSender sender, String[] args) {
        return new ArrayList<>();
    }
}
