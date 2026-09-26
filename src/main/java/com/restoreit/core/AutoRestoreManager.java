package com.restoreit.core;

import com.restoreit.config.ConfigManager;
import com.restoreit.model.Arena;
import com.restoreit.model.Snapshot;
import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.jetbrains.annotations.NotNull;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;

/**
 * Scheduler for recurring arena restores driven by configuration.
 */
public final class AutoRestoreManager {

    private final JavaPlugin plugin;
    private final ConfigManager configManager;
    private final ArenaManager arenaManager;
    private final SnapshotManager snapshotManager;
    private final RestoreManager restoreManager;
    private final Logger logger;
    private final Map<String, BukkitTask> scheduledTasks;

    public AutoRestoreManager(@NotNull JavaPlugin plugin,
                              @NotNull ConfigManager configManager,
                              @NotNull ArenaManager arenaManager,
                              @NotNull SnapshotManager snapshotManager,
                              @NotNull RestoreManager restoreManager) {
        this.plugin = plugin;
        this.configManager = configManager;
        this.arenaManager = arenaManager;
        this.snapshotManager = snapshotManager;
        this.restoreManager = restoreManager;
        this.logger = plugin.getLogger();
        this.scheduledTasks = new ConcurrentHashMap<>();
    }

    /**
     * Reload all configured schedules from disk-backed configuration.
     */
    public void reloadSchedules() {
        cancelAllSchedules();

        if (!configManager.isAutoRestoreEnabled()) {
            logger.fine("Auto-restore schedules are disabled");
            return;
        }

        Map<String, ConfigManager.AutoRestoreEntry> entries = configManager.getAutoRestoreEntries();
        if (entries.isEmpty()) {
            logger.fine("No auto-restore schedules configured");
            return;
        }

        for (ConfigManager.AutoRestoreEntry entry : entries.values()) {
            scheduleEntry(entry);
        }

        logger.info("Loaded " + scheduledTasks.size() + " auto-restore schedule(s)");
    }

    public void shutdown() {
        cancelAllSchedules();
    }

    public boolean isArenaScheduled(@NotNull String arenaName) {
        return scheduledTasks.containsKey(arenaName.toLowerCase());
    }

    public int getScheduledCount() {
        return scheduledTasks.size();
    }

    private void scheduleEntry(@NotNull ConfigManager.AutoRestoreEntry entry) {
        Arena arena = arenaManager.getArena(entry.getArenaName());
        Snapshot snapshot = snapshotManager.getSnapshot(entry.getArenaName(), entry.getSnapshotName());

        if (arena == null) {
            logger.warning("Skipping auto-restore for unknown arena '" + entry.getArenaName() + "'");
            return;
        }

        if (snapshot == null) {
            logger.warning("Skipping auto-restore for arena '" + entry.getArenaName() + "' because snapshot '" +
                entry.getSnapshotName() + "' does not exist");
            return;
        }

        long intervalTicks = entry.getIntervalSeconds() * 20L;
        BukkitTask task = Bukkit.getScheduler().runTaskTimer(plugin, () -> triggerRestore(entry), intervalTicks, intervalTicks);
        scheduledTasks.put(entry.getArenaName().toLowerCase(), task);

        logger.fine("Scheduled auto-restore for arena '" + entry.getArenaName() + "' every " +
            entry.getIntervalSeconds() + " seconds using snapshot '" + entry.getSnapshotName() + "'");
    }

    private void triggerRestore(@NotNull ConfigManager.AutoRestoreEntry entry) {
        Arena arena = arenaManager.getArena(entry.getArenaName());
        if (arena == null) {
            logger.warning("Cancelling auto-restore for missing arena '" + entry.getArenaName() + "'");
            cancelSchedule(entry.getArenaName());
            return;
        }

        Snapshot snapshot = snapshotManager.getSnapshot(entry.getArenaName(), entry.getSnapshotName());
        if (snapshot == null) {
            logger.warning("Cancelling auto-restore for arena '" + entry.getArenaName() +
                "' because snapshot '" + entry.getSnapshotName() + "' no longer exists");
            cancelSchedule(entry.getArenaName());
            return;
        }

        if (restoreManager.isArenaBeingRestored(arena)) {
            logger.fine("Skipping scheduled restore for arena '" + entry.getArenaName() + "' because a restore is already running");
            return;
        }

        // No initiator: a restore every 30 s would otherwise flood the console. Failures are still logged.
        restoreManager.restoreArena(arena, snapshot, null).whenComplete((result, throwable) -> {
            if (throwable != null) {
                logger.warning("Scheduled restore failed for arena '" + entry.getArenaName() + "': " + throwable.getMessage());
                return;
            }

            if (result.isSuccess()) {
                if (configManager.isDebugMode()) logger.info("Auto-restored arena '" + entry.getArenaName() + "' to snapshot '" + entry.getSnapshotName() + "'");
            } else {
                logger.warning("Scheduled restore failed for arena '" + entry.getArenaName() + "': " + result.getErrorMessage());
            }
        });
    }

    private void cancelAllSchedules() {
        for (BukkitTask task : scheduledTasks.values()) {
            task.cancel();
        }
        scheduledTasks.clear();
    }

    private void cancelSchedule(@NotNull String arenaName) {
        BukkitTask task = scheduledTasks.remove(arenaName.toLowerCase());
        if (task != null) {
            task.cancel();
        }
    }
}
