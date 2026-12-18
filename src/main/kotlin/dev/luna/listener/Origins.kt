package dev.luna.listener

import dev.luna.filter.MessageOrigin
import org.bukkit.command.CommandSender
import org.bukkit.command.ConsoleCommandSender
import org.bukkit.command.RemoteConsoleCommandSender
import org.bukkit.entity.Player

/**
 * Maps a Bukkit sender to a [MessageOrigin].
 */
object Origins {
    fun of(sender: CommandSender): MessageOrigin = when (sender) {
        is Player -> MessageOrigin.PLAYER
        is ConsoleCommandSender, is RemoteConsoleCommandSender -> MessageOrigin.CONSOLE
        else -> MessageOrigin.SERVER
    }
}
