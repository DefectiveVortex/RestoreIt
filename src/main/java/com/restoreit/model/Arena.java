package com.restoreit.model;

import org.bukkit.World;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.time.LocalDateTime;
import java.util.*;

/**
 * Arena data model representing a defined cuboid region
 * 
 * Following development rules:
 * - "Define core data structures" (Data Model responsibility)
 * - "Immutable objects where possible to reduce complexity and bugs"
 * - "Single Responsibility: Each class should have one clear responsibility"
 * 
 * @author DefectiveVortex
 * @since 1.0
 */
public final class Arena {
    
    private final String name;
    private final String worldName;
    private final ArenaRegion region;
    private final LocalDateTime createdAt;
    private final String createdBy;
    private final Map<String, Object> metadata;
    private final Set<String> snapshots;
    
    /**
     * Create a new Arena instance
     * 
     * @param name The arena name (must be unique)
     * @param worldName The world name where the arena is located
     * @param region The region defining the arena boundaries
     * @param createdAt When the arena was created
     * @param createdBy Who created the arena
     */
    private Arena(@NotNull String name, @NotNull String worldName, @NotNull ArenaRegion region,
                 @NotNull LocalDateTime createdAt, @NotNull String createdBy,
                 @NotNull Map<String, Object> metadata, @NotNull Set<String> snapshots) {
        this.name = name;
        this.worldName = worldName;
        this.region = region;
        this.createdAt = createdAt;
        this.createdBy = createdBy;
        this.metadata = Collections.unmodifiableMap(new HashMap<>(metadata));
        this.snapshots = Collections.unmodifiableSet(new HashSet<>(snapshots));
    }
    
    /**
     * Get the arena name
     * 
     * @return The arena name
     */
    @NotNull
    public String getName() {
        return name;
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
     * Get the arena region
     * 
     * @return The arena region
     */
    @NotNull
    public ArenaRegion getRegion() {
        return region;
    }
    
    /**
     * Get when the arena was created
     * 
     * @return The creation timestamp
     */
    @NotNull
    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
    
    /**
     * Get who created the arena
     * 
     * @return The creator name
     */
    @NotNull
    public String getCreatedBy() {
        return createdBy;
    }
    
    /**
     * Get arena metadata
     * 
     * @return Immutable map of metadata
     */
    @NotNull
    public Map<String, Object> getMetadata() {
        return metadata;
    }
    
    /**
     * Get the set of snapshot names for this arena
     * 
     * @return Immutable set of snapshot names
     */
    @NotNull
    public Set<String> getSnapshots() {
        return snapshots;
    }
    
    /**
     * Get the number of blocks in this arena
     * 
     * @return The block count
     */
    public long getBlockCount() {
        return region.getVolume();
    }
    
    /**
     * Get the number of snapshots for this arena
     * 
     * @return The snapshot count
     */
    public int getSnapshotCount() {
        return snapshots.size();
    }
    
    /**
     * Check if this arena has any snapshots
     * 
     * @return true if the arena has snapshots
     */
    public boolean hasSnapshots() {
        return !snapshots.isEmpty();
    }
    
    /**
     * Check if this arena has a specific snapshot
     * 
     * @param snapshotName The snapshot name to check
     * @return true if the snapshot exists
     */
    public boolean hasSnapshot(@NotNull String snapshotName) {
        return snapshots.contains(snapshotName);
    }
    
    /**
     * Create a new Arena builder
     * 
     * @param name The arena name
     * @return A new Arena builder
     */
    @NotNull
    public static Builder builder(@NotNull String name) {
        return new Builder(name);
    }
    
    /**
     * Create a copy of this arena with updated snapshots
     * 
     * @param newSnapshots The new set of snapshots
     * @return A new Arena instance with updated snapshots
     */
    @NotNull
    public Arena withSnapshots(@NotNull Set<String> newSnapshots) {
        return new Arena(name, worldName, region, createdAt, createdBy, metadata, newSnapshots);
    }
    
    /**
     * Create a copy of this arena with an added snapshot
     * 
     * @param snapshotName The snapshot name to add
     * @return A new Arena instance with the added snapshot
     */
    @NotNull
    public Arena withAddedSnapshot(@NotNull String snapshotName) {
        Set<String> newSnapshots = new HashSet<>(snapshots);
        newSnapshots.add(snapshotName);
        return withSnapshots(newSnapshots);
    }
    
    /**
     * Create a copy of this arena with a removed snapshot
     * 
     * @param snapshotName The snapshot name to remove
     * @return A new Arena instance with the removed snapshot
     */
    @NotNull
    public Arena withRemovedSnapshot(@NotNull String snapshotName) {
        Set<String> newSnapshots = new HashSet<>(snapshots);
        newSnapshots.remove(snapshotName);
        return withSnapshots(newSnapshots);
    }
    
    @Override
    public boolean equals(@Nullable Object obj) {
        if (this == obj) return true;
        if (obj == null || getClass() != obj.getClass()) return false;
        
        Arena arena = (Arena) obj;
        return Objects.equals(name, arena.name) &&
               Objects.equals(worldName, arena.worldName);
    }
    
    @Override
    public int hashCode() {
        return Objects.hash(name, worldName);
    }
    
    @Override
    @NotNull
    public String toString() {
        return "Arena{" +
               "name='" + name + '\'' +
               ", worldName='" + worldName + '\'' +
               ", region=" + region +
               ", createdAt=" + createdAt +
               ", createdBy='" + createdBy + '\'' +
               ", snapshots=" + snapshots.size() +
               '}';
    }
    
    /**
     * Builder class for creating Arena instances
     * Following builder pattern for complex object construction
     */
    public static final class Builder {
        private final String name;
        private String worldName;
        private ArenaRegion region;
        private LocalDateTime createdAt;
        private String createdBy;
        private final Map<String, Object> metadata = new HashMap<>();
        private final Set<String> snapshots = new HashSet<>();
        
        private Builder(@NotNull String name) {
            this.name = name;
            this.createdAt = LocalDateTime.now();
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
         * Set the world
         * 
         * @param world The world
         * @return This builder
         */
        @NotNull
        public Builder world(@NotNull World world) {
            this.worldName = world.getName();
            return this;
        }
        
        /**
         * Set the arena region
         * 
         * @param region The arena region
         * @return This builder
         */
        @NotNull
        public Builder region(@NotNull ArenaRegion region) {
            this.region = region;
            return this;
        }
        
        /**
         * Set when the arena was created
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
         * Set who created the arena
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
         * Add metadata
         * 
         * @param key The metadata key
         * @param value The metadata value
         * @return This builder
         */
        @NotNull
        public Builder metadata(@NotNull String key, @Nullable Object value) {
            this.metadata.put(key, value);
            return this;
        }
        
        /**
         * Add multiple metadata entries
         * 
         * @param metadata The metadata map
         * @return This builder
         */
        @NotNull
        public Builder metadata(@NotNull Map<String, Object> metadata) {
            this.metadata.putAll(metadata);
            return this;
        }
        
        /**
         * Add a snapshot name
         * 
         * @param snapshotName The snapshot name
         * @return This builder
         */
        @NotNull
        public Builder addSnapshot(@NotNull String snapshotName) {
            this.snapshots.add(snapshotName);
            return this;
        }
        
        /**
         * Add multiple snapshot names
         * 
         * @param snapshots The snapshot names
         * @return This builder
         */
        @NotNull
        public Builder addSnapshots(@NotNull Collection<String> snapshots) {
            this.snapshots.addAll(snapshots);
            return this;
        }
        
        /**
         * Build the Arena instance
         * 
         * @return The constructed Arena
         * @throws IllegalStateException if required fields are missing
         */
        @NotNull
        public Arena build() {
            if (worldName == null) {
                throw new IllegalStateException("World name is required");
            }
            if (region == null) {
                throw new IllegalStateException("Region is required");
            }
            if (createdBy == null) {
                throw new IllegalStateException("Creator is required");
            }
            
            return new Arena(name, worldName, region, createdAt, createdBy, metadata, snapshots);
        }
    }
}
