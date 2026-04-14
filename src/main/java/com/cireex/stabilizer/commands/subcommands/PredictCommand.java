package com.cireex.stabilizer.commands.subcommands;

import com.cireex.stabilizer.StabilizerPlugin;
import com.cireex.stabilizer.services.advanced.PredictiveController;
import com.cireex.stabilizer.util.MessageUtil;
import org.bukkit.command.CommandSender;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

// /stabilizer predict
public class PredictCommand {

    private final StabilizerPlugin plugin;

    public PredictCommand(StabilizerPlugin plugin) {
        this.plugin = plugin;
    }

    public boolean execute(CommandSender sender, String[] args) {
        PredictiveController predictive = plugin.getPredictiveController();

        if (predictive == null) {
            sender.sendMessage(MessageUtil.error("Predictive controller is not enabled"));
            return true;
        }

        sender.sendMessage(MessageUtil.success("═══ Performance Predictions ═══"));
        sender.sendMessage("");

        // Current prediction state
        boolean predictionActive = predictive.isPredictionActive();
        String stateColor = predictionActive ? "§c" : "§a";
        sender.sendMessage(String.format("Pre-Throttle Status: %s%s%s",
                stateColor,
                predictionActive ? "ACTIVE" : "INACTIVE",
                MessageUtil.RESET));
        sender.sendMessage("");

        // Next hour prediction
        double nextHourTPS = predictive.getPredictedNextHourTPS();
        String nextHourColor = nextHourTPS >= 19.8 ? "§a" : (nextHourTPS >= 19.5 ? "§e" : "§c");
        sender.sendMessage(String.format("Next Hour Forecast: %s%.2f TPS%s",
                nextHourColor, nextHourTPS, MessageUtil.RESET));
        sender.sendMessage("");

        // Hourly averages
        sender.sendMessage(MessageUtil.info("24-Hour Average TPS:"));

        Map<Integer, PredictiveController.HourlyStats> hourlyStats = predictive.getHourlyAverages();

        // Show current hour ± 3 hours
        int currentHour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY);

        for (int i = -3; i <= 3; i++) {
            int hour = (currentHour + i + 24) % 24;
            PredictiveController.HourlyStats stats = hourlyStats.get(hour);

            if (stats != null && stats.getSampleCount() > 0) {
                double avgTPS = stats.getAverageTPS();
                int avgPlayers = (int) stats.getAveragePlayerCount();
                String tpsColor = avgTPS >= 19.8 ? "§a" : (avgTPS >= 19.5 ? "§e" : "§c");

                String prefix = (i == 0) ? "→ " : "  ";
                sender.sendMessage(String.format("%s%02d:00 - %s%.2f TPS%s (%d players avg)",
                        prefix, hour, tpsColor, avgTPS, MessageUtil.RESET, avgPlayers));
            }
        }

        sender.sendMessage("");
        sender.sendMessage(MessageUtil.info("Predictions based on " +
                predictive.getRecentHistory().size() + " recent data points"));

        return true;
    }

    public List<String> tabComplete(CommandSender sender, String[] args) {
        return new ArrayList<>();
    }
}
