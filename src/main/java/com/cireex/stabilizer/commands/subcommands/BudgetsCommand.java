package com.cireex.stabilizer.commands.subcommands;

import com.cireex.stabilizer.StabilizerPlugin;
import com.cireex.stabilizer.services.advanced.PluginBudgetManager;
import com.cireex.stabilizer.util.MessageUtil;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

// /stabilizer budgets
public class BudgetsCommand {

    private final StabilizerPlugin plugin;

    public BudgetsCommand(StabilizerPlugin plugin) {
        this.plugin = plugin;
    }

    public boolean execute(CommandSender sender, String[] args) {
        PluginBudgetManager budgetManager = plugin.getPluginBudgetManager();

        if (budgetManager == null) {
            sender.sendMessage(MessageUtil.error("Plugin budget manager is not enabled"));
            return true;
        }

        sender.sendMessage(MessageUtil.success("═══ Plugin CPU Budgets ═══"));
        sender.sendMessage("");

        Map<String, PluginBudgetManager.PluginBudget> budgets = budgetManager.getAllBudgets();

        // Group by priority
        Map<PluginBudgetManager.PluginPriority, List<PluginBudgetManager.PluginBudget>> grouped = budgets.values()
                .stream()
                .collect(Collectors.groupingBy(PluginBudgetManager.PluginBudget::getPriority));

        // Show each priority level
        showPriorityGroup(sender, "CRITICAL (Never Throttled)",
                grouped.get(PluginBudgetManager.PluginPriority.CRITICAL), "§c");

        showPriorityGroup(sender, "HIGH (Throttle < 19.0 TPS)",
                grouped.get(PluginBudgetManager.PluginPriority.HIGH), "§6");

        showPriorityGroup(sender, "NORMAL (Throttle < 19.5 TPS)",
                grouped.get(PluginBudgetManager.PluginPriority.NORMAL), "§e");

        showPriorityGroup(sender, "LOW (Throttle < 19.8 TPS)",
                grouped.get(PluginBudgetManager.PluginPriority.LOW), "§7");

        // Show current throttle status
        double currentTPS = plugin.getPerformanceMonitor().getCurrentTPS();
        sender.sendMessage("");
        sender.sendMessage(String.format(MessageUtil.info("Current TPS: %.2f"), currentTPS));

        return true;
    }

    private void showPriorityGroup(CommandSender sender, String title,
            List<PluginBudgetManager.PluginBudget> budgets, String color) {
        if (budgets == null || budgets.isEmpty()) {
            return;
        }

        sender.sendMessage(color + title + MessageUtil.RESET);

        for (PluginBudgetManager.PluginBudget budget : budgets) {
            String throttled = budget.shouldThrottle() ? " §c[THROTTLED]" : "";
            sender.sendMessage(String.format("  • %s%s", budget.getPluginName(), throttled));
        }

        sender.sendMessage("");
    }

    public List<String> tabComplete(CommandSender sender, String[] args) {
        return new ArrayList<>();
    }
}
