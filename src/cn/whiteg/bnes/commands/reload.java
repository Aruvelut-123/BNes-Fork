package cn.whiteg.bnes.commands;

import cn.whiteg.bnes.BNes;
import cn.whiteg.bnes.common.HasCommandInterface;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;

public class reload extends HasCommandInterface {
    private final BNes plugin;
    public reload(BNes plugin) { this.plugin = plugin; }
    @Override public boolean executo(CommandSender sender, Command cmd, String label, String[] args) {
        plugin.reloadPlugin();
        sender.sendMessage(plugin.lang.message("commands.reload.success"));
        return true;
    }
    @Override public String getDescription() { return plugin.lang.text("commands.reload.description"); }
}
