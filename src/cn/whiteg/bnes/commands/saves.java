package cn.whiteg.bnes.commands;

import cn.whiteg.bnes.BNes;
import cn.whiteg.bnes.common.HasCommandInterface;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class saves extends HasCommandInterface {
    private final BNes plugin;
    public saves(BNes plugin) { this.plugin = plugin; }
    @Override public boolean executo(CommandSender sender, Command cmd, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(plugin.lang.message("commands.player-only"));
            return false;
        }
        int page = 1;
        if (args.length > 0) {
            try { page = Integer.parseInt(args[0]); }
            catch (NumberFormatException e) {
                player.sendMessage(plugin.lang.message("menu.invalid-page"));
                return false;
            }
        }
        return plugin.getMenuManager().openSaves(player, page);
    }
    @Override public String getDescription() { return plugin.lang.text("commands.saves.description"); }
}
