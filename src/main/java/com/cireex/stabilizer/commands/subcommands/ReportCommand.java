package com.cireex.stabilizer.commands.subcommands;

import com.cireex.stabilizer.StabilizerPlugin;
import com.cireex.stabilizer.commands.StabilizerCommand;
import com.cireex.stabilizer.util.MessageUtil;
import org.bukkit.command.CommandSender;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

// /stabilizer report
public class ReportCommand implements StabilizerCommand.SubCommand {

    private final StabilizerPlugin plugin;

    public ReportCommand(StabilizerPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public void execute(CommandSender sender, String[] args) {
        MessageUtil.send(sender, "&7Generating performance report...");

        plugin.getSpikeDetector().generateManualReport();

        MessageUtil.sendSuccess(sender, "Report generated successfully!");
        MessageUtil.send(sender, "&7Check: &e" + plugin.getConfigManager().getReportsDirectory());
    }

    @Override
    public String getName() {
        return "report";
    }

    @Override
    public List<String> getAliases() {
        return Arrays.asList("rep");
    }

    @Override
    public List<String> tabComplete(CommandSender sender, String[] args) {
        return new ArrayList<>();
    }
}
