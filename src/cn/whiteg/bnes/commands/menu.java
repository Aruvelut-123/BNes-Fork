package cn.whiteg.bnes.commands;

import cn.whiteg.bnes.BNes;
import cn.whiteg.bnes.common.HasCommandInterface;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.stream.IntStream;

public class menu extends HasCommandInterface {
    private final BNes plugin;
    public menu(BNes plugin) { this.plugin = plugin; }
    @Override public boolean executo(CommandSender sender, Command cmd, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(plugin.lang.message("commands.player-only"));
            return false;
        }
        int page = 1;
        try { if (args.length > 0) page = Integer.parseInt(args[0]); }
        catch (NumberFormatException ignored) { }
        return plugin.getMenuManager().openCartridges(player, page);
    }
    @Override public List<String> complete(CommandSender sender, Command cmd, String label, String[] args) {
        int size = plugin.setting.menuRows * 9;
        int pages = Math.max(1, (int) Math.ceil(plugin.getCardFactory().getCardNumber() / (double) size));
        return getMatches(args, IntStream.rangeClosed(1, pages).mapToObj(String::valueOf).toList());
    }
    @Override public String getDescription() { return plugin.lang.text("commands.menu.description"); }
}
