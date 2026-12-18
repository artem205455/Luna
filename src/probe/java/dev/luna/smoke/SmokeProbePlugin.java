package dev.luna.smoke;

import java.util.List;
import java.util.Map;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandMap;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Test-only plugin for the smoke test.
 *
 * It provides /mute, /warn and a /ban override that broadcast a marker message, an
 * unexcused /probe-broadcast, and a /pac server chat command that messages every
 * player directly (not through a broadcast event), so a real client can tell what
 * the Luna filter hides and what stays visible during the /ban, /mute, /warn
 * exception.
 *
 * Not shipped: lives in the "probe" source set and only runs on the CI test server.
 */
public final class SmokeProbePlugin extends JavaPlugin {

    @Override
    public void onEnable() {
        registerBroadcastCommand("mute", "mute-output-visible");
        registerBroadcastCommand("warn", "warn-output-visible");
        registerBroadcastCommand("probe-broadcast", "broadcast-should-be-hidden");
        registerServerChatCommand("pac");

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

    private void registerServerChatCommand(String name) {
        PluginCommand command = getCommand(name);
        if (command == null) {
            getLogger().warning("Command /" + name + " is missing from the probe plugin.yml");
            return;
        }
        command.setExecutor((sender, cmd, label, args) -> {
            String text = args.length == 0 ? "" : String.join(" ", args);
            Component message = Component.text("[Server] " + text);
            for (Player player : Bukkit.getOnlinePlayers()) {
                player.sendMessage(message);
            }
            return true;
        });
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
