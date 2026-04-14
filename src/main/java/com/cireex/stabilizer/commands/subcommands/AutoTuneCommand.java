package com.cireex.stabilizer.commands.subcommands;

import com.cireex.stabilizer.StabilizerPlugin;
import com.cireex.stabilizer.services.v4.SelfTuningAI;
import com.cireex.stabilizer.util.MessageUtil;
import org.bukkit.command.CommandSender;

import java.util.*;

// /stabilizer autotune
public class AutoTuneCommand {

    private final StabilizerPlugin plugin;

    public AutoTuneCommand(StabilizerPlugin plugin) {
        this.plugin = plugin;
    }

    public void execute(CommandSender sender, String[] args) {
        SelfTuningAI ai = plugin.getSelfTuningAI();

        if (ai == null) {
            MessageUtil.sendError(sender, "Self-Tuning AI is not enabled!");
            return;
        }

        if (args.length > 0 && args[0].equalsIgnoreCase("trigger")) {
            MessageUtil.send(sender, "&aTriggering manual tuning cycle...");
            ai.triggerManualTuning();
            MessageUtil.sendSuccess(sender, "Tuning cycle triggered!");
            return;
        }

        MessageUtil.sendHeader(sender, "Self-Tuning AI Optimizer");

        // Current state
        MessageUtil.send(sender, "&b&l» &3Current State:");
        String state = ai.getCurrentState().name();
        String stateColor = getColorForState(ai.getCurrentState());
        MessageUtil.send(sender, "  &7State: " + stateColor + state);

        if (ai.getCurrentlyTuning() != null) {
            MessageUtil.send(sender, "  &7Currently Tuning: &e" + ai.getCurrentlyTuning());
        }

        MessageUtil.send(sender, "");
        MessageUtil.send(sender, "&b&l» &3Statistics:");
        MessageUtil.send(sender, "  &7Successful Tunings: &a" + ai.getSuccessfulTunings());
        MessageUtil.send(sender, "  &7Failed Tunings: &c" + ai.getFailedTunings());
        MessageUtil.send(sender, "  &7Avg Improvement: &a" +
                String.format("%.2f", ai.getAvgImprovementPercent()) + "%");

        MessageUtil.send(sender, "");
        MessageUtil.send(sender, "&b&l» &3Tuneable Parameters:");
        Map<String, SelfTuningAI.TuneableParameter> params = ai.getParameters();
        int shown = 0;
        for (SelfTuningAI.TuneableParameter param : params.values()) {
            if (shown >= 5) {
                MessageUtil.send(sender, "  &7... and " + (params.size() - 5) + " more");
                break;
            }
            MessageUtil.send(sender, "  &7" + param.name +
                    " &7[&a" + param.successfulTunings + " &7/ &c" + param.failedTunings + "&7]");
            shown++;
        }

        MessageUtil.send(sender, "");
        MessageUtil.send(sender, "&7AI is continuously learning and optimizing server settings");
        MessageUtil.send(sender, "&7Use &b/stabilizer autotune trigger &7to manually trigger tuning");
        MessageUtil.sendDivider(sender);
    }

    private String getColorForState(SelfTuningAI.TuningState state) {
        switch (state) {
            case OBSERVING:
                return "&e";
            case SELECTING:
                return "&b";
            case TESTING:
                return "&a";
            default:
                return "&7";
        }
    }

    public List<String> tabComplete(CommandSender sender, String[] args) {
        if (args.length == 1) {
            return Arrays.asList("trigger");
        }
        return new ArrayList<>();
    }
}
