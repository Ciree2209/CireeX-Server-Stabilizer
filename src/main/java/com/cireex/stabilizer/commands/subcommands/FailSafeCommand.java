package com.cireex.stabilizer.commands.subcommands;

import com.cireex.stabilizer.StabilizerPlugin;
import com.cireex.stabilizer.services.advanced.FailSafeMonitor;
import com.cireex.stabilizer.util.MessageUtil;
import org.bukkit.command.CommandSender;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

// /stabilizer failsafe
public class FailSafeCommand {

    private final StabilizerPlugin plugin;

    public FailSafeCommand(StabilizerPlugin plugin) {
        this.plugin = plugin;
    }

    public boolean execute(CommandSender sender, String[] args) {
        FailSafeMonitor failSafe = plugin.getFailSafeMonitor();

        if (failSafe == null) {
            sender.sendMessage(MessageUtil.error("Fail-safe monitor is not enabled"));
            return true;
        }

        // Handle reset subcommand
        if (args.length > 1 && args[1].equalsIgnoreCase("reset")) {
            if (!sender.hasPermission("stabilizer.admin")) {
                sender.sendMessage(MessageUtil.error("You don't have permission to reset fail-safe"));
                return true;
            }

            failSafe.resetFailSafe();
            sender.sendMessage(MessageUtil.success("Fail-safe reset - optimizations re-enabled"));
            sender.sendMessage(MessageUtil.warning("Monitor closely for any issues"));
            return true;
        }

        // Show status
        sender.sendMessage(MessageUtil.success("═══ Fail-Safe Status ═══"));
        sender.sendMessage("");

        boolean triggered = failSafe.isFailSafeTriggered();
        boolean enabled = failSafe.isEnabled();

        String statusColor = triggered ? "§c" : "§a";
        String status = triggered ? "TRIGGERED - Optimizations DISABLED" : "NORMAL - Optimizations Active";

        sender.sendMessage(String.format("Status: %s%s%s", statusColor, status, MessageUtil.RESET));
        sender.sendMessage(String.format("Enabled: %s%s%s",
                enabled ? "§a" : "§c",
                enabled ? "YES" : "NO",
                MessageUtil.RESET));
        sender.sendMessage("");

        // Risk statistics
        sender.sendMessage(MessageUtil.info("Risk Counters:"));
        sender.sendMessage("  " + failSafe.getRiskStats());
        sender.sendMessage("");

        if (triggered) {
            sender.sendMessage(MessageUtil.warning("Use '/stabilizer failsafe reset' to re-enable"));
        } else {
            sender.sendMessage(MessageUtil.info("All systems operating normally"));
        }

        return true;
    }

    public List<String> tabComplete(CommandSender sender, String[] args) {
        if (args.length == 2) {
            return Arrays.asList("reset");
        }
        return new ArrayList<>();
    }
}
