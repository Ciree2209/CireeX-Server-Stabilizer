package com.cireex.stabilizer.commands.subcommands;

import com.cireex.stabilizer.StabilizerPlugin;
import com.cireex.stabilizer.services.elite.LagCascadeProtector;
import com.cireex.stabilizer.util.MessageUtil;
import org.bukkit.command.CommandSender;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

// /stabilizer cascade
public class CascadeCommand {

    private final StabilizerPlugin plugin;

    public CascadeCommand(StabilizerPlugin plugin) {
        this.plugin = plugin;
    }

    public void execute(CommandSender sender, String[] args) {
        LagCascadeProtector service = plugin.getLagCascadeProtector();
        if (service == null) {
            MessageUtil.sendError(sender, "LagCascadeProtector is not initialized");
            return;
        }

        MessageUtil.sendHeader(sender, "Lag Cascade Protection");

        // Show protection statistics
        sender.sendMessage(MessageUtil.colorize(MessageUtil.PRIMARY + "Protection Statistics:"));
        sender.sendMessage(MessageUtil.colorize("  §7Cascades Detected: §c" + service.getCascadesDetected()));
        sender.sendMessage(MessageUtil.colorize("  §7Cascades Prevented: §a" + service.getCascadesPrevented()));

        double preventionRate = 0;
        if (service.getCascadesDetected() > 0) {
            preventionRate = (service.getCascadesPrevented() * 100.0) / service.getCascadesDetected();
        }
        sender.sendMessage(MessageUtil.colorize("  §7Prevention Rate: §b" + String.format("%.1f%%", preventionRate)));

        // Show throttled plugins
        Map<String, LagCascadeProtector.ThrottleRecord> throttled = service.getThrottledPlugins();
        if (!throttled.isEmpty()) {
            sender.sendMessage("");
            sender.sendMessage(MessageUtil.colorize(MessageUtil.WARNING + "Currently Throttled Plugins:"));

            for (Map.Entry<String, LagCascadeProtector.ThrottleRecord> entry : throttled.entrySet()) {
                long throttledSince = (System.currentTimeMillis() - entry.getValue().throttledAt) / 1000;
                sender.sendMessage(MessageUtil.colorize("  §c" + entry.getKey() + " §7(for " + throttledSince + "s)"));
            }
        } else {
            sender.sendMessage("");
            MessageUtil.sendSuccess(sender, "No plugins currently throttled");
        }

        // Show recent cascades
        List<LagCascadeProtector.CascadeEvent> recentCascades = service.getRecentCascades();
        if (!recentCascades.isEmpty()) {
            sender.sendMessage("");
            sender.sendMessage(MessageUtil.colorize(MessageUtil.PRIMARY + "Recent Cascade Events:"));

            int count = 0;
            for (int i = recentCascades.size() - 1; i >= 0 && count < 5; i--) {
                LagCascadeProtector.CascadeEvent event = recentCascades.get(i);
                double spike = event.currentTime - event.avgTime;
                sender.sendMessage(MessageUtil
                        .colorize("  §7" + event.pluginName + " §8- §c+" + String.format("%.1f", spike) + "ms"));
                count++;
            }
        }

        MessageUtil.sendDivider(sender);
    }

    public List<String> tabComplete(CommandSender sender, String[] args) {
        return new ArrayList<>();
    }
}
