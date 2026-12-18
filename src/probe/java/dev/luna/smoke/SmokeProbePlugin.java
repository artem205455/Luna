package dev.luna.smoke;

import java.util.List;
import java.util.Map;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandMap;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Test-only plugin for the smoke test.
 *
 * It provides /mute, /warn and a /ban override that broadcast a marker message, plus
 * an unexcused /probe-broadcast, so a real client can tell whether the Luna filter
 * hides a server message or keeps it visible during the /ban, /mute, /warn exception.
 *
 * Not shipped: lives in the "probe" source set and only runs on the CI test server.
 */
public final class SmokeProbePlugin extends JavaPlugin {

    @Override
    public void onEnable() {
        registerBroadcastCommand("mute", "mute-output-visible");
        registerBroadcastCommand("warn", "warn-output-visible");
        registerBroadcastCommand("probe-broadcast", "broadcast-should-be-hidden");

        CommandMap map = getServer().getCommandMap();
        Map<String, Command> known = map.getKnownCommands();
        Command ban = new Command("ban", "Probe /ban command", "/ban <player>", List.of()) {
            @Override
            public boolean execute(CommandSender sender, String commandLabel, String[] args) {
                Bukkit.getServer().broadcast(Component.text("ban-output-visible"));
                return true;
            }
        };
        ban.setPermission("probe.use");
        known.put("ban", ban);
        known.put("probe:ban", ban);
    }

    private void registerBroadcastCommand(String name, String message) {
        PluginCommand command = getCommand(name);
        if (command == null) {
            getLogger().warning("Command /" + name + " is missing from the probe plugin.yml");
            return;
        }
        command.setExecutor((sender, cmd, label, args) -> {
            Bukkit.getServer().broadcast(Component.text(message));
            return true;
        });
    }
}
