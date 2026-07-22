package cn.whiteg.bnes.utils;

import cn.whiteg.bnes.BNes;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

public final class SchedulerUtil {
    private SchedulerUtil() { }

    public static void run(BNes plugin, Runnable task) {
        try {
            Object scheduler = Bukkit.class.getMethod("getGlobalRegionScheduler").invoke(null);
            scheduler.getClass().getMethod("execute", org.bukkit.plugin.Plugin.class, Runnable.class)
                    .invoke(scheduler, plugin, task);
        } catch (ReflectiveOperationException ignored) {
            Bukkit.getScheduler().runTask(plugin, task);
        }
    }

    public static void run(Player player, BNes plugin, Runnable task) {
        try {
            Object scheduler = player.getClass().getMethod("getScheduler").invoke(player);
            scheduler.getClass().getMethod("execute", org.bukkit.plugin.Plugin.class, Runnable.class,
                    Runnable.class, long.class).invoke(scheduler, plugin, task, null, 1L);
        } catch (ReflectiveOperationException ignored) {
            run(plugin, task);
        }
    }
}
