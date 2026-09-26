package com.restoreit.storage;

import com.restoreit.config.ConfigManager;
import com.restoreit.model.Snapshot;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SnapshotStorageTest {

    @TempDir
    Path dataFolder;

    private SnapshotStorage storage;

    @BeforeEach
    void setUp() {
        JavaPlugin plugin = mock(JavaPlugin.class);
        when(plugin.getDataFolder()).thenReturn(dataFolder.toFile());
        when(plugin.getLogger()).thenReturn(Logger.getLogger("RestoreItTest"));
        storage = new SnapshotStorage(plugin, mock(ConfigManager.class));
    }

    private Snapshot snapshot(String arena, String name) throws Exception {
        Snapshot snapshot = Snapshot.builder(name, arena).worldName("world").createdBy("tester")
            .status(Snapshot.SnapshotStatus.READY).build();
        File file = storage.getSnapshotFile(snapshot);
        file.getParentFile().mkdirs();
        Files.writeString(file.toPath(), "schematic bytes");
        return snapshot;
    }

    @Test
    void saveLoadAndDeleteRoundTrip() throws Exception {
        Snapshot start = snapshot("Duel", "start");
        Snapshot end = snapshot("Duel", "end");
        assertTrue(storage.saveSnapshot(start));
        assertTrue(storage.saveSnapshot(end));

        Map<String, Map<String, Snapshot>> loaded = storage.loadSnapshots();
        assertEquals(2, loaded.get("duel").size());
        assertEquals("Duel", loaded.get("duel").get("start").getArenaName());

        assertTrue(storage.deleteSnapshot(start));
        assertFalse(storage.getSnapshotFile(start).exists());
        assertTrue(storage.getSnapshotFile(end).exists());
        assertEquals(1, storage.loadSnapshots().get("duel").size());

        assertTrue(storage.deleteSnapshot(end));
        assertTrue(storage.loadSnapshots().isEmpty());
        assertFalse(dataFolder.resolve("snapshots/duel").toFile().exists(), "empty arena folder should go too");
    }

    @Test
    void refusesFileNamesOutsideTheSnapshotsFolder() {
        Snapshot evil = Snapshot.builder("x", "y").worldName("world").fileName("../../config.yml").build();
        assertThrows(IllegalArgumentException.class, () -> storage.getSnapshotFile(evil));
    }

    @Test
    void concurrentSavesDoNotLoseEntries() throws Exception {
        List<Snapshot> snapshots = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            snapshots.add(snapshot("arena" + (i % 3), "snap" + i));
        }
        List<Thread> threads = new ArrayList<>();
        for (Snapshot snapshot : snapshots) {
            Thread thread = new Thread(() -> storage.saveSnapshot(snapshot));
            threads.add(thread);
            thread.start();
        }
        for (Thread thread : threads) {
            thread.join();
        }

        int total = storage.loadSnapshots().values().stream().mapToInt(Map::size).sum();
        assertEquals(20, total);
    }
}
