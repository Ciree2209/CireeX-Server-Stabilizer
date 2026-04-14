package com.cireex.stabilizer.commands.subcommands;

import com.cireex.stabilizer.StabilizerPlugin;
import com.cireex.stabilizer.services.elite.MicroTickLoadShaper;
import com.cireex.stabilizer.util.MessageUtil;
import org.bukkit.command.CommandSender;

import java.util.ArrayList;
import java.util.List;

// /stabilizer microtick
public class MicroTickCommand {

    private final StabilizerPlugin plugin;

    public MicroTickCommand(StabilizerPlugin plugin) {
        this.plugin = plugin;
    }

    public void execute(CommandSender sender, String[] args) {
        MicroTickLoadShaper service = plugin.getMicroTickLoadShaper();
        if (service == null) {
            MessageUtil.sendError(sender, "MicroTickLoadShaper is not initialized");
            return;
        }

        MessageUtil.sendHeader(sender, "Micro-Tick Load Shaper");

        // Show statistics
        sender.sendMessage(MessageUtil.colorize(MessageUtil.PRIMARY + "Queue Status:"));
        sender.sendMessage(MessageUtil.colorize("  §7Pending Operations: §b" + service.getPendingOperations()));
        sender.sendMessage(
                MessageUtil.colorize("  §7Current Budget: §b" + service.getCurrentBudgetValue() + " ops/tick"));
        sender.sendMessage(
                MessageUtil.colorize("  §7Adaptive Scaling: §" + (service.isAdaptiveScaling() ? "aON" : "cOFF")));

        sender.sendMessage("");
        sender.sendMessage(MessageUtil.colorize(MessageUtil.PRIMARY + "Performance Impact:"));
        sender.sendMessage(
                MessageUtil.colorize("  §7Operations Deferred: §b" + formatNumber(service.getTotalOpsDeferred())));
        sender.sendMessage(
                MessageUtil.colorize("  §7Operations Executed: §b" + formatNumber(service.getTotalOpsExecuted())));
        sender.sendMessage(MessageUtil.colorize(
                "  §7MSPT Variance Reduction: §a" + String.format("%.1f", service.getMsptVarianceReduction()) + "%"));

        if (service.isAutoDisabled()) {
            sender.sendMessage("");
            MessageUtil.sendError(sender, "⚠ Auto-disabled due to variance increase");
        }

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
