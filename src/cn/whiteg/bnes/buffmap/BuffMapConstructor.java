package cn.whiteg.bnes.buffmap;

import java.util.List;

public interface BuffMapConstructor {
    List<?> makeUpdate(byte[] bytes);

    byte[] getBuff();
}
