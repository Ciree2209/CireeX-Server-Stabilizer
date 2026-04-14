package com.cireex.stabilizer.commands.subcommands;

import com.cireex.stabilizer.StabilizerPlugin;
import com.cireex.stabilizer.services.advanced.BatchScheduler;
import com.cireex.stabilizer.util.MessageUtil;
import org.bukkit.command.CommandSender;

import java.util.ArrayList;
import java.util.List;

// /stabilizer batch
public class BatchCommand {

    private final StabilizerPlugin plugin;

    public BatchCommand(StabilizerPlugin plugin) {
        this.plugin = plugin;
    }

    public boolean execute(CommandSender sender, String[] args) {
        BatchScheduler batchScheduler = plugin.getBatchScheduler();

        if (batchScheduler == null) {
            sender.sendMessage(MessageUtil.error("Batch scheduler is not enabled"));
            return true;
        }

        sender.sendMessage(MessageUtil.success("═══ Batch Queue Status ═══"));
        sender.sendMessage("");

        int queueSize = batchScheduler.getQueueSize();
        int processedThisTick = batchScheduler.getProcessedThisTick();
        int totalProcessed = batchScheduler.getTotalProcessed();
        int totalQueued = batchScheduler.getTotalQueued();

        String queueColor = queueSize > 100 ? "§c" : (queueSize > 50 ? "§e" : "§a");

        sender.sendMessage(String.format("Queue Size: %s%d%s", queueColor, queueSize, MessageUtil.RESET));
        sender.sendMessage(String.format("Processed This Tick: %s%d%s", MessageUtil.PRIMARY, processedThisTick,
                MessageUtil.RESET));
        sender.sendMessage("");
        sender.sendMessage(MessageUtil.info("Session Statistics:"));
        sender.sendMessage(
                String.format("  Total Queued: %s%d%s", MessageUtil.PRIMARY, totalQueued, MessageUtil.RESET));
        sender.sendMessage(
                String.format("  Total Processed: %s%d%s", MessageUtil.PRIMARY, totalProcessed, MessageUtil.RESET));

        if (totalQueued > 0) {
            double processingRate = (double) totalProcessed / totalQueued * 100;
            sender.sendMessage(String.format("  Processing Rate: %s%.1f%%%s", MessageUtil.PRIMARY, processingRate,
                    MessageUtil.RESET));
        }

        sender.sendMessage("");

        if (queueSize > 100) {
            sender.sendMessage(MessageUtil.warning("Queue backlog detected - operations may be delayed"));
        } else {
            sender.sendMessage(MessageUtil.info("Queue healthy"));
        }

        return true;
    }

    public List<String> tabComplete(CommandSender sender, String[] args) {
        return new ArrayList<>();
    }
}
