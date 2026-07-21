package cn.whiteg.bnes.buffmap;

import cn.whiteg.bnes.packet.MapPatch;

import java.util.List;

public interface BuffMapConstructor {
    List<MapPatch> makeUpdate(byte[] bytes);

    byte[] getBuff();
}
