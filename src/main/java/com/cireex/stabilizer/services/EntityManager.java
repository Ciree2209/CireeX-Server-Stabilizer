package com.cireex.stabilizer.services;

import com.cireex.stabilizer.StabilizerPlugin;
import com.cireex.stabilizer.core.StabilizerService;
import com.cireex.stabilizer.util.SafetyValidator;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.World;
import org.bukkit.entity.*;
import org.bukkit.scheduler.BukkitTask;

import java.util.*;

/**
 * handles per-chunk entity limits and cleanup
 */
public class EntityManager implements StabilizerService {

    private final StabilizerPlugin plugin;
    private BukkitTask cleanupTask;

    private final Map<Chunk, Map<EntityType, Integer>> chunkEntityCounts = new HashMap<>();

    public EntityManager(StabilizerPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public void enable() {
        if (!plugin.getConfigManager().isEntityManagementEnabled()) {
            plugin.getLogger().info("Entity management is disabled in config");
            return;
        }

        plugin.getLogger().info("Starting entity management...");

        int interval = plugin.getConfigManager().getCleanupInterval();
        cleanupTask = Bukkit.getScheduler().runTaskTimer(plugin, this::performCleanup,
                interval, interval);
    }

    @Override
    public void disable() {
        if (cleanupTask != null) {
            cleanupTask.cancel();
        }
        chunkEntityCounts.clear();
    }

    @Override
    public void reload() {
        disable();
        enable();
    }

    public void performCleanup() {
        if (!plugin.getConfigManager().isEntityManagementEnabled()) {
            return;
        }

        int removedCount = 0;

        for (World world : Bukkit.getWorlds()) {
            if (plugin.getConfigManager().isWorldProtected(world.getName())) {
                continue;
            }

            for (Chunk chunk : world.getLoadedChunks()) {
                removedCount += cleanupChunk(chunk);
            }
        }

        if (removedCount > 0 && plugin.getConfigManager().shouldLogAllActions()) {
            plugin.getLogger().info("Cleanup removed " + removedCount + " entities");
        }

        SafetyValidator.cleanupCombatTracker();
    }

    private int cleanupChunk(Chunk chunk) {
        int removed = 0;
        Entity[] entities = chunk.getEntities();

        Map<EntityType, List<Entity>> entityMap = new HashMap<>();
        for (Entity entity : entities) {
            entityMap.computeIfAbsent(entity.getType(), k -> new ArrayList<>()).add(entity);
        }

        for (Map.Entry<EntityType, List<Entity>> entry : entityMap.entrySet()) {
            EntityType type = entry.getKey();
            List<Entity> typeEntities = entry.getValue();

            int limit = getEntityLimit(type, chunk.getWorld().getName());

            if (typeEntities.size() > limit) {
                int toRemove = typeEntities.size() - limit;
                removed += removeOldestSafeEntities(typeEntities, toRemove);
            }
        }

        removed += removeAgedEntities(chunk);

        return removed;
    }

    private int removeOldestSafeEntities(List<Entity> entities, int count) {
        int removed = 0;

        entities.sort(Comparator.comparingInt(Entity::getTicksLived).reversed());

        for (Entity entity : entities) {
            if (removed >= count)
                break;

            if (SafetyValidator.isSafeToRemove(entity)) {
                entity.remove();
                removed++;
            }
        }

        return removed;
    }

    private int removeAgedEntities(Chunk chunk) {
        int removed = 0;

        for (Entity entity : chunk.getEntities()) {
            if (isEntityTooOld(entity) && SafetyValidator.isSafeToRemove(entity)) {
                entity.remove();
                removed++;
            }
        }

        return removed;
    }

    private boolean isEntityTooOld(Entity entity) {
        int maxAge;

        if (entity instanceof Item) {
            maxAge = plugin.getConfigManager().getMaxAge("items");
        } else if (entity instanceof Projectile) {
            maxAge = plugin.getConfigManager().getMaxAge("projectiles");
        } else if (entity instanceof ExperienceOrb) {
            maxAge = plugin.getConfigManager().getMaxAge("experience");
        } else {
            return false;
        }

        // 20 ticks = 1 second
        int ageSeconds = entity.getTicksLived() / 20;
        return ageSeconds > maxAge;
    }

    private int getEntityLimit(EntityType type, String worldName) {
        if (type == EntityType.DROPPED_ITEM) {
            return plugin.getConfigManager().getEntityLimit("items", worldName);
        } else if (type == EntityType.ARMOR_STAND) {
            return plugin.getConfigManager().getEntityLimit("armor-stands", worldName);
        } else if (type == EntityType.EXPERIENCE_ORB) {
            return plugin.getConfigManager().getEntityLimit("experience", worldName);
        } else if (Projectile.class.isAssignableFrom(type.getEntityClass())) {
            return plugin.getConfigManager().getEntityLimit("projectiles", worldName);
        } else if (LivingEntity.class.isAssignableFrom(type.getEntityClass())) {
            return plugin.getConfigManager().getEntityLimit("living", worldName);
        }

        return 50;
    }

    public int getEntityCount(Chunk chunk, EntityType type) {
        int count = 0;
        for (Entity entity : chunk.getEntities()) {
            if (entity.getType() == type) {
                count++;
            }
        }
        return count;
    }

    public boolean isChunkOverLimit(Chunk chunk) {
        String worldName = chunk.getWorld().getName();

        for (Entity entity : chunk.getEntities()) {
            EntityType type = entity.getType();
            int count = getEntityCount(chunk, type);
            int limit = getEntityLimit(type, worldName);

            if (count > limit) {
                return true;
            }
        }

        return false;
    }
}
