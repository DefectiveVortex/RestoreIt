package com.restoreit.model;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.time.LocalDateTime;
import java.util.*;

/**
 * Snapshot data model representing a captured state of an arena
 * 
 * @author DefectiveVortex
 * @since 1.0
 */
public final class Snapshot {
    
    private final String name;
    private final String arenaName;
    private final String worldName;
    private final LocalDateTime createdAt;
    private final String createdBy;
    private final String description;
    private final long blockCount;
    private final long fileSize;
    private final String fileName;
    private final Map<String, Object> metadata;
    private final SnapshotStatus status;
    
    /**
     * Snapshot status enumeration
     */
    public enum SnapshotStatus {
        CREATING("Creating", "Snapshot is being created"),
        READY("Ready", "Snapshot is ready for use"),
        RESTORING("Restoring", "Snapshot is being restored"),
        ERROR("Error", "Snapshot has an error"),
        CORRUPTED("Corrupted", "Snapshot data is corrupted");
        
        private final String displayName;
        private final String description;
        
        SnapshotStatus(String displayName, String description) {
            this.displayName = displayName;
            this.description = description;
        }
        
        public String getDisplayName() { return displayName; }
        public String getDescription() { return description; }
    }
    
    /**
     * Create a new Snapshot instance
     * 
     * @param name The snapshot name (must be unique within arena)
     * @param arenaName The arena this snapshot belongs to
     * @param worldName The world name where the arena is located
     * @param createdAt When the snapshot was created
     * @param createdBy Who created the snapshot
     * @param description Optional description of the snapshot
     * @param blockCount Number of blocks in the snapshot
     * @param fileSize Size of the snapshot file in bytes
     * @param fileName The file name where snapshot data is stored
     * @param metadata Additional metadata
     * @param status Current status of the snapshot
     */
    private Snapshot(@NotNull String name, @NotNull String arenaName, @NotNull String worldName,
                    @NotNull LocalDateTime createdAt, @NotNull String createdBy,
                    @Nullable String description, long blockCount, long fileSize,
                    @NotNull String fileName, @NotNull Map<String, Object> metadata,
                    @NotNull SnapshotStatus status) {
        this.name = name;
        this.arenaName = arenaName;
        this.worldName = worldName;
        this.createdAt = createdAt;
        this.createdBy = createdBy;
        this.description = description;
        this.blockCount = blockCount;
        this.fileSize = fileSize;
        this.fileName = fileName;
        this.metadata = Collections.unmodifiableMap(new HashMap<>(metadata));
        this.status = status;
    }
    
    /**
     * Get the snapshot name
     * 
     * @return The snapshot name
     */
    @NotNull
    public String getName() {
        return name;
    }
    
    /**
     * Get the arena name this snapshot belongs to
     * 
     * @return The arena name
     */
    @NotNull
    public String getArenaName() {
        return arenaName;
    }
    
    /**
     * Get the world name where the arena is located
     * 
     * @return The world name
     */
    @NotNull
    public String getWorldName() {
        return worldName;
    }
    
    /**
     * Get when the snapshot was created
     * 
     * @return The creation timestamp
     */
    @NotNull
    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
    
    /**
     * Get who created the snapshot
     * 
     * @return The creator name
     */
    @NotNull
    public String getCreatedBy() {
        return createdBy;
    }
    
    /**
     * Get the snapshot description
     * 
     * @return The description, or null if none
     */
    @Nullable
    public String getDescription() {
        return description;
    }
    
    /**
     * Get the number of blocks in the snapshot
     * 
     * @return The block count
     */
    public long getBlockCount() {
        return blockCount;
    }
    
    /**
     * Get the file size in bytes
     * 
     * @return The file size
     */
    public long getFileSize() {
        return fileSize;
    }
    
    /**
     * Get the snapshot file name
     * 
     * @return The file name
     */
    @NotNull
    public String getFileName() {
        return fileName;
    }
    
    /**
     * Get snapshot metadata
     * 
     * @return Immutable map of metadata
     */
    @NotNull
    public Map<String, Object> getMetadata() {
        return metadata;
    }
    
    /**
     * Get the current status of the snapshot
     * 
     * @return The snapshot status
     */
    @NotNull
    public SnapshotStatus getStatus() {
        return status;
    }
    
    /**
     * Get metadata value by key
     * 
     * @param key The metadata key
     * @return The metadata value, or null if not found
     */
    @Nullable
    public Object getMetadata(@NotNull String key) {
        return metadata.get(key);
    }
    
    /**
     * Get a formatted file size string
     * 
     * @return Human-readable file size
     */
    @NotNull
    public String getFormattedFileSize() {
        if (fileSize < 1024) {
            return fileSize + " B";
        } else if (fileSize < 1024 * 1024) {
            return String.format("%.1f KB", fileSize / 1024.0);
        } else if (fileSize < 1024 * 1024 * 1024) {
            return String.format("%.1f MB", fileSize / (1024.0 * 1024.0));
        } else {
            return String.format("%.1f GB", fileSize / (1024.0 * 1024.0 * 1024.0));
        }
    }
    
    /**
     * Get a formatted block count string
     * 
     * @return Human-readable block count
     */
    @NotNull
    public String getFormattedBlockCount() {
        return String.format("%,d", blockCount);
    }
    
    /**
     * Check if the snapshot is ready for use
     * 
     * @return true if the snapshot can be restored
     */
    public boolean isReady() {
        return status == SnapshotStatus.READY;
    }
    
    /**
     * Check if the snapshot has an error
     * 
     * @return true if the snapshot has an error
     */
    public boolean hasError() {
        return status == SnapshotStatus.ERROR || status == SnapshotStatus.CORRUPTED;
    }
    
    /**
     * Get the full identifier for this snapshot
     * 
     * @return arena:snapshot format
     */
    @NotNull
    public String getFullName() {
        return arenaName + ":" + name;
    }
    
    /**
     * Create a copy of this snapshot with updated status
     * 
     * @param newStatus The new status
     * @return A new Snapshot instance with updated status
     */
    @NotNull
    public Snapshot withStatus(@NotNull SnapshotStatus newStatus) {
        return new Snapshot(name, arenaName, worldName, createdAt, createdBy, 
                          description, blockCount, fileSize, fileName, metadata, newStatus);
    }
    
    /**
     * Create a copy of this snapshot with updated file size
     * 
     * @param newFileSize The new file size
     * @return A new Snapshot instance with updated file size
     */
    @NotNull
    public Snapshot withFileSize(long newFileSize) {
        return new Snapshot(name, arenaName, worldName, createdAt, createdBy, 
                          description, blockCount, newFileSize, fileName, metadata, status);
    }
    
    /**
     * Create a copy of this snapshot with additional metadata
     * 
     * @param key The metadata key
     * @param value The metadata value
     * @return A new Snapshot instance with updated metadata
     */
    @NotNull
    public Snapshot withMetadata(@NotNull String key, @Nullable Object value) {
        Map<String, Object> newMetadata = new HashMap<>(metadata);
        if (value == null) {
            newMetadata.remove(key);
        } else {
            newMetadata.put(key, value);
        }
        return new Snapshot(name, arenaName, worldName, createdAt, createdBy, 
                          description, blockCount, fileSize, fileName, newMetadata, status);
    }
    
    /**
     * Create a new snapshot builder
     * 
     * @param name The snapshot name
     * @param arenaName The arena name
     * @return A new builder instance
     */
    @NotNull
    public static Builder builder(@NotNull String name, @NotNull String arenaName) {
        return new Builder(name, arenaName);
    }
    
    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (obj == null || getClass() != obj.getClass()) return false;
        
        Snapshot snapshot = (Snapshot) obj;
        return Objects.equals(name, snapshot.name) &&
               Objects.equals(arenaName, snapshot.arenaName) &&
               Objects.equals(worldName, snapshot.worldName);
    }
    
    @Override
    public int hashCode() {
        return Objects.hash(name, arenaName, worldName);
    }
    
    @Override
    @NotNull
    public String toString() {
        return "Snapshot{" +
               "name='" + name + '\'' +
               ", arena='" + arenaName + '\'' +
               ", world='" + worldName + '\'' +
               ", status=" + status +
               ", blocks=" + getFormattedBlockCount() +
               ", size=" + getFormattedFileSize() +
               ", created=" + createdAt +
               '}';
    }
    
    /**
     * Builder class for creating Snapshot instances
     */
    public static final class Builder {
        private final String name;
        private final String arenaName;
        private String worldName;
        private LocalDateTime createdAt = LocalDateTime.now();
        private String createdBy = "Unknown";
        private String description;
        private long blockCount = 0;
        private long fileSize = 0;
        private String fileName;
        private final Map<String, Object> metadata = new HashMap<>();
        private SnapshotStatus status = SnapshotStatus.CREATING;
        
        private Builder(@NotNull String name, @NotNull String arenaName) {
            this.name = name;
            this.arenaName = arenaName;
            this.fileName = generateFileName(arenaName, name);
        }
        
        /**
         * Set the world name
         * 
         * @param worldName The world name
         * @return This builder
         */
        @NotNull
        public Builder worldName(@NotNull String worldName) {
            this.worldName = worldName;
            return this;
        }
        
        /**
         * Set the creation timestamp
         * 
         * @param createdAt The creation timestamp
         * @return This builder
         */
        @NotNull
        public Builder createdAt(@NotNull LocalDateTime createdAt) {
            this.createdAt = createdAt;
            return this;
        }
        
        /**
         * Set the creator
         * 
         * @param createdBy The creator name
         * @return This builder
         */
        @NotNull
        public Builder createdBy(@NotNull String createdBy) {
            this.createdBy = createdBy;
            return this;
        }
        
        /**
         * Set the description
         * 
         * @param description The description
         * @return This builder
         */
        @NotNull
        public Builder description(@Nullable String description) {
            this.description = description;
            return this;
        }
        
        /**
         * Set the block count
         * 
         * @param blockCount The block count
         * @return This builder
         */
        @NotNull
        public Builder blockCount(long blockCount) {
            this.blockCount = blockCount;
            return this;
        }
        
        /**
         * Set the file size
         * 
         * @param fileSize The file size in bytes
         * @return This builder
         */
        @NotNull
        public Builder fileSize(long fileSize) {
            this.fileSize = fileSize;
            return this;
        }
        
        /**
         * Set the file name
         * 
         * @param fileName The file name
         * @return This builder
         */
        @NotNull
        public Builder fileName(@NotNull String fileName) {
            this.fileName = fileName;
            return this;
        }
        
        /**
         * Add metadata
         * 
         * @param key The metadata key
         * @param value The metadata value
         * @return This builder
         */
        @NotNull
        public Builder metadata(@NotNull String key, @Nullable Object value) {
            if (value == null) {
                this.metadata.remove(key);
            } else {
                this.metadata.put(key, value);
            }
            return this;
        }
        
        /**
         * Set the status
         * 
         * @param status The snapshot status
         * @return This builder
         */
        @NotNull
        public Builder status(@NotNull SnapshotStatus status) {
            this.status = status;
            return this;
        }
        
        /**
         * Build the snapshot
         * 
         * @return A new Snapshot instance
         * @throws IllegalStateException if required fields are missing
         */
        @NotNull
        public Snapshot build() {
            if (worldName == null) {
                throw new IllegalStateException("World name is required");
            }
            
            return new Snapshot(name, arenaName, worldName, createdAt, createdBy,
                              description, blockCount, fileSize, fileName, metadata, status);
        }
        
        /**
         * Generate a file name for the snapshot
         * 
         * @param arenaName The arena name
         * @param snapshotName The snapshot name
         * @return Generated file name
         */
        @NotNull
        private String generateFileName(@NotNull String arenaName, @NotNull String snapshotName) {
            // One folder per arena. 1.1.0 used "<arena>_<snapshot>.schem", where arena "a_b" +
            // snapshot "c" and arena "a" + snapshot "b_c" shared a file. Old snapshots keep the
            // file name stored in snapshots.yml, so they still load.
            return arenaName.toLowerCase() + "/" + snapshotName.toLowerCase() + ".schem";
        }
    }
}
