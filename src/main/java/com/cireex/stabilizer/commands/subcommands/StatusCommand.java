package com.cireex.stabilizer.commands.subcommands;

import com.cireex.stabilizer.StabilizerPlugin;
import com.cireex.stabilizer.commands.StabilizerCommand;
import com.cireex.stabilizer.data.PerformanceData;
import com.cireex.stabilizer.util.MessageUtil;
import org.bukkit.command.CommandSender;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

// /stabilizer status
public class StatusCommand implements StabilizerCommand.SubCommand {

    private final StabilizerPlugin plugin;

    public StatusCommand(StabilizerPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public void execute(CommandSender sender, String[] args) {
        PerformanceData data = plugin.getPerformanceMonitor().getLatestData();

        MessageUtil.sendHeader(sender, "Server Performance Status");

        // TPS
        MessageUtil.send(sender, "&7TPS: " + MessageUtil.formatTPS(data.getTps()) +
                " &8(avg: " + MessageUtil.formatTPS(plugin.getPerformanceMonitor().getAverageTPS()) + "&8)");

        // MSPT
        MessageUtil.send(sender, "&7MSPT: " + MessageUtil.formatMSPT(data.getMspt()) +
                " &8(avg: " + MessageUtil.formatMSPT(plugin.getPerformanceMonitor().getAverageMSPT()) + "&8)");

        // Memory
        MessageUtil.send(sender, "&7Memory: " + MessageUtil.formatMemory(data.getMemoryPercent()) +
                " &8(" + MessageUtil.formatNumber(data.getUsedMemory() / (1024 * 1024)) + "MB / " +
                MessageUtil.formatNumber(data.getMaxMemory() / (1024 * 1024)) + "MB)");

        // Entities
        MessageUtil.send(sender, "&7Entities: &e" + MessageUtil.formatNumber(data.getTotalEntities()));

        // Chunks
        MessageUtil.send(sender, "&7Chunks: &e" + MessageUtil.formatNumber(data.getLoadedChunks()));

        // Throttling status
        if (plugin.getThrottleController().isThrottling()) {
            MessageUtil.send(sender, "&7Throttling: &c&lACTIVE &7(Stage " +
                    plugin.getThrottleController().getCurrentStage() + ")");
        } else {
            MessageUtil.send(sender, "&7Throttling: &a&lNORMAL");
        }

        // Overall health
        String health = data.isHealthy() ? "&a&lHEALTHY" : "&c&lDEGRADED";
        MessageUtil.send(sender, "&7Status: " + health);

        MessageUtil.sendDivider(sender);
    }

    @Override
    public String getName() {
        return "status";
    }

    @Override
    public List<String> getAliases() {
        return Arrays.asList("stat", "info");
    }

    @Override
    public List<String> tabComplete(CommandSender sender, String[] args) {
        return new ArrayList<>();
    }
}
