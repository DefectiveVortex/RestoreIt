package com.restoreit.util;

import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.logging.Logger;

/**
 * Dependency injection container for RestoreIt plugin
 * 
 * Following development rule: "Avoid the use of static methods unless absolutely necessary (favor dependency injection)"
 * This container manages all plugin dependencies and their lifecycle.
 * 
 * @author DefectiveVortex
 * @since 1.0
 */
public final class DependencyContainer {
    
    private final Logger logger;
    private final Map<Class<?>, Object> dependencies;
    private boolean isShutdown = false;
    
    /**
     * Create a new dependency container
     * 
     * @param plugin The plugin instance
     */
    public DependencyContainer(@NotNull JavaPlugin plugin) {
        this.logger = plugin.getLogger();
        this.dependencies = new HashMap<>();
        
        
    }
    
    /**
     * Register a dependency in the container
     * 
     * @param clazz The class type to register
     * @param instance The instance to register
     * @param <T> The type parameter
     * @throws IllegalArgumentException if clazz or instance is null
     * @throws IllegalStateException if container is shutdown or dependency already exists
     */
    public <T> void register(@NotNull Class<T> clazz, @NotNull T instance) {
        if (clazz == null) {
            throw new IllegalArgumentException("Class cannot be null");
        }
        if (instance == null) {
            throw new IllegalArgumentException("Instance cannot be null");
        }
        if (isShutdown) {
            throw new IllegalStateException("Container is shutdown");
        }
        
        if (dependencies.containsKey(clazz)) {
            logger.warning("Overriding existing dependency: " + clazz.getSimpleName());
        }
        
        dependencies.put(clazz, instance);
        
    }
    
    /**
     * Get a dependency from the container
     * 
     * @param clazz The class type to retrieve
     * @param <T> The type parameter
     * @return The dependency instance, or null if not found
     * @throws IllegalArgumentException if clazz is null
     * @throws IllegalStateException if container is shutdown
     */
    @Nullable
    public <T> T get(@NotNull Class<T> clazz) {
        if (clazz == null) {
            throw new IllegalArgumentException("Class cannot be null");
        }
        if (isShutdown) {
            throw new IllegalStateException("Container is shutdown");
        }
        
        Object dependency = dependencies.get(clazz);
        if (dependency == null) {
            
            return null;
        }
        
        try {
            return clazz.cast(dependency);
        } catch (ClassCastException e) {
            logger.severe("Failed to cast dependency " + clazz.getSimpleName() + ": " + e.getMessage());
            return null;
        }
    }
    
    /**
     * Get a required dependency from the container
     * 
     * @param clazz The class type to retrieve
     * @param <T> The type parameter
     * @return The dependency instance
     * @throws IllegalArgumentException if clazz is null
     * @throws IllegalStateException if container is shutdown or dependency not found
     */
    @NotNull
    public <T> T getRequired(@NotNull Class<T> clazz) {
        T dependency = get(clazz);
        if (dependency == null) {
            throw new IllegalStateException("Required dependency not found: " + clazz.getSimpleName());
        }
        return dependency;
    }
    
    /**
     * Check if a dependency is registered
     * 
     * @param clazz The class type to check
     * @return true if the dependency is registered
     * @throws IllegalArgumentException if clazz is null
     */
    public boolean has(@NotNull Class<?> clazz) {
        if (clazz == null) {
            throw new IllegalArgumentException("Class cannot be null");
        }
        if (isShutdown) {
            return false;
        }
        
        return dependencies.containsKey(clazz);
    }
    
    /**
     * Unregister a dependency from the container
     * 
     * @param clazz The class type to unregister
     * @param <T> The type parameter
     * @return The unregistered instance, or null if not found
     * @throws IllegalArgumentException if clazz is null
     */
    @Nullable
    public <T> T unregister(@NotNull Class<T> clazz) {
        if (clazz == null) {
            throw new IllegalArgumentException("Class cannot be null");
        }
        if (isShutdown) {
            return null;
        }
        
        Object dependency = dependencies.remove(clazz);
        if (dependency != null) {
            
            return clazz.cast(dependency);
        }
        
        return null;
    }
    
    /**
     * Get the number of registered dependencies
     * 
     * @return The number of dependencies
     */
    public int size() {
        return isShutdown ? 0 : dependencies.size();
    }
    
    /**
     * Check if the container is empty
     * 
     * @return true if no dependencies are registered
     */
    public boolean isEmpty() {
        return isShutdown || dependencies.isEmpty();
    }
    
    /**
     * Get all registered dependency classes
     * 
     * @return Set of registered classes
     */
    @NotNull
    public java.util.Set<Class<?>> getRegisteredClasses() {
        return isShutdown ? java.util.Collections.emptySet() : 
               java.util.Collections.unmodifiableSet(dependencies.keySet());
    }
    
    /**
     * Clean up the container and all dependencies
     * 
     * Following development rule: "Properly manage and dispose of resources"
     * This method should be called during plugin shutdown.
     */
    public void cleanup() {
        if (isShutdown) {
            return;
        }
        
        
        
        // Clean up dependencies that implement AutoCloseable
        dependencies.values().forEach(dependency -> {
            if (dependency instanceof AutoCloseable) {
                try {
                    ((AutoCloseable) dependency).close();
                    
                } catch (Exception e) {
                    logger.warning("Failed to close dependency " + 
                                 dependency.getClass().getSimpleName() + ": " + e.getMessage());
                }
            }
        });
        
        dependencies.clear();
        isShutdown = true;
        
        
    }
    
    /**
     * Check if the container has been shutdown
     * 
     * @return true if the container is shutdown
     */
    public boolean isShutdown() {
        return isShutdown;
    }
    
    /**
     * Get debug information about the container
     * 
     * @return Debug information string
     */
    @NotNull
    public String getDebugInfo() {
        if (isShutdown) {
            return "DependencyContainer [SHUTDOWN]";
        }
        
        StringBuilder info = new StringBuilder();
        info.append("DependencyContainer [").append(dependencies.size()).append(" dependencies]:\n");
        
        dependencies.keySet().forEach(clazz -> 
            info.append("  - ").append(clazz.getSimpleName()).append("\n"));
        
        return info.toString();
    }
}
