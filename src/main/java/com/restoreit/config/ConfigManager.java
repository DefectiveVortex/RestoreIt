package com.restoreit.config;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;

/**
 * Configuration manager for RestoreIt plugin
 * 
 * Following development rules:
 * - "All configuration values must be validated on load with meaningful error messages"
 * - "Provide sensible defaults for all configuration options"
 * - "No scattered configuration across multiple files without clear justification"
 * 
 * @author DefectiveVortex
 * @since 1.0
 */
public final class ConfigManager {
    
    private final JavaPlugin plugin;
    private final Logger logger;
    private final File configFile;
    private FileConfiguration config;
    
    // Configuration sections
    private static final String SECTION_GENERAL = "general";
    private static final String SECTION_PERFORMANCE = "performance";
    private static final String SECTION_STORAGE = "storage";
    private static final String SECTION_MESSAGES = "messages";
    private static final String SECTION_AUTO_RESTORE = "auto-restore";
    
    // Configuration keys
    private static final String KEY_DEBUG_MODE = SECTION_GENERAL + ".debug-mode";
    private static final String KEY_AUTO_SAVE_INTERVAL = SECTION_GENERAL + ".auto-save-interval";
    private static final String KEY_DEFAULT_LANGUAGE = SECTION_GENERAL + ".default-language";
    
    private static final String KEY_MAX_ARENA_SIZE = SECTION_PERFORMANCE + ".max-arena-size";
    private static final String KEY_MAX_SNAPSHOTS_PER_ARENA = SECTION_PERFORMANCE + ".max-snapshots-per-arena";
    private static final String KEY_ASYNC_OPERATIONS = SECTION_PERFORMANCE + ".async-operations";
    private static final String KEY_BATCH_SIZE = SECTION_PERFORMANCE + ".batch-size";
    private static final String KEY_MAX_CONCURRENT_RESTORES = SECTION_PERFORMANCE + ".max-concurrent-restores";
    
    private static final String KEY_STORAGE_TYPE = SECTION_STORAGE + ".type";
    private static final String KEY_COMPRESSION_ENABLED = SECTION_STORAGE + ".compression-enabled";
    private static final String KEY_COMPRESSION_LEVEL = SECTION_STORAGE + ".compression-level";
    private static final String KEY_CLEANUP_INTERVAL = SECTION_STORAGE + ".cleanup-interval";
    
    private static final String KEY_PREFIX = SECTION_MESSAGES + ".prefix";
    private static final String KEY_DATE_FORMAT = SECTION_MESSAGES + ".date-format";
    private static final String KEY_AUTO_RESTORE_ENABLED = SECTION_AUTO_RESTORE + ".enabled";
    private static final String KEY_AUTO_RESTORE_ARENAS = SECTION_AUTO_RESTORE + ".arenas";
    
    /**
     * Create a new configuration manager
     * 
     * @param plugin The plugin instance
     */
    public ConfigManager(@NotNull JavaPlugin plugin) {
        this.plugin = plugin;
        this.logger = plugin.getLogger();
        this.configFile = new File(plugin.getDataFolder(), "config.yml");
    }
    
    /**
     * Load configuration from file
     * Following development rule: validate all configuration values on load
     */
    public void loadConfig() {
        logger.info("Loading configuration...");
        
        try {
            // Create plugin data folder if it doesn't exist
            if (!plugin.getDataFolder().exists()) {
                plugin.getDataFolder().mkdirs();
            }
            
            // Copy default config if it doesn't exist
            if (!configFile.exists()) {
                createDefaultConfig();
            }
            
            // Load configuration
            this.config = YamlConfiguration.loadConfiguration(configFile);
            setDefaults();
            ensureSectionsExist();
            
            // Validate configuration
            validateConfiguration();
            
            // Save config to update with any missing keys
            saveConfig();
            
            logger.info("Configuration loaded successfully");
            
        } catch (Exception e) {
            logger.severe("Failed to load configuration: " + e.getMessage());
            throw new RuntimeException("Configuration loading failed", e);
        }
    }
    
    /**
     * Create default configuration file
     */
    private void createDefaultConfig() {
        logger.info("Creating default configuration file...");
        
        try (InputStream inputStream = plugin.getResource("config.yml")) {
            if (inputStream != null) {
                Files.copy(inputStream, configFile.toPath(), StandardCopyOption.REPLACE_EXISTING);
                logger.info("Default configuration created");
            } else {
                // Create minimal config if resource doesn't exist
                createMinimalConfig();
            }
        } catch (IOException e) {
            logger.warning("Failed to copy default config, creating minimal config: " + e.getMessage());
            createMinimalConfig();
        }
    }
    
    /**
     * Create minimal configuration with defaults
     */
    private void createMinimalConfig() {
        this.config = new YamlConfiguration();
        setDefaults();
        saveConfig();
    }
    
    /**
     * Set default configuration values
     * Following development rule: "Provide sensible defaults for all configuration options"
     */
    private void setDefaults() {
        // General settings
        config.addDefault(KEY_DEBUG_MODE, false);
        config.addDefault(KEY_AUTO_SAVE_INTERVAL, 300); // 5 minutes
        config.addDefault(KEY_DEFAULT_LANGUAGE, "en");
        
        // Performance settings
        config.addDefault(KEY_MAX_ARENA_SIZE, 1000000); // 1M blocks
        config.addDefault(KEY_MAX_SNAPSHOTS_PER_ARENA, 10);
        config.addDefault(KEY_ASYNC_OPERATIONS, true);
        config.addDefault(KEY_BATCH_SIZE, 1000);
        config.addDefault(KEY_MAX_CONCURRENT_RESTORES, 5);
        
        // Storage settings
        config.addDefault(KEY_STORAGE_TYPE, "file");
        config.addDefault(KEY_COMPRESSION_ENABLED, true);
        config.addDefault(KEY_COMPRESSION_LEVEL, 6);
        config.addDefault(KEY_CLEANUP_INTERVAL, 3600); // 1 hour
        
        // Message settings
        config.addDefault(KEY_PREFIX, "§8[§bRestoreIt§8]§r ");
        config.addDefault(KEY_DATE_FORMAT, "yyyy-MM-dd HH:mm:ss");
        
        // Auto-restore settings
        config.addDefault(KEY_AUTO_RESTORE_ENABLED, false);

        config.options().copyDefaults(true);
    }

    /**
     * Ensure nested sections exist so dynamic configuration can be stored safely.
     */
    private void ensureSectionsExist() {
        if (!config.isConfigurationSection(SECTION_AUTO_RESTORE)) {
            config.createSection(SECTION_AUTO_RESTORE);
        }
        if (!config.isConfigurationSection(KEY_AUTO_RESTORE_ARENAS)) {
            config.createSection(KEY_AUTO_RESTORE_ARENAS);
        }
    }
    
    /**
     * Validate configuration values
     * Following development rule: "All configuration values must be validated on load with meaningful error messages"
     */
    private void validateConfiguration() {
        logger.info("Validating configuration...");
        
        // Validate general settings
        validateIntegerRange(KEY_AUTO_SAVE_INTERVAL, 30, 3600, 
            "Auto-save interval must be between 30 and 3600 seconds");
        
        // Validate performance settings
        validateIntegerRange(KEY_MAX_ARENA_SIZE, 1000, 10000000, 
            "Max arena size must be between 1,000 and 10,000,000 blocks");
        validateIntegerRange(KEY_MAX_SNAPSHOTS_PER_ARENA, 1, 100, 
            "Max snapshots per arena must be between 1 and 100");
        validateIntegerRange(KEY_BATCH_SIZE, 100, 10000, 
            "Batch size must be between 100 and 10,000");
        validateIntegerRange(KEY_MAX_CONCURRENT_RESTORES, 1, 20, 
            "Max concurrent restores must be between 1 and 20");
        
        // Validate storage settings
        validateCompressionLevel();
        validateIntegerRange(KEY_CLEANUP_INTERVAL, 300, 86400, 
            "Cleanup interval must be between 300 and 86400 seconds");

        validateAutoRestoreEntries();
        
        // Validate storage type
        String storageType = config.getString(KEY_STORAGE_TYPE, "file");
        if (!List.of("file", "database").contains(storageType.toLowerCase())) {
            logger.warning("Invalid storage type '" + storageType + "', defaulting to 'file'");
            config.set(KEY_STORAGE_TYPE, "file");
        }
        
        logger.info("Configuration validation completed");
    }

    /**
     * Validate configured auto-restore entries.
     */
    private void validateAutoRestoreEntries() {
        ConfigurationSection arenasSection = config.getConfigurationSection(KEY_AUTO_RESTORE_ARENAS);
        if (arenasSection == null) {
            return;
        }

        for (String arenaName : List.copyOf(arenasSection.getKeys(false))) {
            String basePath = KEY_AUTO_RESTORE_ARENAS + "." + arenaName;
            String snapshotName = config.getString(basePath + ".snapshot", "").trim();
            int intervalSeconds = config.getInt(basePath + ".interval-seconds", 0);

            if (snapshotName.isEmpty()) {
                logger.warning("Auto-restore entry for arena '" + arenaName + "' is missing a snapshot name and will be removed");
                config.set(basePath, null);
                continue;
            }

            if (intervalSeconds < 30 || intervalSeconds > 86400) {
                logger.warning("Auto-restore interval for arena '" + arenaName + "' must be between 30 and 86400 seconds (was: " + intervalSeconds + ")");
                config.set(basePath + ".interval-seconds", 300);
                logger.info("Set auto-restore interval for arena '" + arenaName + "' to default value: 300");
            }
        }
    }
    
    /**
     * Validate integer configuration value within range
     */
    private void validateIntegerRange(String key, int min, int max, String errorMessage) {
        int value = config.getInt(key);
        if (value < min || value > max) {
            logger.warning(errorMessage + " (was: " + value + ")");
            // Set to middle of range as default
            int defaultValue = (min + max) / 2;
            config.set(key, defaultValue);
            logger.info("Set " + key + " to default value: " + defaultValue);
        }
    }
    
    /**
     * Validate compression level
     */
    private void validateCompressionLevel() {
        int level = config.getInt(KEY_COMPRESSION_LEVEL);
        if (level < 0 || level > 9) {
            logger.warning("Compression level must be between 0 and 9 (was: " + level + ")");
            config.set(KEY_COMPRESSION_LEVEL, 6);
            logger.info("Set compression level to default value: 6");
        }
    }
    
    /**
     * Save configuration to file
     */
    public void saveConfig() {
        try {
            config.save(configFile);
            logger.fine("Configuration saved");
        } catch (IOException e) {
            logger.severe("Failed to save configuration: " + e.getMessage());
        }
    }
    
    /**
     * Reload configuration from file
     */
    public void reloadConfig() {
        logger.info("Reloading configuration...");
        loadConfig();
    }
    
    // Configuration getters with safe defaults
    
    public boolean isDebugMode() {
        return config.getBoolean(KEY_DEBUG_MODE, false);
    }
    
    public int getAutoSaveInterval() {
        return config.getInt(KEY_AUTO_SAVE_INTERVAL, 300);
    }
    
    public String getDefaultLanguage() {
        return config.getString(KEY_DEFAULT_LANGUAGE, "en");
    }
    
    public int getMaxArenaSize() {
        return config.getInt(KEY_MAX_ARENA_SIZE, 1000000);
    }
    
    public int getMaxSnapshotsPerArena() {
        return config.getInt(KEY_MAX_SNAPSHOTS_PER_ARENA, 10);
    }
    
    public boolean isAsyncOperationsEnabled() {
        return config.getBoolean(KEY_ASYNC_OPERATIONS, true);
    }
    
    public int getBatchSize() {
        return config.getInt(KEY_BATCH_SIZE, 1000);
    }
    
    public int getMaxConcurrentRestores() {
        return config.getInt(KEY_MAX_CONCURRENT_RESTORES, 5);
    }
    
    public String getStorageType() {
        return config.getString(KEY_STORAGE_TYPE, "file");
    }
    
    public boolean isCompressionEnabled() {
        return config.getBoolean(KEY_COMPRESSION_ENABLED, true);
    }
    
    public int getCompressionLevel() {
        return config.getInt(KEY_COMPRESSION_LEVEL, 6);
    }
    
    public int getCleanupInterval() {
        return config.getInt(KEY_CLEANUP_INTERVAL, 3600);
    }
    
    public String getMessagePrefix() {
        return config.getString(KEY_PREFIX, "§8[§bRestoreIt§8]§r ");
    }
    
    public String getDateFormat() {
        return config.getString(KEY_DATE_FORMAT, "yyyy-MM-dd HH:mm:ss");
    }

    public boolean isAutoRestoreEnabled() {
        return config.getBoolean(KEY_AUTO_RESTORE_ENABLED, false);
    }

    public void setAutoRestoreEnabled(boolean enabled) {
        config.set(KEY_AUTO_RESTORE_ENABLED, enabled);
        saveConfig();
    }

    @NotNull
    public Map<String, AutoRestoreEntry> getAutoRestoreEntries() {
        ConfigurationSection arenasSection = config.getConfigurationSection(KEY_AUTO_RESTORE_ARENAS);
        if (arenasSection == null) {
            return Map.of();
        }

        Map<String, AutoRestoreEntry> entries = new LinkedHashMap<>();
        for (String arenaName : arenasSection.getKeys(false)) {
            String basePath = KEY_AUTO_RESTORE_ARENAS + "." + arenaName;
            String snapshotName = config.getString(basePath + ".snapshot", "").trim();
            int intervalSeconds = config.getInt(basePath + ".interval-seconds", 0);

            if (!snapshotName.isEmpty() && intervalSeconds >= 30 && intervalSeconds <= 86400) {
                entries.put(arenaName.toLowerCase(), new AutoRestoreEntry(arenaName, snapshotName, intervalSeconds));
            }
        }

        return Map.copyOf(entries);
    }

    public void setAutoRestoreEntry(@NotNull String arenaName, @NotNull String snapshotName, int intervalSeconds) {
        String normalizedArenaName = arenaName.toLowerCase();
        String basePath = KEY_AUTO_RESTORE_ARENAS + "." + normalizedArenaName;

        removeAutoRestoreEntry(arenaName);

        config.set(basePath + ".snapshot", snapshotName);
        config.set(basePath + ".interval-seconds", intervalSeconds);
        config.set(KEY_AUTO_RESTORE_ENABLED, true);
        saveConfig();
    }

    public boolean removeAutoRestoreEntry(@NotNull String arenaName) {
        ConfigurationSection arenasSection = config.getConfigurationSection(KEY_AUTO_RESTORE_ARENAS);
        if (arenasSection == null) {
            return false;
        }

        for (String configuredArenaName : arenasSection.getKeys(false)) {
            if (configuredArenaName.equalsIgnoreCase(arenaName)) {
                config.set(KEY_AUTO_RESTORE_ARENAS + "." + configuredArenaName, null);
                saveConfig();
                return true;
            }
        }

        return false;
    }
    
    /**
     * Get the underlying FileConfiguration for advanced access
     * 
     * @return The FileConfiguration instance
     */
    @NotNull
    public FileConfiguration getConfig() {
        return config;
    }

    /**
     * Auto-restore configuration entry.
     */
    public static final class AutoRestoreEntry {
        private final String arenaName;
        private final String snapshotName;
        private final int intervalSeconds;

        public AutoRestoreEntry(@NotNull String arenaName, @NotNull String snapshotName, int intervalSeconds) {
            this.arenaName = arenaName;
            this.snapshotName = snapshotName;
            this.intervalSeconds = intervalSeconds;
        }

        @NotNull
        public String getArenaName() {
            return arenaName;
        }

        @NotNull
        public String getSnapshotName() {
            return snapshotName;
        }

        public int getIntervalSeconds() {
            return intervalSeconds;
        }
    }
}
