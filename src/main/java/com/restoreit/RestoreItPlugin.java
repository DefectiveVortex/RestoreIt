package com.restoreit;

import com.restoreit.command.RestoreItCommand;
import com.restoreit.config.ConfigManager;
import com.restoreit.core.AutoRestoreManager;
import com.restoreit.core.ArenaManager;
import com.restoreit.core.RestoreManager;
import com.restoreit.core.SnapshotManager;
import com.restoreit.integration.WorldEditIntegration;
import com.restoreit.util.DependencyContainer;
import com.restoreit.util.MessageManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;

/**
 * Main plugin class for RestoreIt - Arena Snapshot and Restoration Plugin
 * 
 * This plugin provides efficient snapshot and restoration capabilities for cuboid arenas
 * using WorldEdit integration and Paper API optimizations.
 * 
 * @author DefectiveVortex
 * @version 1.2.0
 * @since 1.0
 */
public final class RestoreItPlugin extends JavaPlugin {

    private DependencyContainer container;
    private ConfigManager configManager;
    private MessageManager messageManager;
    private WorldEditIntegration worldEditIntegration;
    
    // Core managers
    private ArenaManager arenaManager;
    private SnapshotManager snapshotManager;
    private RestoreManager restoreManager;
    private AutoRestoreManager autoRestoreManager;

    /**
     * Plugin enable method - main initialization
     */
    @Override
    public void onEnable() {
        long startTime = System.currentTimeMillis();
        
        try {
            // Initialize dependency injection container
            this.container = new DependencyContainer(this);
            
            initializeCore();
            
            initializeConfiguration();
            
            initializeWorldEdit();
            
            initializeCommands();
            
            setupLogging();
            
            long enableTime = System.currentTimeMillis() - startTime;
            
            // Use Paper's Adventure API for enhanced messaging
            Component enableMessage = Component.text("RestoreIt ")
                .color(NamedTextColor.GREEN)
                .append(Component.text("v" + getPluginMeta().getVersion()))
                .append(Component.text(" enabled successfully in "))
                .append(Component.text(enableTime + "ms", NamedTextColor.YELLOW))
                .append(Component.text("!"));
                
            getServer().getConsoleSender().sendMessage(enableMessage);
            
        } catch (Exception e) {
            getLogger().severe("Failed to enable RestoreIt: " + e.getMessage());
            e.printStackTrace();
            getServer().getPluginManager().disablePlugin(this);
        }
    }

    /**
     * Plugin disable method - cleanup resources
     */
    @Override
    public void onDisable() {
        try {
            // Graceful shutdown of async operations
            if (autoRestoreManager != null) {
                autoRestoreManager.shutdown();
            }

            if (restoreManager != null) {
                restoreManager.shutdown();
            }

            // Finish writing snapshots that are still being saved
            if (snapshotManager != null) {
                snapshotManager.shutdown();
            }

            // No saveConfig() here: every command that changes the config saves it right away, and
            // saving on shutdown overwrote edits made to config.yml while the server was running.
            
            // Clean up resources
            if (container != null) {
                container.cleanup();
            }
            
            Component disableMessage = Component.text("RestoreIt disabled successfully!")
                .color(NamedTextColor.YELLOW);
            getServer().getConsoleSender().sendMessage(disableMessage);
            
        } catch (Exception e) {
            getLogger().severe("Error during plugin disable: " + e.getMessage());
            e.printStackTrace();
        }
    }

    /**
     * Initialize core plugin framework with dependency injection
     */
    private void initializeCore() {
        getLogger().fine("Initializing core framework...");
        
        // Register core plugin instance
        container.register(RestoreItPlugin.class, this);
        container.register(JavaPlugin.class, this);
        
        getLogger().fine("Core framework initialized");
    }

    /**
     * Initialize configuration management
     */
    private void initializeConfiguration() {
        getLogger().fine("Initializing configuration system...");
        
        this.configManager = new ConfigManager(this);
        container.register(ConfigManager.class, configManager);
        
        // Load configuration with validation
        configManager.loadConfig();
        
        this.messageManager = new MessageManager(this, configManager);
        container.register(MessageManager.class, messageManager);
        
        getLogger().fine("Configuration system initialized");
    }

    /**
     * Initialize WorldEdit integration
     */
    private void initializeWorldEdit() {
        getLogger().fine("Initializing WorldEdit integration...");
        
        this.worldEditIntegration = new WorldEditIntegration(this);
        container.register(WorldEditIntegration.class, worldEditIntegration);
        
        if (!worldEditIntegration.isAvailable()) {
            throw new RuntimeException("WorldEdit is required but not available!");
        }
        
        // Initialize core managers with WorldEdit integration
        this.arenaManager = new ArenaManager(this, worldEditIntegration, configManager);
        this.snapshotManager = new SnapshotManager(this, worldEditIntegration, configManager);
        this.restoreManager = new RestoreManager(this, worldEditIntegration, configManager, 
                                                messageManager, snapshotManager.getSnapshotStorage());
        this.autoRestoreManager = new AutoRestoreManager(this, configManager, arenaManager, snapshotManager, restoreManager);
        
        // Register managers in dependency container
        container.register(ArenaManager.class, arenaManager);
        container.register(SnapshotManager.class, snapshotManager);
        container.register(RestoreManager.class, restoreManager);
        container.register(AutoRestoreManager.class, autoRestoreManager);
        
        getLogger().fine("WorldEdit integration initialized");
    }

    /**
     * Initialize command system
     */
    private void initializeCommands() {
        getLogger().fine("Initializing command system...");
        
        // Register main command that handles everything under /restoreit
        RestoreItCommand mainCommand = new RestoreItCommand(this, arenaManager, snapshotManager, 
                                                           restoreManager, messageManager,
                                                           configManager, autoRestoreManager);
        
        // Register only the main command (arena and snapshot are now subcommands)
        getCommand("restoreit").setExecutor(mainCommand);
        getCommand("restoreit").setTabCompleter(mainCommand);
        
        // Register in dependency container
        container.register(RestoreItCommand.class, mainCommand);
        
        getLogger().fine("Command system initialized with unified /restoreit command");

        autoRestoreManager.reloadSchedules();
        getLogger().fine("Auto-restore schedules initialized");
    }

    /**
     * Setup logging infrastructure for testing and monitoring
     */
    private void setupLogging() {
        getLogger().fine("Setting up logging infrastructure...");
        
        // Configure logging levels based on debug mode
        if (configManager.isDebugMode()) {
            getLogger().info("Debug mode is on: every automatic restore will be logged");
        }
        
        getLogger().fine("Logging infrastructure ready");
    }

    // Getter methods for dependency access
    
    /**
     * Get the dependency injection container
     * @return The dependency container instance
     */
    @NotNull
    public DependencyContainer getContainer() {
        return container;
    }

    /**
     * Get the configuration manager
     * @return The configuration manager instance
     */
    @NotNull
    public ConfigManager getConfigManager() {
        return configManager;
    }

    /**
     * Get the message manager
     * @return The message manager instance
     */
    @NotNull
    public MessageManager getMessageManager() {
        return messageManager;
    }

    /**
     * Get the WorldEdit integration
     * @return The WorldEdit integration instance
     */
    @NotNull
    public WorldEditIntegration getWorldEditIntegration() {
        return worldEditIntegration;
    }

    /**
     * Get the arena manager
     * @return The arena manager instance
     */
    @NotNull
    public ArenaManager getArenaManager() {
        return arenaManager;
    }

    /**
     * Get the snapshot manager
     * @return The snapshot manager instance
     */
    @NotNull
    public SnapshotManager getSnapshotManager() {
        return snapshotManager;
    }

    /**
     * Get the restore manager
     * @return The restore manager instance
     */
    @NotNull
    public RestoreManager getRestoreManager() {
        return restoreManager;
    }
}
