package cn.whiteg.bnes.packet;

/**
 * A rectangular update inside a 128x128 Minecraft map.
 */
public record MapPatch(int x, int y, int width, int height, byte[] colors) {
    public MapPatch {
        if (x < 0 || y < 0 || width <= 0 || height <= 0
                || x + width > 128 || y + height > 128) {
            throw new IllegalArgumentException("Invalid map patch: " + x + "," + y
                    + " " + width + "x" + height);
        }
        if (colors == null || colors.length != width * height) {
            throw new IllegalArgumentException("Map patch contains an invalid color array");
        }
    }
}
