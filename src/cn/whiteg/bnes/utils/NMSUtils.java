package cn.whiteg.bnes.utils;

import org.bukkit.Bukkit;

import java.lang.reflect.Field;
import java.util.Arrays;

public class NMSUtils {

    private static Field craftHandler;
    private static Class<?> entityClass;

    static {
        try {
            entityClass = Class.forName("net.minecraft.world.entity.Entity");
            var clazz = NMSUtils.class.getClassLoader().loadClass(Bukkit.getServer().getClass().getPackage().getName() + ".entity.CraftEntity");
            craftHandler = NMSUtils.getFieldFormType(clazz, entityClass);
            craftHandler.setAccessible(true);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    public static Field getFieldFormType(Class<?> clazz, Class<?> type) throws NoSuchFieldException {
        for (Field declaredField : clazz.getDeclaredFields()) {
            if (declaredField.getType().equals(type)) {
                declaredField.setAccessible(true);
                return declaredField;
            }
        }
        var superClass = clazz.getSuperclass();
        if (superClass != null) return getFieldFormType(superClass, type);
        throw new NoSuchFieldException(type.getName());
    }

    public static Field getFieldFormType(Class<?> clazz, String type) throws NoSuchFieldException {
        for (Field declaredField : clazz.getDeclaredFields()) {
            if (declaredField.getAnnotatedType().getType().getTypeName().equals(type)) return declaredField;
        }
        var superClass = clazz.getSuperclass();
        if (superClass != null) return getFieldFormType(clazz, type);
        throw new NoSuchFieldException(type);
    }

    public static Field[] getFieldFormStructure(Class<?> clazz, Class<?>... types) throws NoSuchFieldException {
        var fields = clazz.getDeclaredFields();
        Field[] result = new Field[types.length];
        int index = 0;
        for (Field f : fields) {
            if (f.getType() == types[index]) {
                result[index] = f;
                index++;
                if (index >= types.length) {
                    return result;
                }
            } else {
                index = 0;
            }
        }
        throw new NoSuchFieldException(Arrays.toString(types));
    }

    public static Object getNmsEntity(org.bukkit.entity.Entity entity) {
        try {
            return craftHandler.get(entity);
        } catch (Throwable e) {
            throw new RuntimeException(e);
        }
    }

    @SuppressWarnings("unchecked")
    public static <T> T getEntityType(Class<?> clazz) {
        try {
            Class<?> entityTypeClass = Class.forName("net.minecraft.world.entity.EntityType");
            String name = entityTypeClass.getName().concat("<").concat(clazz.getName()).concat(">");
            for (Field field : entityTypeClass.getFields()) {
                try {
                    if (field.getAnnotatedType().getType().getTypeName().equals(name))
                        return (T) field.get(null);
                } catch (IllegalAccessException e) {
                    e.printStackTrace();
                }
            }
        } catch (ClassNotFoundException e) {
            e.printStackTrace();
        }
        return null;
    }

}
