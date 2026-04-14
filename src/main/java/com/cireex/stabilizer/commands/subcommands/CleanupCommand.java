package com.cireex.stabilizer.commands.subcommands;

import com.cireex.stabilizer.StabilizerPlugin;
import com.cireex.stabilizer.commands.StabilizerCommand;
import com.cireex.stabilizer.util.MessageUtil;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

// /stabilizer cleanup
public class CleanupCommand implements StabilizerCommand.SubCommand {

    private final StabilizerPlugin plugin;

    public CleanupCommand(StabilizerPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public void execute(CommandSender sender, String[] args) {
        if (!sender.hasPermission("stabilizer.control")) {
            MessageUtil.sendError(sender, "No permission!");
            return;
        }

        MessageUtil.send(sender, "&7Running cleanup...");

        // Run cleanup async to avoid blocking
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            plugin.getEntityManager().performCleanup();

            Bukkit.getScheduler().runTask(plugin, () -> {
                MessageUtil.sendSuccess(sender, "Cleanup complete!");
            });
        });
    }

    @Override
    public String getName() {
        return "cleanup";
    }

    @Override
    public List<String> getAliases() {
        return Arrays.asList("clean", "clear");
    }

    @Override
    public List<String> tabComplete(CommandSender sender, String[] args) {
        return new ArrayList<>();
    }
}
