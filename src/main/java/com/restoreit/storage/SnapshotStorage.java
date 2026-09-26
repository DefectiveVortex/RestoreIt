package com.restoreit.storage;

import com.restoreit.config.ConfigManager;
import com.restoreit.model.Snapshot;
import com.restoreit.model.Snapshot.SnapshotStatus;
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
 * Persistent storage handler for snapshots
 * 
 * @author DefectiveVortex
 * @since 1.0
 */
public final class SnapshotStorage {
    
    private static final String SNAPSHOTS_FILE = "snapshots.yml";
    private static final String SNAPSHOTS_DIR = "snapshots";
    private static final DateTimeFormatter TIMESTAMP_FORMAT = DateTimeFormatter.ISO_LOCAL_DATE_TIME;
    
    private final File snapshotsFile;
    private final File snapshotsDir;
    private final Logger logger;
    
    /**
     * Create a new snapshot storage handler
     * 
     * @param plugin The plugin instance
     * @param configManager The configuration manager
     */
    public SnapshotStorage(@NotNull JavaPlugin plugin, @NotNull ConfigManager configManager) {
        this.snapshotsFile = new File(plugin.getDataFolder(), SNAPSHOTS_FILE);
        this.snapshotsDir = new File(plugin.getDataFolder(), SNAPSHOTS_DIR);
        this.logger = plugin.getLogger();
        
        // Ensure directories exist
        if (!plugin.getDataFolder().exists()) {
            plugin.getDataFolder().mkdirs();
        }
        if (!snapshotsDir.exists()) {
            snapshotsDir.mkdirs();
        }
        
        
    }
    
    /**
     * Load all snapshots from storage
     * 
     * @return Map of arena name (lowercase) -> snapshot name (lowercase) -> Snapshot objects
     */
    @NotNull
    public synchronized Map<String, Map<String, Snapshot>> loadSnapshots() {
        Map<String, Map<String, Snapshot>> snapshots = new HashMap<>();
        
        if (!snapshotsFile.exists()) {
            
            return snapshots;
        }
        
        try {
            YamlConfiguration config = YamlConfiguration.loadConfiguration(snapshotsFile);
            ConfigurationSection snapshotsSection = config.getConfigurationSection("snapshots");
            
            if (snapshotsSection == null) {
                
                return snapshots;
            }
            
            for (String arenaName : snapshotsSection.getKeys(false)) {
                ConfigurationSection arenaSection = snapshotsSection.getConfigurationSection(arenaName);
                if (arenaSection == null) continue;
                
                Map<String, Snapshot> arenaSnapshots = new HashMap<>();
                
                for (String snapshotName : arenaSection.getKeys(false)) {
                    try {
                        Snapshot snapshot = loadSnapshot(arenaSection.getConfigurationSection(snapshotName));
                        if (snapshot != null) {
                            arenaSnapshots.put(snapshotName.toLowerCase(), snapshot);
                        }
                    } catch (Exception e) {
                        logger.severe("Failed to load snapshot '" + arenaName + ":" + snapshotName + "': " + e.getMessage());
                    }
                }
                
                if (!arenaSnapshots.isEmpty()) {
                    snapshots.put(arenaName.toLowerCase(), arenaSnapshots);
                }
            }
            
            
            
        } catch (Exception e) {
            logger.severe("Failed to load snapshots from storage: " + e.getMessage());
            e.printStackTrace();
        }
        
        return snapshots;
    }
    
    /**
     * Save all snapshots to storage
     * 
     * @param snapshots Map of snapshots to save
     * @return true if saved successfully
     */
    public synchronized boolean saveSnapshots(@NotNull Map<String, Map<String, Snapshot>> snapshots) {
        try {
            YamlConfiguration config = new YamlConfiguration();
            
            for (Map.Entry<String, Map<String, Snapshot>> arenaEntry : snapshots.entrySet()) {
                for (Snapshot snapshot : arenaEntry.getValue().values()) {
                    saveSnapshot(config, snapshot);
                }
            }
            
            config.save(snapshotsFile);
            
            return true;
            
        } catch (IOException e) {
            logger.severe("Failed to save snapshots to storage: " + e.getMessage());
            e.printStackTrace();
            return false;
        }
    }
    
    /**
     * Save a single snapshot to storage
     * 
     * @param snapshot The snapshot to save
     * @return true if saved successfully
     */
    public synchronized boolean saveSnapshot(@NotNull Snapshot snapshot) {
        try {
            YamlConfiguration config;
            
            if (snapshotsFile.exists()) {
                config = YamlConfiguration.loadConfiguration(snapshotsFile);
            } else {
                config = new YamlConfiguration();
            }
            
            saveSnapshot(config, snapshot);
            config.save(snapshotsFile);
            
            
            return true;
            
        } catch (IOException e) {
            logger.severe("Failed to save snapshot '" + snapshot.getFullName() + "': " + e.getMessage());
            e.printStackTrace();
            return false;
        }
    }
    
    /**
     * Delete a snapshot from storage
     * 
     * @param snapshot The snapshot to delete
     * @return true if deleted successfully
     */
    public synchronized boolean deleteSnapshot(@NotNull Snapshot snapshot) {
        try {
            boolean configDeleted = false;
            boolean fileDeleted = false;
            
            // Delete from configuration
            if (snapshotsFile.exists()) {
                YamlConfiguration config = YamlConfiguration.loadConfiguration(snapshotsFile);
                String path = "snapshots." + snapshot.getArenaName() + "." + snapshot.getName();
                
                if (config.contains(path)) {
                    config.set(path, null);
                    
                    // If arena has no more snapshots, remove arena section
                    ConfigurationSection arenaSection = config.getConfigurationSection("snapshots." + snapshot.getArenaName());
                    if (arenaSection == null || arenaSection.getKeys(false).isEmpty()) {
                        config.set("snapshots." + snapshot.getArenaName(), null);
                    }
                    
                    config.save(snapshotsFile);
                    configDeleted = true;
                }
            }
            
            // Delete snapshot file
            File snapshotFile = getSnapshotFile(snapshot);
            if (snapshotFile.exists()) {
                fileDeleted = snapshotFile.delete();
                if (!fileDeleted) {
                    logger.warning("Failed to delete snapshot file: " + snapshotFile.getAbsolutePath());
                }
                // Drop the arena's folder once its last snapshot is gone (no-op for 1.1.0 flat files)
                File parent = snapshotFile.getParentFile();
                if (!parent.equals(snapshotsDir)) {
                    String[] left = parent.list();
                    if (left != null && left.length == 0) {
                        parent.delete();
                    }
                }
            }
            
            
            return configDeleted;
            
        } catch (IOException e) {
            logger.severe("Failed to delete snapshot '" + snapshot.getFullName() + "': " + e.getMessage());
            e.printStackTrace();
            return false;
        }
    }
    
    /**
     * Get the file for a snapshot
     * 
     * @param snapshot The snapshot
     * @return The snapshot file
     */
    @NotNull
    public File getSnapshotFile(@NotNull Snapshot snapshot) {
        File file = new File(snapshotsDir, snapshot.getFileName());
        // snapshots.yml is editable by hand; never follow a file_name out of the snapshots folder
        if (!file.toPath().normalize().startsWith(snapshotsDir.toPath().normalize())) {
            throw new IllegalArgumentException("Snapshot file is outside the snapshots folder: " + snapshot.getFileName());
        }
        return file;
    }
    
    /**
     * Check if a snapshot file exists
     * 
     * @param snapshot The snapshot
     * @return true if the file exists
     */
    public boolean snapshotFileExists(@NotNull Snapshot snapshot) {
        return getSnapshotFile(snapshot).exists();
    }
    
    /**
     * Get the actual file size of a snapshot
     * 
     * @param snapshot The snapshot
     * @return The file size in bytes, or 0 if file doesn't exist
     */
    public long getSnapshotFileSize(@NotNull Snapshot snapshot) {
        File file = getSnapshotFile(snapshot);
        return file.exists() ? file.length() : 0L;
    }
    
    /**
     * Load a single snapshot from configuration section
     * 
     * @param section The configuration section
     * @return The loaded snapshot, or null if failed
     */
    @Nullable
    private Snapshot loadSnapshot(@Nullable ConfigurationSection section) {
        if (section == null) {
            return null;
        }
        
        try {
            String arenaName = section.getParent().getName();
            String snapshotName = section.getName();
            String worldName = section.getString("world");
            String createdBy = section.getString("created_by", "Unknown");
            String createdAtStr = section.getString("created_at");
            String description = section.getString("description");
            long blockCount = section.getLong("block_count", 0);
            long fileSize = section.getLong("file_size", 0);
            String fileName = section.getString("file_name");
            String statusStr = section.getString("status", "READY");
            
            if (worldName == null || worldName.trim().isEmpty()) {
                logger.warning("Snapshot '" + arenaName + ":" + snapshotName + "' has invalid world name");
                return null;
            }
            
            if (fileName == null || fileName.trim().isEmpty()) {
                logger.warning("Snapshot '" + arenaName + ":" + snapshotName + "' has invalid file name");
                return null;
            }
            
            // Parse created timestamp
            LocalDateTime createdAt = LocalDateTime.now();
            if (createdAtStr != null) {
                try {
                    createdAt = LocalDateTime.parse(createdAtStr, TIMESTAMP_FORMAT);
                } catch (DateTimeParseException e) {
                    logger.warning("Snapshot '" + arenaName + ":" + snapshotName + "' has invalid timestamp: " + createdAtStr);
                }
            }
            
            // Parse status
            SnapshotStatus status = SnapshotStatus.READY;
            try {
                status = SnapshotStatus.valueOf(statusStr);
            } catch (IllegalArgumentException e) {
                logger.warning("Snapshot '" + arenaName + ":" + snapshotName + "' has invalid status: " + statusStr);
            }
            
            // Load metadata
            ConfigurationSection metadataSection = section.getConfigurationSection("metadata");
            Map<String, Object> metadata = new HashMap<>();
            if (metadataSection != null) {
                for (String key : metadataSection.getKeys(false)) {
                    metadata.put(key, metadataSection.get(key));
                }
            }
            
            // Build snapshot
            Snapshot.Builder builder = Snapshot.builder(snapshotName, arenaName)
                .worldName(worldName)
                .createdBy(createdBy)
                .createdAt(createdAt)
                .blockCount(blockCount)
                .fileSize(fileSize)
                .fileName(fileName)
                .status(status);
            
            if (description != null) {
                builder.description(description);
            }
            
            for (Map.Entry<String, Object> entry : metadata.entrySet()) {
                builder.metadata(entry.getKey(), entry.getValue());
            }
            
            return builder.build();
            
        } catch (Exception e) {
            logger.severe("Failed to load snapshot from section: " + e.getMessage());
            return null;
        }
    }
    
    /**
     * Save a snapshot to configuration
     * 
     * @param config The configuration to save to
     * @param snapshot The snapshot to save
     */
    private void saveSnapshot(@NotNull YamlConfiguration config, @NotNull Snapshot snapshot) {
        String path = "snapshots." + snapshot.getArenaName() + "." + snapshot.getName();
        
        config.set(path + ".world", snapshot.getWorldName());
        config.set(path + ".created_by", snapshot.getCreatedBy());
        config.set(path + ".created_at", snapshot.getCreatedAt().format(TIMESTAMP_FORMAT));
        config.set(path + ".block_count", snapshot.getBlockCount());
        config.set(path + ".file_size", snapshot.getFileSize());
        config.set(path + ".file_name", snapshot.getFileName());
        config.set(path + ".status", snapshot.getStatus().name());
        
        if (snapshot.getDescription() != null) {
            config.set(path + ".description", snapshot.getDescription());
        }
        
        // Save metadata
        if (!snapshot.getMetadata().isEmpty()) {
            for (Map.Entry<String, Object> entry : snapshot.getMetadata().entrySet()) {
                config.set(path + ".metadata." + entry.getKey(), entry.getValue());
            }
        }
    }
    
    /**
     * Check if the storage file exists
     * 
     * @return true if the storage file exists
     */
    public boolean storageExists() {
        return snapshotsFile.exists();
    }
    
    /**
     * Get storage directory information
     * 
     * @return Storage information string
     */
    @NotNull
    public String getStorageInfo() {
        long totalSize = 0;
        int fileCount = 0;
        
        if (snapshotsDir.exists() && snapshotsDir.isDirectory()) {
            File[] files = snapshotsDir.listFiles();
            if (files != null) {
                for (File file : files) {
                    if (file.isFile() && (file.getName().endsWith(".schem") || file.getName().endsWith(".snapshot"))) {
                        totalSize += file.length();
                        fileCount++;
                    }
                }
            }
        }
        
        String sizeStr;
        if (totalSize < 1024) {
            sizeStr = totalSize + " B";
        } else if (totalSize < 1024 * 1024) {
            sizeStr = String.format("%.1f KB", totalSize / 1024.0);
        } else if (totalSize < 1024 * 1024 * 1024) {
            sizeStr = String.format("%.1f MB", totalSize / (1024.0 * 1024.0));
        } else {
            sizeStr = String.format("%.1f GB", totalSize / (1024.0 * 1024.0 * 1024.0));
        }
        
        return "Storage directory: " + snapshotsDir.getAbsolutePath() + 
               " (" + fileCount + " files, " + sizeStr + " total)";
    }
    
    /**
     * Clean up orphaned snapshot files (files without metadata entries)
     * 
     * @param validSnapshots Set of valid snapshot filenames
     * @return Number of files cleaned up
     */
    public int cleanupOrphanedFiles(@NotNull Set<String> validSnapshots) {
        if (!snapshotsDir.exists() || !snapshotsDir.isDirectory()) {
            return 0;
        }
        
        File[] files = snapshotsDir.listFiles();
        if (files == null) {
            return 0;
        }
        
        int cleaned = 0;
        for (File file : files) {
            if (file.isFile() && (file.getName().endsWith(".schem") || file.getName().endsWith(".snapshot"))) {
                if (!validSnapshots.contains(file.getName())) {
                    if (file.delete()) {
                        cleaned++;
                        
                    } else {
                        logger.warning("Failed to delete orphaned snapshot file: " + file.getName());
                    }
                }
            }
        }
        
        return cleaned;
    }
}
