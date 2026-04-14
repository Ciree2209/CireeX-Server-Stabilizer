package com.cireex.stabilizer.commands.subcommands;

import com.cireex.stabilizer.StabilizerPlugin;
import com.cireex.stabilizer.services.v4.PredictiveMemoryPrewarmer;
import com.cireex.stabilizer.util.MessageUtil;
import org.bukkit.command.CommandSender;

import java.util.*;

// /stabilizer prewarm
public class PrewarmCommand {

    private final StabilizerPlugin plugin;

    public PrewarmCommand(StabilizerPlugin plugin) {
        this.plugin = plugin;
    }

    public void execute(CommandSender sender, String[] args) {
        PredictiveMemoryPrewarmer prewarmer = plugin.getPredictiveMemoryPrewarmer();

        if (prewarmer == null) {
            MessageUtil.sendError(sender, "Predictive Memory Prewarmer is not enabled!");
            return;
        }

        // Check if manual trigger requested
        if (args.length > 0 && args[0].equalsIgnoreCase("trigger")) {
            MessageUtil.send(sender, "&aTriggering manual prewarm...");
            prewarmer.triggerManualPrewarm();
            MessageUtil.sendSuccess(sender, "Prewarm triggered! Check status in a few seconds.");
            return;
        }

        MessageUtil.sendHeader(sender, "Predictive Memory Prewarmer");

        // Status
        MessageUtil.send(sender, "&b&l» &3Status:");
        String status = prewarmer.isPrewarmed() ? "&aPrewarmed" : "&7Idle";
        MessageUtil.send(sender, "  &7Current State: " + status);

        long timeSince = prewarmer.getTimeSinceLastPrewarm();
        if (timeSince > 0) {
            long minutes = timeSince / 60000;
            MessageUtil.send(sender, "  &7Last Prewarm: &e" + minutes + " minutes ago");
        }

        MessageUtil.send(sender, "  &7Prewarm Cycles: &e" + prewarmer.getPrewarmCycles());

        MessageUtil.send(sender, "");
        MessageUtil.send(sender, "&b&l» &3Peak Hours:");
        Set<Integer> peakHours = prewarmer.getDetectedPeakHours();
        if (peakHours.isEmpty()) {
            MessageUtil.send(sender, "  &7Learning... (needs 12+ hours of data)");
        } else {
            StringBuilder hours = new StringBuilder("  &e");
            for (Integer hour : peakHours) {
                hours.append(hour).append(":00, ");
            }
            MessageUtil.send(sender, hours.toString());
        }

        MessageUtil.send(sender, "");
        MessageUtil.send(sender, "&b&l» &3Pre-allocated Resources:");
        MessageUtil.send(sender, "  &7Buffers: &e" + prewarmer.getPreallocatedBufferCount());
        MessageUtil.send(sender, "  &7Objects: &e" + prewarmer.getPreallocatedObjectCount());

        MessageUtil.send(sender, "");
        MessageUtil.send(sender, "&7Use &b/stabilizer prewarm trigger &7to manually trigger");
        MessageUtil.sendDivider(sender);
    }

    public List<String> tabComplete(CommandSender sender, String[] args) {
        if (args.length == 1) {
            return Arrays.asList("trigger");
        }
        return new ArrayList<>();
    }
}
