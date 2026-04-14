package com.cireex.stabilizer;

import com.cireex.stabilizer.commands.StabilizerCommand;
import com.cireex.stabilizer.core.ServiceRegistry;
import com.cireex.stabilizer.listeners.ChunkListener;
import com.cireex.stabilizer.listeners.CombatListener;
import com.cireex.stabilizer.listeners.EntityListener;
import com.cireex.stabilizer.services.*;
import com.cireex.stabilizer.util.ConfigManager;
import com.cireex.stabilizer.util.MessageUtil;
import org.bukkit.plugin.java.JavaPlugin;

// Main plugin class for CireeX Server Stabilizer
public class StabilizerPlugin extends JavaPlugin {

    private static StabilizerPlugin instance;
    private ServiceRegistry serviceRegistry;
    private ConfigManager configManager;

    // Monitor services
    private PerformanceMonitor performanceMonitor;
    private GCMonitor gcMonitor;
    private LagProfiler lagProfiler;

    // Advanced optimization services
    private com.cireex.stabilizer.services.advanced.ArenaZoneManager arenaZoneManager;
    private com.cireex.stabilizer.services.advanced.AsyncPerformanceScanner asyncScanner;
    private com.cireex.stabilizer.services.advanced.BatchScheduler batchScheduler;
    private com.cireex.stabilizer.services.advanced.PredictiveController predictiveController;
    private com.cireex.stabilizer.services.advanced.LagIsolationEngine lagIsolationEngine;
    private com.cireex.stabilizer.services.advanced.WorldShardOptimizer worldShardOptimizer;
    private com.cireex.stabilizer.services.advanced.PluginBudgetManager pluginBudgetManager;
    private com.cireex.stabilizer.services.advanced.ClientSmoothingController clientSmoothingController;
    private com.cireex.stabilizer.services.advanced.FailSafeMonitor failSafeMonitor;

    // Core optimization services
    private EntityManager entityManager;
    private MobStacker mobStacker;
    private ItemOptimizer itemOptimizer;
    private ChunkOptimizer chunkOptimizer;
    private WorldOptimizer worldOptimizer;
    private ThrottleController throttleController;
    private SpikeDetector spikeDetector;

    // Elite performance services
    private com.cireex.stabilizer.services.elite.MicroTickLoadShaper microTickLoadShaper;
    private com.cireex.stabilizer.services.elite.PerformanceHeatMapEngine performanceHeatMapEngine;
    private com.cireex.stabilizer.services.elite.PredictiveArenaPreloader predictiveArenaPreloader;
    private com.cireex.stabilizer.services.elite.LagCascadeProtector lagCascadeProtector;
    private com.cireex.stabilizer.services.elite.PerceiveSmoothnessLayer perceiveSmoothnessLayer;

    // V4 engine services
    private com.cireex.stabilizer.services.v4.AdaptiveTickVirtualizer adaptiveTickVirtualizer;
    private com.cireex.stabilizer.services.v4.GlobalObjectPool globalObjectPool;
    private com.cireex.stabilizer.services.v4.PredictiveMemoryPrewarmer predictiveMemoryPrewarmer;
    private com.cireex.stabilizer.services.v4.SmartPacketPacer smartPacketPacer;
    private com.cireex.stabilizer.services.v4.HotPathProfiler hotPathProfiler;
    private com.cireex.stabilizer.services.v4.SelfTuningAI selfTuningAI;

    // Combat optimization services
    private com.cireex.stabilizer.services.combat.CombatPacketPriorityEngine combatPacketPriorityEngine;
    private com.cireex.stabilizer.services.combat.VelocityBurstSmoother velocityBurstSmoother;
    private com.cireex.stabilizer.services.combat.NetworkJitterNormalizer networkJitterNormalizer;
    private com.cireex.stabilizer.services.combat.CombatTrafficReservoir combatTrafficReservoir;
    private com.cireex.stabilizer.services.combat.HitTimingConsistencyMonitor hitTimingConsistencyMonitor;

    @Override
    public void onEnable() {
        instance = this;

        MessageUtil.logBanner(getLogger());

        getLogger().info("Loading configuration...");
        saveDefaultConfig();
        configManager = new ConfigManager(this);

        if (!configManager.validate()) {
            getLogger().severe("Configuration validation failed! Using defaults.");
        }

        serviceRegistry = new ServiceRegistry(getLogger());

        registerServices();
        serviceRegistry.enableAll();
        registerListeners();
        registerCommands();

        getLogger().info("╔════════════════════════════════════════╗");
        getLogger().info("║  CireeX Server Stabilizer ENABLED     ║");
        getLogger().info("║  TPS Target: 19.8-20                   ║");
        getLogger().info("║  Services: " + String.format("%-28s", serviceRegistry.getServiceCount()) + "║");
        getLogger().info("╚════════════════════════════════════════╝");
    }

    @Override
    public void onDisable() {
        getLogger().info("Shutting down CireeX Server Stabilizer...");

        if (serviceRegistry != null) {
            serviceRegistry.disableAll();
        }

        getLogger().info("CireeX Server Stabilizer disabled successfully");
        instance = null;
    }

    private void registerServices() {
        performanceMonitor = new PerformanceMonitor(this);
        gcMonitor = new GCMonitor(this);
        lagProfiler = new LagProfiler(this);

        serviceRegistry.registerService(PerformanceMonitor.class, performanceMonitor);
        serviceRegistry.registerService(GCMonitor.class, gcMonitor);
        serviceRegistry.registerService(LagProfiler.class, lagProfiler);

        // advanced services
        arenaZoneManager = new com.cireex.stabilizer.services.advanced.ArenaZoneManager(this);
        asyncScanner = new com.cireex.stabilizer.services.advanced.AsyncPerformanceScanner(this);
        batchScheduler = new com.cireex.stabilizer.services.advanced.BatchScheduler(this);
        predictiveController = new com.cireex.stabilizer.services.advanced.PredictiveController(this);
        lagIsolationEngine = new com.cireex.stabilizer.services.advanced.LagIsolationEngine(this);
        worldShardOptimizer = new com.cireex.stabilizer.services.advanced.WorldShardOptimizer(this);

        serviceRegistry.registerService(com.cireex.stabilizer.services.advanced.ArenaZoneManager.class,
                arenaZoneManager);
        serviceRegistry.registerService(com.cireex.stabilizer.services.advanced.AsyncPerformanceScanner.class,
                asyncScanner);
        serviceRegistry.registerService(com.cireex.stabilizer.services.advanced.BatchScheduler.class, batchScheduler);
        serviceRegistry.registerService(com.cireex.stabilizer.services.advanced.PredictiveController.class,
                predictiveController);
        serviceRegistry.registerService(com.cireex.stabilizer.services.advanced.LagIsolationEngine.class,
                lagIsolationEngine);
        serviceRegistry.registerService(com.cireex.stabilizer.services.advanced.WorldShardOptimizer.class,
                worldShardOptimizer);

        pluginBudgetManager = new com.cireex.stabilizer.services.advanced.PluginBudgetManager(this);
        clientSmoothingController = new com.cireex.stabilizer.services.advanced.ClientSmoothingController(this);

        serviceRegistry.registerService(com.cireex.stabilizer.services.advanced.PluginBudgetManager.class,
                pluginBudgetManager);
        serviceRegistry.registerService(com.cireex.stabilizer.services.advanced.ClientSmoothingController.class,
                clientSmoothingController);

        entityManager = new EntityManager(this);
        mobStacker = new MobStacker(this);
        itemOptimizer = new ItemOptimizer(this);
        chunkOptimizer = new ChunkOptimizer(this);
        worldOptimizer = new WorldOptimizer(this);
        throttleController = new ThrottleController(this);
        spikeDetector = new SpikeDetector(this);

        serviceRegistry.registerService(EntityManager.class, entityManager);
        serviceRegistry.registerService(MobStacker.class, mobStacker);
        serviceRegistry.registerService(ItemOptimizer.class, itemOptimizer);
        serviceRegistry.registerService(ChunkOptimizer.class, chunkOptimizer);
        serviceRegistry.registerService(WorldOptimizer.class, worldOptimizer);
        serviceRegistry.registerService(ThrottleController.class, throttleController);
        serviceRegistry.registerService(SpikeDetector.class, spikeDetector);

        // elite services
        microTickLoadShaper = new com.cireex.stabilizer.services.elite.MicroTickLoadShaper(this);
        performanceHeatMapEngine = new com.cireex.stabilizer.services.elite.PerformanceHeatMapEngine(this);
        predictiveArenaPreloader = new com.cireex.stabilizer.services.elite.PredictiveArenaPreloader(this);
        lagCascadeProtector = new com.cireex.stabilizer.services.elite.LagCascadeProtector(this);
        perceiveSmoothnessLayer = new com.cireex.stabilizer.services.elite.PerceiveSmoothnessLayer(this);

        serviceRegistry.registerService(com.cireex.stabilizer.services.elite.MicroTickLoadShaper.class,
                microTickLoadShaper);
        serviceRegistry.registerService(com.cireex.stabilizer.services.elite.PerformanceHeatMapEngine.class,
                performanceHeatMapEngine);
        serviceRegistry.registerService(com.cireex.stabilizer.services.elite.PredictiveArenaPreloader.class,
                predictiveArenaPreloader);
        serviceRegistry.registerService(com.cireex.stabilizer.services.elite.LagCascadeProtector.class,
                lagCascadeProtector);
        serviceRegistry.registerService(com.cireex.stabilizer.services.elite.PerceiveSmoothnessLayer.class,
                perceiveSmoothnessLayer);

        adaptiveTickVirtualizer = new com.cireex.stabilizer.services.v4.AdaptiveTickVirtualizer(this);
        globalObjectPool = new com.cireex.stabilizer.services.v4.GlobalObjectPool(this);
        predictiveMemoryPrewarmer = new com.cireex.stabilizer.services.v4.PredictiveMemoryPrewarmer(this);
        smartPacketPacer = new com.cireex.stabilizer.services.v4.SmartPacketPacer(this);
        hotPathProfiler = new com.cireex.stabilizer.services.v4.HotPathProfiler(this);
        selfTuningAI = new com.cireex.stabilizer.services.v4.SelfTuningAI(this);

        serviceRegistry.registerService(com.cireex.stabilizer.services.v4.AdaptiveTickVirtualizer.class,
                adaptiveTickVirtualizer);
        serviceRegistry.registerService(com.cireex.stabilizer.services.v4.GlobalObjectPool.class, globalObjectPool);
        serviceRegistry.registerService(com.cireex.stabilizer.services.v4.PredictiveMemoryPrewarmer.class,
                predictiveMemoryPrewarmer);
        serviceRegistry.registerService(com.cireex.stabilizer.services.v4.SmartPacketPacer.class, smartPacketPacer);
        serviceRegistry.registerService(com.cireex.stabilizer.services.v4.HotPathProfiler.class, hotPathProfiler);
        serviceRegistry.registerService(com.cireex.stabilizer.services.v4.SelfTuningAI.class, selfTuningAI);

        combatPacketPriorityEngine = new com.cireex.stabilizer.services.combat.CombatPacketPriorityEngine(this);
        velocityBurstSmoother = new com.cireex.stabilizer.services.combat.VelocityBurstSmoother(this);
        networkJitterNormalizer = new com.cireex.stabilizer.services.combat.NetworkJitterNormalizer(this);
        combatTrafficReservoir = new com.cireex.stabilizer.services.combat.CombatTrafficReservoir(this);
        hitTimingConsistencyMonitor = new com.cireex.stabilizer.services.combat.HitTimingConsistencyMonitor(this);

        serviceRegistry.registerService(com.cireex.stabilizer.services.combat.CombatPacketPriorityEngine.class,
                combatPacketPriorityEngine);
        serviceRegistry.registerService(com.cireex.stabilizer.services.combat.VelocityBurstSmoother.class,
                velocityBurstSmoother);
        serviceRegistry.registerService(com.cireex.stabilizer.services.combat.NetworkJitterNormalizer.class,
                networkJitterNormalizer);
        serviceRegistry.registerService(com.cireex.stabilizer.services.combat.CombatTrafficReservoir.class,
                combatTrafficReservoir);
        serviceRegistry.registerService(com.cireex.stabilizer.services.combat.HitTimingConsistencyMonitor.class,
                hitTimingConsistencyMonitor);

        // fail-safe monitor watches everything
        failSafeMonitor = new com.cireex.stabilizer.services.advanced.FailSafeMonitor(this);
        serviceRegistry.registerService(com.cireex.stabilizer.services.advanced.FailSafeMonitor.class, failSafeMonitor);

        getLogger().info("Registered " + serviceRegistry.getServiceCount()
                + " services (10 core + 9 advanced + 5 elite + 6 v4 + 5 combat)");
    }


    private void registerListeners() {

        getServer().getPluginManager().registerEvents(new EntityListener(this), this);
        getServer().getPluginManager().registerEvents(new ChunkListener(this), this);
        getServer().getPluginManager().registerEvents(new CombatListener(this), this);

        getLogger().info("Event listeners registered");
    }

    private void registerCommands() {
        getLogger().info("Registering commands...");

        StabilizerCommand commandHandler = new StabilizerCommand(this);
        getCommand("stabilizer").setExecutor(commandHandler);
        getCommand("stabilizer").setTabCompleter(commandHandler);

        getLogger().info("Commands registered");
    }

    public void reloadPlugin() {
        getLogger().info("Reloading CireeX Server Stabilizer...");

        reloadConfig();
        configManager = new ConfigManager(this);

        if (serviceRegistry != null) {
            serviceRegistry.reloadAll();
        }

        getLogger().info("Reload complete");
    }

    public static StabilizerPlugin getInstance() {
        return instance;
    }

    public ServiceRegistry getServiceRegistry() {
        return serviceRegistry;
    }

    public ConfigManager getConfigManager() {
        return configManager;
    }

    public PerformanceMonitor getPerformanceMonitor() {
        return performanceMonitor;
    }

    public GCMonitor getGCMonitor() {
        return gcMonitor;
    }

    public LagProfiler getLagProfiler() {
        return lagProfiler;
    }

    public EntityManager getEntityManager() {
        return entityManager;
    }

    public MobStacker getMobStacker() {
        return mobStacker;
    }

    public ItemOptimizer getItemOptimizer() {
        return itemOptimizer;
    }

    public ChunkOptimizer getChunkOptimizer() {
        return chunkOptimizer;
    }

    public WorldOptimizer getWorldOptimizer() {
        return worldOptimizer;
    }

    public ThrottleController getThrottleController() {
        return throttleController;
    }

    public SpikeDetector getSpikeDetector() {
        return spikeDetector;
    }

    public com.cireex.stabilizer.services.advanced.ArenaZoneManager getArenaZoneManager() {
        return arenaZoneManager;
    }

    public com.cireex.stabilizer.services.advanced.AsyncPerformanceScanner getAsyncScanner() {
        return asyncScanner;
    }

    public com.cireex.stabilizer.services.advanced.BatchScheduler getBatchScheduler() {
        return batchScheduler;
    }

    public com.cireex.stabilizer.services.advanced.PredictiveController getPredictiveController() {
        return predictiveController;
    }

    public com.cireex.stabilizer.services.advanced.LagIsolationEngine getLagIsolationEngine() {
        return lagIsolationEngine;
    }

    public com.cireex.stabilizer.services.advanced.WorldShardOptimizer getWorldShardOptimizer() {
        return worldShardOptimizer;
    }

    public com.cireex.stabilizer.services.advanced.PluginBudgetManager getPluginBudgetManager() {
        return pluginBudgetManager;
    }

    public com.cireex.stabilizer.services.advanced.ClientSmoothingController getClientSmoothingController() {
        return clientSmoothingController;
    }

    public com.cireex.stabilizer.services.advanced.FailSafeMonitor getFailSafeMonitor() {
        return failSafeMonitor;
    }

    public com.cireex.stabilizer.services.elite.MicroTickLoadShaper getMicroTickLoadShaper() {
        return microTickLoadShaper;
    }

    public com.cireex.stabilizer.services.elite.PerformanceHeatMapEngine getPerformanceHeatMapEngine() {
        return performanceHeatMapEngine;
    }

    public com.cireex.stabilizer.services.elite.PredictiveArenaPreloader getPredictiveArenaPreloader() {
        return predictiveArenaPreloader;
    }

    public com.cireex.stabilizer.services.elite.LagCascadeProtector getLagCascadeProtector() {
        return lagCascadeProtector;
    }

    public com.cireex.stabilizer.services.elite.PerceiveSmoothnessLayer getPerceiveSmoothnessLayer() {
        return perceiveSmoothnessLayer;
    }

    public com.cireex.stabilizer.services.v4.AdaptiveTickVirtualizer getAdaptiveTickVirtualizer() {
        return adaptiveTickVirtualizer;
    }

    public com.cireex.stabilizer.services.v4.GlobalObjectPool getGlobalObjectPool() {
        return globalObjectPool;
    }

    public com.cireex.stabilizer.services.v4.PredictiveMemoryPrewarmer getPredictiveMemoryPrewarmer() {
        return predictiveMemoryPrewarmer;
    }

    public com.cireex.stabilizer.services.v4.SmartPacketPacer getSmartPacketPacer() {
        return smartPacketPacer;
    }

    public com.cireex.stabilizer.services.v4.HotPathProfiler getHotPathProfiler() {
        return hotPathProfiler;
    }

    public com.cireex.stabilizer.services.v4.SelfTuningAI getSelfTuningAI() {
        return selfTuningAI;
    }

    public com.cireex.stabilizer.services.combat.CombatPacketPriorityEngine getCombatPacketPriorityEngine() {
        return combatPacketPriorityEngine;
    }

    public com.cireex.stabilizer.services.combat.VelocityBurstSmoother getVelocityBurstSmoother() {
        return velocityBurstSmoother;
    }

    public com.cireex.stabilizer.services.combat.NetworkJitterNormalizer getNetworkJitterNormalizer() {
        return networkJitterNormalizer;
    }

    public com.cireex.stabilizer.services.combat.CombatTrafficReservoir getCombatTrafficReservoir() {
        return combatTrafficReservoir;
    }

    public com.cireex.stabilizer.services.combat.HitTimingConsistencyMonitor getHitTimingConsistencyMonitor() {
        return hitTimingConsistencyMonitor;
    }
}
