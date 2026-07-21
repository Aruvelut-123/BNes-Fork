package cn.whiteg.bnes.packet;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerMapData;
import org.bukkit.entity.Player;

final class PacketEventsMapPacketSender implements MapPacketSender {
    @Override
    public String name() {
        return "PacketEvents";
    }

    @Override
    public void send(Player player, MapUpdate[] updates) {
        for (MapUpdate update : updates) {
            MapPatch patch = update.patch();
            var packet = new WrapperPlayServerMapData(
                    update.mapId(), update.scale(), false, update.locked(), null,
                    patch.width(), patch.height(), patch.x(), patch.y(), patch.colors());
            PacketEvents.getAPI().getPlayerManager().sendPacket(player, packet);
        }
    }
}
