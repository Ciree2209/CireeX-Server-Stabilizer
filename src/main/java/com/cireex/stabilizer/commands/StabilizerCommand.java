package com.cireex.stabilizer.commands;

import com.cireex.stabilizer.StabilizerPlugin;
import com.cireex.stabilizer.commands.subcommands.*;
import com.cireex.stabilizer.util.MessageUtil;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;

import java.util.*;

// main command handler for /stabilizer - routes everything to subcommands
public class StabilizerCommand implements CommandExecutor, TabCompleter {

    private final StabilizerPlugin plugin;
    private final Map<String, SubCommand> subCommands;

    public StabilizerCommand(StabilizerPlugin plugin) {
        this.plugin = plugin;
        this.subCommands = new HashMap<>();

        registerSubCommand(new StatusCommand(plugin));
        registerSubCommand(new EntitiesCommand(plugin));
        registerSubCommand(new ChunksCommand(plugin));
        registerSubCommand(new CleanupCommand(plugin));
        registerSubCommand(new ThrottleCommand(plugin));
        registerSubCommand(new ProfileCommand(plugin));
        registerSubCommand(new ReportCommand(plugin));
        registerSubCommand(new ReloadCommand(plugin));
        registerSubCommand(new DebugCommand(plugin));
        registerSubCommand(new LimitsCommand(plugin));
        registerSubCommand(new ResetCommand(plugin));

        // Advanced features
        registerAdvancedCommand("zones", new com.cireex.stabilizer.commands.subcommands.ZonesCommand(plugin));
        registerAdvancedCommand("predict", new com.cireex.stabilizer.commands.subcommands.PredictCommand(plugin));
        registerAdvancedCommand("budgets", new com.cireex.stabilizer.commands.subcommands.BudgetsCommand(plugin));
        registerAdvancedCommand("isolate", new com.cireex.stabilizer.commands.subcommands.IsolateCommand(plugin));
        registerAdvancedCommand("batch", new com.cireex.stabilizer.commands.subcommands.BatchCommand(plugin));
        registerAdvancedCommand("failsafe", new com.cireex.stabilizer.commands.subcommands.FailSafeCommand(plugin));
        registerAdvancedCommand("history", new com.cireex.stabilizer.commands.subcommands.HistoryCommand(plugin));
        registerAdvancedCommand("worldrules", new com.cireex.stabilizer.commands.subcommands.WorldRulesCommand(plugin));

        registerAdvancedCommand("microtick", new com.cireex.stabilizer.commands.subcommands.MicroTickCommand(plugin));
        registerAdvancedCommand("heatmap", new com.cireex.stabilizer.commands.subcommands.HeatMapCommand(plugin));
        registerAdvancedCommand("preload", new com.cireex.stabilizer.commands.subcommands.PreloadCommand(plugin));
        registerAdvancedCommand("cascade", new com.cireex.stabilizer.commands.subcommands.CascadeCommand(plugin));
        registerAdvancedCommand("smooth", new com.cireex.stabilizer.commands.subcommands.SmoothCommand(plugin));

        registerAdvancedCommand("tickvirtual",
                new com.cireex.stabilizer.commands.subcommands.TickVirtualCommand(plugin));
        registerAdvancedCommand("pool", new com.cireex.stabilizer.commands.subcommands.PoolCommand(plugin));
        registerAdvancedCommand("prewarm", new com.cireex.stabilizer.commands.subcommands.PrewarmCommand(plugin));
        registerAdvancedCommand("packets", new com.cireex.stabilizer.commands.subcommands.PacketsCommand(plugin));
        registerAdvancedCommand("autotune", new com.cireex.stabilizer.commands.subcommands.AutoTuneCommand(plugin));

        // Combat smoothness layer
        registerAdvancedCommand("combat", new com.cireex.stabilizer.commands.subcommands.CombatCommand(plugin));
        registerAdvancedCommand("hitsmooth", new com.cireex.stabilizer.commands.subcommands.HitSmoothCommand(plugin));
    }

    private void registerSubCommand(SubCommand subCommand) {
        subCommands.put(subCommand.getName().toLowerCase(), subCommand);
        for (String alias : subCommand.getAliases()) {
            subCommands.put(alias.toLowerCase(), subCommand);
        }
    }

    private void registerAdvancedCommand(String name, final Object cmd) {
        subCommands.put(name.toLowerCase(), new SubCommand() {
            @Override
            public void execute(CommandSender sender, String[] args) {
                try {
                    cmd.getClass().getMethod("execute", CommandSender.class, String[].class)
                            .invoke(cmd, sender, args);
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }

            @Override
            public String getName() {
                return name;
            }

            @Override
            public List<String> getAliases() {
                return new ArrayList<>();
            }

            @Override
            public List<String> tabComplete(CommandSender sender, String[] args) {
                try {
                    return (List<String>) cmd.getClass()
                            .getMethod("tabComplete", CommandSender.class, String[].class)
                            .invoke(cmd, sender, args);
                } catch (Exception e) {
                    return new ArrayList<>();
                }
            }
        });
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("stabilizer.admin")) {
            MessageUtil.sendError(sender, "No permission!");
            return true;
        }

        if (args.length == 0) {
            sendHelp(sender);
            return true;
        }

        String subCommandName = args[0].toLowerCase();
        SubCommand subCommand = subCommands.get(subCommandName);

        if (subCommand == null) {
            MessageUtil.sendError(sender, "Unknown subcommand: " + args[0]);
            sendHelp(sender);
            return true;
        }

        String[] subArgs = Arrays.copyOfRange(args, 1, args.length);
        subCommand.execute(sender, subArgs);

        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            List<String> completions = new ArrayList<>();
            String partial = args[0].toLowerCase();

            for (String name : subCommands.keySet()) {
                if (name.startsWith(partial)) {
                    completions.add(name);
                }
            }

            Collections.sort(completions);
            return completions;
        }

        if (args.length > 1) {
            SubCommand subCommand = subCommands.get(args[0].toLowerCase());
            if (subCommand != null) {
                return subCommand.tabComplete(sender, Arrays.copyOfRange(args, 1, args.length));
            }
        }

        return new ArrayList<>();
    }

    private void sendHelp(CommandSender sender) {
        MessageUtil.sendHeader(sender, "CireeX Server Stabilizer");
        MessageUtil.send(sender, "&b/stabilizer status &7- View performance status");
        MessageUtil.send(sender, "&b/stabilizer entities &7- Entity breakdown");
        MessageUtil.send(sender, "&b/stabilizer chunks &7- Loaded chunks overview");
        MessageUtil.send(sender, "&b/stabilizer cleanup &7- Manual cleanup");
        MessageUtil.send(sender, "&b/stabilizer throttle <on|off> &7- Toggle throttling");
        MessageUtil.send(sender, "&b/stabilizer profile &7- Top lag sources");
        MessageUtil.send(sender, "&b/stabilizer report &7- Generate report");
        MessageUtil.send(sender, "&b/stabilizer reload &7- Reload config");
        MessageUtil.send(sender, "&b/stabilizer debug &7- Toggle debug mode");
        MessageUtil.send(sender, "§b/stabilizer limits §7- View limits");
        MessageUtil.send(sender, "§b/stabilizer reset §7- Reset controllers");
        MessageUtil.send(sender, "");
        MessageUtil.send(sender, "§3Advanced Commands:");
        MessageUtil.send(sender, "§b/stabilizer zones §7- Zone classifications");
        MessageUtil.send(sender, "§b/stabilizer predict §7- Performance predictions");
        MessageUtil.send(sender, "§b/stabilizer budgets §7- Plugin CPU budgets");
        MessageUtil.send(sender, "§b/stabilizer isolate §7- Isolated lag sources");
        MessageUtil.send(sender, "§b/stabilizer batch §7- Batch queue status");
        MessageUtil.send(sender, "§b/stabilizer failsafe §7- Fail-safe status/reset");
        MessageUtil.send(sender, "§b/stabilizer history §7- Performance history");
        MessageUtil.send(sender, "§b/stabilizer worldrules §7- Per-world rules");
        MessageUtil.sendDivider(sender);
    }

    public interface SubCommand {
        void execute(CommandSender sender, String[] args);

        String getName();

        List<String> getAliases();

        List<String> tabComplete(CommandSender sender, String[] args);
    }
}
