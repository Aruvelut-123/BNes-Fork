package cn.whiteg.bnes.commands;

import cn.whiteg.bnes.BNes;
import cn.whiteg.bnes.common.HasCommandInterface;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;

public class showfps extends HasCommandInterface {
    private final BNes plugin;

    public showfps(BNes plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean executo(CommandSender commandSender,Command command,String string,String[] strings) {
        //noinspection AssignmentUsedAsCondition
        plugin.setting.showFps = !plugin.setting.showFps;
        commandSender.sendMessage(plugin.lang.message("commands.showfps.changed", "state",
                plugin.lang.text(plugin.setting.showFps ? "state.enabled" : "state.disabled")));
        return true;
    }

    @Override
    public String getDescription() {
        return plugin.lang.text("commands.showfps.description");
    }
}
