package com.restoreit.model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

class SnapshotTest {

    private static Snapshot snapshot(String arena, String name) {
        return Snapshot.builder(name, arena).worldName("world").build();
    }

    @Test
    void storesEachArenaInItsOwnFolder() {
        assertEquals("duel/start.schem", snapshot("Duel", "Start").getFileName());
    }

    @Test
    void underscoresNoLongerCollide() {
        // 1.1.0 named both of these "a_b_c.schem", so one overwrote the other
        assertNotEquals(snapshot("a_b", "c").getFileName(), snapshot("a", "b_c").getFileName());
    }
}
