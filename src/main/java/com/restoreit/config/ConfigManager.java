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
    private static final String SECTION_MESSAGES = "messages";
    private static final String SECTION_AUTO_RESTORE = "auto-restore";
    
    // Configuration keys
    private static final String KEY_DEBUG_MODE = SECTION_GENERAL + ".debug-mode";
    private static final String KEY_DEFAULT_LANGUAGE = SECTION_GENERAL + ".default-language";
    
    private static final String KEY_MAX_ARENA_SIZE = SECTION_PERFORMANCE + ".max-arena-size";
    private static final String KEY_MAX_SNAPSHOTS_PER_ARENA = SECTION_PERFORMANCE + ".max-snapshots-per-arena";
    private static final String KEY_ASYNC_OPERATIONS = SECTION_PERFORMANCE + ".async-operations";
    private static final String KEY_MAX_CONCURRENT_RESTORES = SECTION_PERFORMANCE + ".max-concurrent-restores";
    
    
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
     */
    public void loadConfig() {
        logger.fine("Loading configuration...");
        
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
            
            logger.fine("Configuration loaded successfully");
            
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
     */
    private void setDefaults() {
        // General settings
        config.addDefault(KEY_DEBUG_MODE, false);
        config.addDefault(KEY_DEFAULT_LANGUAGE, "en");
        
        // Performance settings
        config.addDefault(KEY_MAX_ARENA_SIZE, 1000000); // 1M blocks
        config.addDefault(KEY_MAX_SNAPSHOTS_PER_ARENA, 10);
        config.addDefault(KEY_ASYNC_OPERATIONS, true);
        config.addDefault(KEY_MAX_CONCURRENT_RESTORES, 5);
        
        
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
     */
    private void validateConfiguration() {
        logger.fine("Validating configuration...");
        
        validateIntegerRange(KEY_MAX_ARENA_SIZE, 1, 10000000, 1000000);
        validateIntegerRange(KEY_MAX_SNAPSHOTS_PER_ARENA, 1, 100, 10);
        validateIntegerRange(KEY_MAX_CONCURRENT_RESTORES, 1, 20, 5);
        validateAutoRestoreEntries();
        
        logger.fine("Configuration validation completed");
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
     * Reset a setting to its default when it is outside [min, max]
     */
    private void validateIntegerRange(String key, int min, int max, int defaultValue) {
        int value = config.getInt(key, defaultValue);
        if (value < min || value > max) {
            logger.warning(key + " must be between " + min + " and " + max + " (was: " + value + "); using " + defaultValue);
            config.set(key, defaultValue);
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
        logger.fine("Reloading configuration...");
        loadConfig();
    }
    
    // Configuration getters with safe defaults
    
    public boolean isDebugMode() {
        return config.getBoolean(KEY_DEBUG_MODE, false);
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
    
    public int getMaxConcurrentRestores() {
        return config.getInt(KEY_MAX_CONCURRENT_RESTORES, 5);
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
