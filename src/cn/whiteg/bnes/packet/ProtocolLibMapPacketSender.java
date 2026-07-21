package cn.whiteg.bnes.packet;

import com.comphenix.protocol.ProtocolLibrary;
import com.comphenix.protocol.ProtocolManager;
import com.comphenix.protocol.events.PacketContainer;
import org.bukkit.entity.Player;

final class ProtocolLibMapPacketSender implements MapPacketSender {
    private final ProtocolManager protocolManager;
    private final NmsMapPacketFactory packetFactory;

    ProtocolLibMapPacketSender() throws ReflectiveOperationException {
        protocolManager = ProtocolLibrary.getProtocolManager();
        packetFactory = new NmsMapPacketFactory();
    }

    @Override
    public String name() {
        return "ProtocolLib";
    }

    @Override
    public void send(Player player, MapUpdate[] updates) throws ReflectiveOperationException {
        for (MapUpdate update : updates) {
            PacketContainer packet = PacketContainer.fromPacket(packetFactory.create(update));
            protocolManager.sendServerPacket(player, packet, false);
        }
    }
}
