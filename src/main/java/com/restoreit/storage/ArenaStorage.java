package com.restoreit.storage;

import com.restoreit.model.Arena;
import com.restoreit.model.ArenaRegion;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.logging.Logger;

/**
 * Persistent storage handler for arenas
 * 
 * Phase 2 requirement: "Arena persistence system"
 * Following development rules:
 * - "Single Responsibility: Each class should have one clear responsibility"
 * - "Immutable objects reduce bugs" (Arena objects remain immutable)
 * 
 * @author DefectiveVortex
 * @since 1.0
 */
public final class ArenaStorage {
    
    private static final String ARENAS_FILE = "arenas.yml";
    private static final DateTimeFormatter TIMESTAMP_FORMAT = DateTimeFormatter.ISO_LOCAL_DATE_TIME;
    
    private final File arenasFile;
    private final Logger logger;
    
    /**
     * Create a new arena storage handler
     * 
     * @param plugin The plugin instance
     */
    public ArenaStorage(@NotNull JavaPlugin plugin) {
        this.arenasFile = new File(plugin.getDataFolder(), ARENAS_FILE);
        this.logger = plugin.getLogger();
        
        // Ensure data folder exists
        if (!plugin.getDataFolder().exists()) {
            plugin.getDataFolder().mkdirs();
        }
    }
    
    /**
     * Load all arenas from storage
     * 
     * @return Map of arena name (lowercase) to Arena objects
     */
    @NotNull
    public Map<String, Arena> loadArenas() {
        Map<String, Arena> arenas = new HashMap<>();
        
        if (!arenasFile.exists()) {
            
            return arenas;
        }
        
        try {
            YamlConfiguration config = YamlConfiguration.loadConfiguration(arenasFile);
            ConfigurationSection arenasSection = config.getConfigurationSection("arenas");
            
            if (arenasSection == null) {
                
                return arenas;
            }
            
            for (String arenaName : arenasSection.getKeys(false)) {
                try {
                    Arena arena = loadArena(arenasSection.getConfigurationSection(arenaName));
                    if (arena != null) {
                        arenas.put(arenaName.toLowerCase(), arena);
                    }
                } catch (Exception e) {
                    logger.severe("Failed to load arena '" + arenaName + "': " + e.getMessage());
                }
            }
            
            
            
        } catch (Exception e) {
            logger.severe("Failed to load arenas from storage: " + e.getMessage());
            e.printStackTrace();
        }
        
        return arenas;
    }
    
    /**
     * Save all arenas to storage
     * 
     * @param arenas Collection of arenas to save
     * @return true if saved successfully
     */
    public boolean saveArenas(@NotNull Collection<Arena> arenas) {
        try {
            YamlConfiguration config = new YamlConfiguration();
            
            for (Arena arena : arenas) {
                saveArena(config, arena);
            }
            
            config.save(arenasFile);
            
            return true;
            
        } catch (IOException e) {
            logger.severe("Failed to save arenas to storage: " + e.getMessage());
            e.printStackTrace();
            return false;
        }
    }
    
    /**
     * Save a single arena to storage
     * 
     * @param arena The arena to save
     * @return true if saved successfully
     */
    public boolean saveArena(@NotNull Arena arena) {
        try {
            YamlConfiguration config;
            
            if (arenasFile.exists()) {
                config = YamlConfiguration.loadConfiguration(arenasFile);
            } else {
                config = new YamlConfiguration();
            }
            
            saveArena(config, arena);
            config.save(arenasFile);
            
            
            return true;
            
        } catch (IOException e) {
            logger.severe("Failed to save arena '" + arena.getName() + "': " + e.getMessage());
            e.printStackTrace();
            return false;
        }
    }
    
    /**
     * Delete an arena from storage
     * 
     * @param arenaName The arena name to delete
     * @return true if deleted successfully
     */
    public boolean deleteArena(@NotNull String arenaName) {
        try {
            if (!arenasFile.exists()) {
                return true; // Nothing to delete
            }
            
            YamlConfiguration config = YamlConfiguration.loadConfiguration(arenasFile);
            ConfigurationSection arenasSection = config.getConfigurationSection("arenas");
            
            if (arenasSection != null && arenasSection.contains(arenaName)) {
                arenasSection.set(arenaName, null);
                config.save(arenasFile);
                
                return true;
            }
            
            return false; // Arena not found
            
        } catch (IOException e) {
            logger.severe("Failed to delete arena '" + arenaName + "' from storage: " + e.getMessage());
            e.printStackTrace();
            return false;
        }
    }
    
    /**
     * Load a single arena from configuration section
     * 
     * @param section The configuration section
     * @return The loaded arena, or null if failed
     */
    @Nullable
    private Arena loadArena(@Nullable ConfigurationSection section) {
        if (section == null) {
            return null;
        }
        
        try {
            String name = section.getName();
            String worldName = section.getString("world");
            String createdBy = section.getString("created_by", "Unknown");
            String createdAtStr = section.getString("created_at");
            
            if (worldName == null || worldName.trim().isEmpty()) {
                logger.warning("Arena '" + name + "' has invalid world name");
                return null;
            }
            
            World world = Bukkit.getWorld(worldName);
            if (world == null) {
                logger.warning("Arena '" + name + "' references non-existent world: " + worldName);
                return null;
            }
            
            // Load region
            ConfigurationSection regionSection = section.getConfigurationSection("region");
            if (regionSection == null) {
                logger.warning("Arena '" + name + "' has no region data");
                return null;
            }
            
            ArenaRegion region = loadArenaRegion(regionSection, worldName);
            if (region == null) {
                logger.warning("Arena '" + name + "' has invalid region data");
                return null;
            }
            
            // Parse created timestamp
            LocalDateTime createdAt = LocalDateTime.now();
            if (createdAtStr != null) {
                try {
                    createdAt = LocalDateTime.parse(createdAtStr, TIMESTAMP_FORMAT);
                } catch (DateTimeParseException e) {
                    logger.warning("Arena '" + name + "' has invalid timestamp: " + createdAtStr);
                }
            }
            
            // Load snapshots
            List<String> snapshotList = section.getStringList("snapshots");
            Set<String> snapshots = new HashSet<>(snapshotList);
            
            return Arena.builder(name)
                .world(world)
                .region(region)
                .createdBy(createdBy)
                .createdAt(createdAt)
                .addSnapshots(snapshots)
                .build();
            
        } catch (Exception e) {
            logger.severe("Failed to load arena from section: " + e.getMessage());
            return null;
        }
    }
    
    /**
     * Load an arena region from configuration section
     * 
     * @param section The configuration section
     * @param worldName The world name
     * @return The loaded arena region, or null if failed
     */
    @Nullable
    private ArenaRegion loadArenaRegion(@NotNull ConfigurationSection section, @NotNull String worldName) {
        try {
            int minX = section.getInt("min_x");
            int minY = section.getInt("min_y");
            int minZ = section.getInt("min_z");
            int maxX = section.getInt("max_x");
            int maxY = section.getInt("max_y");
            int maxZ = section.getInt("max_z");
            
            return new ArenaRegion(worldName, minX, minY, minZ, maxX, maxY, maxZ);
            
        } catch (Exception e) {
            logger.severe("Failed to load arena region: " + e.getMessage());
            return null;
        }
    }
    
    /**
     * Save an arena to configuration
     * 
     * @param config The configuration to save to
     * @param arena The arena to save
     */
    private void saveArena(@NotNull YamlConfiguration config, @NotNull Arena arena) {
        String path = "arenas." + arena.getName();
        
        config.set(path + ".world", arena.getWorldName());
        config.set(path + ".created_by", arena.getCreatedBy());
        config.set(path + ".created_at", arena.getCreatedAt().format(TIMESTAMP_FORMAT));
        
        // Save region
        ArenaRegion region = arena.getRegion();
        config.set(path + ".region.min_x", region.getMinX());
        config.set(path + ".region.min_y", region.getMinY());
        config.set(path + ".region.min_z", region.getMinZ());
        config.set(path + ".region.max_x", region.getMaxX());
        config.set(path + ".region.max_y", region.getMaxY());
        config.set(path + ".region.max_z", region.getMaxZ());
        
        // Save snapshots
        config.set(path + ".snapshots", new ArrayList<>(arena.getSnapshots()));
    }
    
    /**
     * Check if the storage file exists
     * 
     * @return true if the storage file exists
     */
    public boolean storageExists() {
        return arenasFile.exists();
    }
    
    /**
     * Get storage file information
     * 
     * @return Storage information string
     */
    @NotNull
    public String getStorageInfo() {
        if (!arenasFile.exists()) {
            return "Storage file does not exist";
        }
        
        return "Storage file: " + arenasFile.getAbsolutePath() + 
               " (Size: " + arenasFile.length() + " bytes, Last modified: " + 
               new Date(arenasFile.lastModified()) + ")";
    }
}
