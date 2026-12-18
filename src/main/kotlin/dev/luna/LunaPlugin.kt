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
        commandMap = server.commandMap
        installChatCommandOverrides(activeFilter, chatCommands, log, 0)

        log.info("Luna enabled: server/console messages are hidden, /luna is ready.")
    }

    override fun onDisable() {
        restoreChatCommandOverrides()
        filter = null
    }

    /**
     * Wraps the configured server chat commands (/say, /pac, ...) in the command map.
     * Commands of plugins that enable later may not be registered yet, so the install
     * is retried on the next ticks before giving up.
     */
    private fun installChatCommandOverrides(
        activeFilter: ServerMessageFilter,
        labels: List<String>,
        log: Logger,
        attempt: Int,
    ) {
        val map = commandMap ?: server.commandMap.also { commandMap = it }
        val known = map.knownCommands
        val missing = mutableListOf<String>()
        for (label in labels) {
            if (overriddenCommands.containsKey(label)) {
                continue
            }
            val existing = known[label]
            if (existing == null || existing is ChatCommandOverride) {
                missing += label
                continue
            }
            val override = ChatCommandOverride(label, activeFilter, log, existing)
            known[label] = override
            known["luna:$label"] = override
            overriddenCommands[label] = existing to override
        }
        if (missing.isEmpty()) {
            return
        }
        if (attempt >= MAX_INSTALL_ATTEMPTS) {
            for (label in missing) {
                log.info("Chat command /$label is not installed; it is not filtered.")
            }
            return
        }
        server.scheduler.runTaskLater(this, Runnable {
            installChatCommandOverrides(activeFilter, missing, log, attempt + 1)
        }, 1L)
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

    private companion object {
        const val MAX_INSTALL_ATTEMPTS = 20
    }
}
