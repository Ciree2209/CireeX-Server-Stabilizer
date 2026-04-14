package com.cireex.stabilizer.listeners;

import com.cireex.stabilizer.StabilizerPlugin;
import com.cireex.stabilizer.util.SafetyValidator;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.PlayerDeathEvent;

/**
 * Combat event listener
 * Tracks combat for safety validation
 */
public class CombatListener implements Listener {

    private final StabilizerPlugin plugin;

    public CombatListener(StabilizerPlugin plugin) {
        this.plugin = plugin;
    }

    /**
     * Track player combat
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerDamage(EntityDamageByEntityEvent event) {
        if (event.getEntity() instanceof Player) {
            Player player = (Player) event.getEntity();
            SafetyValidator.markInCombat(player);
        }

        if (event.getDamager() instanceof Player) {
            Player damager = (Player) event.getDamager();
            SafetyValidator.markInCombat(damager);
        }
    }

    /**
     * Clean combat tag on death
     */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerDeath(PlayerDeathEvent event) {
        // Combat tag will naturally expire, but we could clean it here if needed
        // For now, let the timer handle it
    }
}
