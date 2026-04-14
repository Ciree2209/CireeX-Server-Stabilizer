package com.cireex.stabilizer.commands.subcommands;

import com.cireex.stabilizer.StabilizerPlugin;
import com.cireex.stabilizer.commands.StabilizerCommand;
import com.cireex.stabilizer.util.MessageUtil;
import org.bukkit.command.CommandSender;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

// /stabilizer throttle
public class ThrottleCommand implements StabilizerCommand.SubCommand {

    private final StabilizerPlugin plugin;

    public ThrottleCommand(StabilizerPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public void execute(CommandSender sender, String[] args) {
        if (!sender.hasPermission("stabilizer.control")) {
            MessageUtil.sendError(sender, "No permission!");
            return;
        }

        if (args.length == 0) {
            // Show current status
            boolean enabled = plugin.getThrottleController().isEnabled();
            boolean active = plugin.getThrottleController().isThrottling();

            MessageUtil.send(sender, "&7Throttling: " + (enabled ? "&aEnabled" : "&cDisabled"));
            if (active) {
                MessageUtil.send(sender, "&7Status: &c&lACTIVE &7(Stage " +
                        plugin.getThrottleController().getCurrentStage() + ")");
            } else {
                MessageUtil.send(sender, "&7Status: &a&lNORMAL");
            }
            return;
        }

        String action = args[0].toLowerCase();

        if (action.equals("on") || action.equals("enable")) {
            plugin.getThrottleController().setEnabled(true);
            MessageUtil.sendSuccess(sender, "Dynamic throttling enabled");
        } else if (action.equals("off") || action.equals("disable")) {
            plugin.getThrottleController().setEnabled(false);
            MessageUtil.sendSuccess(sender, "Dynamic throttling disabled");
        } else {
            MessageUtil.sendError(sender, "Usage: /stabilizer throttle <on|off>");
        }
    }

    @Override
    public String getName() {
        return "throttle";
    }

    @Override
    public List<String> getAliases() {
        return Arrays.asList("thr");
    }

    @Override
    public List<String> tabComplete(CommandSender sender, String[] args) {
        if (args.length == 1) {
            return Arrays.asList("on", "off", "enable", "disable");
        }
        return new ArrayList<>();
    }
}
