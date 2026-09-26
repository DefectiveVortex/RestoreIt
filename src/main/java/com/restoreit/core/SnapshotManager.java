package com.restoreit.core;

import com.restoreit.config.ConfigManager;
import com.restoreit.integration.WorldEditIntegration;
import com.restoreit.model.Arena;
import com.restoreit.model.Snapshot;
import com.restoreit.model.Snapshot.SnapshotStatus;
import com.restoreit.storage.SnapshotStorage;
import com.restoreit.util.Names;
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
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Snapshot manager for creating, storing, and managing arena snapshots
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
    private final Map<String, Snapshot> activeOperations; // "arena:snapshot" -> snapshot being written

    // One thread, so schematic writes and snapshots.yml updates never overlap
    private final ExecutorService ioExecutor = Executors.newSingleThreadExecutor(r -> {
        Thread thread = new Thread(r, "RestoreIt-snapshot-io");
        thread.setDaemon(true);
        return thread;
    });
    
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
     * Create a new snapshot of an arena.
     *
     * The blocks are copied on the main thread (WorldEdit needs that); the schematic is then written
     * on the IO thread so a large arena doesn't freeze the server while it compresses.
     *
     * @param arena The arena to snapshot
     * @param snapshotName The snapshot name (must be unique within arena)
     * @param creator Who asked for it (a player or the console)
     * @param description Optional description
     * @return future completed on the main thread with the saved snapshot
     */
    @NotNull
    public CompletableFuture<Snapshot> createSnapshot(@NotNull Arena arena,
                                                     @NotNull String snapshotName,
                                                     @NotNull CommandSender creator,
                                                     @Nullable String description) {
        CompletableFuture<Snapshot> future = new CompletableFuture<>();

        if (!Names.isValid(snapshotName)) {
            future.completeExceptionally(new IllegalArgumentException("Snapshot names may contain " + Names.RULE));
            return future;
        }

        if (hasSnapshot(arena.getName(), snapshotName) || isBeingCreated(arena.getName(), snapshotName)) {
            future.completeExceptionally(new IllegalArgumentException("Snapshot '" + snapshotName + "' already exists in arena '" + arena.getName() + "'"));
            return future;
        }

        int maxSnapshots = configManager.getMaxSnapshotsPerArena();
        if (getSnapshotCount(arena.getName()) >= maxSnapshots) {
            future.completeExceptionally(new IllegalArgumentException("Arena has reached the maximum of " + maxSnapshots +
                " snapshots (performance.max-snapshots-per-arena). Delete one first."));
            return future;
        }

        Snapshot pending = Snapshot.builder(snapshotName, arena.getName())
            .worldName(arena.getWorldName())
            .createdBy(creator.getName())
            .description(description)
            .status(SnapshotStatus.CREATING)
            .build();

        String operationId = operationKey(arena.getName(), snapshotName);
        activeOperations.put(operationId, pending);

        final Clipboard clipboard;
        try {
            clipboard = copyArenaBlocks(arena);
        } catch (Exception e) {
            activeOperations.remove(operationId);
            logger.warning("Failed to copy blocks for snapshot '" + pending.getFullName() + "': " + e.getMessage());
            future.completeExceptionally(e);
            return future;
        }

        Runnable write = () -> {
            try {
                Snapshot saved = writeSnapshot(pending, clipboard);
                runOnMain(() -> {
                    activeOperations.remove(operationId);
                    storeSnapshot(saved);
                    future.complete(saved);
                });
            } catch (Exception e) {
                logger.log(Level.WARNING, "Failed to save snapshot '" + pending.getFullName() + "'", e);
                runOnMain(() -> {
                    activeOperations.remove(operationId);
                    future.completeExceptionally(e);
                });
            }
        };

        if (configManager.isAsyncOperationsEnabled()) {
            ioExecutor.execute(write);
        } else {
            write.run();
        }

        return future;
    }

    /**
     * Copy the arena's blocks into a detached clipboard. Main thread only.
     */
    @NotNull
    private Clipboard copyArenaBlocks(@NotNull Arena arena) throws Exception {
        if (!worldEditIntegration.isAvailable()) {
            throw new IllegalStateException("WorldEdit integration not available");
        }

        org.bukkit.World bukkitWorld = Bukkit.getWorld(arena.getWorldName());
        if (bukkitWorld == null) {
            throw new IllegalStateException("World '" + arena.getWorldName() + "' is not loaded");
        }

        World world = BukkitAdapter.adapt(bukkitWorld);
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
        BlockArrayClipboard clipboard = new BlockArrayClipboard(region);

        try (EditSession editSession = WorldEdit.getInstance().newEditSession(world)) {
            ForwardExtentCopy copy = new ForwardExtentCopy(editSession, region, clipboard, region.getMinimumPoint());
            Operations.complete(copy);
        }

        return clipboard;
    }

    /**
     * Write the schematic and its snapshots.yml entry. Safe to call off the main thread.
     */
    @NotNull
    private Snapshot writeSnapshot(@NotNull Snapshot pending, @NotNull Clipboard clipboard) throws IOException {
        File snapshotFile = snapshotStorage.getSnapshotFile(pending);
        long fileSize;
        try {
            fileSize = saveClipboardToFile(clipboard, snapshotFile);
        } catch (IOException | RuntimeException e) {
            snapshotFile.delete(); // don't leave a half-written schematic behind
            throw e;
        }

        Snapshot saved = Snapshot.builder(pending.getName(), pending.getArenaName())
            .worldName(pending.getWorldName())
            .createdAt(pending.getCreatedAt())
            .createdBy(pending.getCreatedBy())
            .description(pending.getDescription())
            .blockCount(clipboard.getRegion().getVolume())
            .fileSize(fileSize)
            .fileName(pending.getFileName())
            .status(SnapshotStatus.READY)
            .build();

        if (!snapshotStorage.saveSnapshot(saved)) {
            snapshotFile.delete();
            throw new IOException("Could not write snapshots.yml");
        }
        return saved;
    }

    private long saveClipboardToFile(@NotNull Clipboard clipboard, @NotNull File file) throws IOException {
        File parent = file.getParentFile();
        if (!parent.isDirectory() && !parent.mkdirs()) {
            throw new IOException("Could not create folder " + parent);
        }

        // Sponge v3 is WorldEdit's current native format and is compressed already
        try (FileOutputStream fos = new FileOutputStream(file);
             ClipboardWriter writer = BuiltInClipboardFormat.SPONGE_V3_SCHEMATIC.getWriter(fos)) {
            writer.write(clipboard);
        }

        return file.length();
    }

    private void runOnMain(@NotNull Runnable task) {
        if (Bukkit.isPrimaryThread()) {
            task.run();
        } else if (plugin.isEnabled()) {
            Bukkit.getScheduler().runTask(plugin, task);
        } else {
            task.run(); // shutting down: the scheduler won't take new tasks
        }
    }

    private boolean isBeingCreated(@NotNull String arenaName, @NotNull String snapshotName) {
        return activeOperations.containsKey(operationKey(arenaName, snapshotName));
    }

    /**
     * Delete every snapshot of an arena (used when the arena itself is deleted).
     *
     * @return how many were deleted
     */
    public int deleteSnapshotsForArena(@NotNull String arenaName) {
        int deleted = 0;
        for (Snapshot snapshot : List.copyOf(getSnapshots(arenaName))) {
            if (deleteSnapshot(arenaName, snapshot.getName())) {
                deleted++;
            }
        }
        return deleted;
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
    private String operationKey(@NotNull String arenaName, @NotNull String snapshotName) {
        return arenaName.toLowerCase() + ":" + snapshotName.toLowerCase();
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
     * Shutdown the snapshot manager
     */
    public void shutdown() {
        // Let snapshots that are still being written finish, so they aren't left half-saved
        ioExecutor.shutdown();
        try {
            if (!ioExecutor.awaitTermination(30, TimeUnit.SECONDS)) {
                logger.warning("Gave up waiting for " + activeOperations.size() + " snapshot(s) to finish saving");
                ioExecutor.shutdownNow();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
