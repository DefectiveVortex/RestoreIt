package com.restoreit.command;

import com.restoreit.config.ConfigManager;
import com.restoreit.core.ArenaManager;
import com.restoreit.core.AutoRestoreManager;
import com.restoreit.core.RestoreManager;
import com.restoreit.core.SnapshotManager;
import com.restoreit.model.Arena;
import com.restoreit.model.ArenaRegion;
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
import java.util.Map;

/**
 * Arena command handler for managing arenas
 * 
 * @author DefectiveVortex
 * @since 1.0
 */
public final class ArenaCommand implements CommandExecutor, TabCompleter {
    
    private final ArenaManager arenaManager;
    private final SnapshotManager snapshotManager;
    private final RestoreManager restoreManager;
    private final AutoRestoreManager autoRestoreManager;
    private final ConfigManager configManager;
    private final MessageManager messageManager;
    
    /**
     * Create a new arena command handler
     * 
     * @param plugin The plugin instance
     * @param arenaManager The arena manager
     * @param snapshotManager Used for snapshot counts and to delete an arena's snapshots with it
     * @param restoreManager Used to refuse deleting an arena mid-restore
     * @param autoRestoreManager Reloaded when a deleted arena had a schedule
     * @param configManager Holds the auto-restore schedules
     * @param messageManager The message manager
     */
    public ArenaCommand(@NotNull JavaPlugin plugin, @NotNull ArenaManager arenaManager,
                       @NotNull SnapshotManager snapshotManager, @NotNull RestoreManager restoreManager,
                       @NotNull AutoRestoreManager autoRestoreManager, @NotNull ConfigManager configManager,
                       @NotNull MessageManager messageManager) {
        this.arenaManager = arenaManager;
        this.snapshotManager = snapshotManager;
        this.restoreManager = restoreManager;
        this.autoRestoreManager = autoRestoreManager;
        this.configManager = configManager;
        this.messageManager = messageManager;
    }
    
    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                           @NotNull String label, @NotNull String[] args) {
        
        // Check basic permission
        if (!sender.hasPermission("restoreit.arena.use")) {
            messageManager.sendMessage(sender, MessageManager.NO_PERMISSION);
            return true;
        }
        
        // Handle empty command - show help
        if (args.length == 0) {
            showArenaHelp(sender);
            return true;
        }
        
        String subCommand = args[0].toLowerCase();
        
        switch (subCommand) {
            case "help" -> {
                showArenaHelp(sender);
                return true;
            }
            case "create" -> {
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
            case "validate" -> {
                return handleValidate(sender, args);
            }
            case "near" -> {
                return handleNear(sender, args);
            }
            case "stats" -> {
                return handleStats(sender, args);
            }
            default -> {
                messageManager.sendError(sender, "Unknown arena subcommand: " + subCommand);
                showArenaHelp(sender);
                return true;
            }
        }
    }
    
    /**
     * Show arena command help
     * 
     * @param sender The command sender
     */
    private void showArenaHelp(@NotNull CommandSender sender) {
        Component header = Component.text("Arena Commands", NamedTextColor.GOLD);
        sender.sendMessage(messageManager.getPrefixedComponent().append(header));
        
        if (sender.hasPermission("restoreit.arena.create")) {
            sender.sendMessage(Component.text("  /restoreit arena create <name>", NamedTextColor.YELLOW)
                .append(Component.text(" - Create arena from WorldEdit selection", NamedTextColor.GRAY)));
        }
        
        if (sender.hasPermission("restoreit.arena.delete")) {
            sender.sendMessage(Component.text("  /restoreit arena delete <name>", NamedTextColor.YELLOW)
                .append(Component.text(" - Delete an arena", NamedTextColor.GRAY)));
        }
        
        if (sender.hasPermission("restoreit.arena.list")) {
            sender.sendMessage(Component.text("  /restoreit arena list [filter]", NamedTextColor.YELLOW)
                .append(Component.text(" - List all arenas", NamedTextColor.GRAY)));
        }
        
        if (sender.hasPermission("restoreit.arena.info")) {
            sender.sendMessage(Component.text("  /restoreit arena info <name>", NamedTextColor.YELLOW)
                .append(Component.text(" - Show arena information", NamedTextColor.GRAY)));
        }
        
        if (sender.hasPermission("restoreit.arena.create")) {
            sender.sendMessage(Component.text("  /restoreit arena validate <name>", NamedTextColor.YELLOW)
                .append(Component.text(" - Check your selection before creating", NamedTextColor.GRAY)));
        }
        
        if (sender.hasPermission("restoreit.arena.list")) {
            sender.sendMessage(Component.text("  /restoreit arena near [radius]", NamedTextColor.YELLOW)
                .append(Component.text(" - Find nearby arenas", NamedTextColor.GRAY)));
            
            sender.sendMessage(Component.text("  /restoreit arena stats", NamedTextColor.YELLOW)
                .append(Component.text(" - Show arena statistics", NamedTextColor.GRAY)));
        }
    }
    
    /**
     * Handle arena create command
     * 
     * @param sender The command sender
     * @param args Command arguments
     * @return true if command was handled
     */
    private boolean handleCreate(@NotNull CommandSender sender, @NotNull String[] args) {
        if (!sender.hasPermission("restoreit.arena.create")) {
            messageManager.sendMessage(sender, MessageManager.NO_PERMISSION);
            return true;
        }
        
        if (!(sender instanceof Player player)) {
            messageManager.sendMessage(sender, MessageManager.PLAYER_ONLY);
            return true;
        }
        
        if (args.length < 2) {
            messageManager.sendError(sender, "Usage: /restoreit arena create <name>");
            return true;
        }
        
        String arenaName = args[1];
        
        if (arenaManager.arenaExists(arenaName)) {
            messageManager.sendMessage(sender, MessageManager.ARENA_ALREADY_EXISTS, arenaName);
            return true;
        }
        
        Arena arena;
        try {
            arena = arenaManager.createArena(arenaName, player);
        } catch (IllegalArgumentException | IllegalStateException e) {
            messageManager.sendError(sender, "Could not create arena: " + e.getMessage());
            return true;
        }
        
        messageManager.sendSuccess(sender, messageManager.getRawMessage(MessageManager.ARENA_CREATED, arena.getName()));
        messageManager.sendInfo(sender, arena.getRegion().getSizeString() + " (" +
            String.format("%,d", arena.getBlockCount()) + " blocks). Next: /restoreit snapshot " + arena.getName() + " <name>");
        
        List<String> overlapping = arenaManager.findOverlappingArenas(arena.getRegion(), arena.getName());
        if (!overlapping.isEmpty()) {
            messageManager.sendWarning(sender, "Overlaps " + String.join(", ", overlapping) +
                ": restoring one will also overwrite the shared blocks of the other.");
        }
        
        return true;
    }
    
    /**
     * Handle arena delete command
     * 
     * @param sender The command sender
     * @param args Command arguments
     * @return true if command was handled
     */
    private boolean handleDelete(@NotNull CommandSender sender, @NotNull String[] args) {
        if (!sender.hasPermission("restoreit.arena.delete")) {
            messageManager.sendMessage(sender, MessageManager.NO_PERMISSION);
            return true;
        }
        
        if (args.length < 2) {
            messageManager.sendError(sender, "Usage: /restoreit arena delete <name>");
            return true;
        }
        
        Arena arena = arenaManager.getArena(args[1]);
        if (arena == null) {
            messageManager.sendMessage(sender, MessageManager.ARENA_NOT_FOUND, args[1]);
            return true;
        }
        
        if (restoreManager.isArenaBeingRestored(arena)) {
            messageManager.sendError(sender, "Arena '" + arena.getName() + "' is being restored right now; try again in a moment.");
            return true;
        }
        
        if (!arenaManager.deleteArena(arena.getName())) {
            messageManager.sendError(sender, "Failed to delete arena '" + arena.getName() + "'");
            return true;
        }
        
        // Snapshots and schedules belong to the arena. Leaving them behind meant a new arena with
        // the same name inherited them, and restoring pasted the old build into the new area.
        snapshotManager.deleteSnapshotsForArena(arena.getName());
        if (configManager.removeAutoRestoreEntry(arena.getName())) {
            autoRestoreManager.reloadSchedules();
        }
        
        messageManager.sendMessage(sender, MessageManager.ARENA_DELETED, arena.getName());
        return true;
    }
    
    /**
     * Handle arena list command
     * 
     * @param sender The command sender
     * @param args Command arguments
     * @return true if command was handled
     */
    private boolean handleList(@NotNull CommandSender sender, @NotNull String[] args) {
        if (!sender.hasPermission("restoreit.arena.list")) {
            messageManager.sendMessage(sender, MessageManager.NO_PERMISSION);
            return true;
        }
        
        Collection<Arena> arenas = arenaManager.getAllArenas();
        
        if (arenas.isEmpty()) {
            messageManager.sendInfo(sender, "No arenas yet. Select an area with WorldEdit, then /restoreit arena create <name>");
            return true;
        }
        
        // Apply pattern filter if provided
        String pattern = args.length > 1 ? args[1] : null;
        List<String> arenaNames = arenaManager.getArenaNames(pattern);
        
        if (arenaNames.isEmpty()) {
            messageManager.sendError(sender, "No arenas match pattern: " + pattern);
            return true;
        }
        
        // Show header
        messageManager.sendMessage(sender, MessageManager.ARENA_LIST_HEADER, arenaNames.size());
        
        // List arenas
        for (String arenaName : arenaNames) {
            Arena arena = arenaManager.getArena(arenaName);
            if (arena != null) {
                Component arenaInfo = messageManager.createClickableComponent(
                    arena.getName(),
                    "/restoreit arena info " + arena.getName(),
                    "Click to view arena info"
                );
                
                Component entry = Component.text("  • ", NamedTextColor.DARK_GRAY)
                    .append(arenaInfo)
                    .append(Component.text(" (", NamedTextColor.GRAY))
                    .append(Component.text(arena.getBlockCount() + " blocks", NamedTextColor.WHITE))
                    .append(Component.text(", ", NamedTextColor.GRAY))
                    .append(Component.text(snapshotManager.getSnapshotCount(arena.getName()) + " snapshots", NamedTextColor.WHITE))
                    .append(Component.text(")", NamedTextColor.GRAY));
                
                sender.sendMessage(entry);
            }
        }
        
        return true;
    }
    
    /**
     * Handle arena info command
     * 
     * @param sender The command sender
     * @param args Command arguments
     * @return true if command was handled
     */
    private boolean handleInfo(@NotNull CommandSender sender, @NotNull String[] args) {
        if (!sender.hasPermission("restoreit.arena.info")) {
            messageManager.sendMessage(sender, MessageManager.NO_PERMISSION);
            return true;
        }
        
        if (args.length < 2) {
            messageManager.sendError(sender, "Usage: /restoreit arena info <name>");
            return true;
        }
        
        String arenaName = args[1];
        Arena arena = arenaManager.getArena(arenaName);
        
        if (arena == null) {
            messageManager.sendMessage(sender, MessageManager.ARENA_NOT_FOUND, arenaName);
            return true;
        }
        
        // Show arena information
        Component header = Component.text("Arena Information: ", NamedTextColor.GOLD)
            .append(Component.text(arena.getName(), NamedTextColor.YELLOW));
        sender.sendMessage(messageManager.getPrefixedComponent().append(header));
        
        sender.sendMessage(Component.text("  World: ", NamedTextColor.GRAY)
            .append(Component.text(arena.getWorldName(), NamedTextColor.WHITE)));
        
        sender.sendMessage(Component.text("  Size: ", NamedTextColor.GRAY)
            .append(Component.text(arena.getRegion().getSizeString(), NamedTextColor.WHITE))
            .append(Component.text(" (", NamedTextColor.GRAY))
            .append(Component.text(arena.getBlockCount() + " blocks", NamedTextColor.WHITE))
            .append(Component.text(")", NamedTextColor.GRAY)));
        
        sender.sendMessage(Component.text("  Center: ", NamedTextColor.GRAY)
            .append(Component.text(arena.getRegion().getCenterString(), NamedTextColor.WHITE)));
        
        sender.sendMessage(Component.text("  Created: ", NamedTextColor.GRAY)
            .append(Component.text(messageManager.formatTimestamp(arena.getCreatedAt()), NamedTextColor.WHITE))
            .append(Component.text(" by ", NamedTextColor.GRAY))
            .append(Component.text(arena.getCreatedBy(), NamedTextColor.WHITE)));
        
        sender.sendMessage(Component.text("  Snapshots: ", NamedTextColor.GRAY)
            .append(Component.text(snapshotManager.getSnapshotCount(arena.getName()) + "", NamedTextColor.WHITE)));
        
        return true;
    }
    
    /**
     * Handle arena validate command
     * 
     * @param sender The command sender
     * @param args Command arguments
     * @return true if command was handled
     */
    private boolean handleValidate(@NotNull CommandSender sender, @NotNull String[] args) {
        if (!sender.hasPermission("restoreit.arena.create")) {
            messageManager.sendMessage(sender, MessageManager.NO_PERMISSION);
            return true;
        }
        
        if (!(sender instanceof Player player)) {
            messageManager.sendMessage(sender, MessageManager.PLAYER_ONLY);
            return true;
        }
        
        if (args.length < 2) {
            messageManager.sendError(sender, "Usage: /restoreit arena validate <name>");
            return true;
        }
        
        ArenaRegion region = arenaManager.getSelectionRegion(player);
        if (region == null) {
            messageManager.sendError(sender, "No WorldEdit selection. Use //wand, or //pos1 and //pos2.");
            return true;
        }
        
        messageManager.sendInfo(sender, "Selection: " + region.getSizeString() + " (" +
            String.format("%,d", region.getVolume()) + " blocks) in " + region.getWorldName());
        
        ArenaManager.ValidationResult result = arenaManager.validateArenaCreation(args[1], region);
        if (result.isSuccess()) {
            messageManager.sendSuccess(sender, "OK: /restoreit arena create " + args[1] + " will work.");
        } else {
            messageManager.sendError(sender, result.getErrorMessage());
        }
        
        List<String> overlapping = arenaManager.findOverlappingArenas(region, null);
        if (!overlapping.isEmpty()) {
            messageManager.sendWarning(sender, "It would overlap " + String.join(", ", overlapping) + ".");
        }
        return true;
    }
    
    /**
     * Handle arena near command
     * 
     * @param sender The command sender
     * @param args Command arguments
     * @return true if command was handled
     */
    private boolean handleNear(@NotNull CommandSender sender, @NotNull String[] args) {
        if (!sender.hasPermission("restoreit.arena.list")) {
            messageManager.sendMessage(sender, MessageManager.NO_PERMISSION);
            return true;
        }
        
        if (!(sender instanceof Player player)) {
            messageManager.sendMessage(sender, MessageManager.PLAYER_ONLY);
            return true;
        }
        
        int radius = 100; // Default radius
        if (args.length > 1) {
            try {
                radius = Integer.parseInt(args[1]);
                if (radius < 1 || radius > 1000) {
                    messageManager.sendError(sender, "Radius must be between 1 and 1000 blocks");
                    return true;
                }
            } catch (NumberFormatException e) {
                messageManager.sendError(sender, "Invalid radius: " + args[1]);
                return true;
            }
        }
        
        // Find nearby arenas
        List<Arena> nearbyArenas = arenaManager.getArenasNear(
            player.getWorld().getName(),
            player.getLocation().getBlockX(),
            player.getLocation().getBlockY(),
            player.getLocation().getBlockZ(),
            radius
        );
        
        if (nearbyArenas.isEmpty()) {
            messageManager.sendInfo(sender, "No arenas found within " + radius + " blocks");
            return true;
        }
        
        // Show header
        Component header = Component.text("Nearby Arenas ", NamedTextColor.GOLD)
            .append(Component.text("(within " + radius + " blocks)", NamedTextColor.GRAY));
        sender.sendMessage(messageManager.getPrefixedComponent().append(header));
        
        // List nearby arenas with distances
        for (Arena arena : nearbyArenas) {
            double distance = arena.getRegion().getDistanceFrom(
                player.getLocation().getBlockX(),
                player.getLocation().getBlockY(),
                player.getLocation().getBlockZ()
            );
            
            Component arenaInfo = messageManager.createClickableComponent(
                arena.getName(),
                "/restoreit arena info " + arena.getName(),
                "Click to view arena info"
            );
            
            Component entry = Component.text("  • ", NamedTextColor.DARK_GRAY)
                .append(arenaInfo)
                .append(Component.text(" - ", NamedTextColor.GRAY))
                .append(Component.text(String.format("%.1f blocks away", distance), NamedTextColor.WHITE));
            
            sender.sendMessage(entry);
        }
        
        return true;
    }
    
    /**
     * Handle arena stats command
     * 
     * @param sender The command sender
     * @param args Command arguments
     * @return true if command was handled
     */
    private boolean handleStats(@NotNull CommandSender sender, @NotNull String[] args) {
        if (!sender.hasPermission("restoreit.arena.list")) {
            messageManager.sendMessage(sender, MessageManager.NO_PERMISSION);
            return true;
        }
        
        ArenaManager.ArenaStatistics stats = arenaManager.getStatistics();
        
        // Show statistics
        Component header = Component.text("Arena Statistics", NamedTextColor.GOLD);
        sender.sendMessage(messageManager.getPrefixedComponent().append(header));
        
        sender.sendMessage(Component.text("  Total Arenas: ", NamedTextColor.GRAY)
            .append(Component.text(stats.getTotalArenas() + "", NamedTextColor.WHITE)));
        
        sender.sendMessage(Component.text("  Total Blocks: ", NamedTextColor.GRAY)
            .append(Component.text(String.format("%,d", stats.getTotalBlocks()), NamedTextColor.WHITE)));
        
        sender.sendMessage(Component.text("  Total Snapshots: ", NamedTextColor.GRAY)
            .append(Component.text(snapshotManager.getTotalSnapshotCount() + "", NamedTextColor.WHITE)));
        
        if (!stats.getArenasByWorld().isEmpty()) {
            sender.sendMessage(Component.text("  Arenas by World:", NamedTextColor.GRAY));
            for (Map.Entry<String, Integer> entry : stats.getArenasByWorld().entrySet()) {
                sender.sendMessage(Component.text("    " + entry.getKey() + ": ", NamedTextColor.DARK_GRAY)
                    .append(Component.text(entry.getValue() + " arenas", NamedTextColor.WHITE)));
            }
        }
        
        return true;
    }
    
    @Override
    @Nullable
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                    @NotNull String alias, @NotNull String[] args) {
        
        if (!sender.hasPermission("restoreit.arena.use")) {
            return List.of();
        }
        
        if (args.length == 1) {
            List<String> subCommands = Arrays.asList("help", "list", "info", "validate", "near", "stats");
            
            if (sender.hasPermission("restoreit.arena.create")) {
                subCommands = new java.util.ArrayList<>(subCommands);
                subCommands.add("create");
            }
            
            if (sender.hasPermission("restoreit.arena.delete")) {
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
            
            // Tab complete arena names for delete and info commands
            if (("delete".equals(subCommand) || "info".equals(subCommand)) &&
                (sender.hasPermission("restoreit.arena.delete") || sender.hasPermission("restoreit.arena.info"))) {
                
                String input = args[1].toLowerCase();
                return arenaManager.getArenaNames(null).stream()
                    .filter(name -> name.toLowerCase().startsWith(input))
                    .sorted()
                    .toList();
            }
        }
        
        return List.of();
    }
}
