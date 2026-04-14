package com.cireex.stabilizer.commands.subcommands;

import com.cireex.stabilizer.StabilizerPlugin;
import com.cireex.stabilizer.commands.StabilizerCommand;
import com.cireex.stabilizer.services.LagProfiler;
import com.cireex.stabilizer.util.MessageUtil;
import org.bukkit.command.CommandSender;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

// /stabilizer profile
public class ProfileCommand implements StabilizerCommand.SubCommand {

    private final StabilizerPlugin plugin;

    public ProfileCommand(StabilizerPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public void execute(CommandSender sender, String[] args) {
        MessageUtil.sendHeader(sender, "Top Lag Sources");

        List<LagProfiler.TaskTiming> topSources = plugin.getLagProfiler().getTopLagSources(10);

        if (topSources.isEmpty()) {
            MessageUtil.send(sender, "&7No lag sources recorded yet");
        } else {
            for (int i = 0; i < topSources.size(); i++) {
                LagProfiler.TaskTiming timing = topSources.get(i);
                MessageUtil.send(sender, String.format("&7%d. &b%s &7- &e%dms total &8(avg: %dms, x%d)",
                        i + 1, timing.getSource(), timing.getTotalTime(), timing.getAverageTime(),
                        timing.getExecutionCount()));
            }
        }

        MessageUtil.sendDivider(sender);
    }

    @Override
    public String getName() {
        return "profile";
    }

    @Override
    public List<String> getAliases() {
        return Arrays.asList("prof", "lag");
    }

    @Override
    public List<String> tabComplete(CommandSender sender, String[] args) {
        return new ArrayList<>();
    }
}
