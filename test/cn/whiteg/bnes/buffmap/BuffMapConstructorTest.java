package cn.whiteg.bnes.buffmap;

import cn.whiteg.bnes.packet.MapPatch;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class BuffMapConstructorTest {
    @Test
    void scanningConstructorProducesSmallestChangedRectangle() {
        ScanningConstructor constructor = new ScanningConstructor();
        byte[] frame = new byte[128 * 128];

        assertNull(constructor.makeUpdate(frame));
        frame[10 * 128 + 20] = 4;
        frame[12 * 128 + 23] = 5;

        MapPatch patch = onlyPatch(constructor.makeUpdate(frame));
        assertAll(
                () -> assertEquals(20, patch.x()),
                () -> assertEquals(10, patch.y()),
                () -> assertEquals(4, patch.width()),
                () -> assertEquals(3, patch.height()),
                () -> assertEquals(12, patch.colors().length)
        );
        assertNull(constructor.makeUpdate(frame));
    }

    @Test
    void chunkConstructorCopiesPixelsInMapRowOrder() {
        ChunkConstructor constructor = new ChunkConstructor(4);
        byte[] frame = new byte[128 * 128];
        frame[33 * 128 + 2] = 9;

        MapPatch patch = onlyPatch(constructor.makeUpdate(frame));
        assertAll(
                () -> assertEquals(0, patch.x()),
                () -> assertEquals(32, patch.y()),
                () -> assertEquals(32, patch.width()),
                () -> assertEquals(32, patch.height()),
                () -> assertEquals(9, patch.colors()[32 + 2])
        );
    }

    @Test
    void combinedConstructorEmitsAndThenCachesChangedRegion() {
        CAndSConstructor constructor = new CAndSConstructor(4);
        byte[] frame = new byte[128 * 128];
        frame[5 * 128 + 6] = 11;
        frame[7 * 128 + 9] = 12;

        MapPatch patch = onlyPatch(constructor.makeUpdate(frame));
        assertAll(
                () -> assertEquals(6, patch.x()),
                () -> assertEquals(5, patch.y()),
                () -> assertEquals(4, patch.width()),
                () -> assertEquals(3, patch.height()),
                () -> assertEquals(11, patch.colors()[0]),
                () -> assertEquals(12, patch.colors()[11])
        );
        assertNull(constructor.makeUpdate(frame));
    }

    @Test
    void fullFrameConstructorSnapshotsMutableRendererBuffer() {
        NoneConstructor constructor = new NoneConstructor();
        byte[] frame = new byte[128 * 128];
        frame[0] = 7;

        MapPatch patch = onlyPatch(constructor.makeUpdate(frame));
        frame[0] = 2;

        assertEquals(7, patch.colors()[0]);
        assertNotSame(frame, patch.colors());
    }

    @Test
    void mapPatchRejectsMalformedPayload() {
        assertThrows(IllegalArgumentException.class,
                () -> new MapPatch(127, 0, 2, 1, new byte[2]));
        assertThrows(IllegalArgumentException.class,
                () -> new MapPatch(0, 0, 2, 2, new byte[3]));
    }

    private static MapPatch onlyPatch(List<MapPatch> patches) {
        assertNotNull(patches);
        return assertDoesNotThrow(() -> {
            assertEquals(1, patches.size());
            return patches.get(0);
        });
    }
}
