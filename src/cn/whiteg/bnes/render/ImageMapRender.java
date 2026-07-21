package cn.whiteg.bnes.render;

import cn.whiteg.bnes.buffmap.BuffMapConstructor;
import cn.whiteg.bnes.buffmap.ChunkConstructor;
import cn.whiteg.bnes.buffmap.NoneConstructor;
import cn.whiteg.bnes.packet.MapPatch;
import cn.whiteg.bnes.packet.MapUpdate;
import cn.whiteg.bnes.utils.CommonUtils;
import cn.whiteg.bnes.voicechat.VoiceChatAudioOut;
import org.bukkit.entity.Player;
import org.bukkit.map.MapCanvas;
import org.bukkit.map.MapRenderer;
import org.bukkit.map.MapView;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

public class ImageMapRender extends MapRenderer {
    public static Map<String, BuffMapConstructor> cacheMap = new WeakHashMap<>();
    private final BukkitRender handler;
    private final byte[] colors;
    private final int index;

    public ImageMapRender(BukkitRender handler, byte[] colors, int index) {
        super(false);
        this.handler = handler;
        this.colors = colors;
        this.index = index;
    }

    @Override
    public void render(MapView mapView, MapCanvas mapCanvas, Player player) {
        if (handler.isActive()) {
            if (handler.plugin.setting.activelyRenderEveryone) {
                handler.putObservers(player);
                final VoiceChatAudioOut audioOutInterface = handler.audioOutInterface;
                if (audioOutInterface != null && audioOutInterface.channelLost()) {
                    org.bukkit.util.Vector dir = new org.bukkit.util.Vector(player.getFacing().getModX(), player.getFacing().getModY(), player.getFacing().getModZ());
                    audioOutInterface.updateLoc(player.getLocation().add(dir));
                }
            } else {
                if (handler.playerInput.isPlaying(player)) return;
                String key = player.getName() + "#" + index;
                var buffer = cacheMap.computeIfAbsent(key, s -> handler.plugin.setting.sendFullFrame ? new NoneConstructor() : new ChunkConstructor(4));
                List<MapPatch> chunks = buffer.makeUpdate(colors);
                if (chunks != null) {
                    MapUpdate[] packets = new MapUpdate[chunks.size()];
                    for (int i = 0; i < chunks.size(); i++) {
                        packets[i] = new MapUpdate(index, (byte) 3, true, chunks.get(i));
                    }
                    handler.plugin.getMapPacketDispatcher().send(player, packets);
                }
            }

        } else {
            handler.lastRender = System.currentTimeMillis();
            int r = CommonUtils.RANDOM.nextInt(16383);
            int rx = r % 128, ry = r / 128;
            //noinspection removal
            if (mapCanvas.getPixel(rx, ry) == colors[r]) return;
            for (int i = 0; i < colors.length; i++) {
                int x = i % 128, y = i / 128;
                mapCanvas.setPixel(x, y, colors[i]);
            }
        }
    }
}
