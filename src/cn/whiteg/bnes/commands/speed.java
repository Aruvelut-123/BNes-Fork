package cn.whiteg.bnes.commands;

import cn.whiteg.bnes.BNes;
import cn.whiteg.bnes.common.HasCommandInterface;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;

import java.util.List;

public class speed extends HasCommandInterface {
    private final BNes plugin;
    public speed(BNes plugin) { this.plugin = plugin; }
    @Override public boolean executo(CommandSender sender, Command cmd, String label, String[] args) {
        if (args.length == 0) {
            sender.sendMessage(plugin.lang.message("commands.speed.current", "speed", plugin.setting.emulationSpeed));
            return true;
        }
        try {
            int value = Integer.parseInt(args[0]);
            if (value < 10 || value > 1000) throw new NumberFormatException();
            plugin.setting.setEmulationSpeed(value);
            plugin.getRenderMap().values().forEach(render -> render.applySpeed(value));
            plugin.getLogger().info("[Emulator] " + sender.getName() + " changed speed to " + value + "%");
            sender.sendMessage(plugin.lang.message("commands.speed.changed", "speed", value));
            return true;
        } catch (NumberFormatException e) {
            sender.sendMessage(plugin.lang.message("commands.speed.invalid"));
            return false;
        }
    }
    @Override public List<String> complete(CommandSender sender, Command cmd, String label, String[] args) {
        return getMatches(args, List.of("50", "100", "150", "200"));
    }
    @Override public String getDescription() { return plugin.lang.text("commands.speed.description"); }
}
