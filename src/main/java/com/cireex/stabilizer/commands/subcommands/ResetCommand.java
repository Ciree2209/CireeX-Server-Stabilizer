package com.cireex.stabilizer.commands.subcommands;

import com.cireex.stabilizer.StabilizerPlugin;
import com.cireex.stabilizer.commands.StabilizerCommand;
import com.cireex.stabilizer.util.MessageUtil;
import org.bukkit.command.CommandSender;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

// /stabilizer reset
public class ResetCommand implements StabilizerCommand.SubCommand {

    private final StabilizerPlugin plugin;

    public ResetCommand(StabilizerPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public void execute(CommandSender sender, String[] args) {
        if (!sender.hasPermission("stabilizer.control")) {
            MessageUtil.sendError(sender, "No permission!");
            return;
        }

        MessageUtil.send(sender, "&7Resetting performance controllers...");

        // Clear lag profiler data
        plugin.getLagProfiler().clearData();

        // Restore normal throttling
        if (plugin.getThrottleController().isThrottling()) {
            plugin.getWorldOptimizer().restoreNormalSettings();
        }

        MessageUtil.sendSuccess(sender, "Controllers reset successfully!");
    }

    @Override
    public String getName() {
        return "reset";
    }

    @Override
    public List<String> getAliases() {
        return Arrays.asList("rst");
    }

    @Override
    public List<String> tabComplete(CommandSender sender, String[] args) {
        return new ArrayList<>();
    }
}
