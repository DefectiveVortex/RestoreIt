package com.restoreit.core;

import com.restoreit.config.ConfigManager;
import com.restoreit.integration.WorldEditIntegration;
import com.restoreit.model.Arena;
import com.restoreit.model.Snapshot;
import com.restoreit.model.Snapshot.SnapshotStatus;
import com.restoreit.storage.SnapshotStorage;
import com.sk89q.worldedit.EditSession;
import com.sk89q.worldedit.WorldEdit;
import com.sk89q.worldedit.bukkit.BukkitAdapter;
import com.sk89q.worldedit.extent.clipboard.BlockArrayClipboard;
import com.sk89q.worldedit.extent.clipboard.Clipboard;
import com.sk89q.worldedit.extent.clipboard.io.*;
import com.sk89q.worldedit.function.operation.ForwardExtentCopy;
import com.sk89q.worldedit.function.operation.Operations;
import com.sk89q.worldedit.math.BlockVector3;
import com.sk89q.worldedit.regions.CuboidRegion;
import com.sk89q.worldedit.regions.Region;
import com.sk89q.worldedit.world.World;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;

/**
 * Snapshot manager for creating, storing, and managing arena snapshots
 * 
 * Phase 3 requirements:
 * - "Block Data Capture - Efficient WorldEdit-based snapshot creation"
 * - "Compression & Storage - Optimized snapshot file management"
 * - "Performance Optimization - Async operations and memory management"
 * 
 * Following development rules:
 * - "Single Responsibility: Each class should have one clear responsibility"
 * - "Avoid the use of static methods unless absolutely necessary (favor dependency injection)"
 * 
 * @author DefectiveVortex
 * @since 1.0
 */
public final class SnapshotManager {
    
    private final JavaPlugin plugin;
    private final WorldEditIntegration worldEditIntegration;
    private final ConfigManager configManager;
    private final SnapshotStorage snapshotStorage;
    private final Logger logger;
    
    // Thread-safe storage for snapshots
    private final Map<String, Map<String, Snapshot>> snapshots; // arena -> snapshot name -> snapshot
    private final Map<String, Snapshot> activeOperations; // operation ID -> snapshot being processed
    
    /**
     * Create a new snapshot manager
     * 
     * @param plugin The plugin instance
     * @param worldEditIntegration The WorldEdit integration
     * @param configManager The configuration manager
     */
    public SnapshotManager(@NotNull JavaPlugin plugin,
                          @NotNull WorldEditIntegration worldEditIntegration,
                          @NotNull ConfigManager configManager) {
        this.plugin = plugin;
        this.worldEditIntegration = worldEditIntegration;
        this.configManager = configManager;
        this.snapshotStorage = new SnapshotStorage(plugin, configManager);
        this.logger = plugin.getLogger();
        
        // Initialize thread-safe collections
        this.snapshots = new ConcurrentHashMap<>();
        this.activeOperations = new ConcurrentHashMap<>();
        
        // Load existing snapshots from storage
        loadSnapshotsFromStorage();
    }
    
    /**
     * Get the snapshot storage instance
     * 
     * @return The snapshot storage
     */
    @NotNull
    public SnapshotStorage getSnapshotStorage() {
        return snapshotStorage;
    }
    
    /**
     * Create a new snapshot of an arena
     * Phase 3 requirement: Block Data Capture
     * 
     * @param arena The arena to snapshot
     * @param snapshotName The snapshot name (must be unique within arena)
     * @param player The player creating the snapshot
     * @param description Optional description
     * @return CompletableFuture that completes with the created snapshot, or null if failed
     */
    @NotNull
    public CompletableFuture<Snapshot> createSnapshot(@NotNull Arena arena,
                                                     @NotNull String snapshotName,
                                                     @NotNull Player player,
                                                     @Nullable String description) {
        CompletableFuture<Snapshot> future = new CompletableFuture<>();
        
        try {
            // Validate inputs
            if (snapshotName.trim().isEmpty()) {
                future.completeExceptionally(new IllegalArgumentException("Snapshot name cannot be empty"));
                return future;
            }
            
            // Check if snapshot already exists
            if (hasSnapshot(arena.getName(), snapshotName)) {
                future.completeExceptionally(new IllegalArgumentException("Snapshot '" + snapshotName + "' already exists in arena '" + arena.getName() + "'"));
                return future;
            }
            
            // Check arena snapshot limit
            int currentCount = getSnapshotCount(arena.getName());
            int maxSnapshots = configManager.getMaxSnapshotsPerArena();
            if (currentCount >= maxSnapshots) {
                future.completeExceptionally(new IllegalArgumentException("Arena has reached maximum snapshot limit (" + maxSnapshots + ")"));
                return future;
            }
            
            // Create snapshot object in CREATING status
            Snapshot snapshot = Snapshot.builder(snapshotName, arena.getName())
                .worldName(arena.getWorldName())
                .createdBy(player.getName())
                .description(description)
                .status(SnapshotStatus.CREATING)
                .build();
            
            // Store in active operations
            String operationId = generateOperationId(arena.getName(), snapshotName);
            activeOperations.put(operationId, snapshot);
            
            // Create snapshot asynchronously if configured
            if (configManager.isAsyncOperationsEnabled()) {
                createSnapshotAsync(arena, snapshot, future, operationId);
            } else {
                createSnapshotSync(arena, snapshot, future, operationId);
            }
            
        } catch (Exception e) {
            logger.severe("Failed to start snapshot creation: " + e.getMessage());
            future.completeExceptionally(e);
        }
        
        return future;
    }
    
    /**
     * Create snapshot synchronously (runs on main thread for WorldEdit compatibility)
     */
    private void createSnapshotSync(@NotNull Arena arena, @NotNull Snapshot snapshot,
                                  @NotNull CompletableFuture<Snapshot> future, @NotNull String operationId) {
        try {
            // Capture blocks on main thread (WorldEdit requirement)
            Snapshot completedSnapshot = captureArenaBlocks(arena, snapshot);
            
            // Store snapshot in memory
            storeSnapshot(completedSnapshot);
            
            // Save to persistent storage asynchronously to avoid blocking main thread
            CompletableFuture.runAsync(() -> {
                try {
                    snapshotStorage.saveSnapshot(completedSnapshot);
                } catch (Exception e) {
                    logger.warning("Failed to save snapshot to persistent storage: " + e.getMessage());
                }
            });
            
            // Remove from active operations
            activeOperations.remove(operationId);
            
            future.complete(completedSnapshot);
            
        } catch (Exception e) {
            logger.severe("Failed to create snapshot '" + snapshot.getName() + "': " + e.getMessage());
            
            // Mark as error
            Snapshot errorSnapshot = snapshot.withStatus(SnapshotStatus.ERROR);
            storeSnapshot(errorSnapshot);
            activeOperations.remove(operationId);
            
            future.completeExceptionally(e);
        }
    }
    
    /**
     * Create snapshot on main thread (WorldEdit requires main thread)
     */
    private void createSnapshotAsync(@NotNull Arena arena, @NotNull Snapshot snapshot,
                                   @NotNull CompletableFuture<Snapshot> future, @NotNull String operationId) {
        new BukkitRunnable() {
            @Override
            public void run() {
                createSnapshotSync(arena, snapshot, future, operationId);
            }
        }.runTask(plugin); // Use runTask instead of runTaskAsynchronously for main thread
    }
    
    /**
     * Capture arena blocks using WorldEdit
     * Phase 3 requirement: Efficient WorldEdit-based snapshot creation
     */
    @NotNull
    private Snapshot captureArenaBlocks(@NotNull Arena arena, @NotNull Snapshot snapshot) throws Exception {
        if (!worldEditIntegration.isAvailable()) {
            throw new IllegalStateException("WorldEdit integration not available");
        }
        
        // Convert arena region to WorldEdit region
        World world = BukkitAdapter.adapt(Bukkit.getWorld(arena.getWorldName()));
        BlockVector3 min = BlockVector3.at(
            arena.getRegion().getMinX(),
            arena.getRegion().getMinY(),
            arena.getRegion().getMinZ()
        );
        BlockVector3 max = BlockVector3.at(
            arena.getRegion().getMaxX(),
            arena.getRegion().getMaxY(),
            arena.getRegion().getMaxZ()
        );
        
        Region region = new CuboidRegion(world, min, max);
        
        // Create clipboard
        BlockArrayClipboard clipboard = new BlockArrayClipboard(region);
        
        // Copy blocks to clipboard
        try (EditSession editSession = WorldEdit.getInstance().newEditSession(world)) {
            ForwardExtentCopy forwardExtentCopy = new ForwardExtentCopy(
                editSession, region, clipboard, region.getMinimumPoint()
            );
            
            Operations.complete(forwardExtentCopy);
        }
        
        // Save clipboard to file with compression
        File snapshotFile = snapshotStorage.getSnapshotFile(snapshot);
        long blockCount = region.getVolume();
        long fileSize = saveClipboardToFile(clipboard, snapshotFile);
        
        // Create updated snapshot with actual block count and file size
        return Snapshot.builder(snapshot.getName(), snapshot.getArenaName())
            .worldName(snapshot.getWorldName())
            .createdAt(snapshot.getCreatedAt())
            .createdBy(snapshot.getCreatedBy())
            .description(snapshot.getDescription())
            .blockCount(blockCount)
            .fileSize(fileSize)
            .fileName(snapshot.getFileName())
            .status(SnapshotStatus.READY)
            .build();
    }
    
    /**
     * Save clipboard to file with compression
     * Phase 3 requirement: Compression & Storage
     */
    private long saveClipboardToFile(@NotNull Clipboard clipboard, @NotNull File file) throws IOException {
        file.getParentFile().mkdirs();
        
        // Use Sponge Schematic format (WorldEdit's native format)
        ClipboardFormat format = BuiltInClipboardFormat.SPONGE_SCHEMATIC;
        
        // Save without additional compression - Sponge format handles compression internally
        try (FileOutputStream fos = new FileOutputStream(file);
             ClipboardWriter writer = format.getWriter(fos)) {
            
            writer.write(clipboard);
        }
        
        return file.length();
    }
    
    /**
     * Delete a snapshot
     * 
     * @param arenaName The arena name
     * @param snapshotName The snapshot name
     * @return true if deleted successfully
     */
    public boolean deleteSnapshot(@NotNull String arenaName, @NotNull String snapshotName) {
        try {
            Map<String, Snapshot> arenaSnapshots = snapshots.get(arenaName.toLowerCase());
            if (arenaSnapshots == null) {
                return false;
            }
            
            Snapshot snapshot = arenaSnapshots.remove(snapshotName.toLowerCase());
            if (snapshot == null) {
                return false;
            }
            
            // Delete from persistent storage
            snapshotStorage.deleteSnapshot(snapshot);
            
            // Clean up empty arena entry
            if (arenaSnapshots.isEmpty()) {
                snapshots.remove(arenaName.toLowerCase());
            }
            
            return true;
            
        } catch (Exception e) {
            logger.severe("Failed to delete snapshot '" + snapshotName + "': " + e.getMessage());
            return false;
        }
    }
    
    /**
     * Get a snapshot by arena and name
     * 
     * @param arenaName The arena name
     * @param snapshotName The snapshot name
     * @return The snapshot, or null if not found
     */
    @Nullable
    public Snapshot getSnapshot(@NotNull String arenaName, @NotNull String snapshotName) {
        Map<String, Snapshot> arenaSnapshots = snapshots.get(arenaName.toLowerCase());
        if (arenaSnapshots == null) {
            return null;
        }
        return arenaSnapshots.get(snapshotName.toLowerCase());
    }
    
    /**
     * Check if a snapshot exists
     * 
     * @param arenaName The arena name
     * @param snapshotName The snapshot name
     * @return true if the snapshot exists
     */
    public boolean hasSnapshot(@NotNull String arenaName, @NotNull String snapshotName) {
        return getSnapshot(arenaName, snapshotName) != null;
    }
    
    /**
     * Get all snapshots for an arena
     * 
     * @param arenaName The arena name
     * @return Collection of snapshots for the arena
     */
    @NotNull
    public Collection<Snapshot> getSnapshots(@NotNull String arenaName) {
        Map<String, Snapshot> arenaSnapshots = snapshots.get(arenaName.toLowerCase());
        if (arenaSnapshots == null) {
            return Collections.emptyList();
        }
        return Collections.unmodifiableCollection(arenaSnapshots.values());
    }
    
    /**
     * Get the number of snapshots for an arena
     * 
     * @param arenaName The arena name
     * @return The snapshot count
     */
    public int getSnapshotCount(@NotNull String arenaName) {
        Map<String, Snapshot> arenaSnapshots = snapshots.get(arenaName.toLowerCase());
        return arenaSnapshots != null ? arenaSnapshots.size() : 0;
    }
    
    /**
     * Get the total number of snapshots across all arenas
     * 
     * @return The total snapshot count
     */
    public int getTotalSnapshotCount() {
        return snapshots.values().stream()
            .mapToInt(Map::size)
            .sum();
    }
    
    /**
     * Get all snapshots across all arenas
     * 
     * @return Collection of all snapshots
     */
    @NotNull
    public Collection<Snapshot> getAllSnapshots() {
        return snapshots.values().stream()
            .flatMap(map -> map.values().stream())
            .toList();
    }
    
    /**
     * Store a snapshot in memory
     * 
     * @param snapshot The snapshot to store
     */
    private void storeSnapshot(@NotNull Snapshot snapshot) {
        snapshots.computeIfAbsent(snapshot.getArenaName().toLowerCase(), k -> new ConcurrentHashMap<>())
            .put(snapshot.getName().toLowerCase(), snapshot);
    }
    
    /**
     * Load snapshots from persistent storage
     */
    private void loadSnapshotsFromStorage() {
        try {
            Map<String, Map<String, Snapshot>> loadedSnapshots = snapshotStorage.loadSnapshots();
            
            for (Map.Entry<String, Map<String, Snapshot>> arenaEntry : loadedSnapshots.entrySet()) {
                for (Snapshot snapshot : arenaEntry.getValue().values()) {
                    storeSnapshot(snapshot);
                }
            }
            
        } catch (Exception e) {
            logger.severe("Failed to load snapshots from storage: " + e.getMessage());
            e.printStackTrace();
        }
    }
    
    /**
     * Generate operation ID for tracking
     * 
     * @param arenaName The arena name
     * @param snapshotName The snapshot name
     * @return Generated operation ID
     */
    @NotNull
    private String generateOperationId(@NotNull String arenaName, @NotNull String snapshotName) {
        return arenaName.toLowerCase() + ":" + snapshotName.toLowerCase() + ":" + System.currentTimeMillis();
    }
    
    /**
     * Get currently active operations
     * 
     * @return Map of operation ID to snapshot
     */
    @NotNull
    public Map<String, Snapshot> getActiveOperations() {
        return Collections.unmodifiableMap(activeOperations);
    }
    
    /**
     * Check if there are any active operations
     * 
     * @return true if there are active operations
     */
    public boolean hasActiveOperations() {
        return !activeOperations.isEmpty();
    }
    
    /**
     * Get debug information about the snapshot manager
     * 
     * @return Debug information string
     */
    @NotNull
    public String getDebugInfo() {
        StringBuilder info = new StringBuilder();
        info.append("Snapshot Manager Debug Info:\n");
        info.append("  Total Snapshots: ").append(getTotalSnapshotCount()).append("\n");
        info.append("  Active Operations: ").append(activeOperations.size()).append("\n");
        info.append("  Arenas with Snapshots: ").append(snapshots.size()).append("\n");
        
        for (Map.Entry<String, Map<String, Snapshot>> entry : snapshots.entrySet()) {
            info.append("    ").append(entry.getKey()).append(": ")
                .append(entry.getValue().size()).append(" snapshots\n");
        }
        
        return info.toString();
    }
    
    /**
     * Clean up old snapshots based on configuration limits
     * 
     * @param arenaName The arena name
     * @return Number of snapshots cleaned up
     */
    public int cleanupOldSnapshots(@NotNull String arenaName) {
        Map<String, Snapshot> arenaSnapshots = snapshots.get(arenaName.toLowerCase());
        if (arenaSnapshots == null || arenaSnapshots.isEmpty()) {
            return 0;
        }
        
        int maxSnapshots = configManager.getMaxSnapshotsPerArena();
        if (arenaSnapshots.size() <= maxSnapshots) {
            return 0;
        }
        
        // Sort by creation time (oldest first)
        List<Snapshot> sortedSnapshots = arenaSnapshots.values().stream()
            .sorted(Comparator.comparing(Snapshot::getCreatedAt))
            .toList();
        
        int toRemove = arenaSnapshots.size() - maxSnapshots;
        int removed = 0;
        
        for (int i = 0; i < toRemove && i < sortedSnapshots.size(); i++) {
            Snapshot snapshot = sortedSnapshots.get(i);
            if (deleteSnapshot(arenaName, snapshot.getName())) {
                removed++;
            }
        }
        
        return removed;
    }
    
    /**
     * Shutdown the snapshot manager
     */
    public void shutdown() {
        // Wait for active operations to complete (with timeout)
        long timeout = System.currentTimeMillis() + 30000; // 30 seconds
        while (!activeOperations.isEmpty() && System.currentTimeMillis() < timeout) {
            try {
                Thread.sleep(100);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
        
        if (!activeOperations.isEmpty()) {
            logger.warning("Shutdown with " + activeOperations.size() + " active operations remaining");
        }
    }
}
