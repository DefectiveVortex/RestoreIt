package com.restoreit.command;

import com.restoreit.core.ArenaManager;
import com.restoreit.core.RestoreManager;
import com.restoreit.core.SnapshotManager;
import com.restoreit.model.Arena;
import com.restoreit.model.Snapshot;
import com.restoreit.util.MessageManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Logger;

/**
 * Main RestoreIt command handler
 * 
 * Restructured to include both arena and snapshot management under /restoreit
 * to avoid conflicts with WorldEdit's snapshot system.
 * 
 * @author DefectiveVortex
 * @since 1.0
 */
public final class RestoreItCommand implements CommandExecutor, TabCompleter {
    
    private final JavaPlugin plugin;
    private final ArenaManager arenaManager;
    private final SnapshotManager snapshotManager;
    private final RestoreManager restoreManager;
    private final MessageManager messageManager;
    private final Logger logger;
    
    // Command delegates
    private final ArenaCommand arenaCommand;
    private final SnapshotCommand snapshotCommand;
    
    /**
     * Create a new RestoreIt command handler
     * 
     * @param plugin The plugin instance
     * @param arenaManager The arena manager
     * @param snapshotManager The snapshot manager
     * @param restoreManager The restore manager  
     * @param messageManager The message manager
     */
    public RestoreItCommand(@NotNull JavaPlugin plugin, @NotNull ArenaManager arenaManager,
                           @NotNull SnapshotManager snapshotManager, @NotNull RestoreManager restoreManager,
                           @NotNull MessageManager messageManager) {
        this.plugin = plugin;
        this.arenaManager = arenaManager;
        this.snapshotManager = snapshotManager;
        this.restoreManager = restoreManager;
        this.messageManager = messageManager;
        this.logger = plugin.getLogger();
        
        // Create command delegates for modularity
        this.arenaCommand = new ArenaCommand(plugin, arenaManager, messageManager);
        this.snapshotCommand = new SnapshotCommand(plugin, snapshotManager, arenaManager, messageManager);
    }
    
    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, 
                           @NotNull String label, @NotNull String[] args) {
        
        // Check basic permission
        if (!sender.hasPermission("restoreit.use")) {
            messageManager.sendMessage(sender, MessageManager.NO_PERMISSION);
            return true;
        }
        
        // Handle empty command - show help
        if (args.length == 0) {
            showHelp(sender);
            return true;
        }
        
        String subCommand = args[0].toLowerCase();
        
        switch (subCommand) {
            case "help" -> {
                showHelp(sender);
                return true;
            }
            case "version", "ver" -> {
                showVersion(sender);
                return true;
            }
            case "reload" -> {
                return handleReload(sender);
            }
            case "debug" -> {
                return handleDebug(sender);
            }
            // Arena management
            case "arena" -> {
                return delegateToArenaCommand(sender, command, label, Arrays.copyOfRange(args, 1, args.length));
            }
            // Snapshot operations
            case "snapshot" -> {
                return handleSnapshotCreate(sender, Arrays.copyOfRange(args, 1, args.length));
            }
            case "restore" -> {
                return handleSnapshotRestore(sender, Arrays.copyOfRange(args, 1, args.length));
            }
            case "list" -> {
                return handleSnapshotList(sender, Arrays.copyOfRange(args, 1, args.length));
            }
            case "info" -> {
                return handleSnapshotInfo(sender, Arrays.copyOfRange(args, 1, args.length));
            }
            case "status" -> {
                return handleSnapshotStatus(sender);
            }
            case "delete", "remove" -> {
                return handleSnapshotDelete(sender, Arrays.copyOfRange(args, 1, args.length));
            }
            default -> {
                messageManager.sendError(sender, "Unknown subcommand: " + subCommand);
                showHelp(sender);
                return true;
            }
        }
    }
    
    /**
     * Show help information to the sender
     * 
     * @param sender The command sender
     */
    private void showHelp(@NotNull CommandSender sender) {
        Component header = Component.text("RestoreIt Commands", NamedTextColor.GOLD)
            .append(Component.text(" - Arena Snapshot & Restoration", NamedTextColor.GRAY));
        
        sender.sendMessage(messageManager.getPrefixedComponent().append(header));
        
        // System commands
        if (sender.hasPermission("restoreit.admin")) {
            sender.sendMessage(Component.text("  /restoreit help", NamedTextColor.YELLOW)
                .append(Component.text(" - Show this help message", NamedTextColor.GRAY)));
            
            sender.sendMessage(Component.text("  /restoreit version", NamedTextColor.YELLOW)
                .append(Component.text(" - Show plugin version", NamedTextColor.GRAY)));
                
            sender.sendMessage(Component.text("  /restoreit reload", NamedTextColor.YELLOW)
                .append(Component.text(" - Reload plugin configuration", NamedTextColor.GRAY)));
        }
        
        // Arena management
        if (sender.hasPermission("restoreit.arena.use")) {
            sender.sendMessage(Component.text("Arena Management:", NamedTextColor.AQUA));
            sender.sendMessage(Component.text("  /restoreit arena create <name>", NamedTextColor.YELLOW)
                .append(Component.text(" - Create new arena", NamedTextColor.GRAY)));
            sender.sendMessage(Component.text("  /restoreit arena delete <name>", NamedTextColor.YELLOW)
                .append(Component.text(" - Delete arena", NamedTextColor.GRAY)));
            sender.sendMessage(Component.text("  /restoreit arena list", NamedTextColor.YELLOW)
                .append(Component.text(" - List all arenas", NamedTextColor.GRAY)));
        }
        
        // Snapshot management
        if (sender.hasPermission("restoreit.snapshot.use")) {
            sender.sendMessage(Component.text("Snapshot Management:", NamedTextColor.AQUA));
            sender.sendMessage(Component.text("  /restoreit snapshot <arena> <name> [description]", NamedTextColor.YELLOW)
                .append(Component.text(" - Create snapshot", NamedTextColor.GRAY)));
            sender.sendMessage(Component.text("  /restoreit list [arena]", NamedTextColor.YELLOW)
                .append(Component.text(" - List snapshots", NamedTextColor.GRAY)));
            sender.sendMessage(Component.text("  /restoreit info <arena> <name>", NamedTextColor.YELLOW)
                .append(Component.text(" - Show snapshot info", NamedTextColor.GRAY)));
            sender.sendMessage(Component.text("  /restoreit delete <arena> <name>", NamedTextColor.YELLOW)
                .append(Component.text(" - Delete snapshot", NamedTextColor.GRAY)));
            sender.sendMessage(Component.text("  /restoreit status", NamedTextColor.YELLOW)
                .append(Component.text(" - Show active operations", NamedTextColor.GRAY)));
        }
        
        // Future features
        sender.sendMessage(Component.text("  /restoreit restore <arena> <name>", NamedTextColor.DARK_GRAY)
            .append(Component.text(" - Restore snapshot", NamedTextColor.GREEN)));
    }
    
    /**
     * Delegate arena commands to ArenaCommand
     */
    private boolean delegateToArenaCommand(@NotNull CommandSender sender, @NotNull Command command, 
                                         @NotNull String label, @NotNull String[] args) {
        return arenaCommand.onCommand(sender, command, label, args);
    }
    
    /**
     * Handle snapshot creation
     */
    private boolean handleSnapshotCreate(@NotNull CommandSender sender, @NotNull String[] args) {
        if (!sender.hasPermission("restoreit.snapshot.create")) {
            messageManager.sendMessage(sender, MessageManager.NO_PERMISSION);
            return true;
        }
        
        if (!(sender instanceof Player player)) {
            messageManager.sendMessage(sender, MessageManager.PLAYER_ONLY);
            return true;
        }
        
        if (args.length < 2) {
            messageManager.sendError(sender, "Usage: /restoreit snapshot <arena> <name> [description]");
            return true;
        }
        
        String arenaName = args[0];
        String snapshotName = args[1];
        String description = args.length > 2 ? String.join(" ", Arrays.copyOfRange(args, 2, args.length)) : null;
        
        // Validate arena exists
        Arena arena = arenaManager.getArena(arenaName);
        if (arena == null) {
            messageManager.sendMessage(sender, MessageManager.ARENA_NOT_FOUND, arenaName);
            return true;
        }
        
        // Validate snapshot name
        if (snapshotName.trim().isEmpty()) {
            messageManager.sendError(sender, "Snapshot name cannot be empty!");
            return true;
        }
        
        if (snapshotManager.hasSnapshot(arenaName, snapshotName)) {
            messageManager.sendError(sender, "Snapshot '" + snapshotName + "' already exists in arena '" + arenaName + "'");
            return true;
        }
        
        // Start snapshot creation
        messageManager.sendInfo(sender, "Creating snapshot '" + snapshotName + "' for arena '" + arenaName + "'...");
        
        CompletableFuture<Snapshot> future = snapshotManager.createSnapshot(arena, snapshotName, player, description);
        
        future.whenComplete((snapshot, throwable) -> {
            if (throwable != null) {
                messageManager.sendError(sender, "Failed to create snapshot: " + throwable.getMessage());
                logger.warning("Snapshot creation failed for " + player.getName() + ": " + throwable.getMessage());
            } else {
                messageManager.sendSuccess(sender, "Snapshot '" + snapshotName + "' created successfully!");
                messageManager.sendInfo(sender, "Size: " + snapshot.getFormattedFileSize() + 
                                               " (" + snapshot.getFormattedBlockCount() + " blocks)");
                
            }
        });
        
        return true;
    }
    
    /**
     * Handle snapshot restoration
     * Phase 4 implementation: Arena restoration functionality
     */
    private boolean handleSnapshotRestore(@NotNull CommandSender sender, @NotNull String[] args) {
        // Check permission
        if (!sender.hasPermission("restoreit.snapshot.restore")) {
            messageManager.sendMessage(sender, MessageManager.NO_PERMISSION);
            return true;
        }
        
        // Must be a player for location-based operations
        if (!(sender instanceof Player)) {
            messageManager.sendMessage(sender, MessageManager.PLAYER_ONLY);
            return true;
        }
        
        // Validate arguments: /restoreit restore <arena> <snapshot>
        if (args.length < 2) {
            messageManager.sendError(sender, "Usage: /restoreit restore <arena> <snapshot>");
            return true;
        }
        
        String arenaName = args[0];
        String snapshotName = args[1];
        
        // Check if arena exists
        Arena arena = arenaManager.getArena(arenaName);
        if (arena == null) {
            messageManager.sendMessage(sender, MessageManager.ARENA_NOT_FOUND, arenaName);
            return true;
        }
        
        // Check if snapshot exists
        Snapshot snapshot = snapshotManager.getSnapshot(arenaName, snapshotName);
        if (snapshot == null) {
            messageManager.sendError(sender, "Snapshot '" + snapshotName + "' not found in arena '" + arenaName + "'");
            return true;
        }
        
        // Check if arena is already being restored
        if (restoreManager.isArenaBeingRestored(arena)) {
            messageManager.sendError(sender, "Arena '" + arenaName + "' is already being restored!");
            return true;
        }
        
        // Start restoration
        messageManager.sendInfo(sender, "§6Starting restoration of arena '§e" + arenaName + 
            "§6' to snapshot '§e" + snapshotName + "§6'...");
        
        restoreManager.restoreArena(arena, snapshot, sender).whenComplete((result, throwable) -> {
            if (throwable != null) {
                messageManager.sendError(sender, "Failed to restore arena: " + throwable.getMessage());
                logger.warning("Restoration failed for arena '" + arenaName + "': " + throwable.getMessage());
            }
            // Success/failure messages are handled by RestoreManager
        });
        
        return true;
    }
    
    /**
     * Handle snapshot listing
     */
    private boolean handleSnapshotList(@NotNull CommandSender sender, @NotNull String[] args) {
        if (!sender.hasPermission("restoreit.snapshot.list")) {
            messageManager.sendMessage(sender, MessageManager.NO_PERMISSION);
            return true;
        }
        
        // Create modified args for snapshot command
        String[] snapshotArgs = new String[args.length + 1];
        snapshotArgs[0] = "list";
        System.arraycopy(args, 0, snapshotArgs, 1, args.length);
        
        return snapshotCommand.onCommand(sender, null, "snapshot", snapshotArgs);
    }
    
    /**
     * Handle snapshot info
     */
    private boolean handleSnapshotInfo(@NotNull CommandSender sender, @NotNull String[] args) {
        if (!sender.hasPermission("restoreit.snapshot.info")) {
            messageManager.sendMessage(sender, MessageManager.NO_PERMISSION);
            return true;
        }
        
        // Create modified args for snapshot command
        String[] snapshotArgs = new String[args.length + 1];
        snapshotArgs[0] = "info";
        System.arraycopy(args, 0, snapshotArgs, 1, args.length);
        
        return snapshotCommand.onCommand(sender, null, "snapshot", snapshotArgs);
    }
    
    /**
     * Handle snapshot status
     */
    private boolean handleSnapshotStatus(@NotNull CommandSender sender) {
        if (!sender.hasPermission("restoreit.snapshot.list")) {
            messageManager.sendMessage(sender, MessageManager.NO_PERMISSION);
            return true;
        }
        
        return snapshotCommand.onCommand(sender, null, "snapshot", new String[]{"status"});
    }
    
    /**
     * Handle snapshot deletion
     */
    private boolean handleSnapshotDelete(@NotNull CommandSender sender, @NotNull String[] args) {
        if (!sender.hasPermission("restoreit.snapshot.delete")) {
            messageManager.sendMessage(sender, MessageManager.NO_PERMISSION);
            return true;
        }
        
        // Create modified args for snapshot command
        String[] snapshotArgs = new String[args.length + 1];
        snapshotArgs[0] = "delete";
        System.arraycopy(args, 0, snapshotArgs, 1, args.length);
        
        return snapshotCommand.onCommand(sender, null, "snapshot", snapshotArgs);
    }
    
    /**
     * Show version information to the sender
     * 
     * @param sender The command sender
     */
    private void showVersion(@NotNull CommandSender sender) {
        String version = plugin.getPluginMeta().getVersion();
        
        Component versionMessage = Component.text("RestoreIt ", NamedTextColor.GREEN)
            .append(Component.text("v" + version, NamedTextColor.YELLOW))
            .append(Component.text(" by ", NamedTextColor.GRAY))
            .append(Component.text("RestoreIt Team", NamedTextColor.AQUA));
        
        sender.sendMessage(messageManager.getPrefixedComponent().append(versionMessage));
        
        Component description = Component.text("Efficient arena snapshot and restoration plugin", NamedTextColor.GRAY);
        sender.sendMessage(messageManager.getPrefixedComponent().append(description));
    }
    
    /**
     * Handle reload command
     * 
     * @param sender The command sender
     * @return true if command was handled
     */
    private boolean handleReload(@NotNull CommandSender sender) {
        if (!sender.hasPermission("restoreit.reload")) {
            messageManager.sendMessage(sender, MessageManager.NO_PERMISSION);
            return true;
        }
        
        try {
            messageManager.sendInfo(sender, "Reloading RestoreIt configuration...");
            
            // Reload configuration
            plugin.reloadConfig();
            messageManager.reload();
            
            messageManager.sendSuccess(sender, "RestoreIt reloaded successfully!");
            
            
        } catch (Exception e) {
            messageManager.sendError(sender, "Failed to reload: " + e.getMessage());
            logger.severe("Failed to reload configuration: " + e.getMessage());
        }
        
        return true;
    }
    
    /**
     * Handle debug command
     * 
     * @param sender The command sender
     * @return true if command was handled
     */
    private boolean handleDebug(@NotNull CommandSender sender) {
        if (!sender.hasPermission("restoreit.debug")) {
            messageManager.sendMessage(sender, MessageManager.NO_PERMISSION);
            return true;
        }
        
        sender.sendMessage(Component.text("=== RestoreIt Debug Information ===", NamedTextColor.GOLD));
        
        // Plugin information
        sender.sendMessage(Component.text("Plugin Version: ", NamedTextColor.YELLOW)
            .append(Component.text(plugin.getPluginMeta().getVersion(), NamedTextColor.WHITE)));
        
        sender.sendMessage(Component.text("Server Version: ", NamedTextColor.YELLOW)
            .append(Component.text(plugin.getServer().getVersion(), NamedTextColor.WHITE)));
        
        // Show enabled/disabled status
        sender.sendMessage(Component.text("Plugin Status: ", NamedTextColor.YELLOW)
            .append(Component.text(plugin.isEnabled() ? "ENABLED" : "DISABLED", 
                   plugin.isEnabled() ? NamedTextColor.GREEN : NamedTextColor.RED)));
        
        return true;
    }
    
    @Override
    @Nullable
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                    @NotNull String alias, @NotNull String[] args) {
        
        if (!sender.hasPermission("restoreit.use")) {
            return List.of();
        }
        
        if (args.length == 1) {
            List<String> subCommands = new ArrayList<>(Arrays.asList("help", "version", "list", "info", "status"));
            
            // Add permission-restricted commands
            if (sender.hasPermission("restoreit.admin")) {
                subCommands.add("reload");
                subCommands.add("debug");
            }
            
            if (sender.hasPermission("restoreit.arena.use")) {
                subCommands.add("arena");
            }
            
            if (sender.hasPermission("restoreit.snapshot.create")) {
                subCommands.add("snapshot");
            }
            
            if (sender.hasPermission("restoreit.snapshot.delete")) {
                subCommands.add("delete");
                subCommands.add("remove");
            }
            
            // Future feature
            subCommands.add("restore");
            
            // Filter by what the player has typed
            String input = args[0].toLowerCase();
            return subCommands.stream()
                .filter(sub -> sub.startsWith(input))
                .sorted()
                .toList();
        }
        
        // Handle subcommand tab completion
        String subCommand = args[0].toLowerCase();
        
        switch (subCommand) {
            case "arena" -> {
                if (sender.hasPermission("restoreit.arena.use")) {
                    return arenaCommand.onTabComplete(sender, command, alias, Arrays.copyOfRange(args, 1, args.length));
                }
            }
            case "snapshot", "delete", "remove", "info" -> {
                if (args.length == 2) {
                    // Tab complete arena names
                    String input = args[1].toLowerCase();
                    return arenaManager.getArenaNames(null).stream()
                        .filter(name -> name.toLowerCase().startsWith(input))
                        .sorted()
                        .toList();
                }
                if (args.length == 3 && ("delete".equals(subCommand) || "remove".equals(subCommand) || "info".equals(subCommand))) {
                    // Tab complete snapshot names for the arena
                    String arenaName = args[1];
                    String input = args[2].toLowerCase();
                    return snapshotManager.getSnapshots(arenaName).stream()
                        .map(Snapshot::getName)
                        .filter(name -> name.toLowerCase().startsWith(input))
                        .sorted()
                        .toList();
                }
            }
            case "list" -> {
                if (args.length == 2) {
                    // Tab complete arena names for list command
                    String input = args[1].toLowerCase();
                    return arenaManager.getArenaNames(null).stream()
                        .filter(name -> name.toLowerCase().startsWith(input))
                        .sorted()
                        .toList();
                }
            }
            case "restore" -> {
                // Future feature - same as delete/info
                if (args.length == 2) {
                    String input = args[1].toLowerCase();
                    return arenaManager.getArenaNames(null).stream()
                        .filter(name -> name.toLowerCase().startsWith(input))
                        .sorted()
                        .toList();
                }
                if (args.length == 3) {
                    String arenaName = args[1];
                    String input = args[2].toLowerCase();
                    return snapshotManager.getSnapshots(arenaName).stream()
                        .map(Snapshot::getName)
                        .filter(name -> name.toLowerCase().startsWith(input))
                        .sorted()
                        .toList();
                }
            }
        }
        
        return List.of();
    }
}
