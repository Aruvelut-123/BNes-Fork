package cn.whiteg.bnes.packet;

import java.lang.reflect.Constructor;
import java.util.Optional;

final class NmsMapPacketFactory {
    private final Constructor<?> mapIdConstructor;
    private final Constructor<?> mapPatchConstructor;
    private final Constructor<?> mapPacketConstructor;

    NmsMapPacketFactory() throws ReflectiveOperationException {
        Class<?> mapIdClass = Class.forName("net.minecraft.world.level.saveddata.maps.MapId");
        Class<?> mapPatchClass = Class.forName(
                "net.minecraft.world.level.saveddata.maps.MapItemSavedData$MapPatch");
        Class<?> packetClass = Class.forName(
                "net.minecraft.network.protocol.game.ClientboundMapItemDataPacket");

        mapIdConstructor = mapIdClass.getConstructor(int.class);
        mapPatchConstructor = mapPatchClass.getConstructor(
                int.class, int.class, int.class, int.class, byte[].class);
        mapPacketConstructor = packetClass.getConstructor(
                mapIdClass, byte.class, boolean.class, Optional.class, Optional.class);
    }

    Object create(MapUpdate update) throws ReflectiveOperationException {
        MapPatch patch = update.patch();
        Object mapId = mapIdConstructor.newInstance(update.mapId());
        Object mapPatch = mapPatchConstructor.newInstance(
                patch.x(), patch.y(), patch.width(), patch.height(), patch.colors());
        return mapPacketConstructor.newInstance(
                mapId, update.scale(), update.locked(), Optional.empty(), Optional.of(mapPatch));
    }
}
