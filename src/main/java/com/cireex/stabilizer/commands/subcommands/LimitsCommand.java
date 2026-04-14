package com.cireex.stabilizer.commands.subcommands;

import com.cireex.stabilizer.StabilizerPlugin;
import com.cireex.stabilizer.commands.StabilizerCommand;
import com.cireex.stabilizer.util.MessageUtil;
import org.bukkit.command.CommandSender;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

// /stabilizer limits
public class LimitsCommand implements StabilizerCommand.SubCommand {

    private final StabilizerPlugin plugin;

    public LimitsCommand(StabilizerPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public void execute(CommandSender sender, String[] args) {
        MessageUtil.sendHeader(sender, "Current Limits & Thresholds");

        // TPS thresholds
        MessageUtil.send(sender, "&b&lTPS Thresholds:");
        MessageUtil.send(sender, "  &7Target: &e" + plugin.getConfigManager().getTargetTPS());
        MessageUtil.send(sender, "  &7Warning: &e" + plugin.getConfigManager().getWarningTPS());
        MessageUtil.send(sender, "  &7Critical: &e" + plugin.getConfigManager().getCriticalTPS());

        MessageUtil.send(sender, "");

        // MSPT thresholds
        MessageUtil.send(sender, "&b&lMSPT Thresholds:");
        MessageUtil.send(sender, "  &7Warning: &e" + plugin.getConfigManager().getWarningMSPT() + "ms");
        MessageUtil.send(sender, "  &7Critical: &e" + plugin.getConfigManager().getCriticalMSPT() + "ms");
        MessageUtil.send(sender, "  &7Spike: &e" + plugin.getConfigManager().getSpikeMSPT() + "ms");

        MessageUtil.send(sender, "");

        // Entity limits (default world)
        MessageUtil.send(sender, "&b&lEntity Limits (default):");
        MessageUtil.send(sender, "  &7Living: &e" + plugin.getConfigManager().getEntityLimit("living", "world"));
        MessageUtil.send(sender, "  &7Items: &e" + plugin.getConfigManager().getEntityLimit("items", "world"));
        MessageUtil.send(sender,
                "  &7Armor Stands: &e" + plugin.getConfigManager().getEntityLimit("armor-stands", "world"));

        MessageUtil.send(sender, "");

        // Mob stacking
        if (plugin.getConfigManager().isMobStackingEnabled()) {
            MessageUtil.send(sender, "&b&lMob Stacking:");
            MessageUtil.send(sender, "  &7Max Stack: &e" + plugin.getConfigManager().getMaxStackSize());
            MessageUtil.send(sender, "  &7Merge Radius: &e" + plugin.getConfigManager().getMergeRadius() + " blocks");
        }

        MessageUtil.sendDivider(sender);
    }

    @Override
    public String getName() {
        return "limits";
    }

    @Override
    public List<String> getAliases() {
        return Arrays.asList("limit", "caps");
    }

    @Override
    public List<String> tabComplete(CommandSender sender, String[] args) {
        return new ArrayList<>();
    }
}
