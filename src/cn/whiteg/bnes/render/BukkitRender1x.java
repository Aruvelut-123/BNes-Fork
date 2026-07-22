package cn.whiteg.bnes.render;

import cn.whiteg.bnes.BNes;
import cn.whiteg.bnes.utils.MapUtils;

public class BukkitRender1x extends BukkitRender {

    //单个地图的实例
    public BukkitRender1x(String name,BNes plugin) {
        super(name,plugin);
        size = 1;
    }

    @Override
    public void updateFrame(int[] frame, int width, int height) {
        for (int x = 0; x < 128; x++) {
            for (int y = 0; y < 128; y++) {
                int index = (y * 2) * width + x * 2;
                if (index >= frame.length) continue;
                colors[0][y * 128 + x] = MapUtils.matchColor(frame[index] & 0xFFFFFF);
            }
        }
        renderFps.draw();
    }
}
