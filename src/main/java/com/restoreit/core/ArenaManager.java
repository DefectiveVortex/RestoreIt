package com.restoreit.core;

import com.restoreit.config.ConfigManager;
import com.restoreit.integration.WorldEditIntegration;
import com.restoreit.model.Arena;
import com.restoreit.model.ArenaRegion;
import com.restoreit.storage.ArenaStorage;
import com.sk89q.worldedit.math.BlockVector3;
import com.sk89q.worldedit.regions.Region;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;

/**
 * Arena manager for creating, deleting, and managing arena definitions
 * 
 * Following development plan Phase 2 requirements:
 * - Arena creation and deletion functionality
 * - Region validation using WorldEdit selections
 * - Arena persistence system
 * - Basic arena listing and information commands
 * 
 * Following development rules:
 * - "Single Responsibility: Each class should have one clear responsibility"
 * - "Avoid the use of static methods unless absolutely necessary (favor dependency injection)"
 * 
 * @author DefectiveVortex
 * @since 1.0
 */
public final class ArenaManager {
    
    private final WorldEditIntegration worldEditIntegration;
    private final ConfigManager configManager;
    private final ArenaStorage arenaStorage;
    private final Logger logger;
    
    // Thread-safe storage for arenas
    private final Map<String, Arena> arenas;
    private final Map<String, Set<String>> arenasByWorld;
    
    /**
     * Create a new arena manager
     * 
     * @param plugin The plugin instance
     * @param worldEditIntegration The WorldEdit integration
     * @param configManager The configuration manager
     */
    public ArenaManager(@NotNull JavaPlugin plugin, 
                       @NotNull WorldEditIntegration worldEditIntegration,
                       @NotNull ConfigManager configManager) {
        this.worldEditIntegration = worldEditIntegration;
        this.configManager = configManager;
        this.arenaStorage = new ArenaStorage(plugin);
        this.logger = plugin.getLogger();
        
        // Initialize thread-safe collections
        this.arenas = new ConcurrentHashMap<>();
        this.arenasByWorld = new ConcurrentHashMap<>();
        
        // Load existing arenas from storage
        loadArenasFromStorage();
    }
    
    /**
     * Create a new arena from a player's WorldEdit selection
     * Phase 2 requirement: Arena creation functionality
     * 
     * @param name The arena name (must be unique)
     * @param player The player creating the arena
     * @return The created arena, or null if creation failed
     */
    @Nullable
    public Arena createArena(@NotNull String name, @NotNull Player player) {
        try {
            // Validate input
            if (name.trim().isEmpty()) {
                logger.warning("Arena name cannot be empty");
                return null;
            }
            
            // Check if arena already exists
            if (arenas.containsKey(name.toLowerCase())) {
                return null;
            }
            
            // Get player's WorldEdit selection
            Region selection = worldEditIntegration.getPlayerSelection(player);
            if (selection == null) {
                logger.info("Player " + player.getName() + " has no WorldEdit selection");
                return null;
            }
            
            // Validate selection
            if (!isValidSelection(selection)) {
                return null;
            }
            
            // Convert WorldEdit region to ArenaRegion
            ArenaRegion arenaRegion = convertToArenaRegion(selection, player.getWorld().getName());
            
            // Create arena
            Arena arena = Arena.builder(name)
                .world(player.getWorld())
                .region(arenaRegion)
                .createdBy(player.getName())
                .createdAt(LocalDateTime.now())
                .build();
            
            // Store arena
            storeArena(arena);
            
            // Save to persistent storage
            arenaStorage.saveArena(arena);
            
            return arena;
            
        } catch (Exception e) {
            logger.severe("Failed to create arena '" + name + "': " + e.getMessage());
            e.printStackTrace();
            return null;
        }
    }
    
    /**
     * Delete an existing arena
     * Phase 2 requirement: Arena deletion functionality
     * 
     * @param name The arena name to delete
     * @return true if the arena was deleted successfully
     */
    public boolean deleteArena(@NotNull String name) {
        try {
            String arenaKey = name.toLowerCase();
            Arena arena = arenas.get(arenaKey);
            
            if (arena == null) {
                logger.info("Arena '" + name + "' not found for deletion");
                return false;
            }
            
            // Remove from storage
            removeArena(arena);
            
            // Delete from persistent storage
            arenaStorage.deleteArena(name);
            
            logger.info("Arena '" + name + "' deleted successfully");
            return true;
            
        } catch (Exception e) {
            logger.severe("Failed to delete arena '" + name + "': " + e.getMessage());
            e.printStackTrace();
            return false;
        }
    }
    
    /**
     * Get an arena by name
     * 
     * @param name The arena name
     * @return The arena, or null if not found
     */
    @Nullable
    public Arena getArena(@NotNull String name) {
        return arenas.get(name.toLowerCase());
    }
    
    /**
     * Check if an arena exists
     * 
     * @param name The arena name
     * @return true if the arena exists
     */
    public boolean arenaExists(@NotNull String name) {
        return arenas.containsKey(name.toLowerCase());
    }
    
    /**
     * Get all arenas
     * Phase 2 requirement: Basic arena listing
     * 
     * @return Collection of all arenas
     */
    @NotNull
    public Collection<Arena> getAllArenas() {
        return Collections.unmodifiableCollection(arenas.values());
    }
    
    /**
     * Get arenas in a specific world
     * 
     * @param worldName The world name
     * @return Collection of arenas in the specified world
     */
    @NotNull
    public Collection<Arena> getArenasInWorld(@NotNull String worldName) {
        Set<String> arenaNames = arenasByWorld.getOrDefault(worldName, Collections.emptySet());
        return arenaNames.stream()
            .map(arenas::get)
            .filter(Objects::nonNull)
            .toList();
    }
    
    /**
     * Get the number of arenas
     * 
     * @return The arena count
     */
    public int getArenaCount() {
        return arenas.size();
    }
    
    /**
     * Get arena names matching a pattern
     * 
     * @param pattern The pattern to match (case-insensitive)
     * @return List of matching arena names
     */
    @NotNull
    public List<String> getArenaNames(@Nullable String pattern) {
        if (pattern == null || pattern.trim().isEmpty()) {
            return new ArrayList<>(arenas.keySet());
        }
        
        String lowerPattern = pattern.toLowerCase();
        return arenas.keySet().stream()
            .filter(name -> name.contains(lowerPattern))
            .sorted()
            .toList();
    }
    
    /**
     * Validate a WorldEdit selection for arena creation
     * Phase 2 requirement: Region validation using WorldEdit selections
     * 
     * @param selection The WorldEdit selection
     * @return true if the selection is valid for arena creation
     */
    private boolean isValidSelection(@NotNull Region selection) {
        // Check if WorldEdit integration is available
        if (!worldEditIntegration.isAvailable()) {
            logger.warning("WorldEdit integration not available for selection validation");
            return false;
        }
        
        // Validate using WorldEdit integration
        long maxSize = configManager.getMaxArenaSize();
        if (!worldEditIntegration.isValidArenaRegion(selection, maxSize)) {
            logger.info("Selection failed arena region validation");
            return false;
        }
        
        // Additional validation can be added here
        long volume = selection.getVolume();
        if (volume < 1) {
            logger.info("Selection is too small: " + volume + " blocks");
            return false;
        }
        
        if (volume > maxSize) {
            logger.info("Selection is too large: " + volume + " blocks (max: " + maxSize + ")");
            return false;
        }
        
        return true;
    }
    
    /**
     * Convert a WorldEdit Region to an ArenaRegion
     * 
     * @param region The WorldEdit region
     * @param worldName The world name
     * @return The converted ArenaRegion
     */
    @NotNull
    private ArenaRegion convertToArenaRegion(@NotNull Region region, @NotNull String worldName) {
        BlockVector3 min = region.getMinimumPoint();
        BlockVector3 max = region.getMaximumPoint();
        
        return new ArenaRegion(
            worldName,
            min.getX(), min.getY(), min.getZ(),
            max.getX(), max.getY(), max.getZ()
        );
    }
    
    /**
     * Store an arena in memory
     * 
     * @param arena The arena to store
     */
    private void storeArena(@NotNull Arena arena) {
        String arenaKey = arena.getName().toLowerCase();
        arenas.put(arenaKey, arena);
        
        // Update world index
        arenasByWorld.computeIfAbsent(arena.getWorldName(), k -> ConcurrentHashMap.newKeySet())
            .add(arenaKey);
    }
    
    /**
     * Remove an arena from memory
     * 
     * @param arena The arena to remove
     */
    private void removeArena(@NotNull Arena arena) {
        String arenaKey = arena.getName().toLowerCase();
        arenas.remove(arenaKey);
        
        // Update world index
        Set<String> worldArenas = arenasByWorld.get(arena.getWorldName());
        if (worldArenas != null) {
            worldArenas.remove(arenaKey);
            if (worldArenas.isEmpty()) {
                arenasByWorld.remove(arena.getWorldName());
            }
        }
    }
    
    /**
     * Update an arena's snapshot list
     * This method is called by SnapshotManager to keep arena data consistent
     * 
     * @param arenaName The arena name
     * @param snapshots The updated set of snapshots
     */
    public void updateArenaSnapshots(@NotNull String arenaName, @NotNull Set<String> snapshots) {
        String arenaKey = arenaName.toLowerCase();
        Arena arena = arenas.get(arenaKey);
        
        if (arena != null) {
            Arena updatedArena = arena.withSnapshots(snapshots);
            arenas.put(arenaKey, updatedArena);
            
        }
    }
    
    /**
     * Get debug information about the arena manager
     * 
     * @return Debug information string
     */
    @NotNull
    public String getDebugInfo() {
        StringBuilder info = new StringBuilder();
        info.append("Arena Manager Debug Info:\n");
        info.append("  Total Arenas: ").append(arenas.size()).append("\n");
        info.append("  Worlds with Arenas: ").append(arenasByWorld.size()).append("\n");
        
        for (Map.Entry<String, Set<String>> entry : arenasByWorld.entrySet()) {
            info.append("    ").append(entry.getKey()).append(": ")
                .append(entry.getValue().size()).append(" arenas\n");
        }
        
        return info.toString();
    }
    
    /**
     * Clear all arenas (for testing purposes)
     */
    public void clearAll() {
        arenas.clear();
        arenasByWorld.clear();
        logger.info("All arenas cleared");
    }
    
    /**
     * Load arenas from persistent storage
     * Phase 2 requirement: Arena persistence system
     */
    private void loadArenasFromStorage() {
        try {
            Map<String, Arena> loadedArenas = arenaStorage.loadArenas();
            
            for (Arena arena : loadedArenas.values()) {
                storeArena(arena);
            }
            
            logger.info("Loaded " + loadedArenas.size() + " arenas from storage");
            
        } catch (Exception e) {
            logger.severe("Failed to load arenas from storage: " + e.getMessage());
            e.printStackTrace();
        }
    }
    
    /**
     * Save all arenas to persistent storage
     * 
     * @return true if saved successfully
     */
    public boolean saveAllArenas() {
        try {
            return arenaStorage.saveArenas(arenas.values());
        } catch (Exception e) {
            logger.severe("Failed to save all arenas: " + e.getMessage());
            e.printStackTrace();
            return false;
        }
    }
    
    /**
     * Check for arena overlaps
     * Phase 2 requirement: Arena validation including overlap detection
     * 
     * @param newRegion The region to check for overlaps
     * @param excludeArena Arena to exclude from overlap check (null to check all)
     * @return List of arena names that overlap with the given region
     */
    @NotNull
    public List<String> findOverlappingArenas(@NotNull ArenaRegion newRegion, @Nullable String excludeArena) {
        List<String> overlapping = new ArrayList<>();
        
        // Get arenas in the same world
        Collection<Arena> worldArenas = getArenasInWorld(newRegion.getWorldName());
        
        for (Arena arena : worldArenas) {
            // Skip the arena we're excluding (useful for arena updates)
            if (excludeArena != null && arena.getName().equalsIgnoreCase(excludeArena)) {
                continue;
            }
            
            // Check if regions overlap
            if (arena.getRegion().overlaps(newRegion)) {
                overlapping.add(arena.getName());
            }
        }
        
        return overlapping;
    }
    
    /**
     * Validate that an arena can be created at the given region
     * Phase 2 requirement: Enhanced region validation
     * 
     * @param name The arena name
     * @param region The region to validate
     * @return ValidationResult with success status and error message
     */
    @NotNull
    public ValidationResult validateArenaCreation(@NotNull String name, @NotNull ArenaRegion region) {
        // Check name validity
        if (name.trim().isEmpty()) {
            return ValidationResult.error("Arena name cannot be empty");
        }
        
        if (arenaExists(name)) {
            return ValidationResult.error("Arena '" + name + "' already exists");
        }
        
        // Check size limits
        long volume = region.getVolume();
        long maxSize = configManager.getMaxArenaSize();
        
        if (volume < 1) {
            return ValidationResult.error("Arena region is too small: " + volume + " blocks");
        }
        
        if (volume > maxSize) {
            return ValidationResult.error("Arena region is too large: " + volume + " blocks (max: " + maxSize + ")");
        }
        
        // Check for overlaps
        List<String> overlapping = findOverlappingArenas(region, null);
        if (!overlapping.isEmpty()) {
            return ValidationResult.error("Arena would overlap with existing arenas: " + String.join(", ", overlapping));
        }
        
        return ValidationResult.success();
    }
    
    /**
     * Get arenas within a certain distance of a location
     * 
     * @param worldName The world name
     * @param x X coordinate
     * @param y Y coordinate  
     * @param z Z coordinate
     * @param radius Search radius in blocks
     * @return List of arenas within the specified radius
     */
    @NotNull
    public List<Arena> getArenasNear(@NotNull String worldName, int x, int y, int z, int radius) {
        return getArenasInWorld(worldName).stream()
            .filter(arena -> arena.getRegion().isWithinDistance(x, y, z, radius))
            .sorted((a, b) -> Double.compare(
                a.getRegion().getDistanceFrom(x, y, z),
                b.getRegion().getDistanceFrom(x, y, z)
            ))
            .toList();
    }
    
    /**
     * Get arena statistics
     * 
     * @return ArenaStatistics object with various stats
     */
    @NotNull
    public ArenaStatistics getStatistics() {
        long totalBlocks = arenas.values().stream()
            .mapToLong(Arena::getBlockCount)
            .sum();
        
        int totalSnapshots = arenas.values().stream()
            .mapToInt(Arena::getSnapshotCount)
            .sum();
        
        Map<String, Integer> arenasByWorldCount = new HashMap<>();
        for (Map.Entry<String, Set<String>> entry : arenasByWorld.entrySet()) {
            arenasByWorldCount.put(entry.getKey(), entry.getValue().size());
        }
        
        return new ArenaStatistics(
            arenas.size(),
            totalBlocks,
            totalSnapshots,
            arenasByWorldCount
        );
    }
    
    /**
     * Validation result for arena operations
     */
    public static final class ValidationResult {
        private final boolean success;
        private final String errorMessage;
        
        private ValidationResult(boolean success, @Nullable String errorMessage) {
            this.success = success;
            this.errorMessage = errorMessage;
        }
        
        public static ValidationResult success() {
            return new ValidationResult(true, null);
        }
        
        public static ValidationResult error(@NotNull String message) {
            return new ValidationResult(false, message);
        }
        
        public boolean isSuccess() {
            return success;
        }
        
        @Nullable
        public String getErrorMessage() {
            return errorMessage;
        }
    }
    
    /**
     * Arena statistics data class
     */
    public static final class ArenaStatistics {
        private final int totalArenas;
        private final long totalBlocks;
        private final int totalSnapshots;
        private final Map<String, Integer> arenasByWorld;
        
        public ArenaStatistics(int totalArenas, long totalBlocks, int totalSnapshots, 
                             @NotNull Map<String, Integer> arenasByWorld) {
            this.totalArenas = totalArenas;
            this.totalBlocks = totalBlocks;
            this.totalSnapshots = totalSnapshots;
            this.arenasByWorld = Collections.unmodifiableMap(new HashMap<>(arenasByWorld));
        }
        
        public int getTotalArenas() { return totalArenas; }
        public long getTotalBlocks() { return totalBlocks; }
        public int getTotalSnapshots() { return totalSnapshots; }
        @NotNull public Map<String, Integer> getArenasByWorld() { return arenasByWorld; }
    }
}
