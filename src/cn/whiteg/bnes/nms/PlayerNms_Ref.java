package cn.whiteg.bnes.nms;

import cn.whiteg.bnes.BNes;
import cn.whiteg.bnes.utils.NMSUtils;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;

import java.lang.reflect.Field;

public class PlayerNms_Ref implements PlayerNms {

    private static final Field jump;
    private static final Field inputX;
    private static final Field inputZ;
    private static final Field inputY;

    static {
        try {
            Class<?> nmsLivingEntity = Class.forName("net.minecraft.world.entity.LivingEntity");
            Field[] result = NMSUtils.getFieldFormStructure(nmsLivingEntity, boolean.class, float.class, float.class, float.class);
            jump = result[0];
            inputX = result[1];
            inputY = result[2];
            inputZ = result[3];

            if (BNes.plugin != null && BNes.plugin.setting.DEBUG) {
                System.out.println("jump映射: " + jump);
                System.out.println("inputX映射: " + inputX);
                System.out.println("inputY映射: " + inputY);
                System.out.println("inputZ映射: " + inputZ);
            }
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    @Override
    public boolean getJumping(LivingEntity entity) {
        try {
            return (boolean) jump.get(NMSUtils.getNmsEntity(entity));
        } catch (Exception e) {
            return false;
        }
    }

    @Override
    public float getInputX(LivingEntity entity) {
        try {
            return (float) inputX.get(NMSUtils.getNmsEntity(entity));
        } catch (Exception e) {
            return 0f;
        }
    }

    @Override
    public float getInputZ(LivingEntity entity) {
        try {
            return (float) inputZ.get(NMSUtils.getNmsEntity(entity));
        } catch (Exception e) {
            return 0f;
        }
    }

    @Override
    public float getInputY(LivingEntity entity) {
        try {
            return (float) inputY.get(NMSUtils.getNmsEntity(entity));
        } catch (Exception e) {
            return 0f;
        }
    }

    @Override
    public void sendPacket(Player player, Object... packets) {
        try {
            Object connection = getPlayerNetwork(player);
            if (connection != null) {
                boolean isConnected = (boolean) connection.getClass().getMethod("isConnected").invoke(connection);
                if (isConnected) {
                    Object channel = connection.getClass().getField("channel").get(connection);
                    java.lang.reflect.Method writeMethod = channel.getClass().getMethod("write", Object.class);
                    for (Object p : packets) {
                        if (p != null) {
                            writeMethod.invoke(channel, p);
                        }
                    }
                    channel.getClass().getMethod("flush").invoke(channel);
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public Object getPlayerNetwork(Player player) {
        try {
            Object handle = player.getClass().getMethod("getHandle").invoke(player);
            Object playerConnection = handle.getClass().getField("connection").get(handle);
            return playerConnection.getClass().getField("connection").get(playerConnection);
        } catch (Exception e) {
            return null;
        }
    }
}
