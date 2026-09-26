package com.restoreit.integration;

import com.sk89q.worldedit.bukkit.BukkitAdapter;
import com.sk89q.worldedit.bukkit.WorldEditPlugin;
import com.sk89q.worldedit.regions.Region;
import com.sk89q.worldedit.IncompleteRegionException;
import com.sk89q.worldedit.LocalSession;
import com.sk89q.worldedit.WorldEdit;
import com.sk89q.worldedit.session.SessionManager;
import com.sk89q.worldedit.world.World;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.logging.Logger;

/**
 * WorldEdit integration layer for RestoreIt plugin
 * 
 * This class provides a clean interface to WorldEdit functionality while
 * handling version compatibility and error conditions gracefully.
 * 
 * @author DefectiveVortex
 * @since 1.0
 */
public final class WorldEditIntegration {
    
    private final JavaPlugin plugin;
    private final Logger logger;
    private WorldEditPlugin worldEditPlugin;
    private boolean isAvailable;
    
    /**
     * Create a new WorldEdit integration instance
     * 
     * @param plugin The plugin instance
     */
    public WorldEditIntegration(@NotNull JavaPlugin plugin) {
        this.plugin = plugin;
        this.logger = plugin.getLogger();
        this.isAvailable = false;
        
        initialize();
    }
    
    /**
     * Initialize WorldEdit integration
     */
    private void initialize() {
        
        
        try {
            // Check if WorldEdit plugin is available
            org.bukkit.plugin.Plugin worldEditBukkit = plugin.getServer()
                .getPluginManager().getPlugin("WorldEdit");
            
            if (worldEditBukkit == null) {
                logger.severe("WorldEdit plugin not found! RestoreIt requires WorldEdit to function.");
                return;
            }
            
            if (!worldEditBukkit.isEnabled()) {
                logger.severe("WorldEdit plugin is not enabled! RestoreIt requires WorldEdit to function.");
                return;
            }
            
            // Cast to WorldEdit plugin
            if (worldEditBukkit instanceof WorldEditPlugin) {
                this.worldEditPlugin = (WorldEditPlugin) worldEditBukkit;
                this.isAvailable = true;
                
                logger.info("WorldEdit integration initialized successfully (Version: " + 
                           worldEditPlugin.getPluginMeta().getVersion() + ")");
            } else {
                logger.severe("Invalid WorldEdit plugin instance!");
            }
            
        } catch (Exception e) {
            logger.severe("Failed to initialize WorldEdit integration: " + e.getMessage());
            e.printStackTrace();
            this.isAvailable = false;
        }
    }
    
    /**
     * Check if WorldEdit is available and ready for use
     * 
     * @return true if WorldEdit integration is available
     */
    public boolean isAvailable() {
        return isAvailable && worldEditPlugin != null && worldEditPlugin.isEnabled();
    }
    
    /**
     * Get the player's current WorldEdit selection
     * 
     * @param player The player to get the selection for
     * @return The selected region, or null if no selection or error
     */
    @Nullable
    public Region getPlayerSelection(@NotNull Player player) {
        if (!isAvailable()) {
            logger.warning("WorldEdit not available when getting player selection");
            return null;
        }
        
        try {
            // Get WorldEdit session manager
            SessionManager sessionManager = WorldEdit.getInstance().getSessionManager();
            
            // Get player's session
            LocalSession session = sessionManager.get(BukkitAdapter.adapt(player));
            
            // Get the selection
            World world = BukkitAdapter.adapt(player.getWorld());
            Region selection = session.getSelection(world);
            
            if (selection == null) {
                
                return null;
            }
            
            logger.fine("Retrieved WorldEdit selection for player " + player.getName() + 
                       " (size: " + selection.getVolume() + " blocks)");
            
            return selection;
            
        } catch (IncompleteRegionException e) {
            return null; // only one corner (or none) set: an ordinary "no selection"
        } catch (Exception e) {
            logger.warning("Failed to get WorldEdit selection for player " + player.getName() + 
                          ": " + e.getMessage());
            return null;
        }
    }
    
    /**
     * Check if a player has a valid WorldEdit selection
     * 
     * @param player The player to check
     * @return true if the player has a valid selection
     */
    public boolean hasValidSelection(@NotNull Player player) {
        Region selection = getPlayerSelection(player);
        return selection != null && selection.getVolume() > 0;
    }
    
    /**
     * Get the volume (number of blocks) in a region
     * 
     * @param region The region to calculate volume for
     * @return The number of blocks in the region
     */
    public long getRegionVolume(@NotNull Region region) {
        try {
            return region.getVolume();
        } catch (Exception e) {
            logger.warning("Failed to calculate region volume: " + e.getMessage());
            return 0;
        }
    }
    
    /**
     * Validate that a region is suitable for arena use
     * 
     * @param region The region to validate
     * @param maxSize The maximum allowed size in blocks
     * @return true if the region is valid for arena use
     */
    public boolean isValidArenaRegion(@NotNull Region region, long maxSize) {
        try {
            long volume = region.getVolume();
            
            // Check minimum size
            if (volume < 1) {
                
                return false;
            }
            
            // Check maximum size
            if (volume > maxSize) {
                
                return false;
            }
            
            // Check if region is a valid cuboid (basic validation)
            // Additional validation can be added here for specific region types
            return true;
            
        } catch (Exception e) {
            logger.warning("Failed to validate arena region: " + e.getMessage());
            return false;
        }
    }
    
    /**
     * Get WorldEdit plugin instance
     * 
     * @return The WorldEdit plugin instance, or null if not available
     */
    @Nullable
    public WorldEditPlugin getWorldEditPlugin() {
        return isAvailable() ? worldEditPlugin : null;
    }
    
    /**
     * Get WorldEdit version information
     * 
     * @return Version string, or "Unknown" if not available
     */
    @NotNull
    public String getVersion() {
        if (!isAvailable()) {
            return "Unknown";
        }
        
        return worldEditPlugin.getPluginMeta().getVersion();
    }
    
    /**
     * Check if WorldEdit supports async operations
     * This is used for Paper API optimizations
     * 
     * @return true if async operations are supported
     */
    public boolean supportsAsyncOperations() {
        if (!isAvailable()) {
            return false;
        }
        
        // Check WorldEdit version for async support
        // This is a simplified check - in reality, you'd parse version numbers
        String version = getVersion();
        try {
            // WorldEdit 7.2+ generally supports better async operations
            return !version.startsWith("6.") && !version.equals("Unknown");
        } catch (Exception e) {
            logger.warning("Failed to check WorldEdit async support: " + e.getMessage());
            return false;
        }
    }
    
    /**
     * Get debug information about WorldEdit integration
     * 
     * @return Debug information string
     */
    @NotNull
    public String getDebugInfo() {
        if (!isAvailable()) {
            return "WorldEdit: NOT AVAILABLE";
        }
        
        StringBuilder info = new StringBuilder();
        info.append("WorldEdit Integration:\n");
        info.append("  Version: ").append(getVersion()).append("\n");
        info.append("  Plugin Enabled: ").append(worldEditPlugin.isEnabled()).append("\n");
        info.append("  Async Support: ").append(supportsAsyncOperations()).append("\n");
        
        return info.toString();
    }
}
