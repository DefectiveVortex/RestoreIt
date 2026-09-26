package com.restoreit.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NamesTest {

    @Test
    void acceptsOrdinaryNames() {
        assertTrue(Names.isValid("duel"));
        assertTrue(Names.isValid("Round_Start-2"));
        assertTrue(Names.isValid("a"));
        assertTrue(Names.isValid("x".repeat(Names.MAX_LENGTH)));
    }

    @Test
    void rejectsNamesThatBreakPathsOrYaml() {
        assertFalse(Names.isValid(null));
        assertFalse(Names.isValid(""));
        assertFalse(Names.isValid("../escape"));
        assertFalse(Names.isValid("a/b"));
        assertFalse(Names.isValid("a\\b"));
        assertFalse(Names.isValid("a.b"));
        assertFalse(Names.isValid("with space"));
        assertFalse(Names.isValid("x".repeat(Names.MAX_LENGTH + 1)));
    }
}
