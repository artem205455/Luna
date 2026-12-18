package dev.luna.util

import org.junit.jupiter.api.Assertions.assertEquals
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
}
