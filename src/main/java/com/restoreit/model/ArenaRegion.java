package com.restoreit.model;

import org.jetbrains.annotations.NotNull;

import java.util.Objects;

/**
 * Represents a cuboid region for an arena
 * 
 * This class defines the 3D boundaries of an arena using minimum and maximum coordinates.
 * Following development rules:
 * - "Immutable objects where possible to reduce complexity and bugs"
 * - "Define core data structures" (Data Model responsibility)
 * 
 * @author DefectiveVortex
 * @since 1.0
 */
public final class ArenaRegion {
    
    private final String worldName;
    private final int minX;
    private final int minY;
    private final int minZ;
    private final int maxX;
    private final int maxY;
    private final int maxZ;
    
    /**
     * Create a new arena region
     * 
     * @param worldName The world name
     * @param minX Minimum X coordinate
     * @param minY Minimum Y coordinate
     * @param minZ Minimum Z coordinate
     * @param maxX Maximum X coordinate
     * @param maxY Maximum Y coordinate
     * @param maxZ Maximum Z coordinate
     */
    public ArenaRegion(@NotNull String worldName, int minX, int minY, int minZ, 
                      int maxX, int maxY, int maxZ) {
        this.worldName = worldName;
        
        // Ensure min coordinates are actually smaller than max coordinates
        this.minX = Math.min(minX, maxX);
        this.minY = Math.min(minY, maxY);
        this.minZ = Math.min(minZ, maxZ);
        this.maxX = Math.max(minX, maxX);
        this.maxY = Math.max(minY, maxY);
        this.maxZ = Math.max(minZ, maxZ);
    }
    
    /**
     * Get the world name
     * 
     * @return The world name
     */
    @NotNull
    public String getWorldName() {
        return worldName;
    }
    
    /**
     * Get the minimum X coordinate
     * 
     * @return The minimum X coordinate
     */
    public int getMinX() {
        return minX;
    }
    
    /**
     * Get the minimum Y coordinate
     * 
     * @return The minimum Y coordinate
     */
    public int getMinY() {
        return minY;
    }
    
    /**
     * Get the minimum Z coordinate
     * 
     * @return The minimum Z coordinate
     */
    public int getMinZ() {
        return minZ;
    }
    
    /**
     * Get the maximum X coordinate
     * 
     * @return The maximum X coordinate
     */
    public int getMaxX() {
        return maxX;
    }
    
    /**
     * Get the maximum Y coordinate
     * 
     * @return The maximum Y coordinate
     */
    public int getMaxY() {
        return maxY;
    }
    
    /**
     * Get the maximum Z coordinate
     * 
     * @return The maximum Z coordinate
     */
    public int getMaxZ() {
        return maxZ;
    }
    
    /**
     * Get the width of the region (X axis)
     * 
     * @return The width in blocks
     */
    public int getWidth() {
        return maxX - minX + 1;
    }
    
    /**
     * Get the height of the region (Y axis)
     * 
     * @return The height in blocks
     */
    public int getHeight() {
        return maxY - minY + 1;
    }
    
    /**
     * Get the length of the region (Z axis)
     * 
     * @return The length in blocks
     */
    public int getLength() {
        return maxZ - minZ + 1;
    }
    
    /**
     * Get the volume of the region in blocks
     * 
     * @return The number of blocks in the region
     */
    public long getVolume() {
        return (long) getWidth() * getHeight() * getLength();
    }
    
    /**
     * Check if a coordinate is within this region
     * 
     * @param x The X coordinate
     * @param y The Y coordinate
     * @param z The Z coordinate
     * @return true if the coordinate is within the region
     */
    public boolean contains(int x, int y, int z) {
        return x >= minX && x <= maxX &&
               y >= minY && y <= maxY &&
               z >= minZ && z <= maxZ;
    }
    
    /**
     * Check if this region overlaps with another region
     * 
     * @param other The other region
     * @return true if the regions overlap
     */
    public boolean overlaps(@NotNull ArenaRegion other) {
        if (!worldName.equals(other.worldName)) {
            return false;
        }
        
        return !(minX > other.maxX || maxX < other.minX ||
                minY > other.maxY || maxY < other.minY ||
                minZ > other.maxZ || maxZ < other.minZ);
    }
    
    /**
     * Get a string representation of the region center
     * 
     * @return The center coordinates as a string
     */
    @NotNull
    public String getCenterString() {
        int centerX = (minX + maxX) / 2;
        int centerY = (minY + maxY) / 2;
        int centerZ = (minZ + maxZ) / 2;
        return centerX + ", " + centerY + ", " + centerZ;
    }
    
    /**
     * Get a string representation of the region size
     * 
     * @return The region dimensions as a string
     */
    @NotNull
    public String getSizeString() {
        return getWidth() + "x" + getHeight() + "x" + getLength();
    }
    
    /**
     * Create a region from two corner points
     * 
     * @param worldName The world name
     * @param x1 First corner X coordinate
     * @param y1 First corner Y coordinate
     * @param z1 First corner Z coordinate
     * @param x2 Second corner X coordinate
     * @param y2 Second corner Y coordinate
     * @param z2 Second corner Z coordinate
     * @return A new ArenaRegion
     */
    @NotNull
    public static ArenaRegion fromCorners(@NotNull String worldName, 
                                         int x1, int y1, int z1, 
                                         int x2, int y2, int z2) {
        return new ArenaRegion(worldName, x1, y1, z1, x2, y2, z2);
    }
    
    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (obj == null || getClass() != obj.getClass()) return false;
        
        ArenaRegion that = (ArenaRegion) obj;
        return minX == that.minX &&
               minY == that.minY &&
               minZ == that.minZ &&
               maxX == that.maxX &&
               maxY == that.maxY &&
               maxZ == that.maxZ &&
               Objects.equals(worldName, that.worldName);
    }
    
    @Override
    public int hashCode() {
        return Objects.hash(worldName, minX, minY, minZ, maxX, maxY, maxZ);
    }
    
    @Override
    @NotNull
    public String toString() {
        return "ArenaRegion{" +
               "world='" + worldName + '\'' +
               ", min=(" + minX + "," + minY + "," + minZ + ")" +
               ", max=(" + maxX + "," + maxY + "," + maxZ + ")" +
               ", size=" + getSizeString() +
               ", volume=" + getVolume() +
               '}';
    }
    
    /**
     * Check if a point is within a certain distance from this region
     * 
     * @param x X coordinate of the point
     * @param y Y coordinate of the point
     * @param z Z coordinate of the point
     * @param radius Maximum distance
     * @return true if the point is within the specified distance
     */
    public boolean isWithinDistance(int x, int y, int z, int radius) {
        return getDistanceFrom(x, y, z) <= radius;
    }
    
    /**
     * Calculate the minimum distance from a point to this region
     * If the point is inside the region, the distance is 0
     * 
     * @param x X coordinate of the point
     * @param y Y coordinate of the point
     * @param z Z coordinate of the point
     * @return The minimum distance in blocks
     */
    public double getDistanceFrom(int x, int y, int z) {
        // If point is inside the region, distance is 0
        if (contains(x, y, z)) {
            return 0.0;
        }
        
        // Calculate distance to closest point on the region boundary
        double dx = Math.max(0, Math.max(minX - x, x - maxX));
        double dy = Math.max(0, Math.max(minY - y, y - maxY));
        double dz = Math.max(0, Math.max(minZ - z, z - maxZ));
        
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }
}
