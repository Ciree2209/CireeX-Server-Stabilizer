package com.cireex.stabilizer.commands.subcommands;

import com.cireex.stabilizer.StabilizerPlugin;
import com.cireex.stabilizer.services.advanced.LagIsolationEngine;
import com.cireex.stabilizer.util.MessageUtil;
import org.bukkit.command.CommandSender;

import java.util.ArrayList;
import java.util.List;

// /stabilizer isolate
public class IsolateCommand {

    private final StabilizerPlugin plugin;

    public IsolateCommand(StabilizerPlugin plugin) {
        this.plugin = plugin;
    }

    public boolean execute(CommandSender sender, String[] args) {
        LagIsolationEngine isolationEngine = plugin.getLagIsolationEngine();

        if (isolationEngine == null) {
            sender.sendMessage(MessageUtil.error("Lag isolation engine is not enabled"));
            return true;
        }

        sender.sendMessage(MessageUtil.success("═══ Lag Isolation Status ═══"));
        sender.sendMessage("");

        int isolatedCount = isolationEngine.getIsolatedTaskCount();

        if (isolatedCount > 0) {
            sender.sendMessage(MessageUtil.warning("Isolated Tasks: " + isolatedCount));
        } else {
            sender.sendMessage(MessageUtil.info("No tasks currently isolated"));
        }

        sender.sendMessage("");
        sender.sendMessage(MessageUtil.info("Top Lag-Causing Plugins:"));

        List<LagIsolationEngine.PluginPerformance> topPlugins = isolationEngine.getTopLagPlugins(10);

        if (topPlugins.isEmpty()) {
            sender.sendMessage("  No data yet");
        } else {
            for (int i = 0; i < topPlugins.size(); i++) {
                LagIsolationEngine.PluginPerformance perf = topPlugins.get(i);

                String color = i < 3 ? "§c" : (i < 6 ? "§e" : "§a");

                sender.sendMessage(String.format("%s%d. %s%s - %dms total, %d tasks%s",
                        color,
                        i + 1,
                        MessageUtil.PRIMARY,
                        perf.getPluginName(),
                        perf.getTotalExecutionTime(),
                        perf.getTaskCount(),
                        MessageUtil.RESET));
            }
        }

        return true;
    }

    public List<String> tabComplete(CommandSender sender, String[] args) {
        return new ArrayList<>();
    }
}
