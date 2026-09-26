package com.restoreit.command;

import com.restoreit.config.ConfigManager;
import com.restoreit.core.ArenaManager;
import com.restoreit.core.AutoRestoreManager;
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
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Logger;

/**
 * Main RestoreIt command handler.
 */
public final class RestoreItCommand implements CommandExecutor, TabCompleter {

    private final JavaPlugin plugin;
    private final ArenaManager arenaManager;
    private final SnapshotManager snapshotManager;
    private final RestoreManager restoreManager;
    private final MessageManager messageManager;
    private final ConfigManager configManager;
    private final AutoRestoreManager autoRestoreManager;
    private final Logger logger;

    // Command delegates
    private final ArenaCommand arenaCommand;
    private final SnapshotCommand snapshotCommand;

    public RestoreItCommand(@NotNull JavaPlugin plugin,
                            @NotNull ArenaManager arenaManager,
                            @NotNull SnapshotManager snapshotManager,
                            @NotNull RestoreManager restoreManager,
                            @NotNull MessageManager messageManager,
                            @NotNull ConfigManager configManager,
                            @NotNull AutoRestoreManager autoRestoreManager) {
        this.plugin = plugin;
        this.arenaManager = arenaManager;
        this.snapshotManager = snapshotManager;
        this.restoreManager = restoreManager;
        this.messageManager = messageManager;
        this.configManager = configManager;
        this.autoRestoreManager = autoRestoreManager;
        this.logger = plugin.getLogger();

        this.arenaCommand = new ArenaCommand(plugin, arenaManager, snapshotManager, restoreManager,
                                             autoRestoreManager, configManager, messageManager);
        this.snapshotCommand = new SnapshotCommand(plugin, snapshotManager, arenaManager, messageManager);
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {

        if (!sender.hasPermission("restoreit.use")) {
            messageManager.sendMessage(sender, MessageManager.NO_PERMISSION);
            return true;
        }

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
            case "arena" -> {
                return delegateToArenaCommand(sender, command, label, Arrays.copyOfRange(args, 1, args.length));
            }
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
            case "autorestore" -> {
                return handleAutoRestore(sender, Arrays.copyOfRange(args, 1, args.length));
            }
            default -> {
                messageManager.sendError(sender, "Unknown subcommand: " + subCommand);
                showHelp(sender);
                return true;
            }
        }
    }

    private void showHelp(@NotNull CommandSender sender) {
        Component header = Component.text("RestoreIt Commands", NamedTextColor.GOLD)
            .append(Component.text(" - Arena Snapshot & Restoration", NamedTextColor.GRAY));

        sender.sendMessage(messageManager.getPrefixedComponent().append(header));

        if (sender.hasPermission("restoreit.admin")) {
            sender.sendMessage(Component.text("  /restoreit help", NamedTextColor.YELLOW)
                .append(Component.text(" - Show this help message", NamedTextColor.GRAY)));
            sender.sendMessage(Component.text("  /restoreit version", NamedTextColor.YELLOW)
                .append(Component.text(" - Show plugin version", NamedTextColor.GRAY)));
            sender.sendMessage(Component.text("  /restoreit reload", NamedTextColor.YELLOW)
                .append(Component.text(" - Reload plugin configuration", NamedTextColor.GRAY)));
        }

        if (sender.hasPermission("restoreit.arena.use")) {
            sender.sendMessage(Component.text("Arena Management:", NamedTextColor.AQUA));
            sender.sendMessage(Component.text("  /restoreit arena create <name>", NamedTextColor.YELLOW)
                .append(Component.text(" - Create new arena", NamedTextColor.GRAY)));
            sender.sendMessage(Component.text("  /restoreit arena delete <name>", NamedTextColor.YELLOW)
                .append(Component.text(" - Delete arena", NamedTextColor.GRAY)));
            sender.sendMessage(Component.text("  /restoreit arena list", NamedTextColor.YELLOW)
                .append(Component.text(" - List all arenas", NamedTextColor.GRAY)));
        }

        if (sender.hasPermission("restoreit.snapshot.use")) {
            sender.sendMessage(Component.text("Snapshot Management:", NamedTextColor.AQUA));
            sender.sendMessage(Component.text("  /restoreit snapshot <arena> <name> [description]", NamedTextColor.YELLOW)
                .append(Component.text(" - Create snapshot", NamedTextColor.GRAY)));
            sender.sendMessage(Component.text("  /restoreit restore <arena> <name>", NamedTextColor.YELLOW)
                .append(Component.text(" - Restore snapshot", NamedTextColor.GRAY)));
            sender.sendMessage(Component.text("  /restoreit list [arena]", NamedTextColor.YELLOW)
                .append(Component.text(" - List snapshots", NamedTextColor.GRAY)));
            sender.sendMessage(Component.text("  /restoreit info <arena> <name>", NamedTextColor.YELLOW)
                .append(Component.text(" - Show snapshot info", NamedTextColor.GRAY)));
            sender.sendMessage(Component.text("  /restoreit delete <arena> <name>", NamedTextColor.YELLOW)
                .append(Component.text(" - Delete snapshot", NamedTextColor.GRAY)));
            sender.sendMessage(Component.text("  /restoreit status", NamedTextColor.YELLOW)
                .append(Component.text(" - Show active operations", NamedTextColor.GRAY)));
        }

        if (canViewAutoRestore(sender)) {
            sender.sendMessage(Component.text("Automatic Restore:", NamedTextColor.AQUA));
            sender.sendMessage(Component.text("  /restoreit autorestore list", NamedTextColor.YELLOW)
                .append(Component.text(" - Show configured schedules", NamedTextColor.GRAY)));
        }

        if (canManageAutoRestore(sender)) {
            sender.sendMessage(Component.text("  /restoreit autorestore set <arena> <snapshot> <intervalSeconds>", NamedTextColor.YELLOW)
                .append(Component.text(" - Schedule recurring restores", NamedTextColor.GRAY)));
            sender.sendMessage(Component.text("  /restoreit autorestore remove <arena>", NamedTextColor.YELLOW)
                .append(Component.text(" - Remove an arena schedule", NamedTextColor.GRAY)));
            sender.sendMessage(Component.text("  /restoreit autorestore enable|disable", NamedTextColor.YELLOW)
                .append(Component.text(" - Toggle all schedules", NamedTextColor.GRAY)));
        }
    }

    private boolean delegateToArenaCommand(@NotNull CommandSender sender, @NotNull Command command,
                                           @NotNull String label, @NotNull String[] args) {
        return arenaCommand.onCommand(sender, command, label, args);
    }

    private boolean handleSnapshotCreate(@NotNull CommandSender sender, @NotNull String[] args) {
        if (!sender.hasPermission("restoreit.snapshot.create")) {
            messageManager.sendMessage(sender, MessageManager.NO_PERMISSION);
            return true;
        }

        // Console and command blocks can snapshot too: the arena already knows its region
        if (args.length < 2) {
            messageManager.sendError(sender, "Usage: /restoreit snapshot <arena> <name> [description]");
            return true;
        }

        String arenaName = args[0];
        String snapshotName = args[1];
        String description = args.length > 2 ? String.join(" ", Arrays.copyOfRange(args, 2, args.length)) : null;

        Arena arena = arenaManager.getArena(arenaName);
        if (arena == null) {
            messageManager.sendMessage(sender, MessageManager.ARENA_NOT_FOUND, arenaName);
            return true;
        }

        messageManager.sendInfo(sender, "Creating snapshot '" + snapshotName + "' for arena '" + arena.getName() + "'...");

        CompletableFuture<Snapshot> future = snapshotManager.createSnapshot(arena, snapshotName, sender, description);
        future.whenComplete((snapshot, throwable) -> {
            if (throwable != null) {
                messageManager.sendError(sender, "Failed to create snapshot: " + throwable.getMessage());
            } else {
                messageManager.sendSuccess(sender, "Snapshot '" + snapshotName + "' created successfully!");
                messageManager.sendInfo(sender, "Size: " + snapshot.getFormattedFileSize() +
                    " (" + snapshot.getFormattedBlockCount() + " blocks)");
            }
        });

        return true;
    }

    private boolean handleSnapshotRestore(@NotNull CommandSender sender, @NotNull String[] args) {
        if (!sender.hasPermission("restoreit.snapshot.restore")) {
            messageManager.sendMessage(sender, MessageManager.NO_PERMISSION);
            return true;
        }

        if (args.length < 2) {
            messageManager.sendError(sender, "Usage: /restoreit restore <arena> <snapshot>");
            return true;
        }

        String arenaName = args[0];
        String snapshotName = args[1];

        Arena arena = arenaManager.getArena(arenaName);
        if (arena == null) {
            messageManager.sendMessage(sender, MessageManager.ARENA_NOT_FOUND, arenaName);
            return true;
        }

        Snapshot snapshot = snapshotManager.getSnapshot(arenaName, snapshotName);
        if (snapshot == null) {
            messageManager.sendError(sender, "Snapshot '" + snapshotName + "' not found in arena '" + arenaName + "'");
            return true;
        }

        if (restoreManager.isArenaBeingRestored(arena)) {
            messageManager.sendError(sender, "Arena '" + arenaName + "' is already being restored!");
            return true;
        }

        messageManager.sendInfo(sender, "Restoring arena '" + arena.getName() +
            "' to snapshot '" + snapshot.getName() + "'...");

        // RestoreManager reports success or failure to the sender itself
        restoreManager.restoreArena(arena, snapshot, sender);

        return true;
    }

    private boolean handleSnapshotList(@NotNull CommandSender sender, @NotNull String[] args) {
        if (!sender.hasPermission("restoreit.snapshot.list")) {
            messageManager.sendMessage(sender, MessageManager.NO_PERMISSION);
            return true;
        }

        String[] snapshotArgs = new String[args.length + 1];
        snapshotArgs[0] = "list";
        System.arraycopy(args, 0, snapshotArgs, 1, args.length);

        return snapshotCommand.onCommand(sender, null, "snapshot", snapshotArgs);
    }

    private boolean handleSnapshotInfo(@NotNull CommandSender sender, @NotNull String[] args) {
        if (!sender.hasPermission("restoreit.snapshot.info")) {
            messageManager.sendMessage(sender, MessageManager.NO_PERMISSION);
            return true;
        }

        String[] snapshotArgs = new String[args.length + 1];
        snapshotArgs[0] = "info";
        System.arraycopy(args, 0, snapshotArgs, 1, args.length);

        return snapshotCommand.onCommand(sender, null, "snapshot", snapshotArgs);
    }

    private boolean handleSnapshotStatus(@NotNull CommandSender sender) {
        if (!sender.hasPermission("restoreit.snapshot.list")) {
            messageManager.sendMessage(sender, MessageManager.NO_PERMISSION);
            return true;
        }

        snapshotCommand.onCommand(sender, null, "snapshot", new String[]{"status"});

        Map<java.util.UUID, RestoreManager.RestoreOperation> restores = restoreManager.getActiveRestorations();
        if (restores.isEmpty()) {
            messageManager.sendInfo(sender, "No restores running");
        } else {
            sender.sendMessage(Component.text("Restores running (" + restores.size() + "):", NamedTextColor.GOLD));
            for (RestoreManager.RestoreOperation operation : restores.values()) {
                sender.sendMessage(Component.text("  • ", NamedTextColor.DARK_GRAY)
                    .append(Component.text(operation.getArena().getName() + " -> " + operation.getSnapshot().getName(), NamedTextColor.YELLOW))
                    .append(Component.text(" - " + operation.getStatus() + String.format(" (%.1fs)", operation.getDurationSeconds()), NamedTextColor.GRAY)));
            }
        }
        return true;
    }

    private boolean handleSnapshotDelete(@NotNull CommandSender sender, @NotNull String[] args) {
        if (!sender.hasPermission("restoreit.snapshot.delete")) {
            messageManager.sendMessage(sender, MessageManager.NO_PERMISSION);
            return true;
        }

        String[] snapshotArgs = new String[args.length + 1];
        snapshotArgs[0] = "delete";
        System.arraycopy(args, 0, snapshotArgs, 1, args.length);

        snapshotCommand.onCommand(sender, null, "snapshot", snapshotArgs);

        // A schedule pointing at a deleted snapshot would just sit there as [inactive]
        if (args.length >= 2 && !snapshotManager.hasSnapshot(args[0], args[1])) {
            ConfigManager.AutoRestoreEntry entry = configManager.getAutoRestoreEntries().get(args[0].toLowerCase());
            if (entry != null && entry.getSnapshotName().equalsIgnoreCase(args[1])) {
                configManager.removeAutoRestoreEntry(args[0]);
                autoRestoreManager.reloadSchedules();
                messageManager.sendWarning(sender, "Removed the auto-restore schedule of arena '" + args[0] + "', which used that snapshot.");
            }
        }
        return true;
    }

    private boolean handleAutoRestore(@NotNull CommandSender sender, @NotNull String[] args) {
        if (args.length == 0 || "help".equalsIgnoreCase(args[0])) {
            showAutoRestoreHelp(sender);
            return true;
        }

        String action = args[0].toLowerCase();
        switch (action) {
            case "list" -> {
                if (!canViewAutoRestore(sender)) {
                    messageManager.sendMessage(sender, MessageManager.NO_PERMISSION);
                    return true;
                }

                Map<String, ConfigManager.AutoRestoreEntry> entries = configManager.getAutoRestoreEntries();
                String enabledState = configManager.isAutoRestoreEnabled() ? "enabled" : "disabled";
                messageManager.sendInfo(sender, "Auto-restore is currently " + enabledState +
                    ". Active schedules: " + autoRestoreManager.getScheduledCount());

                if (entries.isEmpty()) {
                    messageManager.sendWarning(sender, "No auto-restore schedules configured.");
                    return true;
                }

                sender.sendMessage(Component.text("Configured Schedules:", NamedTextColor.AQUA));
                entries.values().stream()
                    .sorted((left, right) -> left.getArenaName().compareToIgnoreCase(right.getArenaName()))
                    .forEach(entry -> {
                        boolean active = autoRestoreManager.isArenaScheduled(entry.getArenaName());
                        Component line = Component.text("  " + entry.getArenaName(), NamedTextColor.YELLOW)
                            .append(Component.text(" -> " + entry.getSnapshotName() +
                                " every " + entry.getIntervalSeconds() + "s", NamedTextColor.GRAY))
                            .append(Component.text(active ? " [active]" : " [inactive]",
                                active ? NamedTextColor.GREEN : NamedTextColor.RED));
                        sender.sendMessage(line);
                    });
                return true;
            }
            case "set" -> {
                if (!canManageAutoRestore(sender)) {
                    messageManager.sendMessage(sender, MessageManager.NO_PERMISSION);
                    return true;
                }

                if (args.length < 4) {
                    messageManager.sendError(sender, "Usage: /restoreit autorestore set <arena> <snapshot> <intervalSeconds>");
                    return true;
                }

                String arenaName = args[1];
                String snapshotName = args[2];
                int intervalSeconds;
                try {
                    intervalSeconds = Integer.parseInt(args[3]);
                } catch (NumberFormatException ex) {
                    messageManager.sendError(sender, "Interval must be a whole number of seconds.");
                    return true;
                }

                if (intervalSeconds < 30 || intervalSeconds > 86400) {
                    messageManager.sendError(sender, "Interval must be between 30 and 86400 seconds.");
                    return true;
                }

                Arena arena = arenaManager.getArena(arenaName);
                if (arena == null) {
                    messageManager.sendMessage(sender, MessageManager.ARENA_NOT_FOUND, arenaName);
                    return true;
                }

                Snapshot snapshot = snapshotManager.getSnapshot(arenaName, snapshotName);
                if (snapshot == null) {
                    messageManager.sendError(sender, "Snapshot '" + snapshotName + "' not found in arena '" + arenaName + "'");
                    return true;
                }

                configManager.setAutoRestoreEntry(arena.getName(), snapshot.getName(), intervalSeconds);
                autoRestoreManager.reloadSchedules();

                messageManager.sendSuccess(sender, "Auto-restore configured for arena '" + arena.getName() +
                    "' every " + intervalSeconds + " seconds using snapshot '" + snapshot.getName() + "'.");
                return true;
            }
            case "remove", "delete" -> {
                if (!canManageAutoRestore(sender)) {
                    messageManager.sendMessage(sender, MessageManager.NO_PERMISSION);
                    return true;
                }

                if (args.length < 2) {
                    messageManager.sendError(sender, "Usage: /restoreit autorestore remove <arena>");
                    return true;
                }

                if (!configManager.removeAutoRestoreEntry(args[1])) {
                    messageManager.sendError(sender, "No auto-restore schedule exists for arena '" + args[1] + "'.");
                    return true;
                }

                autoRestoreManager.reloadSchedules();
                messageManager.sendSuccess(sender, "Removed auto-restore schedule for arena '" + args[1] + "'.");
                return true;
            }
            case "enable" -> {
                if (!canManageAutoRestore(sender)) {
                    messageManager.sendMessage(sender, MessageManager.NO_PERMISSION);
                    return true;
                }

                configManager.setAutoRestoreEnabled(true);
                autoRestoreManager.reloadSchedules();
                messageManager.sendSuccess(sender, "Auto-restore schedules enabled.");
                return true;
            }
            case "disable" -> {
                if (!canManageAutoRestore(sender)) {
                    messageManager.sendMessage(sender, MessageManager.NO_PERMISSION);
                    return true;
                }

                configManager.setAutoRestoreEnabled(false);
                autoRestoreManager.reloadSchedules();
                messageManager.sendSuccess(sender, "Auto-restore schedules disabled.");
                return true;
            }
            default -> {
                messageManager.sendError(sender, "Unknown autorestore action: " + action);
                showAutoRestoreHelp(sender);
                return true;
            }
        }
    }

    private void showAutoRestoreHelp(@NotNull CommandSender sender) {
        sender.sendMessage(Component.text("Automatic Restore Commands", NamedTextColor.GOLD));

        if (canViewAutoRestore(sender)) {
            sender.sendMessage(Component.text("  /restoreit autorestore list", NamedTextColor.YELLOW)
                .append(Component.text(" - Show configured schedules", NamedTextColor.GRAY)));
        }

        if (canManageAutoRestore(sender)) {
            sender.sendMessage(Component.text("  /restoreit autorestore set <arena> <snapshot> <intervalSeconds>", NamedTextColor.YELLOW)
                .append(Component.text(" - Create or update a schedule", NamedTextColor.GRAY)));
            sender.sendMessage(Component.text("  /restoreit autorestore remove <arena>", NamedTextColor.YELLOW)
                .append(Component.text(" - Remove a schedule", NamedTextColor.GRAY)));
            sender.sendMessage(Component.text("  /restoreit autorestore enable", NamedTextColor.YELLOW)
                .append(Component.text(" - Enable all schedules", NamedTextColor.GRAY)));
            sender.sendMessage(Component.text("  /restoreit autorestore disable", NamedTextColor.YELLOW)
                .append(Component.text(" - Disable all schedules", NamedTextColor.GRAY)));
        }
    }

    private void showVersion(@NotNull CommandSender sender) {
        String version = plugin.getPluginMeta().getVersion();

        Component versionMessage = Component.text("RestoreIt ", NamedTextColor.GREEN)
            .append(Component.text("v" + version, NamedTextColor.YELLOW))
            .append(Component.text(" by ", NamedTextColor.GRAY))
            .append(Component.text(String.join(", ", plugin.getPluginMeta().getAuthors()), NamedTextColor.AQUA));

        sender.sendMessage(messageManager.getPrefixedComponent().append(versionMessage));
        sender.sendMessage(messageManager.getPrefixedComponent().append(
            Component.text("Efficient arena snapshot and restoration plugin", NamedTextColor.GRAY)
        ));
    }

    private boolean handleReload(@NotNull CommandSender sender) {
        if (!sender.hasPermission("restoreit.reload")) {
            messageManager.sendMessage(sender, MessageManager.NO_PERMISSION);
            return true;
        }

        try {
            messageManager.sendInfo(sender, "Reloading RestoreIt configuration...");

            configManager.reloadConfig();
            messageManager.reload();
            autoRestoreManager.reloadSchedules();

            messageManager.sendSuccess(sender, "RestoreIt reloaded successfully!");
        } catch (Exception e) {
            messageManager.sendError(sender, "Failed to reload: " + e.getMessage());
            logger.severe("Failed to reload configuration: " + e.getMessage());
        }

        return true;
    }

    private boolean handleDebug(@NotNull CommandSender sender) {
        if (!sender.hasPermission("restoreit.debug")) {
            messageManager.sendMessage(sender, MessageManager.NO_PERMISSION);
            return true;
        }

        sender.sendMessage(Component.text("=== RestoreIt Debug Information ===", NamedTextColor.GOLD));
        sender.sendMessage(Component.text("Plugin Version: ", NamedTextColor.YELLOW)
            .append(Component.text(plugin.getPluginMeta().getVersion(), NamedTextColor.WHITE)));
        sender.sendMessage(Component.text("Server Version: ", NamedTextColor.YELLOW)
            .append(Component.text(plugin.getServer().getVersion(), NamedTextColor.WHITE)));
        sender.sendMessage(Component.text("Plugin Status: ", NamedTextColor.YELLOW)
            .append(Component.text(plugin.isEnabled() ? "ENABLED" : "DISABLED",
                plugin.isEnabled() ? NamedTextColor.GREEN : NamedTextColor.RED)));
        sender.sendMessage(Component.text("Auto-Restore Enabled: ", NamedTextColor.YELLOW)
            .append(Component.text(configManager.isAutoRestoreEnabled() ? "YES" : "NO",
                configManager.isAutoRestoreEnabled() ? NamedTextColor.GREEN : NamedTextColor.RED)));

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
            List<String> subCommands = new ArrayList<>(Arrays.asList("help", "version", "list", "info", "status", "restore"));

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

            if (canViewAutoRestore(sender) || canManageAutoRestore(sender)) {
                subCommands.add("autorestore");
            }

            String input = args[0].toLowerCase();
            return subCommands.stream()
                .filter(sub -> sub.startsWith(input))
                .sorted()
                .toList();
        }

        String subCommand = args[0].toLowerCase();

        switch (subCommand) {
            case "arena" -> {
                if (sender.hasPermission("restoreit.arena.use")) {
                    return arenaCommand.onTabComplete(sender, command, alias, Arrays.copyOfRange(args, 1, args.length));
                }
            }
            case "snapshot", "delete", "remove", "info" -> {
                if (args.length == 2) {
                    String input = args[1].toLowerCase();
                    return arenaManager.getArenaNames(null).stream()
                        .filter(name -> name.toLowerCase().startsWith(input))
                        .sorted()
                        .toList();
                }
                if (args.length == 3 && ("delete".equals(subCommand) || "remove".equals(subCommand) || "info".equals(subCommand))) {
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
                    String input = args[1].toLowerCase();
                    return arenaManager.getArenaNames(null).stream()
                        .filter(name -> name.toLowerCase().startsWith(input))
                        .sorted()
                        .toList();
                }
            }
            case "restore" -> {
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
            case "autorestore" -> {
                return handleAutoRestoreTabCompletion(sender, args);
            }
        }

        return List.of();
    }

    @NotNull
    private List<String> handleAutoRestoreTabCompletion(@NotNull CommandSender sender, @NotNull String[] args) {
        if (args.length == 2) {
            List<String> actions = new ArrayList<>();
            if (canViewAutoRestore(sender)) {
                actions.add("list");
            }
            if (canManageAutoRestore(sender)) {
                actions.add("set");
                actions.add("remove");
                actions.add("delete");
                actions.add("enable");
                actions.add("disable");
            }
            actions.add("help");

            String input = args[1].toLowerCase();
            return actions.stream()
                .filter(action -> action.startsWith(input))
                .sorted()
                .toList();
        }

        if (args.length == 3 && ("set".equalsIgnoreCase(args[1]) || "remove".equalsIgnoreCase(args[1]) || "delete".equalsIgnoreCase(args[1]))) {
            String input = args[2].toLowerCase();
            return arenaManager.getArenaNames(null).stream()
                .filter(name -> name.toLowerCase().startsWith(input))
                .sorted()
                .toList();
        }

        if (args.length == 4 && "set".equalsIgnoreCase(args[1])) {
            String arenaName = args[2];
            String input = args[3].toLowerCase();
            return snapshotManager.getSnapshots(arenaName).stream()
                .map(Snapshot::getName)
                .filter(name -> name.toLowerCase().startsWith(input))
                .sorted()
                .toList();
        }

        if (args.length == 5 && "set".equalsIgnoreCase(args[1])) {
            String input = args[4].toLowerCase();
            return List.of("60", "300", "600", "1800").stream()
                .filter(value -> value.startsWith(input))
                .toList();
        }

        return List.of();
    }

    private boolean canViewAutoRestore(@NotNull CommandSender sender) {
        return sender.hasPermission("restoreit.autorestore.view") || canManageAutoRestore(sender);
    }

    private boolean canManageAutoRestore(@NotNull CommandSender sender) {
        return sender.hasPermission("restoreit.autorestore.manage");
    }
}
