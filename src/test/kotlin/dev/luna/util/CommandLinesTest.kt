package dev.luna.util

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class CommandLinesTest {

    @Test
    fun labelIsTheFirstWordWithoutSlashOrNamespace() {
        assertEquals("say", CommandLines.label("say hi"))
        assertEquals("say", CommandLines.label("/say hi"))
        assertEquals("luna", CommandLines.label("  LUNA   version"))
        assertEquals("ban", CommandLines.label("minecraft:ban Steve"))
        assertEquals("ban", CommandLines.label("luna:ban Steve"))
        assertEquals("ban", CommandLines.label("/minecraft:ban Steve"))
    }

    @Test
    fun blankCommandLinesHaveNoLabel() {
        assertEquals("", CommandLines.label(""))
        assertEquals("", CommandLines.label("   "))
        assertEquals("", CommandLines.label("/"))
        assertEquals("", CommandLines.label(null))
    }

    @Test
    fun lunaCommandIsDetected() {
        assertTrue(CommandLines.isLunaCommand("luna"))
        assertTrue(CommandLines.isLunaCommand("luna version"))
        assertTrue(CommandLines.isLunaCommand("/luna say hi"))
        assertTrue(CommandLines.isLunaCommand("luna:luna version"))
        assertFalse(CommandLines.isLunaCommand("lunatic"))
        assertFalse(CommandLines.isLunaCommand("say luna hi"))
        assertFalse(CommandLines.isLunaCommand("minecraft:say hi"))
        assertFalse(CommandLines.isLunaCommand(""))
    }
}
