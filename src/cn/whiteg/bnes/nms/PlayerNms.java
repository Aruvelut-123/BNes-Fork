package cn.whiteg.bnes.nms;

import org.bukkit.Bukkit;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.Optional;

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
        } catch (Exception ignored) {
        }
        try {
            return new PlayerNms_Paper();
        } catch (Exception e) {
            return new PlayerNms_Ref();
        }
    }

    boolean getJumping(LivingEntity entity);

    float getInputX(LivingEntity entity);

    float getInputZ(LivingEntity entity);

    float getInputY(LivingEntity entity);

    void sendPacket(Player player, Object... packets);

    default void sendMap(Player player, int id, byte[] colors) {
        sendPacket(player, createMapPacket(id, colors));
    }

    /**
     * Creates a MapItemDataPacket using reflection (NMS class not available at compile time).
     */
    static Object createMapPacket(int id, byte[] colors) {
        try {
            Class<?> mapIdClass = Class.forName("net.minecraft.world.level.saveddata.maps.MapId");
            Constructor<?> mapIdCtor = mapIdClass.getConstructor(int.class);
            Object mapId = mapIdCtor.newInstance(id);

            Class<?> mapPatchClass = Class.forName("net.minecraft.world.level.saveddata.maps.MapItemSavedData$MapPatch");
            Constructor<?> mapPatchCtor = mapPatchClass.getConstructor(int.class, int.class, int.class, int.class, byte[].class);
            Object mapPatch = mapPatchCtor.newInstance(0, 0, 128, 128, colors);

            Class<?> packetClass = Class.forName("net.minecraft.network.protocol.game.ClientboundMapItemDataPacket");
            Constructor<?> packetCtor = packetClass.getConstructor(mapIdClass, byte.class, boolean.class, Optional.class, Optional.class);
            return packetCtor.newInstance(mapId, (byte) 1, true, Optional.empty(), Optional.of(mapPatch));
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    static Object createMapPacket(int id, Object mapPatch, byte scale) {
        try {
            Class<?> mapIdClass = Class.forName("net.minecraft.world.level.saveddata.maps.MapId");
            Constructor<?> mapIdCtor = mapIdClass.getConstructor(int.class);
            Object mapId = mapIdCtor.newInstance(id);

            Class<?> packetClass = Class.forName("net.minecraft.network.protocol.game.ClientboundMapItemDataPacket");
            Constructor<?> packetCtor = packetClass.getConstructor(mapIdClass, byte.class, boolean.class, Optional.class, Optional.class);
            return packetCtor.newInstance(mapId, scale, true, Optional.empty(), Optional.of(mapPatch));
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    static Object createMapPacket(int id, Object mapPatch) {
        return createMapPacket(id, mapPatch, (byte) 1);
    }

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
