package com.restoreit.command;

import com.restoreit.core.ArenaManager;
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

import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Logger;

/**
 * Snapshot command handler for managing snapshots
 * 
 * Phase 3 requirement: "Snapshot Commands - Create, delete, list, compare snapshots"
 * Following development rules:
 * - "Parse and validate user commands" (Command Layer responsibility)
 * - "Route commands to appropriate managers" (Command Layer responsibility)
 * 
 * @author DefectiveVortex
 * @since 1.0
 */
public final class SnapshotCommand implements CommandExecutor, TabCompleter {
    
    private final SnapshotManager snapshotManager;
    private final ArenaManager arenaManager;
    private final MessageManager messageManager;
    private final Logger logger;
    
    /**
     * Create a new snapshot command handler
     * 
     * @param plugin The plugin instance
     * @param snapshotManager The snapshot manager
     * @param arenaManager The arena manager
     * @param messageManager The message manager
     */
    public SnapshotCommand(@NotNull JavaPlugin plugin, @NotNull SnapshotManager snapshotManager,
                          @NotNull ArenaManager arenaManager, @NotNull MessageManager messageManager) {
        this.snapshotManager = snapshotManager;
        this.arenaManager = arenaManager;
        this.messageManager = messageManager;
        this.logger = plugin.getLogger();
    }
    
    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                           @NotNull String label, @NotNull String[] args) {
        
        // Check basic permission
        if (!sender.hasPermission("restoreit.snapshot.use")) {
            messageManager.sendMessage(sender, MessageManager.NO_PERMISSION);
            return true;
        }
        
        // Handle empty command - show help
        if (args.length == 0) {
            showSnapshotHelp(sender);
            return true;
        }
        
        String subCommand = args[0].toLowerCase();
        
        switch (subCommand) {
            case "help" -> {
                showSnapshotHelp(sender);
                return true;
            }
            case "create", "take" -> {
                return handleCreate(sender, args);
            }
            case "delete", "remove" -> {
                return handleDelete(sender, args);
            }
            case "list" -> {
                return handleList(sender, args);
            }
            case "info" -> {
                return handleInfo(sender, args);
            }
            case "status" -> {
                return handleStatus(sender, args);
            }
            case "restore" -> {
                messageManager.sendInfo(sender, "Snapshot restoration will be implemented in Phase 4");
                return true;
            }
            default -> {
                messageManager.sendError(sender, "Unknown snapshot subcommand: " + subCommand);
                showSnapshotHelp(sender);
                return true;
            }
        }
    }
    
    /**
     * Show snapshot command help
     * 
     * @param sender The command sender
     */
    private void showSnapshotHelp(@NotNull CommandSender sender) {
        Component header = Component.text("Snapshot Commands", NamedTextColor.GOLD);
        sender.sendMessage(messageManager.getPrefixedComponent().append(header));
        
        if (sender.hasPermission("restoreit.snapshot.create")) {
            sender.sendMessage(Component.text("  /snapshot create <arena> <name> [description]", NamedTextColor.YELLOW)
                .append(Component.text(" - Create arena snapshot", NamedTextColor.GRAY)));
        }
        
        if (sender.hasPermission("restoreit.snapshot.delete")) {
            sender.sendMessage(Component.text("  /snapshot delete <arena> <name>", NamedTextColor.YELLOW)
                .append(Component.text(" - Delete a snapshot", NamedTextColor.GRAY)));
        }
        
        if (sender.hasPermission("restoreit.snapshot.list")) {
            sender.sendMessage(Component.text("  /snapshot list [arena]", NamedTextColor.YELLOW)
                .append(Component.text(" - List snapshots", NamedTextColor.GRAY)));
        }
        
        if (sender.hasPermission("restoreit.snapshot.info")) {
            sender.sendMessage(Component.text("  /snapshot info <arena> <name>", NamedTextColor.YELLOW)
                .append(Component.text(" - Show snapshot information", NamedTextColor.GRAY)));
        }
        
        if (sender.hasPermission("restoreit.snapshot.list")) {
            sender.sendMessage(Component.text("  /snapshot status", NamedTextColor.YELLOW)
                .append(Component.text(" - Show active operations", NamedTextColor.GRAY)));
        }
        
        sender.sendMessage(Component.text("  /snapshot restore <arena> <name>", NamedTextColor.DARK_GRAY)
            .append(Component.text(" - Restore snapshot (Phase 4)", NamedTextColor.GRAY)));
    }
    
    /**
     * Handle snapshot create command
     * Phase 3 requirement: Block Data Capture
     * 
     * @param sender The command sender
     * @param args Command arguments
     * @return true if command was handled
     */
    private boolean handleCreate(@NotNull CommandSender sender, @NotNull String[] args) {
        if (!sender.hasPermission("restoreit.snapshot.create")) {
            messageManager.sendMessage(sender, MessageManager.NO_PERMISSION);
            return true;
        }
        
        if (!(sender instanceof Player player)) {
            messageManager.sendMessage(sender, MessageManager.PLAYER_ONLY);
            return true;
        }
        
        if (args.length < 3) {
            messageManager.sendError(sender, "Usage: /snapshot create <arena> <name> [description]");
            return true;
        }
        
        String arenaName = args[1];
        String snapshotName = args[2];
        String description = args.length > 3 ? String.join(" ", Arrays.copyOfRange(args, 3, args.length)) : null;
        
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
     * Handle snapshot delete command
     * 
     * @param sender The command sender
     * @param args Command arguments
     * @return true if command was handled
     */
    private boolean handleDelete(@NotNull CommandSender sender, @NotNull String[] args) {
        if (!sender.hasPermission("restoreit.snapshot.delete")) {
            messageManager.sendMessage(sender, MessageManager.NO_PERMISSION);
            return true;
        }
        
        if (args.length < 3) {
            messageManager.sendError(sender, "Usage: /snapshot delete <arena> <name>");
            return true;
        }
        
        String arenaName = args[1];
        String snapshotName = args[2];
        
        // Check if snapshot exists
        if (!snapshotManager.hasSnapshot(arenaName, snapshotName)) {
            messageManager.sendError(sender, "Snapshot '" + snapshotName + "' not found in arena '" + arenaName + "'");
            return true;
        }
        
        boolean deleted = snapshotManager.deleteSnapshot(arenaName, snapshotName);
        
        if (deleted) {
            messageManager.sendSuccess(sender, "Snapshot '" + snapshotName + "' deleted successfully!");
            
        } else {
            messageManager.sendError(sender, "Failed to delete snapshot '" + snapshotName + "'");
        }
        
        return true;
    }
    
    /**
     * Handle snapshot list command
     * 
     * @param sender The command sender
     * @param args Command arguments
     * @return true if command was handled
     */
    private boolean handleList(@NotNull CommandSender sender, @NotNull String[] args) {
        if (!sender.hasPermission("restoreit.snapshot.list")) {
            messageManager.sendMessage(sender, MessageManager.NO_PERMISSION);
            return true;
        }
        
        if (args.length > 1) {
            // List snapshots for specific arena
            String arenaName = args[1];
            
            if (!arenaManager.arenaExists(arenaName)) {
                messageManager.sendMessage(sender, MessageManager.ARENA_NOT_FOUND, arenaName);
                return true;
            }
            
            Collection<Snapshot> snapshots = snapshotManager.getSnapshots(arenaName);
            
            if (snapshots.isEmpty()) {
                messageManager.sendInfo(sender, "No snapshots found for arena '" + arenaName + "'");
                return true;
            }
            
            // Show header
            Component header = Component.text("Snapshots for arena ", NamedTextColor.GOLD)
                .append(Component.text(arenaName, NamedTextColor.YELLOW))
                .append(Component.text(" (" + snapshots.size() + " total)", NamedTextColor.GRAY));
            sender.sendMessage(messageManager.getPrefixedComponent().append(header));
            
            // List snapshots
            for (Snapshot snapshot : snapshots) {
                showSnapshotListEntry(sender, snapshot);
            }
            
        } else {
            // List all snapshots
            Collection<Snapshot> allSnapshots = snapshotManager.getAllSnapshots();
            
            if (allSnapshots.isEmpty()) {
                messageManager.sendInfo(sender, "No snapshots found. Create one with /snapshot create <arena> <name>");
                return true;
            }
            
            // Show header
            Component header = Component.text("All Snapshots ", NamedTextColor.GOLD)
                .append(Component.text("(" + allSnapshots.size() + " total)", NamedTextColor.GRAY));
            sender.sendMessage(messageManager.getPrefixedComponent().append(header));
            
            // Group by arena
            allSnapshots.stream()
                .collect(java.util.stream.Collectors.groupingBy(Snapshot::getArenaName))
                .forEach((arenaName, snapshots) -> {
                    sender.sendMessage(Component.text("  Arena: ", NamedTextColor.AQUA)
                        .append(Component.text(arenaName, NamedTextColor.WHITE)));
                    
                    snapshots.forEach(snapshot -> showSnapshotListEntry(sender, snapshot));
                });
        }
        
        return true;
    }
    
    /**
     * Show a snapshot list entry
     */
    private void showSnapshotListEntry(@NotNull CommandSender sender, @NotNull Snapshot snapshot) {
        Component snapshotInfo = messageManager.createClickableComponent(
            snapshot.getName(),
            "/snapshot info " + snapshot.getArenaName() + " " + snapshot.getName(),
            "Click to view snapshot info"
        );
        
        Component statusColor = switch (snapshot.getStatus()) {
            case READY -> Component.text("●", NamedTextColor.GREEN);
            case CREATING -> Component.text("●", NamedTextColor.YELLOW);
            case ERROR, CORRUPTED -> Component.text("●", NamedTextColor.RED);
            default -> Component.text("●", NamedTextColor.GRAY);
        };
        
        Component entry = Component.text("    • ", NamedTextColor.DARK_GRAY)
            .append(statusColor)
            .append(Component.text(" ", NamedTextColor.WHITE))
            .append(snapshotInfo)
            .append(Component.text(" (", NamedTextColor.GRAY))
            .append(Component.text(snapshot.getFormattedFileSize(), NamedTextColor.WHITE))
            .append(Component.text(", ", NamedTextColor.GRAY))
            .append(Component.text(snapshot.getFormattedBlockCount() + " blocks", NamedTextColor.WHITE))
            .append(Component.text(")", NamedTextColor.GRAY));
        
        sender.sendMessage(entry);
    }
    
    /**
     * Handle snapshot info command
     * 
     * @param sender The command sender
     * @param args Command arguments
     * @return true if command was handled
     */
    private boolean handleInfo(@NotNull CommandSender sender, @NotNull String[] args) {
        if (!sender.hasPermission("restoreit.snapshot.info")) {
            messageManager.sendMessage(sender, MessageManager.NO_PERMISSION);
            return true;
        }
        
        if (args.length < 3) {
            messageManager.sendError(sender, "Usage: /snapshot info <arena> <name>");
            return true;
        }
        
        String arenaName = args[1];
        String snapshotName = args[2];
        
        Snapshot snapshot = snapshotManager.getSnapshot(arenaName, snapshotName);
        if (snapshot == null) {
            messageManager.sendError(sender, "Snapshot '" + snapshotName + "' not found in arena '" + arenaName + "'");
            return true;
        }
        
        // Show snapshot information
        Component header = Component.text("Snapshot Information: ", NamedTextColor.GOLD)
            .append(Component.text(snapshot.getFullName(), NamedTextColor.YELLOW));
        sender.sendMessage(messageManager.getPrefixedComponent().append(header));
        
        sender.sendMessage(Component.text("  Arena: ", NamedTextColor.GRAY)
            .append(Component.text(snapshot.getArenaName(), NamedTextColor.WHITE)));
        
        sender.sendMessage(Component.text("  World: ", NamedTextColor.GRAY)
            .append(Component.text(snapshot.getWorldName(), NamedTextColor.WHITE)));
        
        sender.sendMessage(Component.text("  Status: ", NamedTextColor.GRAY)
            .append(Component.text(snapshot.getStatus().getDisplayName(), getStatusColor(snapshot.getStatus()))));
        
        sender.sendMessage(Component.text("  Blocks: ", NamedTextColor.GRAY)
            .append(Component.text(snapshot.getFormattedBlockCount(), NamedTextColor.WHITE)));
        
        sender.sendMessage(Component.text("  File Size: ", NamedTextColor.GRAY)
            .append(Component.text(snapshot.getFormattedFileSize(), NamedTextColor.WHITE)));
        
        sender.sendMessage(Component.text("  Created: ", NamedTextColor.GRAY)
            .append(Component.text(messageManager.formatTimestamp(snapshot.getCreatedAt()), NamedTextColor.WHITE))
            .append(Component.text(" by ", NamedTextColor.GRAY))
            .append(Component.text(snapshot.getCreatedBy(), NamedTextColor.WHITE)));
        
        if (snapshot.getDescription() != null) {
            sender.sendMessage(Component.text("  Description: ", NamedTextColor.GRAY)
                .append(Component.text(snapshot.getDescription(), NamedTextColor.WHITE)));
        }
        
        return true;
    }
    
    /**
     * Handle snapshot status command
     * 
     * @param sender The command sender
     * @param args Command arguments
     * @return true if command was handled
     */
    private boolean handleStatus(@NotNull CommandSender sender, @NotNull String[] args) {
        if (!sender.hasPermission("restoreit.snapshot.list")) {
            messageManager.sendMessage(sender, MessageManager.NO_PERMISSION);
            return true;
        }
        
        var activeOperations = snapshotManager.getActiveOperations();
        
        if (activeOperations.isEmpty()) {
            messageManager.sendInfo(sender, "No active snapshot operations");
            return true;
        }
        
        Component header = Component.text("Active Snapshot Operations ", NamedTextColor.GOLD)
            .append(Component.text("(" + activeOperations.size() + " total)", NamedTextColor.GRAY));
        sender.sendMessage(messageManager.getPrefixedComponent().append(header));
        
        for (var entry : activeOperations.entrySet()) {
            Snapshot snapshot = entry.getValue();
            Component operation = Component.text("  • ", NamedTextColor.DARK_GRAY)
                .append(Component.text(snapshot.getFullName(), NamedTextColor.YELLOW))
                .append(Component.text(" - ", NamedTextColor.GRAY))
                .append(Component.text(snapshot.getStatus().getDisplayName(), getStatusColor(snapshot.getStatus())));
            
            sender.sendMessage(operation);
        }
        
        return true;
    }
    
    /**
     * Get color for snapshot status
     */
    private NamedTextColor getStatusColor(Snapshot.SnapshotStatus status) {
        return switch (status) {
            case READY -> NamedTextColor.GREEN;
            case CREATING, RESTORING -> NamedTextColor.YELLOW;
            case ERROR, CORRUPTED -> NamedTextColor.RED;
        };
    }
    
    @Override
    @Nullable
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                    @NotNull String alias, @NotNull String[] args) {
        
        if (!sender.hasPermission("restoreit.snapshot.use")) {
            return List.of();
        }
        
        if (args.length == 1) {
            List<String> subCommands = Arrays.asList("help", "list", "info", "status", "restore");
            
            if (sender.hasPermission("restoreit.snapshot.create")) {
                subCommands = new java.util.ArrayList<>(subCommands);
                subCommands.add("create");
            }
            
            if (sender.hasPermission("restoreit.snapshot.delete")) {
                subCommands = new java.util.ArrayList<>(subCommands);
                subCommands.add("delete");
            }
            
            String input = args[0].toLowerCase();
            return subCommands.stream()
                .filter(sub -> sub.startsWith(input))
                .sorted()
                .toList();
        }
        
        if (args.length == 2) {
            String subCommand = args[0].toLowerCase();
            
            // Tab complete arena names for commands that need them
            if (("create".equals(subCommand) || "delete".equals(subCommand) || 
                 "info".equals(subCommand) || "list".equals(subCommand)) &&
                (sender.hasPermission("restoreit.snapshot.create") || 
                 sender.hasPermission("restoreit.snapshot.delete") ||
                 sender.hasPermission("restoreit.snapshot.info") ||
                 sender.hasPermission("restoreit.snapshot.list"))) {
                
                String input = args[1].toLowerCase();
                return arenaManager.getArenaNames(null).stream()
                    .filter(name -> name.toLowerCase().startsWith(input))
                    .sorted()
                    .toList();
            }
        }
        
        if (args.length == 3) {
            String subCommand = args[0].toLowerCase();
            String arenaName = args[1];
            
            // Tab complete snapshot names for delete and info commands
            if (("delete".equals(subCommand) || "info".equals(subCommand)) &&
                (sender.hasPermission("restoreit.snapshot.delete") || sender.hasPermission("restoreit.snapshot.info"))) {
                
                String input = args[2].toLowerCase();
                return snapshotManager.getSnapshots(arenaName).stream()
                    .map(Snapshot::getName)
                    .filter(name -> name.toLowerCase().startsWith(input))
                    .sorted()
                    .toList();
            }
        }
        
        return List.of();
    }
}
