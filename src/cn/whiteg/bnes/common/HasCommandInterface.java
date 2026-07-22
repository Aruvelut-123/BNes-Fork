package cn.whiteg.bnes.common;

import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import cn.whiteg.bnes.BNes;

import java.util.List;

public abstract class HasCommandInterface extends CommandInterface {
    public abstract boolean executo(CommandSender sender,Command cmd,String str,String[] args);

    public List<String> complete(CommandSender sender,Command cmd,String str,String[] args) {
        return getPlayersList(args);
    }

    @Override
    public boolean onCommand(CommandSender sender,Command cmd,String str,String[] args) {
        if (canUseCommand(sender)){
            return executo(sender,cmd,str,args);
        } else {
            sender.sendMessage(BNes.getPlugin().lang.message("commands.no-permission"));
            return false;
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender,Command cmd,String label,String[] args) {
        if (canUseCommand(sender)){
            return complete(sender,cmd,label,args);
        } else return null;
    }
}
