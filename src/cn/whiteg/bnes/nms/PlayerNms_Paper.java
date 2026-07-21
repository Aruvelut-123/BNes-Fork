package cn.whiteg.bnes.nms;

import org.bukkit.entity.LivingEntity;

import java.lang.reflect.Method;

public class PlayerNms_Paper implements PlayerNms {
    private static Method getLastClientInputMethod;
    private static Method getHandleMethod;
    private static Class<?> serverPlayerClass;

    static {
        try {
            serverPlayerClass = Class.forName("net.minecraft.server.level.ServerPlayer");
            getLastClientInputMethod = serverPlayerClass.getMethod("getLastClientInput");
            getHandleMethod = Class.forName("org.bukkit.craftbukkit.entity.CraftPlayer").getMethod("getHandle");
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

    private Object getNmsEntity(LivingEntity entity) {
        try {
            return getHandleMethod.invoke(entity);
        } catch (Exception e) {
            return null;
        }
    }
}
