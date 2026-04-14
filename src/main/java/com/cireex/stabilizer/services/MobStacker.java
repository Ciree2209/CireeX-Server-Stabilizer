package com.cireex.stabilizer.services;

import com.cireex.stabilizer.StabilizerPlugin;
import com.cireex.stabilizer.core.StabilizerService;
import com.cireex.stabilizer.util.SafetyValidator;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.metadata.FixedMetadataValue;
import org.bukkit.scheduler.BukkitTask;

/**
 * stacks nearby mobs to keep entity count low
 */
public class MobStacker implements StabilizerService {

    private final StabilizerPlugin plugin;
    private BukkitTask stackTask;

    private static final String STACK_SIZE_KEY = "stabilizer_stack_size";

    public MobStacker(StabilizerPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public void enable() {
        if (!plugin.getConfigManager().isMobStackingEnabled()) {
            plugin.getLogger().info("Mob stacking is disabled in config");
            return;
        }

        plugin.getLogger().info("Starting mob stacking...");

        // run every 5s
        stackTask = Bukkit.getScheduler().runTaskTimer(plugin, this::performStacking, 100L, 100L);
    }

    @Override
    public void disable() {
        if (stackTask != null) {
            stackTask.cancel();
        }
    }

    @Override
    public void reload() {
        disable();
        enable();
    }

    private void performStacking() {
        int stackedCount = 0;

        for (World world : Bukkit.getWorlds()) {
            if (plugin.getConfigManager().isWorldProtected(world.getName())) {
                continue;
            }

            for (Entity entity : world.getEntities()) {
                if (entity instanceof LivingEntity && !(entity instanceof org.bukkit.entity.Player)) {
                    LivingEntity mob = (LivingEntity) entity;

                    if (tryStackMob(mob)) {
                        stackedCount++;
                    }
                }
            }
        }

        if (stackedCount > 0 && plugin.getConfigManager().shouldLogAllActions()) {
            plugin.getLogger().info("Stacked " + stackedCount + " mobs");
        }
    }

    private boolean tryStackMob(LivingEntity mob) {
        if (isStackedMob(mob)) {
            return false;
        }

        double radius = plugin.getConfigManager().getMergeRadius();

        for (Entity nearby : mob.getNearbyEntities(radius, radius, radius)) {
            if (nearby instanceof LivingEntity && nearby.getType() == mob.getType()) {
                LivingEntity target = (LivingEntity) nearby;

                if (SafetyValidator.canStack(mob, target)) {
                    return stackMobs(target, mob);
                }
            }
        }

        return false;
    }

    // merges 'toStack' into 'base' and kills 'toStack'
    private boolean stackMobs(LivingEntity base, LivingEntity toStack) {
        int maxStackSize = plugin.getConfigManager().getMaxStackSize();

        int baseStackSize = getStackSize(base);
        int toStackSize = getStackSize(toStack);

        if (baseStackSize + toStackSize > maxStackSize) {
            return false;
        }

        int newStackSize = baseStackSize + toStackSize;
        setStackSize(base, newStackSize);

        toStack.remove();
        return true;
    }

    private int getStackSize(LivingEntity mob) {
        if (mob.hasMetadata(STACK_SIZE_KEY)) {
            return mob.getMetadata(STACK_SIZE_KEY).get(0).asInt();
        }
        return 1;
    }

    private void setStackSize(LivingEntity mob, int size) {
        mob.setMetadata(STACK_SIZE_KEY, new FixedMetadataValue(plugin, size));

        if (size > 1) {
            String typeName = mob.getType().name().replace("_", " ");
            mob.setCustomName("§e" + typeName + " §7x" + size);
            mob.setCustomNameVisible(true);
        } else {
            mob.setCustomName(null);
            mob.setCustomNameVisible(false);
        }
    }

    private boolean isStackedMob(LivingEntity mob) {
        return mob.hasMetadata(STACK_SIZE_KEY);
    }

    // unstack when damaged or targeted
    public void unstackMob(LivingEntity mob) {
        int stackSize = getStackSize(mob);

        if (stackSize <= 1) {
            return;
        }

        setStackSize(mob, stackSize - 1);

        LivingEntity newMob = (LivingEntity) mob.getWorld().spawnEntity(mob.getLocation(), mob.getType());

        newMob.setMaxHealth(mob.getMaxHealth());
        newMob.setHealth(mob.getHealth());
    }
}
