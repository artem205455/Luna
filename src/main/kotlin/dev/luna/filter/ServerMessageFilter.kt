package dev.luna.filter

import dev.luna.util.CommandLines
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

/**
 * Decides which incoming messages are hidden and when the exception for
 * `/ban`, `/mute` and `/warn` applies.
 *
 * Rules:
 * - messages from players are never hidden;
 * - messages from the server and the console are hidden;
 * - while an excused command has just run, server/console messages stay visible,
 *   so the output of `/ban`, `/mute` and `/warn` is kept.
 */
class ServerMessageFilter(
    excusedCommands: Set<String>,
    excusedWindowMillis: Long,
    private val clock: () -> Long,
) {
    private val excusedCommands: Set<String> = excusedCommands
        .filter { it.isNotBlank() }
        .map { it.trim().lowercase(Locale.ROOT) }
        .toSet()

    private val excusedWindowMillis: Long = excusedWindowMillis.coerceAtLeast(0L)
    private val excusedUntil = AtomicLong(Long.MIN_VALUE)

    /**
     * Whether a message with this origin must be hidden from chat.
     */
    fun shouldHide(origin: MessageOrigin): Boolean = origin != MessageOrigin.PLAYER && !isExcused()

    /**
     * Whether the output of a server chat command (`/say`, `/pac`) must be hidden.
     */
    fun shouldHideChatCommand(): Boolean = !isExcused()

    /**
     * Whether the exception window opened by [openExcusedWindow] is still open.
     */
    fun isExcused(): Boolean = clock() <= excusedUntil.get()

    /**
     * Opens (or extends) the exception window: messages produced until it closes stay visible.
     */
    fun openExcusedWindow() {
        val until = clock() + excusedWindowMillis
        excusedUntil.accumulateAndGet(until) { current, update -> maxOf(current, update) }
    }

    /**
     * Whether the command line runs one of the excused commands (`/ban`, `/mute`, `/warn`).
     */
    fun isExcusedCommand(commandLine: String?): Boolean {
        val label = CommandLines.label(commandLine)
        return label.isNotEmpty() && label in excusedCommands
    }
}
