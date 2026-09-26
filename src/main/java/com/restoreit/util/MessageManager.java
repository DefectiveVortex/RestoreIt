package com.restoreit.util;

import com.restoreit.config.ConfigManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;
import java.util.logging.Logger;

/**
 * Message manager for RestoreIt plugin using Paper's Adventure API
 * 
 * @author DefectiveVortex
 * @since 1.0
 */
public final class MessageManager {
    
    private final JavaPlugin plugin;
    private final ConfigManager configManager;
    private final Logger logger;
    private final Map<String, FileConfiguration> languageConfigs;
    private final LegacyComponentSerializer legacySerializer;
    
    // Common message keys
    public static final String PREFIX = "prefix";
    public static final String NO_PERMISSION = "no-permission";
    public static final String COMMAND_USAGE = "command-usage";
    public static final String PLAYER_ONLY = "player-only";
    public static final String INVALID_ARGS = "invalid-args";
    public static final String OPERATION_SUCCESS = "operation-success";
    public static final String OPERATION_FAILED = "operation-failed";
    
    // Arena message keys
    public static final String ARENA_CREATED = "arena.created";
    public static final String ARENA_DELETED = "arena.deleted";
    public static final String ARENA_NOT_FOUND = "arena.not-found";
    public static final String ARENA_ALREADY_EXISTS = "arena.already-exists";
    public static final String ARENA_LIST_HEADER = "arena.list-header";
    public static final String ARENA_LIST_ENTRY = "arena.list-entry";
    public static final String ARENA_INFO = "arena.info";
    
    // Snapshot message keys
    public static final String SNAPSHOT_CREATED = "snapshot.created";
    public static final String SNAPSHOT_DELETED = "snapshot.deleted";
    public static final String SNAPSHOT_NOT_FOUND = "snapshot.not-found";
    public static final String SNAPSHOT_RESTORED = "snapshot.restored";
    public static final String SNAPSHOT_LIST_HEADER = "snapshot.list-header";
    public static final String SNAPSHOT_LIST_ENTRY = "snapshot.list-entry";
    
    // Error message keys
    public static final String ERROR_WORLDEDIT_REQUIRED = "error.worldedit-required";
    public static final String ERROR_NO_SELECTION = "error.no-selection";
    public static final String ERROR_INVALID_SELECTION = "error.invalid-selection";
    public static final String ERROR_ARENA_TOO_LARGE = "error.arena-too-large";
    public static final String ERROR_OPERATION_IN_PROGRESS = "error.operation-in-progress";
    
    /**
     * Create a new message manager
     * 
     * @param plugin The plugin instance
     * @param configManager The configuration manager
     */
    public MessageManager(@NotNull JavaPlugin plugin, @NotNull ConfigManager configManager) {
        this.plugin = plugin;
        this.configManager = configManager;
        this.logger = plugin.getLogger();
        this.languageConfigs = new HashMap<>();
        this.legacySerializer = LegacyComponentSerializer.legacySection();
        
        loadLanguages();
    }
    
    /**
     * Load language configuration files
     */
    private void loadLanguages() {
        
        
        // Load default language (English)
        loadLanguage("en");
        
        // Load configured default language if different
        String defaultLang = configManager.getDefaultLanguage();
        if (!"en".equals(defaultLang)) {
            loadLanguage(defaultLang);
        }
        
        
    }
    
    /**
     * Load a specific language configuration
     * 
     * @param language The language code to load
     */
    private void loadLanguage(@NotNull String language) {
        try {
            String resourcePath = "lang/" + language + ".yml";
            InputStream inputStream = plugin.getResource(resourcePath);
            
            if (inputStream != null) {
                FileConfiguration langConfig = YamlConfiguration.loadConfiguration(
                    new InputStreamReader(inputStream, StandardCharsets.UTF_8));
                languageConfigs.put(language, langConfig);
                
            } else {
                logger.warning("Language file not found: " + resourcePath);
                if ("en".equals(language)) {
                    // Create default English messages if resource doesn't exist
                    createDefaultMessages();
                }
            }
        } catch (Exception e) {
            logger.severe("Failed to load language " + language + ": " + e.getMessage());
        }
    }
    
    /**
     * Create default English messages
     */
    private void createDefaultMessages() {
        FileConfiguration defaultConfig = new YamlConfiguration();
        
        // General messages
        defaultConfig.set(PREFIX, "§8[§bRestoreIt§8]§r ");
        defaultConfig.set(NO_PERMISSION, "§cYou don't have permission to do that!");
        defaultConfig.set(COMMAND_USAGE, "§cUsage: {0}");
        defaultConfig.set(PLAYER_ONLY, "§cThis command can only be used by players!");
        defaultConfig.set(INVALID_ARGS, "§cInvalid arguments. Use §e{0}§c for help.");
        defaultConfig.set(OPERATION_SUCCESS, "§aOperation completed successfully!");
        defaultConfig.set(OPERATION_FAILED, "§cOperation failed: {0}");
        
        // Arena messages
        defaultConfig.set(ARENA_CREATED, "§aArena '§e{0}§a' created successfully!");
        defaultConfig.set(ARENA_DELETED, "§aArena '§e{0}§a' deleted successfully!");
        defaultConfig.set(ARENA_NOT_FOUND, "§cArena '§e{0}§c' not found!");
        defaultConfig.set(ARENA_ALREADY_EXISTS, "§cArena '§e{0}§c' already exists!");
        defaultConfig.set(ARENA_LIST_HEADER, "§6§lArenas ({0}):");
        defaultConfig.set(ARENA_LIST_ENTRY, "§8- §e{0} §7({1} blocks, {2} snapshots)");
        defaultConfig.set(ARENA_INFO, "§6Arena Info: §e{0}\n§7Size: §f{1} blocks\n§7Snapshots: §f{2}\n§7Created: §f{3}");
        
        // Snapshot messages
        defaultConfig.set(SNAPSHOT_CREATED, "§aSnapshot '§e{0}§a' created for arena '§e{1}§a'!");
        defaultConfig.set(SNAPSHOT_DELETED, "§aSnapshot '§e{0}§a' deleted successfully!");
        defaultConfig.set(SNAPSHOT_NOT_FOUND, "§cSnapshot '§e{0}§c' not found!");
        defaultConfig.set(SNAPSHOT_RESTORED, "§aArena '§e{0}§a' restored to snapshot '§e{1}§a'!");
        defaultConfig.set(SNAPSHOT_LIST_HEADER, "§6§lSnapshots for arena '§e{0}§6§l' ({1}):");
        defaultConfig.set(SNAPSHOT_LIST_ENTRY, "§8- §e{0} §7(created: {1})");
        
        // Error messages
        defaultConfig.set(ERROR_WORLDEDIT_REQUIRED, "§cWorldEdit is required but not available!");
        defaultConfig.set(ERROR_NO_SELECTION, "§cYou need to make a WorldEdit selection first!");
        defaultConfig.set(ERROR_INVALID_SELECTION, "§cInvalid WorldEdit selection!");
        defaultConfig.set(ERROR_ARENA_TOO_LARGE, "§cArena is too large! Maximum size: {0} blocks");
        defaultConfig.set(ERROR_OPERATION_IN_PROGRESS, "§cAnother operation is already in progress for this arena!");
        
        languageConfigs.put("en", defaultConfig);
        
    }
    
    /**
     * Get a raw message string from the language files
     * 
     * @param key The message key
     * @param args Optional arguments for message formatting
     * @return The formatted message string
     */
    @NotNull
    public String getRawMessage(@NotNull String key, @Nullable Object... args) {
        String language = configManager.getDefaultLanguage();
        FileConfiguration langConfig = languageConfigs.get(language);
        
        // Fallback to English if language not found
        if (langConfig == null) {
            langConfig = languageConfigs.get("en");
        }
        
        // Final fallback to key if message not found
        if (langConfig == null) {
            logger.warning("No language configuration available for key: " + key);
            return key;
        }
        
        String message = langConfig.getString(key, key);
        
        return formatPlaceholders(message, args);
    }

    /**
     * Replace {0}, {1}, ... with the given arguments.
     *
     * Deliberately not MessageFormat: that treats an apostrophe as a quote, so a message like
     * "Arena '{0}' not found" printed the literal text {0} instead of the arena name.
     */
    @NotNull
    static String formatPlaceholders(@NotNull String message, @Nullable Object... args) {
        if (args == null) {
            return message;
        }
        for (int i = 0; i < args.length; i++) {
            message = message.replace("{" + i + "}", String.valueOf(args[i]));
        }
        return message;
    }
    
    /**
     * Get a Component message from the language files
     * Using Paper's Adventure API for enhanced text formatting
     * 
     * @param key The message key
     * @param args Optional arguments for message formatting
     * @return The Component message
     */
    @NotNull
    public Component getMessage(@NotNull String key, @Nullable Object... args) {
        String rawMessage = getRawMessage(key, args);
        return legacySerializer.deserialize(rawMessage);
    }
    
    /**
     * Get a prefixed Component message
     * 
     * @param key The message key
     * @param args Optional arguments for message formatting
     * @return The prefixed Component message
     */
    @NotNull
    public Component getPrefixedMessage(@NotNull String key, @Nullable Object... args) {
        Component prefix = legacySerializer.deserialize(configManager.getMessagePrefix());
        Component message = getMessage(key, args);
        return prefix.append(message);
    }
    
    /**
     * Send a message to a command sender
     * 
     * @param sender The command sender
     * @param key The message key
     * @param args Optional arguments for message formatting
     */
    public void sendMessage(@NotNull CommandSender sender, @NotNull String key, @Nullable Object... args) {
        Component message = getPrefixedMessage(key, args);
        sender.sendMessage(message);
    }
    
    /**
     * Send a raw message component to a command sender
     * 
     * @param sender The command sender
     * @param message The message component
     */
    public void sendMessage(@NotNull CommandSender sender, @NotNull Component message) {
        sender.sendMessage(message);
    }
    
    /**
     * Send a success message with green formatting
     * 
     * @param sender The command sender
     * @param message The success message
     */
    public void sendSuccess(@NotNull CommandSender sender, @NotNull String message) {
        Component successMessage = legacySerializer.deserialize(message)
            .color(NamedTextColor.GREEN);
        sendMessage(sender, getPrefixedComponent().append(successMessage));
    }
    
    /**
     * Send an error message with red formatting
     * 
     * @param sender The command sender
     * @param message The error message
     */
    public void sendError(@NotNull CommandSender sender, @NotNull String message) {
        Component errorMessage = legacySerializer.deserialize(message)
            .color(NamedTextColor.RED);
        sendMessage(sender, getPrefixedComponent().append(errorMessage));
    }
    
    /**
     * Send a warning message with yellow formatting
     * 
     * @param sender The command sender
     * @param message The warning message
     */
    public void sendWarning(@NotNull CommandSender sender, @NotNull String message) {
        Component warningMessage = legacySerializer.deserialize(message)
            .color(NamedTextColor.YELLOW);
        sendMessage(sender, getPrefixedComponent().append(warningMessage));
    }
    
    /**
     * Send an info message with blue formatting
     * 
     * @param sender The command sender
     * @param message The info message
     */
    public void sendInfo(@NotNull CommandSender sender, @NotNull String message) {
        Component infoMessage = legacySerializer.deserialize(message)
            .color(NamedTextColor.AQUA);
        sendMessage(sender, getPrefixedComponent().append(infoMessage));
    }
    
    /**
     * Get the message prefix as a Component
     * 
     * @return The prefix component
     */
    @NotNull
    public Component getPrefixedComponent() {
        return legacySerializer.deserialize(configManager.getMessagePrefix());
    }
    
    /**
     * Format a timestamp using the configured date format
     * 
     * @param dateTime The LocalDateTime to format
     * @return The formatted timestamp string
     */
    @NotNull
    public String formatTimestamp(@NotNull LocalDateTime dateTime) {
        try {
            DateTimeFormatter formatter = DateTimeFormatter.ofPattern(configManager.getDateFormat());
            return dateTime.format(formatter);
        } catch (Exception e) {
            logger.warning("Failed to format timestamp: " + e.getMessage());
            return dateTime.toString();
        }
    }
    
    /**
     * Create a clickable component with hover text
     * Using Paper's Adventure API advanced features
     * 
     * @param text The display text
     * @param command The command to run when clicked
     * @param hoverText The hover text
     * @return The clickable component
     */
    @NotNull
    public Component createClickableComponent(@NotNull String text, @NotNull String command, 
                                            @NotNull String hoverText) {
        return Component.text(text)
            .color(NamedTextColor.YELLOW)
            .decorate(TextDecoration.UNDERLINED)
            .clickEvent(net.kyori.adventure.text.event.ClickEvent.runCommand(command))
            .hoverEvent(net.kyori.adventure.text.event.HoverEvent.showText(
                Component.text(hoverText).color(NamedTextColor.GRAY)));
    }
    
    /**
     * Reload language configurations
     */
    public void reload() {
        
        languageConfigs.clear();
        loadLanguages();
    }
}
