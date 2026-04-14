package com.cireex.stabilizer.core;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Registry for all stabilizer services
 */
public class ServiceRegistry {

    private final Map<Class<? extends StabilizerService>, StabilizerService> services;
    private final List<StabilizerService> enabledServices;
    private final Logger logger;
    private boolean initialized;

    public ServiceRegistry(Logger logger) {
        this.services = new HashMap<>();
        this.enabledServices = new ArrayList<>();
        this.logger = logger;
        this.initialized = false;
    }

    // call this during startup before starting anything up
    public <T extends StabilizerService> void registerService(Class<T> serviceClass, T service) {
        if (initialized) {
            logger.warning("Cannot register service " + serviceClass.getSimpleName() + " after initialization");
            return;
        }
        services.put(serviceClass, service);
        logger.info("Registered service: " + serviceClass.getSimpleName());
    }

    @SuppressWarnings("unchecked")
    public <T extends StabilizerService> T getService(Class<T> serviceClass) {
        return (T) services.get(serviceClass);
    }

    // fire everything up in registration order
    public void enableAll() {
        if (initialized) {
            logger.warning("Services already initialized");
            return;
        }

        logger.info("Enabling " + services.size() + " services...");

        for (Map.Entry<Class<? extends StabilizerService>, StabilizerService> entry : services.entrySet()) {
            try {
                StabilizerService service = entry.getValue();
                service.enable();
                enabledServices.add(service);
                logger.info("Enabled: " + entry.getKey().getSimpleName());
            } catch (Exception e) {
                logger.log(Level.SEVERE, "Failed to enable service: " + entry.getKey().getSimpleName(), e);
            }
        }

        initialized = true;
        logger.info("All services enabled successfully");
    }

    // shutdown in reverse to avoid dependency issues
    public void disableAll() {
        logger.info("Disabling services...");

        for (int i = enabledServices.size() - 1; i >= 0; i--) {
            try {
                StabilizerService service = enabledServices.get(i);
                service.disable();
                logger.info("Disabled: " + service.getClass().getSimpleName());
            } catch (Exception e) {
                logger.log(Level.SEVERE, "Error disabling service", e);
            }
        }

        enabledServices.clear();
        initialized = false;
        logger.info("All services disabled");
    }

    // fresh config reload
    public void reloadAll() {
        logger.info("Reloading all services...");

        for (StabilizerService service : enabledServices) {
            try {
                service.reload();
                logger.info("Reloaded: " + service.getClass().getSimpleName());
            } catch (Exception e) {
                logger.log(Level.SEVERE, "Error reloading service", e);
            }
        }

        logger.info("All services reloaded");
    }

    public boolean isInitialized() {
        return initialized;
    }

    public int getServiceCount() {
        return services.size();
    }
}
