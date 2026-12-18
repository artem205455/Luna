package dev.luna.filter

import java.util.concurrent.atomic.AtomicLong
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ServerMessageFilterTest {

    private val now = AtomicLong(1_000L)
    private val filter = ServerMessageFilter(setOf("ban", "mute", "warn"), 2_000L) { now.get() }

    @Test
    fun serverAndConsoleMessagesAreHidden() {
        assertTrue(filter.shouldHide(MessageOrigin.SERVER))
        assertTrue(filter.shouldHide(MessageOrigin.CONSOLE))
    }

    @Test
    fun playerMessagesAreNeverHidden() {
        assertFalse(filter.shouldHide(MessageOrigin.PLAYER))
        filter.openExcusedWindow()
        assertFalse(filter.shouldHide(MessageOrigin.PLAYER))
    }

    @Test
    fun chatCommandOutputIsHiddenUntilExcused() {
        assertTrue(filter.shouldHideChatCommand())
        filter.openExcusedWindow()
        assertFalse(filter.shouldHideChatCommand())
        now.addAndGet(2_001L)
        assertTrue(filter.shouldHideChatCommand())
    }

    @Test
    fun excusedWindowKeepsMessagesUntilItCloses() {
        filter.openExcusedWindow()
        assertFalse(filter.shouldHide(MessageOrigin.CONSOLE))
        assertFalse(filter.shouldHide(MessageOrigin.SERVER))
        now.addAndGet(2_000L)
        assertFalse(filter.shouldHide(MessageOrigin.CONSOLE))
        now.addAndGet(1L)
        assertTrue(filter.shouldHide(MessageOrigin.CONSOLE))
        assertTrue(filter.shouldHide(MessageOrigin.SERVER))
    }

    @Test
    fun laterExcusedCommandsOnlyExtendTheWindow() {
        filter.openExcusedWindow()
        now.set(2_500L)
        filter.openExcusedWindow()
        now.set(3_500L)
        assertTrue(filter.isExcused())
        now.set(4_500L)
        assertTrue(filter.isExcused())
        now.set(4_501L)
        assertFalse(filter.isExcused())
    }

    @Test
    fun excusedCommandsAreMatchedByLabel() {
        assertTrue(filter.isExcusedCommand("ban Steve"))
        assertTrue(filter.isExcusedCommand("/MUTE Steve 1h"))
        assertTrue(filter.isExcusedCommand("  warn   Steve spam"))
        assertTrue(filter.isExcusedCommand("luna:ban Steve"))
        assertFalse(filter.isExcusedCommand("banish Steve"))
        assertFalse(filter.isExcusedCommand("luna ban Steve"))
        assertFalse(filter.isExcusedCommand(""))
        assertFalse(filter.isExcusedCommand(null))
    }

    @Test
    fun excusedCommandsAreCaseInsensitiveAndTrimmed() {
        val mixed = ServerMessageFilter(setOf("  Ban "), 1_000L) { now.get() }
        assertTrue(mixed.isExcusedCommand("ban Steve"))
        assertTrue(mixed.isExcusedCommand("BAN Steve"))
    }

    @Test
    fun zeroWindowDoesNotExcuseLaterMilliseconds() {
        val noWindow = ServerMessageFilter(setOf("ban"), 0L) { now.get() }
        noWindow.openExcusedWindow()
        now.addAndGet(1L)
        assertTrue(noWindow.shouldHide(MessageOrigin.SERVER))
    }

    @Test
    fun negativeWindowIsClampedToZero() {
        val negative = ServerMessageFilter(setOf("ban"), -5L) { now.get() }
        negative.openExcusedWindow()
        now.addAndGet(1L)
        assertTrue(negative.shouldHide(MessageOrigin.SERVER))
    }

    @Test
    fun emptyOrBlankExcusedCommandsExcuseNothing() {
        val empty = ServerMessageFilter(setOf("", "   "), 2_000L) { now.get() }
        assertFalse(empty.isExcusedCommand("ban Steve"))
        assertTrue(empty.shouldHide(MessageOrigin.SERVER))
    }
}
