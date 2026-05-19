package com.restoreit.core;

import com.restoreit.config.ConfigManager;
import com.restoreit.integration.WorldEditIntegration;
import com.restoreit.model.Arena;
import com.restoreit.model.Snapshot;
import com.restoreit.storage.SnapshotStorage;
import com.restoreit.util.MessageManager;
import com.sk89q.worldedit.EditSession;
import com.sk89q.worldedit.WorldEdit;
import com.sk89q.worldedit.bukkit.BukkitAdapter;
import com.sk89q.worldedit.extent.clipboard.Clipboard;
import com.sk89q.worldedit.extent.clipboard.io.BuiltInClipboardFormat;
import com.sk89q.worldedit.extent.clipboard.io.ClipboardFormat;
import com.sk89q.worldedit.extent.clipboard.io.ClipboardFormats;
import com.sk89q.worldedit.extent.clipboard.io.ClipboardReader;
import com.sk89q.worldedit.function.operation.Operation;
import com.sk89q.worldedit.function.operation.Operations;
import com.sk89q.worldedit.math.BlockVector3;
import com.sk89q.worldedit.session.ClipboardHolder;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Restore manager for executing arena restoration operations
 * 
 * Phase 4 implementation providing:
 * - Arena restoration functionality
 * - Asynchronous restoration processing  
 * - Restoration progress tracking
 * - Error handling and rollback capabilities
 * - Batch block operations for performance
 * 
 * Following development rules:
 * - "Use asynchronous processing for all potentially blocking operations"
 * - "Batch operations for bulk block manipulations"
 * - "Handle all error conditions gracefully without crashing the plugin"
 * - "Provide clear, actionable error messages to users"
 * 
 * @author DefectiveVortex
 * @since 1.0
 */
public final class RestoreManager {
    
    private final JavaPlugin plugin;
    private final WorldEditIntegration worldEditIntegration;
    private final ConfigManager configManager;
    private final MessageManager messageManager;
    private final SnapshotStorage snapshotStorage;
    private final Logger logger;
    
    // Track ongoing restoration operations
    private final Map<UUID, RestoreOperation> activeRestorations;
    
    /**
     * Create a new restore manager
     * 
     * @param plugin The plugin instance
     * @param worldEditIntegration The WorldEdit integration
     * @param configManager The configuration manager
     * @param messageManager The message manager
     * @param snapshotStorage The snapshot storage
     */
    public RestoreManager(@NotNull JavaPlugin plugin,
                         @NotNull WorldEditIntegration worldEditIntegration,
                         @NotNull ConfigManager configManager,
                         @NotNull MessageManager messageManager,
                         @NotNull SnapshotStorage snapshotStorage) {
        this.plugin = plugin;
        this.worldEditIntegration = worldEditIntegration;
        this.configManager = configManager;
        this.messageManager = messageManager;
        this.snapshotStorage = snapshotStorage;
        this.logger = plugin.getLogger();
        this.activeRestorations = new ConcurrentHashMap<>();
    }
    
    /**
     * Restore an arena to a specific snapshot state
     * 
     * @param arena The arena to restore
     * @param snapshot The snapshot to restore to
     * @param initiator The player/sender who initiated the restoration
     * @return CompletableFuture that completes when restoration is done
     */
    @NotNull
    public CompletableFuture<RestoreResult> restoreArena(@NotNull Arena arena, @NotNull Snapshot snapshot,
                                                        @NotNull CommandSender initiator) {
        // Check if arena is already being restored
        UUID operationId = UUID.randomUUID();
        if (isArenaBeingRestored(arena)) {
            CompletableFuture<RestoreResult> future = new CompletableFuture<>();
            future.complete(RestoreResult.failure("Arena '" + arena.getName() + "' is already being restored"));
            return future;
        }

        if (activeRestorations.size() >= configManager.getMaxConcurrentRestores()) {
            CompletableFuture<RestoreResult> future = new CompletableFuture<>();
            future.complete(RestoreResult.failure("Maximum concurrent restore limit reached"));
            return future;
        }
        
        // Create restore operation tracker
        RestoreOperation operation = new RestoreOperation(operationId, arena, snapshot, initiator, LocalDateTime.now());
        activeRestorations.put(operationId, operation);
        
        // Execute restoration asynchronously
        return CompletableFuture.supplyAsync(() -> {
            try {
                messageManager.sendInfo(initiator, "§6Starting restoration of arena '§e" + arena.getName() + 
                    "§6' to snapshot '§e" + snapshot.getName() + "§6'...");
                
                // Load snapshot data
                operation.setStatus(RestoreStatus.LOADING_SNAPSHOT);
                Optional<Clipboard> clipboardOpt = loadSnapshotClipboard(snapshot);
                if (clipboardOpt.isEmpty()) {
                    return RestoreResult.failure("Failed to load snapshot data");
                }
                
                Clipboard clipboard = clipboardOpt.get();
                operation.setStatus(RestoreStatus.RESTORING_BLOCKS);
                
                // Execute restoration on main thread (WorldEdit requirement)
                CompletableFuture<RestoreResult> mainThreadResult = new CompletableFuture<>();
                
                Bukkit.getScheduler().runTask(plugin, () -> {
                    try {
                        performMainThreadRestoration(arena, clipboard, operation, mainThreadResult);
                    } catch (Exception e) {
                        logger.log(Level.SEVERE, "Error during main thread restoration", e);
                        mainThreadResult.complete(RestoreResult.failure("Restoration failed: " + e.getMessage()));
                    }
                });
                
                // Wait for main thread operation to complete
                RestoreResult result = mainThreadResult.get(30, TimeUnit.SECONDS);
                
                if (result.isSuccess()) {
                    operation.setStatus(RestoreStatus.COMPLETED);
                    messageManager.sendSuccess(initiator, "§aArena '§e" + arena.getName() + 
                        "§a' successfully restored to snapshot '§e" + snapshot.getName() + "§a'!");
                    
                    String duration = String.format("%.2f", operation.getDurationSeconds());
                    messageManager.sendInfo(initiator, "§7Restoration completed in §f" + duration + "s");
                } else {
                    operation.setStatus(RestoreStatus.FAILED);
                    messageManager.sendError(initiator, "§cRestoration failed: " + result.getErrorMessage());
                }
                
                return result;
                
            } catch (Exception e) {
                logger.log(Level.SEVERE, "Error during arena restoration", e);
                operation.setStatus(RestoreStatus.FAILED);
                return RestoreResult.failure("Restoration failed: " + e.getMessage());
            } finally {
                // Clean up operation tracker
                activeRestorations.remove(operationId);
            }
        });
    }
    
    /**
     * Perform the actual restoration on the main thread
     */
    private void performMainThreadRestoration(@NotNull Arena arena, @NotNull Clipboard clipboard,
                                            @NotNull RestoreOperation operation, 
                                            @NotNull CompletableFuture<RestoreResult> result) {
        try {
            // Verify WorldEdit is available
            if (!worldEditIntegration.isAvailable()) {
                result.complete(RestoreResult.failure("WorldEdit is not available"));
                return;
            }
            
            // Get world from arena
            org.bukkit.World bukkitWorld = Bukkit.getWorld(arena.getWorldName());
            if (bukkitWorld == null) {
                result.complete(RestoreResult.failure("World '" + arena.getWorldName() + "' not found"));
                return;
            }
            
            try (EditSession editSession = WorldEdit.getInstance().newEditSession(
                BukkitAdapter.adapt(bukkitWorld)
            )) {
                // Apply configuration settings to edit session
                int blockChangeLimit = configManager.getBatchSize() * 1000; // Use batch size as a multiplier
                editSession.setBlockChangeLimit(blockChangeLimit);

                // Calculate paste position (min point of arena)
                BlockVector3 pastePosition = BlockVector3.at(
                    arena.getRegion().getMinX(),
                    arena.getRegion().getMinY(),
                    arena.getRegion().getMinZ()
                );

                // Create clipboard holder and paste operation
                ClipboardHolder clipboardHolder = new ClipboardHolder(clipboard);
                Operation pasteOperation = clipboardHolder
                    .createPaste(editSession)
                    .to(pastePosition)
                    .ignoreAirBlocks(false) // Include air blocks to clear areas
                    .build();

                // Execute the paste operation
                Operations.complete(pasteOperation);

                // Update operation statistics
                operation.setBlocksProcessed(clipboard.getRegion().getVolume());
            }
            
            result.complete(RestoreResult.success(operation.getBlocksProcessed()));
            
        } catch (Exception e) {
            logger.log(Level.SEVERE, "Error during WorldEdit restoration", e);
            result.complete(RestoreResult.failure("WorldEdit operation failed: " + e.getMessage()));
        }
    }
    
    /**
     * Load snapshot clipboard from storage
     */
    @NotNull
    private Optional<Clipboard> loadSnapshotClipboard(@NotNull Snapshot snapshot) {
        try {
            // Use snapshot storage to get the file
            File snapshotFile = snapshotStorage.getSnapshotFile(snapshot);
            if (!snapshotFile.exists()) {
                logger.warning("Snapshot file not found: " + snapshotFile.getAbsolutePath());
                return Optional.empty();
            }
            
            // Read schematic file directly (Sponge format handles compression internally)
            try (FileInputStream fis = new FileInputStream(snapshotFile)) {
                
                ClipboardFormat format = ClipboardFormats.findByFile(snapshotFile);
                if (format == null) {
                    // Default to Sponge schematic format for .schem files
                    format = BuiltInClipboardFormat.SPONGE_SCHEMATIC;
                }
                
                try (ClipboardReader reader = format.getReader(fis)) {
                    Clipboard clipboard = reader.read();
                    logger.fine("Successfully loaded snapshot clipboard with " + 
                        clipboard.getRegion().getVolume() + " blocks");
                    return Optional.of(clipboard);
                }
            }
            
        } catch (IOException e) {
            logger.log(Level.WARNING, "Failed to load snapshot: " + snapshot.getFileName(), e);
            return Optional.empty();
        }
    }
    
    /**
     * Check if an arena is currently being restored
     */
    public boolean isArenaBeingRestored(@NotNull Arena arena) {
        return activeRestorations.values().stream()
            .anyMatch(op -> op.getArena().getName().equals(arena.getName()) && 
                           op.getStatus() != RestoreStatus.COMPLETED && 
                           op.getStatus() != RestoreStatus.FAILED);
    }
    
    /**
     * Get active restoration operation for an arena
     */
    @NotNull
    public Optional<RestoreOperation> getActiveRestoration(@NotNull Arena arena) {
        return activeRestorations.values().stream()
            .filter(op -> op.getArena().getName().equals(arena.getName()) && 
                         op.getStatus() != RestoreStatus.COMPLETED && 
                         op.getStatus() != RestoreStatus.FAILED)
            .findFirst();
    }
    
    /**
     * Get all active restoration operations
     */
    @NotNull
    public Map<UUID, RestoreOperation> getActiveRestorations() {
        return Map.copyOf(activeRestorations);
    }
    
    /**
     * Cancel an ongoing restoration operation
     */
    public boolean cancelRestoration(@NotNull UUID operationId) {
        RestoreOperation operation = activeRestorations.get(operationId);
        if (operation != null && operation.getStatus() == RestoreStatus.RESTORING_BLOCKS) {
            operation.setStatus(RestoreStatus.CANCELLED);
            activeRestorations.remove(operationId);
            logger.info("Cancelled restoration operation: " + operationId);
            return true;
        }
        return false;
    }
    
    /**
     * Shutdown the restore manager and clean up resources
     * Called during plugin disable
     */
    public void shutdown() {
        logger.info("Shutting down restore manager...");
        
        // Cancel any active restorations
        int cancelledCount = 0;
        for (UUID operationId : activeRestorations.keySet()) {
            if (cancelRestoration(operationId)) {
                cancelledCount++;
            }
        }
        
        if (cancelledCount > 0) {
            logger.info("Cancelled " + cancelledCount + " active restoration operations");
        }
        
        activeRestorations.clear();
        logger.info("Restore manager shutdown complete");
    }
    
    /**
     * Restoration operation tracker
     */
    public static final class RestoreOperation {
        private final UUID operationId;
        private final Arena arena;
        private final Snapshot snapshot;
        private final CommandSender initiator;
        private final LocalDateTime startTime;
        private volatile RestoreStatus status;
        private volatile long blocksProcessed;
        private volatile LocalDateTime endTime;
        
        public RestoreOperation(@NotNull UUID operationId, @NotNull Arena arena, @NotNull Snapshot snapshot,
                              @NotNull CommandSender initiator, @NotNull LocalDateTime startTime) {
            this.operationId = operationId;
            this.arena = arena;
            this.snapshot = snapshot;
            this.initiator = initiator;
            this.startTime = startTime;
            this.status = RestoreStatus.STARTING;
            this.blocksProcessed = 0;
        }
        
        // Getters and setters
        @NotNull public UUID getOperationId() { return operationId; }
        @NotNull public Arena getArena() { return arena; }
        @NotNull public Snapshot getSnapshot() { return snapshot; }
        @NotNull public CommandSender getInitiator() { return initiator; }
        @NotNull public LocalDateTime getStartTime() { return startTime; }
        @NotNull public RestoreStatus getStatus() { return status; }
        public long getBlocksProcessed() { return blocksProcessed; }
        @Nullable public LocalDateTime getEndTime() { return endTime; }
        
        public void setStatus(@NotNull RestoreStatus status) { 
            this.status = status;
            if (status == RestoreStatus.COMPLETED || status == RestoreStatus.FAILED || status == RestoreStatus.CANCELLED) {
                this.endTime = LocalDateTime.now();
            }
        }
        
        public void setBlocksProcessed(long blocksProcessed) { this.blocksProcessed = blocksProcessed; }
        
        public double getDurationSeconds() {
            LocalDateTime end = endTime != null ? endTime : LocalDateTime.now();
            return java.time.Duration.between(startTime, end).toMillis() / 1000.0;
        }
    }
    
    /**
     * Restoration status enumeration
     */
    public enum RestoreStatus {
        STARTING,
        LOADING_SNAPSHOT,
        RESTORING_BLOCKS,
        COMPLETED,
        FAILED,
        CANCELLED
    }
    
    /**
     * Restoration result wrapper
     */
    public static final class RestoreResult {
        private final boolean success;
        private final String errorMessage;
        private final long blocksRestored;
        
        private RestoreResult(boolean success, @Nullable String errorMessage, long blocksRestored) {
            this.success = success;
            this.errorMessage = errorMessage;
            this.blocksRestored = blocksRestored;
        }
        
        @NotNull
        public static RestoreResult success(long blocksRestored) {
            return new RestoreResult(true, null, blocksRestored);
        }
        
        @NotNull
        public static RestoreResult failure(@NotNull String errorMessage) {
            return new RestoreResult(false, errorMessage, 0);
        }
        
        public boolean isSuccess() { return success; }
        @Nullable public String getErrorMessage() { return errorMessage; }
        public long getBlocksRestored() { return blocksRestored; }
    }
}
