package com.restoreit.storage;

import com.restoreit.model.Arena;
import com.restoreit.model.ArenaRegion;
import org.bukkit.Bukkit;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.lang.reflect.Field;
import java.nio.file.Path;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ArenaStorageTest {

    private static World world;

    @TempDir
    Path dataFolder;

    private ArenaStorage storage;

    @BeforeAll
    static void fakeServer() throws Exception {
        world = mock(World.class);
        when(world.getName()).thenReturn("world");
        Server server = mock(Server.class);
        when(server.getWorld(anyString())).thenReturn(world);
        // Bukkit.setServer() wants Paper's build info, which a unit test doesn't have
        Field field = Bukkit.class.getDeclaredField("server");
        field.setAccessible(true);
        field.set(null, server);
    }

    @BeforeEach
    void setUp() {
        JavaPlugin plugin = mock(JavaPlugin.class);
        when(plugin.getDataFolder()).thenReturn(dataFolder.toFile());
        when(plugin.getLogger()).thenReturn(Logger.getLogger("RestoreItTest"));
        storage = new ArenaStorage(plugin);
    }

    private Arena arena(String name) {
        return Arena.builder(name).world(world).createdBy("tester")
            .region(new ArenaRegion("world", 0, -60, 0, 9, -51, 9)).build();
    }

    @Test
    void savedArenaLoadsBackWithItsRegion() {
        assertTrue(storage.saveArena(arena("Duel")));
        Arena loaded = storage.loadArenas().get("duel");
        assertEquals("Duel", loaded.getName());
        assertEquals(1000, loaded.getBlockCount());
    }

    @Test
    void deleteIgnoresCase() {
        // "/ri arena delete duel" on an arena saved as "Duel" used to leave it in arenas.yml
        storage.saveArena(arena("Duel"));
        storage.saveArena(arena("Other"));
        assertTrue(storage.deleteArena("duel"));
        assertEquals(1, storage.loadArenas().size());
        assertTrue(storage.loadArenas().containsKey("other"));
    }
}
