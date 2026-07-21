package cn.whiteg.bnes.nms;

import org.bukkit.Bukkit;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.Map;

public interface PlayerNms {
    static PlayerNms getInstance() {
        String packageName = Bukkit.getServer().getClass().getPackage().getName();
        String version = packageName.substring(packageName.lastIndexOf('.') + 1);
        var me = PlayerNms.class;
        String name = me.getPackageName() + "." + me.getSimpleName() + "_" + version;
        try {
            var clazz = me.getClassLoader().loadClass(name);
            PlayerNms playerNms = (PlayerNms) clazz.getConstructor().newInstance();
            playerNms.test();
            return playerNms;
        } catch (Exception | LinkageError ignored) {
        }
        try {
            return new PlayerNms_Paper();
        } catch (Exception | LinkageError paperFailure) {
            try {
                return new PlayerNms_Ref();
            } catch (Exception | LinkageError reflectionFailure) {
                reflectionFailure.addSuppressed(paperFailure);
                throw new IllegalStateException("No compatible player input implementation is available",
                        reflectionFailure);
            }
        }
    }

    boolean getJumping(LivingEntity entity);

    float getInputX(LivingEntity entity);

    float getInputZ(LivingEntity entity);

    float getInputY(LivingEntity entity);

    default void addInvOrDrop(Inventory inv, ItemStack... itemStacks) {
        var callBack = inv.addItem(itemStacks);
        if (!callBack.isEmpty()) {
            for (Map.Entry<Integer, ItemStack> entry : callBack.entrySet()) {
                if (inv.getHolder() instanceof Player player) {
                    player.getWorld().dropItem(player.getLocation(), entry.getValue());
                }
            }
        }
    }

    @SuppressWarnings("RedundantThrows")
    default void test() throws Exception {
    }
}
