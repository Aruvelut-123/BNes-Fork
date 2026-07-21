package cn.whiteg.bnes.buffmap;

import cn.whiteg.bnes.packet.MapPatch;

import java.util.ArrayList;
import java.util.List;

public class ChunkConstructor implements BuffMapConstructor {
    private final int number;
    private final int width;
    byte[] buff = new byte[16384];
    public ChunkConstructor(int size) {
        double dValue = 128d / size;
        this.width = (int) dValue;
        if (dValue != width) throw new IllegalArgumentException("invalid size:" + size + "");
        this.number = size * size;
    }

    @SuppressWarnings("SuspiciousNameCombination")
    @Override
    public List<MapPatch> makeUpdate(byte[] bytes) {
        var chunks = new ArrayList<MapPatch>(number);
        for (int mod_x = 0; mod_x < 128; mod_x += width) {
            for (int mod_y = 0; mod_y < 128; mod_y += width) {
                int end_x = mod_x + width, end_y = mod_y + width;
                loop:
                for (int y = mod_y; y < end_y; y++) {
                    int line = y * 128;
                    for (int x = mod_x; x < end_x; x++) {
                        int index = line + x;
                        if (bytes[index] != buff[index]) {
                            var rectangle = new byte[width * width];
                            for (x = 0; x < width; x++) {
                                for (y = 0; y < width; y++) {
                                    rectangle[y * width + x] = bytes[(mod_y + y) * 128 + x + mod_x];
                                }
                            }
                            chunks.add(new MapPatch(mod_x, mod_y, width, width, rectangle));
                            break loop;
                        }
                    }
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
}
