package cn.whiteg.bnes.packet;

/**
 * A complete outbound map update, independent of NMS and packet libraries.
 */
public record MapUpdate(int mapId, byte scale, boolean locked, MapPatch patch) {
}
