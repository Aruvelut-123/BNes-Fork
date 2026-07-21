package cn.whiteg.bnes.packet;

import org.bukkit.entity.Player;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * Final fallback which uses Connection#send(Packet). It deliberately never
 * touches Connection#channel, because ProtocolLib may replace that channel
 * with a package-private proxy.
 */
final class NativeMapPacketSender implements MapPacketSender {
    private final NmsMapPacketFactory packetFactory;
    private final Method getHandle;
    private final Field listenerField;
    private final Field connectionField;
    private final Method sendPacket;

    NativeMapPacketSender() throws ReflectiveOperationException {
        packetFactory = new NmsMapPacketFactory();

        Class<?> craftPlayerClass = Class.forName("org.bukkit.craftbukkit.entity.CraftPlayer");
        Class<?> serverPlayerClass = Class.forName("net.minecraft.server.level.ServerPlayer");
        Class<?> connectionClass = Class.forName("net.minecraft.network.Connection");
        Class<?> packetClass = Class.forName("net.minecraft.network.protocol.Packet");

        getHandle = craftPlayerClass.getMethod("getHandle");
        listenerField = serverPlayerClass.getField("connection");
        connectionField = listenerField.getType().getField("connection");
        sendPacket = connectionClass.getMethod("send", packetClass);
    }

    @Override
    public String name() {
        return "native NMS";
    }

    @Override
    public void send(Player player, MapUpdate[] updates) throws ReflectiveOperationException {
        Object serverPlayer = getHandle.invoke(player);
        Object packetListener = listenerField.get(serverPlayer);
        Object connection = connectionField.get(packetListener);
        if (connection == null) {
            throw new IllegalStateException("Player network connection is unavailable");
        }

        for (MapUpdate update : updates) {
            sendPacket.invoke(connection, packetFactory.create(update));
        }
    }
}
