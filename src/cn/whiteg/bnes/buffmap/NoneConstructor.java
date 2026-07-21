package cn.whiteg.bnes.buffmap;

import java.lang.reflect.Constructor;
import java.util.Collections;
import java.util.List;

public class NoneConstructor implements BuffMapConstructor {
    private static Constructor<?> mapPatchCtor;

    static {
        try {
            Class<?> cls = Class.forName("net.minecraft.world.level.saveddata.maps.MapItemSavedData$MapPatch");
            mapPatchCtor = cls.getConstructor(int.class, int.class, int.class, int.class, byte[].class);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    @Override
    public List<?> makeUpdate(byte[] bytes) {
        try {
            return Collections.singletonList(mapPatchCtor.newInstance(0, 0, 128, 128, bytes));
        } catch (Exception e) {
            return null;
        }
    }

    @Override
    public byte[] getBuff() {
        return new byte[128 * 128];
    }
}
