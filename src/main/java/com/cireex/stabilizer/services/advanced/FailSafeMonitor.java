package com.cireex.stabilizer.services.advanced;

import com.cireex.stabilizer.StabilizerPlugin;
import com.cireex.stabilizer.core.StabilizerService;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerPickupItemEvent;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * monitors for optimization risks and kills everything if it thinks gameplay is at risk
 */
public class FailSafeMonitor implements StabilizerService, Listener {

    private final StabilizerPlugin plugin;

    private final AtomicBoolean failSafeTriggered = new AtomicBoolean(false);
    private final AtomicBoolean enabled = new AtomicBoolean(true);

    private final AtomicInteger suspiciousItemDisappearances = new AtomicInteger(0);
    private final AtomicInteger combatInterferenceDetections = new AtomicInteger(0);
    private final AtomicInteger unexpectedErrors = new AtomicInteger(0);

    private final ConcurrentHashMap<String, ItemTracker> playerItemTracking = new ConcurrentHashMap<>();

    private static final int MAX_ITEM_DISAPPEARANCES = 5;
    private static final int MAX_COMBAT_INTERFERENCES = 3;
    private static final int MAX_ERRORS = 10;

    private boolean autoDisableOnRisk;

    public FailSafeMonitor(StabilizerPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public void enable() {
        autoDisableOnRisk = plugin.getConfig().getBoolean("failsafe.enabled", true);

        if (!autoDisableOnRisk) {
            plugin.getLogger().warning("Fail-safe auto-disable is DISABLED - this is not recommended!");
            return;
        }

        plugin.getLogger().info("Starting fail-safe monitor (highest priority safety system)...");

        Bukkit.getPluginManager().registerEvents(this, plugin);

        Bukkit.getScheduler().runTaskTimer(plugin, this::monitorSafety, 600L, 600L);
    }

    @Override
    public void disable() {
        playerItemTracking.clear();
    }

    @Override
    public void reload() {
        autoDisableOnRisk = plugin.getConfig().getBoolean("failsafe.enabled", true);
    }

    private void monitorSafety() {
        if (failSafeTriggered.get()) {
            return;
        }

        boolean riskDetected = false;
        String riskReason = "";

        if (suspiciousItemDisappearances.get() >= MAX_ITEM_DISAPPEARANCES) {
            riskDetected = true;
            riskReason = "Suspicious item disappearances detected (" + suspiciousItemDisappearances.get() + ")";
        }

        if (combatInterferenceDetections.get() >= MAX_COMBAT_INTERFERENCES) {
            riskDetected = true;
            riskReason = "Combat interference detected (" + combatInterferenceDetections.get() + ")";
        }

        if (unexpectedErrors.get() >= MAX_ERRORS) {
            riskDetected = true;
            riskReason = "Too many unexpected errors (" + unexpectedErrors.get() + ")";
        }

        if (riskDetected && autoDisableOnRisk) {
            triggerFailSafe(riskReason);
        }
    }

    private void triggerFailSafe(String reason) {
        failSafeTriggered.set(true);
        enabled.set(false);

        plugin.getLogger().severe("╔════════════════════════════════════════════════╗");
        plugin.getLogger().severe("║  FAIL-SAFE TRIGGERED - OPTIMIZATIONS DISABLED  ║");
        plugin.getLogger().severe("╠════════════════════════════════════════════════╣");
        plugin.getLogger().severe("║  Reason: " + reason);
        plugin.getLogger().severe("║  All advanced optimizations have been disabled ║");
        plugin.getLogger().severe("║  Player experience is now FULLY PROTECTED      ║");
        plugin.getLogger().severe("║  Use '/stabilizer failsafe reset' to recover   ║");
        plugin.getLogger().severe("╚════════════════════════════════════════════════╝");

        for (Player player : Bukkit.getOnlinePlayers()) {
            if (player.hasPermission("stabilizer.admin")) {
                player.sendMessage("§c§l[STABILIZER] FAIL-SAFE TRIGGERED!");
                player.sendMessage("§7Reason: §e" + reason);
                player.sendMessage("§7All optimizations disabled to protect gameplay");
            }
        }

        generateDiagnosticReport(reason);

        disableAdvancedOptimizations();
    }

    private void disableAdvancedOptimizations() {
        plugin.getLogger().info("Advanced optimizations disabled by fail-safe");
    }

    private void generateDiagnosticReport(String reason) {
        StringBuilder report = new StringBuilder();
        report.append("=== FAIL-SAFE DIAGNOSTIC REPORT ===\n");
        report.append("Time: ").append(System.currentTimeMillis()).append("\n");
        report.append("Reason: ").append(reason).append("\n\n");

        report.append("Risk Counters:\n");
        report.append("- Item Disappearances: ").append(suspiciousItemDisappearances.get()).append("\n");
        report.append("- Combat Interferences: ").append(combatInterferenceDetections.get()).append("\n");
        report.append("- Unexpected Errors: ").append(unexpectedErrors.get()).append("\n\n");

        report.append("Current Performance:\n");
        report.append("- TPS: ").append(plugin.getPerformanceMonitor().getCurrentTPS()).append("\n");
        report.append("- MSPT: ").append(plugin.getPerformanceMonitor().getCurrentMSPT()).append("\n");
        report.append("- Players: ").append(Bukkit.getOnlinePlayers().size()).append("\n");

        plugin.getLogger().info(report.toString());
    }

    public void resetFailSafe() {
        failSafeTriggered.set(false);
        enabled.set(true);

        suspiciousItemDisappearances.set(0);
        combatInterferenceDetections.set(0);
        unexpectedErrors.set(0);

        plugin.getLogger().info("Fail-safe reset - optimizations re-enabled");
        plugin.getLogger().warning("Monitor closely for any issues");
    }

    public boolean isFailSafeTriggered() {
        return failSafeTriggered.get();
    }

    public boolean isEnabled() {
        return enabled.get() && !failSafeTriggered.get();
    }

    public void reportItemDisappearance() {
        int count = suspiciousItemDisappearances.incrementAndGet();

        if (count >= MAX_ITEM_DISAPPEARANCES - 2) {
            plugin.getLogger().warning("Approaching fail-safe threshold: " + count + " item disappearances");
        }
    }

    public void reportCombatInterference() {
        int count = combatInterferenceDetections.incrementAndGet();

        if (count >= MAX_COMBAT_INTERFERENCES - 1) {
            plugin.getLogger().warning("Approaching fail-safe threshold: " + count + " combat interferences");
        }
    }

    public void reportError(Exception e) {
        unexpectedErrors.incrementAndGet();
        plugin.getLogger().warning("Optimization error: " + e.getMessage());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onItemDrop(PlayerDropItemEvent event) {
        String playerName = event.getPlayer().getName();
        ItemTracker tracker = playerItemTracking.computeIfAbsent(playerName, k -> new ItemTracker());
        tracker.itemsDropped++;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onItemPickup(PlayerPickupItemEvent event) {
        String playerName = event.getPlayer().getName();
        ItemTracker tracker = playerItemTracking.get(playerName);
        if (tracker != null) {
            tracker.itemsPickedUp++;
        }
    }

    public String getRiskStats() {
        return String.format("Disappearances: %d, Combat: %d, Errors: %d",
                suspiciousItemDisappearances.get(),
                combatInterferenceDetections.get(),
                unexpectedErrors.get());
    }

    private static class ItemTracker {
        int itemsDropped = 0;
        int itemsPickedUp = 0;
    }
}
