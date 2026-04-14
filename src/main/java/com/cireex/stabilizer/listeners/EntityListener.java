package com.cireex.stabilizer.listeners;

import com.cireex.stabilizer.StabilizerPlugin;
import com.cireex.stabilizer.util.SafetyValidator;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.*;

/**
 * Entity event listener
 * Tracks entity events for safety and optimization
 */
public class EntityListener implements Listener {

    private final StabilizerPlugin plugin;

    public EntityListener(StabilizerPlugin plugin) {
        this.plugin = plugin;
    }

    /**
     * Handle entity damage - mark in combat and unstack mobs
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEntityDamage(EntityDamageEvent event) {
        if (event.getEntity() instanceof LivingEntity) {
            LivingEntity entity = (LivingEntity) event.getEntity();

            // Mark in combat
            SafetyValidator.markInCombat(entity);

            // Unstack if mob is stacked
            if (!(entity instanceof Player) && plugin.getConfigManager().isMobStackingEnabled()) {
                plugin.getMobStacker().unstackMob(entity);
            }
        }
    }

    /**
     * Handle entity damage by entity - mark both in combat
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEntityDamageByEntity(EntityDamageByEntityEvent event) {
        // Mark damaged entity
        SafetyValidator.markInCombat(event.getEntity());

        // Mark damager
        SafetyValidator.markInCombat(event.getDamager());
    }

    /**
     * Handle entity target - unstack when targeted
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEntityTarget(EntityTargetEvent event) {
        if (event.getTarget() instanceof LivingEntity) {
            LivingEntity target = (LivingEntity) event.getTarget();
            SafetyValidator.markInCombat(target);

            // Unstack if targeted
            if (!(target instanceof Player) && plugin.getConfigManager().isMobStackingEnabled()) {
                plugin.getMobStacker().unstackMob(target);
            }
        }

        if (event.getEntity() instanceof LivingEntity) {
            LivingEntity entity = (LivingEntity) event.getEntity();
            SafetyValidator.markInCombat(entity);
        }
    }

    /**
     * Track spawn attempts for throttling
     */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = false)
    public void onCreatureSpawn(CreatureSpawnEvent event) {
        // Check if throttling is active
        if (plugin.getThrottleController().isThrottling()) {
            // Get spawn reduction multiplier
            double multiplier = plugin.getThrottleController().getMobSpawnMultiplier();

            // Cancel spawn based on multiplier (simple probability)
            if (Math.random() > multiplier) {
                event.setCancelled(true);
            }
        }
    }
}
