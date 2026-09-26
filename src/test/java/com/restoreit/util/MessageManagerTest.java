package com.restoreit.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MessageManagerTest {

    @Test
    void fillsPlaceholdersInsideApostrophes() {
        // MessageFormat would print "Arena {0} not found!" here
        assertEquals("Arena 'duel' not found!", MessageManager.formatPlaceholders("Arena '{0}' not found!", "duel"));
    }

    @Test
    void fillsSeveralPlaceholdersAndLeavesTheRest() {
        assertEquals("a b {2}", MessageManager.formatPlaceholders("{0} {1} {2}", "a", "b"));
        assertEquals("You don't have permission", MessageManager.formatPlaceholders("You don't have permission"));
    }
}
