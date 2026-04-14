package com.cireex.stabilizer.util;

import com.cireex.stabilizer.StabilizerPlugin;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * handles safety checks for entity operations to prevent gameplay disruption
 */
public class SafetyValidator {

    private static final Map<Integer, Long> combatTracker = new ConcurrentHashMap<>();
    private static final long COMBAT_TAG_DURATION = 15000; // 15 seconds

    public static boolean isSafeToRemove(Entity entity) {
        if (entity instanceof Player) {
            return false;
        }

        if (isInCombat(entity)) {
            return false;
        }

        if (entity.getCustomName() != null && !entity.getCustomName().isEmpty()) {
            if (!entity.getCustomName().contains("x")) {
                return false;
            }
        }

        String worldName = entity.getWorld().getName();
        if (StabilizerPlugin.getInstance().getConfigManager().isWorldProtected(worldName)) {
            return false;
        }

        if (isNearPlayers(entity.getLocation())) {
            return false;
        }

        return true;
    }

    public static boolean isInCombat(Entity entity) {
        Long lastCombatTime = combatTracker.get(entity.getEntityId());
        if (lastCombatTime == null) {
            return false;
        }

        long timeSinceCombat = System.currentTimeMillis() - lastCombatTime;
        return timeSinceCombat < COMBAT_TAG_DURATION;
    }

    public static void markInCombat(Entity entity) {
        combatTracker.put(entity.getEntityId(), System.currentTimeMillis());
    }

    public static boolean isNearPlayers(Location location) {
        double radius = StabilizerPlugin.getInstance().getConfigManager().getCombatProtectionRadius();

        for (Entity entity : location.getWorld().getNearbyEntities(location, radius, radius, radius)) {
            if (entity instanceof Player) {
                return true;
            }
        }
        return false;
    }

    public static boolean canStack(LivingEntity entity1, LivingEntity entity2) {
        if (entity1.getType() != entity2.getType()) {
            return false;
        }

        if (isInCombat(entity1) || isInCombat(entity2)) {
            return false;
        }

        if (hasNonStackCustomName(entity1) || hasNonStackCustomName(entity2)) {
            return false;
        }

        if (hasEquipment(entity1) || hasEquipment(entity2)) {
            return false;
        }

        return true;
    }

    private static boolean hasNonStackCustomName(LivingEntity entity) {
        String name = entity.getCustomName();
        if (name == null || name.isEmpty()) {
            return false;
        }
        return !name.contains("x");
    }

    private static boolean hasEquipment(LivingEntity entity) {
        if (entity.getEquipment() == null) {
            return false;
        }

        return entity.getEquipment().getHelmet() != null ||
                entity.getEquipment().getChestplate() != null ||
                entity.getEquipment().getLeggings() != null ||
                entity.getEquipment().getBoots() != null ||
                entity.getEquipment().getItemInHand() != null;
    }

    public static void cleanupCombatTracker() {
        long now = System.currentTimeMillis();
        combatTracker.entrySet().removeIf(entry -> now - entry.getValue() > COMBAT_TAG_DURATION);
    }
}
