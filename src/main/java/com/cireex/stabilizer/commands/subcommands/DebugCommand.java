package com.cireex.stabilizer.commands.subcommands;

import com.cireex.stabilizer.StabilizerPlugin;
import com.cireex.stabilizer.commands.StabilizerCommand;
import com.cireex.stabilizer.util.MessageUtil;
import org.bukkit.command.CommandSender;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

// /stabilizer debug
public class DebugCommand implements StabilizerCommand.SubCommand {

    private final StabilizerPlugin plugin;

    public DebugCommand(StabilizerPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public void execute(CommandSender sender, String[] args) {
        if (!sender.hasPermission("stabilizer.admin")) {
            MessageUtil.sendError(sender, "No permission!");
            return;
        }

        boolean currentDebug = plugin.getConfigManager().isDebugEnabled();

        // Toggle debug by updating config
        plugin.getConfig().set("admin.debug.enabled", !currentDebug);
        plugin.saveConfig();
        plugin.reloadConfig();

        if (!currentDebug) {
            MessageUtil.sendSuccess(sender, "Debug mode enabled");
        } else {
            MessageUtil.sendSuccess(sender, "Debug mode disabled");
        }
    }

    @Override
    public String getName() {
        return "debug";
    }

    @Override
    public List<String> getAliases() {
        return Arrays.asList("dbg");
    }

    @Override
    public List<String> tabComplete(CommandSender sender, String[] args) {
        return new ArrayList<>();
    }
}
