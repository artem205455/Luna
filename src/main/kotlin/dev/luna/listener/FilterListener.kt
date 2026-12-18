package dev.luna.listener

import dev.luna.filter.MessageOrigin
import dev.luna.filter.ServerMessageFilter
import java.util.logging.Level
import java.util.logging.Logger
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.player.PlayerCommandPreprocessEvent
import org.bukkit.event.server.BroadcastMessageEvent
import org.bukkit.event.server.ServerCommandEvent

/**
 * Applies the filter to the Bukkit chat surfaces.
 *
 * - [BroadcastMessageEvent] covers messages broadcast by the server, the console
 *   or plugins through `Server#broadcast*`.
 * - [ServerCommandEvent] and [PlayerCommandPreprocessEvent] only open the
 *   exception window for `/ban`, `/mute` and `/warn`.
 *
 * Player chat (`AsyncChatEvent`) is deliberately not touched.
 */
class FilterListener(
    private val filter: ServerMessageFilter,
    private val logger: Logger,
) : Listener {

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    fun onBroadcast(event: BroadcastMessageEvent) {
        if (!filter.shouldHide(MessageOrigin.SERVER)) {
            return
        }
        if (logger.isLoggable(Level.FINE)) {
            logger.fine("Hidden broadcast: " + PlainTextComponentSerializer.plainText().serialize(event.message()))
        }
        event.isCancelled = true
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    fun onServerCommand(event: ServerCommandEvent) {
        if (filter.isExcusedCommand(event.command)) {
            filter.openExcusedWindow()
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    fun onPlayerCommand(event: PlayerCommandPreprocessEvent) {
        if (filter.isExcusedCommand(event.message)) {
            filter.openExcusedWindow()
        }
    }
}
