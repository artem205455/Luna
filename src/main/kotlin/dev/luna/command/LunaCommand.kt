package dev.luna.command

import dev.luna.filter.ServerMessageFilter
import dev.luna.util.CommandLines
import dev.luna.util.RecursionGuard
import java.util.logging.Level
import java.util.logging.Logger
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import org.bukkit.Bukkit
import org.bukkit.command.Command
import org.bukkit.command.CommandException
import org.bukkit.command.CommandExecutor
import org.bukkit.command.CommandSender
import org.bukkit.command.ConsoleCommandSender
import org.bukkit.command.RemoteConsoleCommandSender
import org.bukkit.entity.Player

/**
 * `/luna <command> [args...]`: runs any server command as the console, with console
 * permissions, for operators, the console and the server.
 */
class LunaCommand(
    private val filter: ServerMessageFilter,
    private val guard: RecursionGuard,
    private val logger: Logger,
) : CommandExecutor {

    override fun onCommand(sender: CommandSender, command: Command, label: String, args: Array<out String>): Boolean {
        if (!isAllowed(sender)) {
            sender.sendMessage(prefix("only operators, the console and the server can use /luna.", NamedTextColor.RED))
            return true
        }
        val commandLine = args.joinToString(" ").trim()
        if (commandLine.isEmpty()) {
            sender.sendMessage(Component.text("/luna <command> [args...]", NamedTextColor.YELLOW))
            return true
        }
        if (CommandLines.isLunaCommand(commandLine)) {
            sender.sendMessage(prefix("/luna cannot run /luna.", NamedTextColor.RED))
            return true
        }
        if (!guard.enter()) {
            sender.sendMessage(prefix("/luna is already running.", NamedTextColor.RED))
            return true
        }
        try {
            if (filter.isExcusedCommand(commandLine)) {
                filter.openExcusedWindow()
            }
            val console = Bukkit.getServer().consoleSender
            val handled = try {
                Bukkit.getServer().dispatchCommand(console, commandLine)
            } catch (ex: CommandException) {
                logger.log(Level.WARNING, "Failed to run /luna $commandLine", ex)
                sender.sendMessage(prefix("command failed: $commandLine", NamedTextColor.RED))
                return true
            }
            if (!handled) {
                sender.sendMessage(prefix("unknown command: $commandLine", NamedTextColor.RED))
                return true
            }
            if (sender is Player) {
                sender.sendMessage(prefix("executed as server: $commandLine", NamedTextColor.GRAY))
            }
            return true
        } finally {
            guard.exit()
        }
    }

    companion object {
        const val PERMISSION = "luna.use"

        /**
         * Operators, the console and the server may use `/luna`.
         */
        fun isAllowed(sender: CommandSender): Boolean {
            if (sender is ConsoleCommandSender || sender is RemoteConsoleCommandSender) {
                return true
            }
            return sender.isOp && sender.hasPermission(PERMISSION)
        }

        private fun prefix(message: String, color: NamedTextColor): Component =
            Component.text("Luna: ", NamedTextColor.GOLD).append(Component.text(message, color))
    }
}
