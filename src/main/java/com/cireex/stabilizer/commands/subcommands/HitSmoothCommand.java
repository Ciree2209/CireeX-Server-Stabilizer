package com.cireex.stabilizer.commands.subcommands;

import com.cireex.stabilizer.StabilizerPlugin;
import com.cireex.stabilizer.services.combat.HitTimingConsistencyMonitor;
import com.cireex.stabilizer.util.MessageUtil;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.*;

// /stabilizer hitsmooth
public class HitSmoothCommand {

    private final StabilizerPlugin plugin;

    public HitSmoothCommand(StabilizerPlugin plugin) {
        this.plugin = plugin;
    }

    public void execute(CommandSender sender, String[] args) {
        HitTimingConsistencyMonitor monitor = plugin.getHitTimingConsistencyMonitor();

        if (monitor == null) {
            MessageUtil.sendError(sender, "Hit Timing Monitor is not enabled!");
            return;
        }

        MessageUtil.sendHeader(sender, "Hit Timing Consistency");

        // Overall statistics
        MessageUtil.send(sender, "&b&l» &3Overall Statistics:");
        MessageUtil.send(sender, "  &7Total Hits Monitored: &e" + monitor.getTotalHitsMonitored());
        MessageUtil.send(sender, "  &7Anomalies Detected: &c" + monitor.getAnomaliesDetected());
        MessageUtil.send(sender, "  &7Anomaly Rate: &e" +
                String.format("%.2f", monitor.getAnomalyRate()) + "%");
        MessageUtil.send(sender, "  &7Avg Hit Interval: &a" +
                String.format("%.0f", monitor.getAvgHitInterval()) + "ms");
        MessageUtil.send(sender, "  &7Max Burst Detected: &e" +
                String.format("%.0f", monitor.getMaxBurstDetected()) + " hits/100ms");

        // Player-specific if sender is a player
        if (sender instanceof Player) {
            Player player = (Player) sender;
            double consistency = monitor.getPlayerConsistency(player);

            MessageUtil.send(sender, "");
            MessageUtil.send(sender, "&b&l» &3Your Hit Consistency:");

            String consistencyColor;
            if (consistency >= 90) {
                consistencyColor = "&a"; // Excellent
            } else if (consistency >= 75) {
                consistencyColor = "&e"; // Good
            } else if (consistency >= 60) {
                consistencyColor = "&6"; // Fair
            } else {
                consistencyColor = "&c"; // Poor
            }

            MessageUtil.send(sender, "  &7Consistency Score: " + consistencyColor +
                    String.format("%.1f", consistency) + "/100");

            if (consistency >= 90) {
                MessageUtil.send(sender, "  &aExcellent hit timing!");
            } else if (consistency >= 75) {
                MessageUtil.send(sender, "  &eGood hit timing");
            } else if (consistency >= 60) {
                MessageUtil.send(sender, "  &6Some timing irregularities detected");
            } else {
                MessageUtil.send(sender, "  &cSignificant timing irregularities - check connection");
            }
        }

        MessageUtil.send(sender, "");
        MessageUtil.send(sender, "&7Combat smoothing actively correcting timing irregularities");
        MessageUtil.sendDivider(sender);
    }

    public List<String> tabComplete(CommandSender sender, String[] args) {
        return new ArrayList<>();
    }
}
