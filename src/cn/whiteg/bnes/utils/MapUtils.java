package cn.whiteg.bnes.utils;

import it.unimi.dsi.fastutil.ints.Int2ByteOpenHashMap;
import org.bukkit.map.MapPalette;
import org.bukkit.map.MapView;

import java.awt.*;
import java.lang.reflect.Field;
import java.util.Collections;
import java.util.Map;

public class MapUtils {
    public static Map<Integer, Byte> colorCacheMap = Collections.synchronizedMap(new Int2ByteOpenHashMap(64));
    static Field getWorldMapField = null;
    static Field getBytesField;
    private static Class<?> mapItemSavedDataClass;

    static {
        try {
            mapItemSavedDataClass = Class.forName("net.minecraft.world.level.saveddata.maps.MapItemSavedData");
            for (Field field : mapItemSavedDataClass.getDeclaredFields()) {
                Class<?> type = field.getType();
                if (type.isArray() && type.getComponentType().equals(byte.class)) {
                    field.setAccessible(true);
                    getBytesField = field;
                    break;
                }
            }
            final Field field = MapPalette.class.getDeclaredField("colors");
            field.setAccessible(true);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public static Object getWorldMap(MapView mapView) {
        if (getWorldMapField == null) {
            findField:
            {
                for (Field field : mapView.getClass().getDeclaredFields()) {
                    if (mapItemSavedDataClass != null && mapItemSavedDataClass.isAssignableFrom(field.getType())) {
                        field.setAccessible(true);
                        getWorldMapField = field;
                        break findField;
                    }
                }
                throw new RuntimeException("cant find WorldMap field!");
            }
        }

        try {
            return getWorldMapField.get(mapView);
        } catch (IllegalAccessException e) {
            throw new RuntimeException(e);
        }
    }

    public static byte[] getBytes(Object worldMap) {
        try {
            return (byte[]) getBytesField.get(worldMap);
        } catch (Exception e) {
            e.printStackTrace();
            return new byte[128 * 128];
        }
    }

    public static byte[] getBytes(MapView mapView) {
        return getBytes(getWorldMap(mapView));
    }

    @SuppressWarnings("removal")
    public static byte matchColor(int color) {
        return colorCacheMap.computeIfAbsent(color, integer -> MapPalette.matchColor(new Color(color)));
    }

    public static byte[] matchColors(int[] colors) {
        byte[] bytes = new byte[colors.length];
        for (int i = 0; i < bytes.length; i++) {
            bytes[i] = matchColor(colors[i]);
        }
        return bytes;
    }
}
