package cn.whiteg.bnes.buffmap;

import cn.whiteg.bnes.packet.MapPatch;

import java.util.Collections;
import java.util.List;

public class NoneConstructor implements BuffMapConstructor {
    @Override
    public List<MapPatch> makeUpdate(byte[] bytes) {
        // The source is the live renderer buffer. Network writes may be
        // queued, so a full-frame update must own a stable snapshot.
        return Collections.singletonList(new MapPatch(0, 0, 128, 128, bytes.clone()));
    }

    @Override
    public byte[] getBuff() {
        return new byte[128 * 128];
    }
}
