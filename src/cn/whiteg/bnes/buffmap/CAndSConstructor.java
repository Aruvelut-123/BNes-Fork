package cn.whiteg.bnes.buffmap;

import java.lang.ref.WeakReference;
import java.lang.reflect.Constructor;
import java.util.ArrayList;
import java.util.List;

public class CAndSConstructor implements BuffMapConstructor {
    private final int number;
    private final int width;
    byte[] buff = new byte[16384];
    WeakReference<List<Object>> tmpList = new WeakReference<>(null);
    private static Constructor<?> mapPatchCtor;

    static {
        try {
            Class<?> cls = Class.forName("net.minecraft.world.level.saveddata.maps.MapItemSavedData$MapPatch");
            mapPatchCtor = cls.getConstructor(int.class, int.class, int.class, int.class, byte[].class);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public CAndSConstructor(int size) {
        double dValue = 128d / size;
        this.width = (int) dValue;
        if (dValue != width) throw new IllegalArgumentException("invalid size:" + size + "");
        this.number = size * size;
    }

    @SuppressWarnings("SuspiciousNameCombination")
    @Override
    public List<?> makeUpdate(byte[] bytes) {
        var chunks = getTmpList(number);
        for (int start_x = 0; start_x < 128; start_x += width) {
            for (int start_y = 0; start_y < 128; start_y += width) {
                int m_x = start_x, m_y = -1, end_x = start_x + width - 1, end_y = start_y + width - 1;
                loop:
                for (int y = start_y; y <= end_y; y++) {
                    for (int x = start_x; x <= end_x; x++) {
                        int index = y * 128 + x;
                        if (bytes[index] != buff[index]) {
                            m_y = y;
                            break loop;
                        }
                    }
                }
                if (m_y == -1) continue;
                loop:
                for (int y = end_y; y >= m_y; y--) {
                    for (int x = m_x; x <= end_x; x++) {
                        int index = (y * 128) + x;
                        if (bytes[index] != buff[index]) {
                            end_y = y;
                            break loop;
                        }
                    }
                }
                loop:
                for (int x = m_x; x <= end_x; x++) {
                    for (int y = m_y; y <= end_y; y++) {
                        int index = (y * 128) + x;
                        if (bytes[index] != buff[index]) {
                            m_x = x;
                            break loop;
                        }
                    }
                }
                loop:
                for (int x = end_x; x >= m_x; x--) {
                    for (int y = m_y; y <= end_y; y++) {
                        int index = (y * 128) + x;
                        if (bytes[index] != buff[index]) {
                            end_x = x;
                            break loop;
                        }
                    }
                }
                int w = end_x - m_x + 1, h = end_y - m_y + 1;
                var rectangle = new byte[w * h];
                for (int x = 0; x < w; x++) {
                    for (int y = 0; y < h; y++) {
                        int px = x + m_x, py = y + m_y;
                        rectangle[y * w + x] = bytes[py * 128 + px];
                    }
                }
                try {
                    chunks.add(mapPatchCtor.newInstance(m_x, m_y, w, h, rectangle));
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }
        }
        if (chunks.isEmpty()) return null;
        System.arraycopy(bytes, 0, buff, 0, bytes.length);
        return chunks;
    }

    @Override
    public byte[] getBuff() {
        return buff;
    }

    List<Object> getTmpList(int initialCapacity) {
        List<Object> list = tmpList.get();
        if (list == null) {
            list = new ArrayList<>(initialCapacity);
            tmpList = new WeakReference<>(list);
        } else {
            list.clear();
        }
        return list;
    }
}
