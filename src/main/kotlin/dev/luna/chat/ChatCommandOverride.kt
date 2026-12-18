package dev.luna.chat

import dev.luna.filter.ServerMessageFilter
import java.util.logging.Level
import java.util.logging.Logger
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer
import org.bukkit.Location
import org.bukkit.command.Command
import org.bukkit.command.CommandSender

/**
 * Wraps a server chat command such as `/say` or `/pac`.
 *
 * The output of these commands is a server message (`[Server] ...`), so it is
 * dropped from chat unless the exception window of `/ban`, `/mute`, `/warn` is
 * open. Permission checks, the usage message and tab completion still come from the
 * original command.
 */
class ChatCommandOverride(
    private val label: String,
    private val filter: ServerMessageFilter,
    private val logger: Logger,
    private val original: Command,
) : Command(label, "Server chat command filtered by Luna.", "/$label <message>", emptyList()) {

    override fun execute(sender: CommandSender, commandLabel: String, args: Array<out String>): Boolean {
        if (!original.testPermissionSilent(sender) || args.isEmpty()) {
            // Let the original command print its permission message or usage.
            return original.execute(sender, label, args)
        }
        if (!filter.shouldHideChatCommand()) {
            return original.execute(sender, label, args)
        }
        if (logger.isLoggable(Level.FINE)) {
            val text = args.joinToString(" ")
            logger.fine("Hidden /$label: " + PlainTextComponentSerializer.plainText().serialize(Component.text(text)))
        }
        return true
    }

    override fun tabComplete(sender: CommandSender, alias: String, args: Array<out String>, location: Location?): List<String> =
        original.tabComplete(sender, alias, args, location)

    override fun canBeOverriden(): Boolean = true
}
