package dev.luna

import dev.luna.chat.ChatCommandOverride
import dev.luna.command.LunaCommand
import dev.luna.filter.ServerMessageFilter
import dev.luna.listener.FilterListener
import dev.luna.util.RecursionGuard
import java.util.Locale
import java.util.logging.Logger
import org.bukkit.command.Command
import org.bukkit.command.CommandMap
import org.bukkit.plugin.java.JavaPlugin

class LunaPlugin : JavaPlugin() {

    private var filter: ServerMessageFilter? = null
    private var commandMap: CommandMap? = null
    private val overriddenCommands = mutableMapOf<String, Pair<Command, Command>>()

    override fun onEnable() {
        saveDefaultConfig()
        val log = logger

        val activeFilter = ServerMessageFilter(
            getConfig().getStringList("excused-commands").toSet(),
            getConfig().getLong("excused-window-ms", 2000L),
            { System.currentTimeMillis() },
        )
        filter = activeFilter

        server.pluginManager.registerEvents(FilterListener(activeFilter, log), this)

        val luna = getCommand("luna")
        if (luna == null) {
            log.severe("Command /luna is missing from plugin.yml; disabling Luna.")
            server.pluginManager.disablePlugin(this)
            return
        }
        luna.setExecutor(LunaCommand(activeFilter, RecursionGuard(), log))

        val chatCommands = getConfig().getStringList("filtered-commands")
            .map { it.trim().lowercase(Locale.ROOT) }
            .filter { it.isNotEmpty() && it != "luna" }
            .distinct()
        installChatCommandOverrides(activeFilter, chatCommands, log)

        log.info("Luna enabled: server/console messages are hidden, /luna is ready.")
    }

    override fun onDisable() {
        restoreChatCommandOverrides()
        filter = null
    }

    private fun installChatCommandOverrides(activeFilter: ServerMessageFilter, labels: List<String>, log: Logger) {
        val map = server.commandMap
        val known = map.knownCommands
        commandMap = map
        for (label in labels) {
            val existing = known[label]
            if (existing == null || existing is ChatCommandOverride) {
                log.info("Chat command /$label is not installed; it is not filtered.")
                continue
            }
            val override = ChatCommandOverride(label, activeFilter, log, existing)
            known[label] = override
            known["luna:$label"] = override
            overriddenCommands[label] = existing to override
        }
    }

    private fun restoreChatCommandOverrides() {
        val map = commandMap ?: return
        val known = map.knownCommands
        for ((label, pair) in overriddenCommands) {
            val (original, override) = pair
            if (known[label] === override) {
                known[label] = original
            }
            if (known["luna:$label"] === override) {
                known.remove("luna:$label")
            }
        }
        overriddenCommands.clear()
        commandMap = null
    }
}
