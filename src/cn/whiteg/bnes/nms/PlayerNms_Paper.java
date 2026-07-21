package cn.whiteg.bnes.nms;

import cn.whiteg.bnes.BNes;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;

import java.lang.reflect.Method;

public class PlayerNms_Paper implements PlayerNms {
    private static Method getLastClientInputMethod;
    private static Method getHandleMethod;
    private static Object connectionField; // Field object for 'connection'
    private static Class<?> connectionClass;
    private static Class<?> serverPlayerClass;

    static {
        try {
            serverPlayerClass = Class.forName("net.minecraft.server.level.ServerPlayer");
            getLastClientInputMethod = serverPlayerClass.getMethod("getLastClientInput");
            getHandleMethod = Class.forName("org.bukkit.craftbukkit.entity.CraftPlayer").getMethod("getHandle");
            connectionClass = Class.forName("net.minecraft.network.Connection");
            connectionField = serverPlayerClass.getField("connection");
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    @Override
    public boolean getJumping(LivingEntity entity) {
        try {
            Object nmsEntity = getNmsEntity(entity);
            if (serverPlayerClass.isInstance(nmsEntity)) {
                Object input = getLastClientInputMethod.invoke(nmsEntity);
                return (boolean) input.getClass().getMethod("jump").invoke(input);
            }
        } catch (Exception ignored) {
        }
        return false;
    }

    @Override
    public float getInputX(LivingEntity entity) {
        try {
            Object nmsEntity = getNmsEntity(entity);
            if (serverPlayerClass.isInstance(nmsEntity)) {
                Object input = getLastClientInputMethod.invoke(nmsEntity);
                boolean left = (boolean) input.getClass().getMethod("left").invoke(input);
                boolean right = (boolean) input.getClass().getMethod("right").invoke(input);
                return left ? 1 : (right ? -1 : 0);
            }
        } catch (Exception ignored) {
        }
        return 0f;
    }

    @Override
    public float getInputZ(LivingEntity entity) {
        try {
            Object nmsEntity = getNmsEntity(entity);
            if (serverPlayerClass.isInstance(nmsEntity)) {
                Object input = getLastClientInputMethod.invoke(nmsEntity);
                boolean backward = (boolean) input.getClass().getMethod("backward").invoke(input);
                boolean forward = (boolean) input.getClass().getMethod("forward").invoke(input);
                return backward ? -1 : (forward ? 1 : 0);
            }
        } catch (Exception ignored) {
        }
        return 0f;
    }

    @Override
    public float getInputY(LivingEntity entity) {
        try {
            Object nmsEntity = getNmsEntity(entity);
            if (serverPlayerClass.isInstance(nmsEntity)) {
                Object input = getLastClientInputMethod.invoke(nmsEntity);
                boolean jump = (boolean) input.getClass().getMethod("jump").invoke(input);
                boolean shift = (boolean) input.getClass().getMethod("shift").invoke(input);
                return jump ? 1 : (shift ? -1 : 0);
            }
        } catch (Exception ignored) {
        }
        return 0f;
    }

    @Override
    public void sendPacket(Player player, Object... packets) {
        try {
            Object connection = getPlayerConnection(player);
            if (connection != null) {
                Method isConnected = connection.getClass().getMethod("isConnected");
                if ((boolean) isConnected.invoke(connection)) {
                    Object channel = connection.getClass().getField("channel").get(connection);
                    Method writeMethod = channel.getClass().getMethod("write", Object.class);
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

    private Object getPlayerConnection(Player player) {
        try {
            Object handle = getHandleMethod.invoke(player);
            java.lang.reflect.Field connField = serverPlayerClass.getField("connection");
            Object playerConnection = connField.get(handle);
            return playerConnection.getClass().getField("connection").get(playerConnection);
        } catch (Exception e) {
            return null;
        }
    }

    private Object getNmsEntity(LivingEntity entity) {
        try {
            return getHandleMethod.invoke(entity);
        } catch (Exception e) {
            return null;
        }
    }
}
