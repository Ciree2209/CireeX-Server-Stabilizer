package com.cireex.stabilizer.services.advanced;

import com.cireex.stabilizer.StabilizerPlugin;
import com.cireex.stabilizer.core.StabilizerService;
import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * manages CPU budgets for plugins based on priority
 */
public class PluginBudgetManager implements StabilizerService {

    private final StabilizerPlugin plugin;

    private final Set<String> criticalPlugins = Collections.newSetFromMap(new ConcurrentHashMap<>());
    private final Set<String> highPriorityPlugins = Collections.newSetFromMap(new ConcurrentHashMap<>());
    private final Set<String> lowPriorityPlugins = Collections.newSetFromMap(new ConcurrentHashMap<>());

    private final Map<String, PluginBudget> pluginBudgets = new ConcurrentHashMap<>();

    private boolean enabled;

    public PluginBudgetManager(StabilizerPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public void enable() {
        enabled = plugin.getConfig().getBoolean("budgets.enabled", true);

        if (!enabled) {
            plugin.getLogger().info("Plugin budgeting disabled in config");
            return;
        }

        plugin.getLogger().info("Starting plugin budget manager...");

        loadPriorityClassifications();

        for (Plugin p : Bukkit.getPluginManager().getPlugins()) {
            initializePluginBudget(p.getName());
        }

        plugin.getLogger().info(String.format("Plugin priorities: %d critical, %d high, %d low",
                criticalPlugins.size(), highPriorityPlugins.size(), lowPriorityPlugins.size()));

        Bukkit.getScheduler().runTaskTimer(plugin, this::adjustBudgets, 600L, 600L);
    }

    @Override
    public void disable() {
        criticalPlugins.clear();
        highPriorityPlugins.clear();
        lowPriorityPlugins.clear();
        pluginBudgets.clear();
    }

    @Override
    public void reload() {
        criticalPlugins.clear();
        highPriorityPlugins.clear();
        lowPriorityPlugins.clear();
        loadPriorityClassifications();
    }

    private void loadPriorityClassifications() {
        List<String> critical = plugin.getConfig().getStringList("budgets.priorities.critical");
        List<String> high = plugin.getConfig().getStringList("budgets.priorities.high");
        List<String> low = plugin.getConfig().getStringList("budgets.priorities.low");

        if (critical.isEmpty()) {
            critical = Arrays.asList("BedWars", "Practice", "QueueSystem", "CombatEngine", "MatchManager");
        }

        criticalPlugins.addAll(critical);
        highPriorityPlugins.addAll(high);
        lowPriorityPlugins.addAll(low);
    }

    private void initializePluginBudget(String pluginName) {
        PluginPriority priority = getPluginPriority(pluginName);
        PluginBudget budget = new PluginBudget(pluginName, priority);
        pluginBudgets.put(pluginName, budget);
    }

    private PluginPriority getPluginPriority(String pluginName) {
        if (criticalPlugins.contains(pluginName)) {
            return PluginPriority.CRITICAL;
        }
        if (highPriorityPlugins.contains(pluginName)) {
            return PluginPriority.HIGH;
        }
        if (lowPriorityPlugins.contains(pluginName)) {
            return PluginPriority.LOW;
        }

        String lowerName = pluginName.toLowerCase();
        for (String critical : criticalPlugins) {
            if (lowerName.contains(critical.toLowerCase())) {
                return PluginPriority.CRITICAL;
            }
        }
        for (String high : highPriorityPlugins) {
            if (lowerName.contains(high.toLowerCase())) {
                return PluginPriority.HIGH;
            }
        }
        for (String low : lowPriorityPlugins) {
            if (lowerName.contains(low.toLowerCase())) {
                return PluginPriority.LOW;
            }
        }

        return PluginPriority.NORMAL;
    }

    private void adjustBudgets() {
        if (!enabled) {
            return;
        }

        double currentTPS = plugin.getPerformanceMonitor().getCurrentTPS();

        ThrottleLevel throttleLevel;
        if (currentTPS >= 19.8) {
            throttleLevel = ThrottleLevel.NONE;
        } else if (currentTPS >= 19.5) {
            throttleLevel = ThrottleLevel.LIGHT;
        } else if (currentTPS >= 19.0) {
            throttleLevel = ThrottleLevel.MODERATE;
        } else {
            throttleLevel = ThrottleLevel.AGGRESSIVE;
        }

        for (PluginBudget budget : pluginBudgets.values()) {
            budget.updateThrottleLevel(throttleLevel);
        }

        if (plugin.getConfigManager().isDebugEnabled()) {
            plugin.getLogger().info("Budget Manager: TPS=" + String.format("%.2f", currentTPS) +
                    ", Throttle=" + throttleLevel);
        }
    }

    public boolean shouldThrottle(String pluginName) {
        if (!enabled) {
            return false;
        }

        PluginBudget budget = pluginBudgets.get(pluginName);
        if (budget == null) {
            return plugin.getPerformanceMonitor().getCurrentTPS() < 19.5;
        }

        return budget.shouldThrottle();
    }

    public PluginPriority getPriority(String pluginName) {
        PluginBudget budget = pluginBudgets.get(pluginName);
        return budget != null ? budget.priority : PluginPriority.NORMAL;
    }

    public Map<String, PluginBudget> getAllBudgets() {
        return new HashMap<>(pluginBudgets);
    }

    public enum PluginPriority {
        CRITICAL,
        HIGH,
        NORMAL,
        LOW;

        public String getDisplayName() {
            return name().charAt(0) + name().substring(1).toLowerCase();
        }
    }

    private enum ThrottleLevel {
        NONE,
        LIGHT,
        MODERATE,
        AGGRESSIVE;
    }

/**
 * budget tracking per plugin
 */
    public static class PluginBudget {
        private final String pluginName;
        private final PluginPriority priority;
        private ThrottleLevel currentThrottle = ThrottleLevel.NONE;

        public PluginBudget(String pluginName, PluginPriority priority) {
            this.pluginName = pluginName;
            this.priority = priority;
        }

        public void updateThrottleLevel(ThrottleLevel level) {
            this.currentThrottle = level;
        }

        public boolean shouldThrottle() {
            switch (priority) {
                case CRITICAL:
                    return false;

                case HIGH:
                    return currentThrottle == ThrottleLevel.AGGRESSIVE;

                case NORMAL:
                    return currentThrottle == ThrottleLevel.MODERATE ||
                            currentThrottle == ThrottleLevel.AGGRESSIVE;

                case LOW:
                    return currentThrottle != ThrottleLevel.NONE;

                default:
                    return false;
            }
        }

        public String getPluginName() {
            return pluginName;
        }

        public PluginPriority getPriority() {
            return priority;
        }

        public ThrottleLevel getCurrentThrottle() {
            return currentThrottle;
        }
    }
}
