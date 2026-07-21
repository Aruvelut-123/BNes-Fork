package cn.whiteg.bnes.packet;

import org.bukkit.entity.Player;

interface MapPacketSender {
    String name();

    void send(Player player, MapUpdate[] updates) throws Exception;
}
