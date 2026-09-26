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
import java.io.UncheckedIOException;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Restore manager for executing arena restoration operations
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

    // Reads schematics off the main thread
    private final ExecutorService ioExecutor = Executors.newSingleThreadExecutor(r -> {
        Thread thread = new Thread(r, "RestoreIt-restore-io");
        thread.setDaemon(true);
        return thread;
    });
    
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
     * Restore an arena to a specific snapshot state.
     *
     * The schematic is read on the IO thread, then pasted on the main thread. Nothing blocks
     * while waiting, so a slow disk or a huge arena can't make a working restore look failed.
     *
     * @param arena The arena to restore
     * @param snapshot The snapshot to restore to
     * @param initiator Who to tell about the result, or null for a quiet restore (auto-restore)
     * @return future completed on the main thread when the paste is done
     */
    @NotNull
    public CompletableFuture<RestoreResult> restoreArena(@NotNull Arena arena, @NotNull Snapshot snapshot,
                                                        @Nullable CommandSender initiator) {
        if (isArenaBeingRestored(arena)) {
            return refuse(initiator, "Arena '" + arena.getName() + "' is already being restored");
        }

        if (activeRestorations.size() >= configManager.getMaxConcurrentRestores()) {
            return refuse(initiator, "Too many restores running at once (performance.max-concurrent-restores is " +
                configManager.getMaxConcurrentRestores() + "); try again in a moment");
        }

        UUID operationId = UUID.randomUUID();
        RestoreOperation operation = new RestoreOperation(operationId, arena, snapshot, initiator, LocalDateTime.now());
        activeRestorations.put(operationId, operation);
        operation.setStatus(RestoreStatus.LOADING_SNAPSHOT);

        CompletableFuture<RestoreResult> result = new CompletableFuture<>();

        ioExecutor.execute(() -> {
            Clipboard clipboard;
            try {
                clipboard = loadSnapshotClipboard(snapshot);
            } catch (Exception e) {
                logger.log(Level.WARNING, "Failed to load snapshot " + snapshot.getFullName(), e);
                runOnMain(() -> finish(operation, RestoreResult.failure("Could not read the snapshot file: " + e.getMessage()), result));
                return;
            }

            runOnMain(() -> {
                if (operation.getStatus() == RestoreStatus.CANCELLED) {
                    finish(operation, RestoreResult.failure("Restore was cancelled"), result);
                    return;
                }
                operation.setStatus(RestoreStatus.RESTORING_BLOCKS);
                finish(operation, paste(arena, clipboard, operation), result);
            });
        });

        return result;
    }

    @NotNull
    private CompletableFuture<RestoreResult> refuse(@Nullable CommandSender initiator, @NotNull String reason) {
        if (initiator != null) {
            messageManager.sendError(initiator, reason);
        }
        return CompletableFuture.completedFuture(RestoreResult.failure(reason));
    }

    private void finish(@NotNull RestoreOperation operation, @NotNull RestoreResult outcome,
                        @NotNull CompletableFuture<RestoreResult> result) {
        activeRestorations.remove(operation.getOperationId());
        if (operation.getStatus() != RestoreStatus.CANCELLED) {
            operation.setStatus(outcome.isSuccess() ? RestoreStatus.COMPLETED : RestoreStatus.FAILED);
        }

        CommandSender initiator = operation.getInitiator();
        if (initiator != null) {
            if (outcome.isSuccess()) {
                messageManager.sendSuccess(initiator, "Arena '§e" + operation.getArena().getName() +
                    "§a' restored to snapshot '§e" + operation.getSnapshot().getName() + "§a' (" +
                    String.format("%,d", outcome.getBlocksRestored()) + " blocks in " +
                    String.format("%.2f", operation.getDurationSeconds()) + "s).");
            } else {
                messageManager.sendError(initiator, "Restore failed: " + outcome.getErrorMessage());
            }
        }

        result.complete(outcome);
    }

    /**
     * Paste the clipboard back into the world. Main thread only.
     */
    @NotNull
    private RestoreResult paste(@NotNull Arena arena, @NotNull Clipboard clipboard, @NotNull RestoreOperation operation) {
        try {
            if (!worldEditIntegration.isAvailable()) {
                return RestoreResult.failure("WorldEdit is not available");
            }

            org.bukkit.World bukkitWorld = Bukkit.getWorld(arena.getWorldName());
            if (bukkitWorld == null) {
                return RestoreResult.failure("World '" + arena.getWorldName() + "' is not loaded");
            }

            try (EditSession editSession = WorldEdit.getInstance().newEditSession(BukkitAdapter.adapt(bukkitWorld))) {
                // The arena size is already capped by max-arena-size; a block limit here only made
                // big restores fail halfway (it used to be batch-size x 1000).
                editSession.setBlockChangeLimit(-1);

                BlockVector3 pastePosition = BlockVector3.at(
                    arena.getRegion().getMinX(),
                    arena.getRegion().getMinY(),
                    arena.getRegion().getMinZ()
                );

                Operation pasteOperation = new ClipboardHolder(clipboard)
                    .createPaste(editSession)
                    .to(pastePosition)
                    .ignoreAirBlocks(false) // air has to be pasted too, or new blocks never get cleared
                    .build();

                Operations.complete(pasteOperation);
                operation.setBlocksProcessed(clipboard.getRegion().getVolume());
            }

            return RestoreResult.success(operation.getBlocksProcessed());

        } catch (Exception e) {
            logger.log(Level.SEVERE, "Error during WorldEdit restoration of " + arena.getName(), e);
            return RestoreResult.failure("WorldEdit operation failed: " + e.getMessage());
        }
    }

    /**
     * Read a snapshot's schematic. Handles both the Sponge v2 files 1.1.0 wrote and the v3 files written now.
     */
    @NotNull
    private Clipboard loadSnapshotClipboard(@NotNull Snapshot snapshot) throws IOException {
        File snapshotFile = snapshotStorage.getSnapshotFile(snapshot);
        if (!snapshotFile.isFile()) {
            throw new IOException("Snapshot file not found: " + snapshotFile.getAbsolutePath());
        }

        // findByInputStream exists from WorldEdit 7.3.0 on (findByPath only arrived in 7.4)
        ClipboardFormat format = ClipboardFormats.findByInputStream(() -> {
            try {
                return new FileInputStream(snapshotFile);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        });
        if (format == null) {
            throw new IOException("Unrecognised schematic format: " + snapshotFile.getName());
        }

        try (FileInputStream fis = new FileInputStream(snapshotFile);
             ClipboardReader reader = format.getReader(fis)) {
            return reader.read();
        }
    }

    private void runOnMain(@NotNull Runnable task) {
        if (Bukkit.isPrimaryThread()) {
            task.run();
        } else if (plugin.isEnabled()) {
            Bukkit.getScheduler().runTask(plugin, task);
        }
        // else: shutting down, the restore is dropped (shutdown() already cleared the tracker)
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
        if (operation != null && (operation.getStatus() == RestoreStatus.LOADING_SNAPSHOT
                || operation.getStatus() == RestoreStatus.RESTORING_BLOCKS)) {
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
        logger.fine("Shutting down restore manager...");
        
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
        ioExecutor.shutdownNow();
        logger.fine("Restore manager shutdown complete");
    }
    
    /**
     * Restoration operation tracker
     */
    public static final class RestoreOperation {
        private final UUID operationId;
        private final Arena arena;
        private final Snapshot snapshot;
        private final CommandSender initiator; // null for auto-restore
        private final LocalDateTime startTime;
        private volatile RestoreStatus status;
        private volatile long blocksProcessed;
        private volatile LocalDateTime endTime;
        
        public RestoreOperation(@NotNull UUID operationId, @NotNull Arena arena, @NotNull Snapshot snapshot,
                              @Nullable CommandSender initiator, @NotNull LocalDateTime startTime) {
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
        @Nullable public CommandSender getInitiator() { return initiator; }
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
