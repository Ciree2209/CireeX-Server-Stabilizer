package com.cireex.stabilizer.commands.subcommands;

import com.cireex.stabilizer.StabilizerPlugin;
import com.cireex.stabilizer.services.v4.SmartPacketPacer;
import com.cireex.stabilizer.util.MessageUtil;
import org.bukkit.command.CommandSender;

import java.util.*;

// /stabilizer packets
public class PacketsCommand {

    private final StabilizerPlugin plugin;

    public PacketsCommand(StabilizerPlugin plugin) {
        this.plugin = plugin;
    }

    public void execute(CommandSender sender, String[] args) {
        SmartPacketPacer pacer = plugin.getSmartPacketPacer();

        if (pacer == null) {
            MessageUtil.sendError(sender, "Smart Packet Pacer is not enabled!");
            return;
        }

        MessageUtil.sendHeader(sender, "Smart Network Packet Pacing");

        // Current settings
        MessageUtil.send(sender, "&b&l» &3Current Settings:");
        MessageUtil.send(sender, "  &7Chunk Send Rate: &e" + pacer.getCurrentChunkSendRate() + " chunks/tick");
        MessageUtil.send(sender, "  &7Max Packets/Tick: &e" + pacer.getCurrentMaxPacketsPerTick());

        MessageUtil.send(sender, "");
        MessageUtil.send(sender, "&b&l» &3Statistics:");
        MessageUtil.send(sender, "  &7Packets Sent: &e" + pacer.getTotalPacketsSent());
        MessageUtil.send(sender, "  &7Packets Throttled: &e" + pacer.getTotalPacketsThrottled());
        MessageUtil.send(sender, "  &7Bandwidth Savings: &a" +
                String.format("%.1f", pacer.getAvgBandwidthSaving()) + "%");

        MessageUtil.send(sender, "");
        MessageUtil.send(sender, "&7Packet pacing automatically adjusts based on player count and TPS");
        MessageUtil.sendDivider(sender);
    }

    public List<String> tabComplete(CommandSender sender, String[] args) {
        return new ArrayList<>();
    }
}
