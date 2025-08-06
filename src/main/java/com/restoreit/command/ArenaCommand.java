package com.restoreit.command;

import com.restoreit.core.ArenaManager;
import com.restoreit.model.Arena;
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
 * Following development plan Phase 2 requirement: "Basic arena listing and information commands"
 * Following development rules:
 * - "Parse and validate user commands" (Command Layer responsibility)
 * - "Route commands to appropriate managers" (Command Layer responsibility)
 * 
 * @author DefectiveVortex
 * @since 1.0
 */
public final class ArenaCommand implements CommandExecutor, TabCompleter {
    
    private final ArenaManager arenaManager;
    private final MessageManager messageManager;
    
    /**
     * Create a new arena command handler
     * 
     * @param plugin The plugin instance
     * @param arenaManager The arena manager
     * @param messageManager The message manager
     */
    public ArenaCommand(@NotNull JavaPlugin plugin, @NotNull ArenaManager arenaManager,
                       @NotNull MessageManager messageManager) {
        this.arenaManager = arenaManager;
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
            sender.sendMessage(Component.text("  /arena create <name>", NamedTextColor.YELLOW)
                .append(Component.text(" - Create arena from WorldEdit selection", NamedTextColor.GRAY)));
        }
        
        if (sender.hasPermission("restoreit.arena.delete")) {
            sender.sendMessage(Component.text("  /arena delete <name>", NamedTextColor.YELLOW)
                .append(Component.text(" - Delete an arena", NamedTextColor.GRAY)));
        }
        
        if (sender.hasPermission("restoreit.arena.list")) {
            sender.sendMessage(Component.text("  /arena list [pattern]", NamedTextColor.YELLOW)
                .append(Component.text(" - List all arenas", NamedTextColor.GRAY)));
        }
        
        if (sender.hasPermission("restoreit.arena.info")) {
            sender.sendMessage(Component.text("  /arena info <name>", NamedTextColor.YELLOW)
                .append(Component.text(" - Show arena information", NamedTextColor.GRAY)));
        }
        
        if (sender.hasPermission("restoreit.arena.create")) {
            sender.sendMessage(Component.text("  /arena validate <name>", NamedTextColor.YELLOW)
                .append(Component.text(" - Validate arena creation", NamedTextColor.GRAY)));
        }
        
        if (sender.hasPermission("restoreit.arena.list")) {
            sender.sendMessage(Component.text("  /arena near [radius]", NamedTextColor.YELLOW)
                .append(Component.text(" - Find nearby arenas", NamedTextColor.GRAY)));
            
            sender.sendMessage(Component.text("  /arena stats", NamedTextColor.YELLOW)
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
            messageManager.sendError(sender, "Usage: /arena create <name>");
            return true;
        }
        
        String arenaName = args[1];
        
        // Validate arena name
        if (arenaName.trim().isEmpty()) {
            messageManager.sendError(sender, "Arena name cannot be empty!");
            return true;
        }
        
        if (arenaManager.arenaExists(arenaName)) {
            messageManager.sendMessage(sender, MessageManager.ARENA_ALREADY_EXISTS, arenaName);
            return true;
        }
        
        // Create arena
        Arena arena = arenaManager.createArena(arenaName, player);
        
        if (arena != null) {
            String message = messageManager.getRawMessage(MessageManager.ARENA_CREATED, arenaName);
            messageManager.sendSuccess(sender, message);
            
        } else {
            messageManager.sendError(sender, "Failed to create arena. Check your WorldEdit selection!");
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
            messageManager.sendError(sender, "Usage: /arena delete <name>");
            return true;
        }
        
        String arenaName = args[1];
        
        if (!arenaManager.arenaExists(arenaName)) {
            messageManager.sendMessage(sender, MessageManager.ARENA_NOT_FOUND, arenaName);
            return true;
        }
        
        boolean deleted = arenaManager.deleteArena(arenaName);
        
        if (deleted) {
            messageManager.sendMessage(sender, MessageManager.ARENA_DELETED, arenaName);
            
        } else {
            messageManager.sendError(sender, "Failed to delete arena '" + arenaName + "'");
        }
        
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
            messageManager.sendInfo(sender, "No arenas found. Create one with /arena create <name>");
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
                    "/arena info " + arena.getName(),
                    "Click to view arena info"
                );
                
                Component entry = Component.text("  • ", NamedTextColor.DARK_GRAY)
                    .append(arenaInfo)
                    .append(Component.text(" (", NamedTextColor.GRAY))
                    .append(Component.text(arena.getBlockCount() + " blocks", NamedTextColor.WHITE))
                    .append(Component.text(", ", NamedTextColor.GRAY))
                    .append(Component.text(arena.getSnapshotCount() + " snapshots", NamedTextColor.WHITE))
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
            messageManager.sendError(sender, "Usage: /arena info <name>");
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
            .append(Component.text(arena.getSnapshotCount() + "", NamedTextColor.WHITE)));
        
        return true;
    }
    
    /**
     * Handle arena validate command
     * Phase 2 requirement: Enhanced validation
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
        
        if (!(sender instanceof Player)) {
            messageManager.sendMessage(sender, MessageManager.PLAYER_ONLY);
            return true;
        }
        
        if (args.length < 2) {
            messageManager.sendError(sender, "Usage: /arena validate <name>");
            return true;
        }
        
        // This is a placeholder - in a full implementation, you'd get the player's
        // WorldEdit selection and validate it
        messageManager.sendInfo(sender, "Arena validation feature coming soon!");
        messageManager.sendInfo(sender, "Use /arena create <name> to create an arena with built-in validation.");
        
        return true;
    }
    
    /**
     * Handle arena near command
     * Phase 2 requirement: Enhanced arena discovery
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
                "/arena info " + arena.getName(),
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
     * Phase 2 requirement: Arena management information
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
            .append(Component.text(stats.getTotalSnapshots() + "", NamedTextColor.WHITE)));
        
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
