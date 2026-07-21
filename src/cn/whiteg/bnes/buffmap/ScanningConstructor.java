package cn.whiteg.bnes.buffmap;

import java.lang.reflect.Constructor;
import java.util.Collections;
import java.util.List;

public class ScanningConstructor implements BuffMapConstructor {
    byte[] buff = new byte[16384];
    private static Constructor<?> mapPatchCtor;

    static {
        try {
            Class<?> cls = Class.forName("net.minecraft.world.level.saveddata.maps.MapItemSavedData$MapPatch");
            mapPatchCtor = cls.getConstructor(int.class, int.class, int.class, int.class, byte[].class);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public ScanningConstructor() {
    }

    @Override
    public List<?> makeUpdate(byte[] bytes) {
        int mw = 128, mh = 128, mx = 0, my = -1;
        loop:
        for (int y = 0; y < mh; y++) {
            for (int x = 0; x < 128; x++) {
                int index = (y * 128) + x;
                if (bytes[index] != buff[index]) {
                    mh -= y;
                    my = y;
                    break loop;
                }
            }
        }
        if (my == -1) {
            return null;
        }
        loop:
        for (int y = 127; y > my; y--) {
            for (int x = 0; x < 128; x++) {
                int index = (y * 128) + x;
                if (bytes[index] != buff[index]) {
                    mh -= (127 - y);
                    break loop;
                }
            }
        }
        int eh = my + mh;
        loop:
        for (int x = 0; x < 128; x++) {
            for (int y = my; y < eh; y++) {
                int index = (y * 128) + x;
                if (bytes[index] != buff[index]) {
                    mw -= x;
                    mx += x;
                    break loop;
                }
            }
        }
        loop:
        for (int x = 127; x >= 0; x--) {
            for (int y = my; y < eh; y++) {
                int index = (y * 128) + x;
                if (bytes[index] != buff[index]) {
                    mw -= (127 - x);
                    break loop;
                }
            }
        }
        System.arraycopy(bytes, 0, buff, 0, bytes.length);
        if (mh < 128 || mw < 128) {
            var rectangle = new byte[mw * mh];
            for (int y = 0; y < mh; y++) {
                for (int x = 0; x < mw; x++) {
                    rectangle[y * mw + x] = bytes[(my + y) * 128 + x + mx];
                }
            }
            try {
                return Collections.singletonList(mapPatchCtor.newInstance(mx, my, mw, mh, rectangle));
            } catch (Exception e) {
                return null;
            }
        }
        try {
            return Collections.singletonList(mapPatchCtor.newInstance(0, 0, 128, 128, bytes));
        } catch (Exception e) {
            return null;
        }
    }

    @Override
    public byte[] getBuff() {
        return buff;
    }
}
