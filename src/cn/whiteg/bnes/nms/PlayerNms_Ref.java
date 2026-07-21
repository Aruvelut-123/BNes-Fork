package cn.whiteg.bnes.nms;

import cn.whiteg.bnes.BNes;
import cn.whiteg.bnes.utils.NMSUtils;
import org.bukkit.entity.LivingEntity;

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

}
