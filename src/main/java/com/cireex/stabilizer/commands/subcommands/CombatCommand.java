package com.cireex.stabilizer.commands.subcommands;

import com.cireex.stabilizer.StabilizerPlugin;
import com.cireex.stabilizer.services.combat.*;
import com.cireex.stabilizer.util.MessageUtil;
import org.bukkit.command.CommandSender;

import java.util.*;

// /stabilizer combat
public class CombatCommand {

    private final StabilizerPlugin plugin;

    public CombatCommand(StabilizerPlugin plugin) {
        this.plugin = plugin;
    }

    public void execute(CommandSender sender, String[] args) {
        MessageUtil.sendHeader(sender, "Combat Smoothness Layer");

        // Packet Priority Engine
        CombatPacketPriorityEngine priority = plugin.getCombatPacketPriorityEngine();
        if (priority != null) {
            MessageUtil.send(sender, "&b&l» &3Packet Priority:");
            MessageUtil.send(sender, "  &7Combat Packets Prioritized: &a" + priority.getCombatPacketsPrioritized());
            MessageUtil.send(sender, "  &7Normal Packets Delayed: &e" + priority.getNormalPacketsDelayed());
            MessageUtil.send(sender, "  &7Latency Reduction: &a" +
                    String.format("%.2f", priority.getAvgLatencyReduction()) + "ms");
        } else {
            MessageUtil.send(sender, "&b&l» &3Packet Priority: &cDisabled");
        }

        MessageUtil.send(sender, "");

        // Velocity Smoother
        VelocityBurstSmoother velocity = plugin.getVelocityBurstSmoother();
        if (velocity != null) {
            MessageUtil.send(sender, "&b&l» &3Velocity Smoothing:");
            MessageUtil.send(sender, "  &7Burst Events Detected: &e" + velocity.getBurstEventsDetected());
            MessageUtil.send(sender, "  &7Velocities Smoothened: &a" + velocity.getVelocitiesSmoothened());
            MessageUtil.send(sender, "  &7Avg Smoothing: &e" +
                    String.format("%.1f", velocity.getAvgSmoothingTicks()) + " ticks");
        } else {
            MessageUtil.send(sender, "&b&l» &3Velocity Smoothing: &cDisabled");
        }

        MessageUtil.send(sender, "");

        // Network Jitter
        NetworkJitterNormalizer jitter = plugin.getNetworkJitterNormalizer();
        if (jitter != null) {
            MessageUtil.send(sender, "&b&l» &3Network Jitter:");
            MessageUtil.send(sender, "  &7Packets Normalized: &a" + jitter.getPacketsNormalized());
            MessageUtil.send(sender, "  &7Avg Jitter Reduction: &a" +
                    String.format("%.2f", jitter.getAvgJitterReduction()) + "ms");
            MessageUtil.send(sender, "  &7Max Jitter Detected: &e" +
                    String.format("%.2f", jitter.getMaxJitterDetected()) + "ms");
        } else {
            MessageUtil.send(sender, "&b&l» &3Network Jitter: &cDisabled");
        }

        MessageUtil.send(sender, "");

        // Combat Reservoir
        CombatTrafficReservoir reservoir = plugin.getCombatTrafficReservoir();
        if (reservoir != null) {
            MessageUtil.send(sender, "&b&l» &3Combat Budget Reservoir:");
            MessageUtil.send(sender, "  &7Reserved CPU: &e" +
                    String.format("%.2f", reservoir.getReservedCpuBudgetMs()) + "ms/tick");
            MessageUtil.send(sender, "  &7Reserved Bandwidth: &e" +
                    String.format("%.2f", reservoir.getReservedBandwidthKbps()) + " Kbps");
            MessageUtil.send(sender, "  &7CPU Usage: &a" +
                    String.format("%.1f", reservoir.getCpuUsagePercent()) + "%");
            MessageUtil.send(sender, "  &7Bandwidth Usage: &a" +
                    String.format("%.1f", reservoir.getBandwidthUsagePercent()) + "%");
        } else {
            MessageUtil.send(sender, "&b&l» &3Combat Reservoir: &cDisabled");
        }

        MessageUtil.sendDivider(sender);
    }

    public List<String> tabComplete(CommandSender sender, String[] args) {
        return new ArrayList<>();
    }
}
