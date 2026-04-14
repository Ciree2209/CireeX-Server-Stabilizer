package com.cireex.stabilizer.services.elite;

import com.cireex.stabilizer.StabilizerPlugin;
import com.cireex.stabilizer.core.StabilizerService;
import com.cireex.stabilizer.util.SafetyValidator;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Monster;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * spreads heavy operations across multiple ticks to avoid mspt spikes
 */
public class MicroTickLoadShaper implements StabilizerService {

    private final StabilizerPlugin plugin;

    private boolean enabled;
    private int maxHeavyOpsPerTick;
    private boolean adaptiveScaling;
    private int aiRotationDelay;

    private final Queue<HeavyOperation> pendingOps;
    private final Set<UUID> combatEntities;

    private final Map<UUID, Long> lastAIUpdate;
    private int currentTickOps;

    private final Deque<Double> recentMSPT;
    private double baselineMSPTVariance;
    private boolean autoDisabled;

    private long totalOpsDeferred;
    private long totalOpsExecuted;
    private double msptVarianceReduction;

    public MicroTickLoadShaper(StabilizerPlugin plugin) {
        this.plugin = plugin;
        this.pendingOps = new ConcurrentLinkedQueue<>();
        this.combatEntities = ConcurrentHashMap.newKeySet();
        this.lastAIUpdate = new ConcurrentHashMap<>();
        this.recentMSPT = new ArrayDeque<>(100);
        this.autoDisabled = false;
    }

    @Override
    public void enable() {
        loadConfig();

        if (!enabled) {
            return;
        }

        calculateBaselineVariance();
        startOperationProcessor();

        if (aiRotationDelay > 0) {
            startAIRotation();
        }

        startVarianceMonitor();

        plugin.getLogger().info("[MicroTickLoadShaper] Enabled with max " + maxHeavyOpsPerTick + " ops/tick");
    }

    @Override
    public void disable() {
        pendingOps.clear();
        combatEntities.clear();
        lastAIUpdate.clear();

        plugin.getLogger().info("[MicroTickLoadShaper] Disabled - deferred " + totalOpsDeferred + " operations");
    }

    @Override
    public void reload() {
        disable();
        enable();
    }

    private void loadConfig() {
        enabled = plugin.getConfig().getBoolean("microtick.enabled", true);
        maxHeavyOpsPerTick = plugin.getConfig().getInt("microtick.max-heavy-ops-per-tick", 5);
        adaptiveScaling = plugin.getConfig().getBoolean("microtick.adaptive-scaling", true);
        aiRotationDelay = plugin.getConfig().getInt("microtick.ai-rotation-delay", 2);
    }

    public void queueOperation(HeavyOperation op) {
        if (!enabled || autoDisabled) {
            op.execute();
            return;
        }

        if (isCriticalOperation(op)) {
            op.execute();
            totalOpsExecuted++;
            return;
        }

        pendingOps.offer(op);
        totalOpsDeferred++;
    }

    private boolean isCriticalOperation(HeavyOperation op) {
        if (op.entity != null) {
            if (combatEntities.contains(op.entity.getUniqueId())) {
                return true;
            }

            if (op.entity.getType().name().equals("PLAYER")) {
                return true;
            }

            if (SafetyValidator.isInCombat(op.entity)) {
                combatEntities.add(op.entity.getUniqueId());
                return true;
            }
        }

        return op.type == OperationType.PLAYER_INTERACTION ||
                op.type == OperationType.ITEM_SPAWN ||
                op.type == OperationType.COMBAT;
    }

    private void startOperationProcessor() {
        new BukkitRunnable() {
            @Override
            public void run() {
                if (!enabled || autoDisabled) {
                    return;
                }

                if (!enabled || autoDisabled) {
                    return;
                }

                if (plugin.getFailSafeMonitor() != null &&
                        plugin.getFailSafeMonitor().isFailSafeTriggered()) {
                    return;
                }

                currentTickOps = 0;
                int budget = getCurrentBudget();

                while (currentTickOps < budget && !pendingOps.isEmpty()) {
                    HeavyOperation op = pendingOps.poll();
                    if (op != null) {
                        op.execute();
                        currentTickOps++;
                        totalOpsExecuted++;
                    }
                }
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    private int getCurrentBudget() {
        if (!adaptiveScaling) {
            return maxHeavyOpsPerTick;
        }

        double tps = plugin.getPerformanceMonitor().getCurrentTPS();

        if (tps >= 19.8) {
            return maxHeavyOpsPerTick;
        } else if (tps >= 19.0) {
            return Math.max(1, maxHeavyOpsPerTick / 2);
        } else {
            return 1; // min budget when struggling
        }
    }

    private void startAIRotation() {
        new BukkitRunnable() {
            @Override
            public void run() {
                if (!enabled || autoDisabled) {
                    return;
                }

                // AI rotation for entities to skip updates and save budget
                long currentTick = plugin.getServer().getWorlds().get(0).getFullTime();

                for (Entity entity : getAllNonCombatMobs()) {
                    UUID uuid = entity.getUniqueId();
                    Long lastUpdate = lastAIUpdate.get(uuid);

                    if (lastUpdate == null || currentTick - lastUpdate >= aiRotationDelay) {
                        lastAIUpdate.put(uuid, currentTick);
                    }
                }

                // Clean up old entries
                if (lastAIUpdate.size() > 1000) {
                    lastAIUpdate.clear();
                }
            }
        }.runTaskTimer(plugin, 0L, 20L); // Every second
    }

    private List<Entity> getAllNonCombatMobs() {
        List<Entity> mobs = new ArrayList<>();

        plugin.getServer().getWorlds().forEach(world -> {
            for (Entity entity : world.getEntities()) {
                if (entity instanceof Monster && !combatEntities.contains(entity.getUniqueId())) {
                    if (!SafetyValidator.isInCombat(entity)) {
                        mobs.add(entity);
                    }
                }
            }
        });

        return mobs;
    }

    private void startVarianceMonitor() {
        new BukkitRunnable() {
            @Override
            public void run() {
                if (!enabled || autoDisabled) {
                    return;
                }

                double currentMSPT = plugin.getPerformanceMonitor().getAverageMSPT();
                recentMSPT.offer(currentMSPT);

                if (recentMSPT.size() > 100) {
                    recentMSPT.poll();
                }

                if (recentMSPT.size() >= 50) {
                    double currentVariance = calculateVariance(recentMSPT);

                    if (currentVariance > baselineMSPTVariance * 1.2) {
                        autoDisabled = true;
                        plugin.getLogger().warning("[MicroTickLoadShaper] Auto-disabled - MSPT variance increased");
                        plugin.getLogger().warning("Baseline: " + String.format("%.2f", baselineMSPTVariance) +
                                ", Current: " + String.format("%.2f", currentVariance));
                    } else {
                        msptVarianceReduction = ((baselineMSPTVariance - currentVariance) / baselineMSPTVariance) * 100;
                    }
                }
            }
        }.runTaskTimer(plugin, 0L, 100L);
    }

    private void calculateBaselineVariance() {
        List<Double> history = new ArrayList<>();
        for (int i = 0; i < 100; i++) {
            history.add(plugin.getPerformanceMonitor().getAverageMSPT());
        }
        baselineMSPTVariance = calculateVariance(history);

        plugin.getLogger().info("[MicroTickLoadShaper] Baseline MSPT variance: " +
                String.format("%.2f", baselineMSPTVariance));
    }

    private double calculateVariance(Collection<Double> values) {
        if (values.isEmpty()) {
            return 0.0;
        }

        double mean = values.stream().mapToDouble(Double::doubleValue).average().orElse(0.0);
        double variance = values.stream()
                .mapToDouble(v -> Math.pow(v - mean, 2))
                .average()
                .orElse(0.0);

        return Math.sqrt(variance);
    }

    public void markCombat(Entity entity) {
        combatEntities.add(entity.getUniqueId());

        new BukkitRunnable() {
            @Override
            public void run() {
                combatEntities.remove(entity.getUniqueId());
            }
        }.runTaskLater(plugin, 200L);
    }

    public int getPendingOperations() {
        return pendingOps.size();
    }

    public int getCurrentBudgetValue() {
        return getCurrentBudget();
    }

    public long getTotalOpsDeferred() {
        return totalOpsDeferred;
    }

    public long getTotalOpsExecuted() {
        return totalOpsExecuted;
    }

    public double getMsptVarianceReduction() {
        return msptVarianceReduction;
    }

    public boolean isAutoDisabled() {
        return autoDisabled;
    }

    public boolean isAdaptiveScaling() {
        return adaptiveScaling;
    }

    public static class HeavyOperation {
        private final Runnable task;
        private final OperationType type;
        private final Entity entity;

        public HeavyOperation(Runnable task, OperationType type) {
            this(task, type, null);
        }

        public HeavyOperation(Runnable task, OperationType type, Entity entity) {
            this.task = task;
            this.type = type;
            this.entity = entity;
        }

        public void execute() {
            task.run();
        }
    }

    public enum OperationType {
        ENTITY_AI,
        CHUNK_GENERATION,
        PATHFINDING,
        ENTITY_SPAWN,
        WORLD_SAVE,
        PLAYER_INTERACTION,
        ITEM_SPAWN,
        COMBAT
    }
}
