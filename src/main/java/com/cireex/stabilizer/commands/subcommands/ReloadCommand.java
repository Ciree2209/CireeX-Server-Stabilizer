package com.cireex.stabilizer.commands.subcommands;

import com.cireex.stabilizer.StabilizerPlugin;
import com.cireex.stabilizer.commands.StabilizerCommand;
import com.cireex.stabilizer.util.MessageUtil;
import org.bukkit.command.CommandSender;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

// /stabilizer reload
public class ReloadCommand implements StabilizerCommand.SubCommand {

    private final StabilizerPlugin plugin;

    public ReloadCommand(StabilizerPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public void execute(CommandSender sender, String[] args) {
        if (!sender.hasPermission("stabilizer.control")) {
            MessageUtil.sendError(sender, "No permission!");
            return;
        }

        MessageUtil.send(sender, "&7Reloading configuration...");

        plugin.reloadPlugin();

        MessageUtil.sendSuccess(sender, "Configuration reloaded successfully!");
    }

    @Override
    public String getName() {
        return "reload";
    }

    @Override
    public List<String> getAliases() {
        return Arrays.asList("rl");
    }

    @Override
    public List<String> tabComplete(CommandSender sender, String[] args) {
        return new ArrayList<>();
    }
}
