package dev.luna

import dev.luna.chat.SayOverrideCommand
import dev.luna.command.LunaCommand
import dev.luna.filter.ServerMessageFilter
import dev.luna.listener.FilterListener
import dev.luna.util.RecursionGuard
import java.util.logging.Logger
import org.bukkit.command.Command
import org.bukkit.command.CommandMap
import org.bukkit.plugin.java.JavaPlugin

class LunaPlugin : JavaPlugin() {

    private var filter: ServerMessageFilter? = null
    private var commandMap: CommandMap? = null
    private var vanillaSay: Command? = null
    private var sayOverride: Command? = null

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

        if (config.getBoolean("filter-vanilla-say", true)) {
            installSayOverride(activeFilter, log)
        }

        log.info("Luna enabled: server/console messages are hidden, /luna is ready.")
    }

    override fun onDisable() {
        restoreSayOverride()
        filter = null
    }

    private fun installSayOverride(activeFilter: ServerMessageFilter, log: Logger) {
        val map = server.commandMap
        val known = map.knownCommands
        val existing = known["say"]
        if (existing == null || existing is SayOverrideCommand) {
            log.warning("Vanilla /say not found; vanilla /say filtering is off.")
            return
        }
        val override = SayOverrideCommand(activeFilter, log, existing)
        commandMap = map
        vanillaSay = existing
        sayOverride = override
        known["say"] = override
        known["luna:say"] = override
    }

    private fun restoreSayOverride() {
        val map = commandMap ?: return
        val original = vanillaSay ?: return
        val override = sayOverride ?: return
        val known = map.knownCommands
        if (known["say"] === override) {
            known["say"] = original
        }
        if (known["luna:say"] === override) {
            known.remove("luna:say")
        }
        commandMap = null
        vanillaSay = null
        sayOverride = null
    }
}
