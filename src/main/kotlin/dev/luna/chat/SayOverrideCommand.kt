package dev.luna.chat

import dev.luna.filter.ServerMessageFilter
import dev.luna.listener.Origins
import java.util.logging.Level
import java.util.logging.Logger
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer
import org.bukkit.Location
import org.bukkit.command.Command
import org.bukkit.command.CommandSender

/**
 * Takes over the vanilla `/say` command.
 *
 * Vanilla `/say` is not covered by `BroadcastMessageEvent`: the command broadcasts
 * straight to the players from the command source. This override runs the decision of
 * [ServerMessageFilter] before the vanilla command is executed:
 *
 * - messages from the server and the console are dropped, so `[Server] ...` never
 *   reaches the players;
 * - during the `/ban`, `/mute`, `/warn` exception window the vanilla command runs
 *   unchanged;
 * - messages from players, the usage message and the permission message are handled
 *   by the vanilla command as usual.
 */
class SayOverrideCommand(
    private val filter: ServerMessageFilter,
    private val logger: Logger,
    private val vanilla: Command,
) : Command("say", "Broadcasts a message to all players.", "/say <message>", emptyList()) {

    override fun execute(sender: CommandSender, commandLabel: String, args: Array<out String>): Boolean {
        if (!sender.hasPermission(VANILLA_PERMISSION) || args.isEmpty()) {
            // Let the vanilla command print its permission message or usage.
            return vanilla.execute(sender, "say", args)
        }
        if (!filter.shouldHide(Origins.of(sender))) {
            return vanilla.execute(sender, "say", args)
        }
        if (logger.isLoggable(Level.FINE)) {
            val text = args.joinToString(" ")
            logger.fine("Hidden /say: " + PlainTextComponentSerializer.plainText().serialize(Component.text(text)))
        }
        return true
    }

    override fun tabComplete(sender: CommandSender, alias: String, args: Array<out String>, location: Location?): List<String> =
        vanilla.tabComplete(sender, alias, args, location)

    override fun canBeOverriden(): Boolean = true

    companion object {
        private const val VANILLA_PERMISSION = "minecraft.command.say"
    }
}
