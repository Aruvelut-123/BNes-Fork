package cn.whiteg.bnes.packet;

import cn.whiteg.bnes.BNes;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.InvocationTargetException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Level;

/**
 * Chooses the best installed packet backend and permanently falls through to
 * the next one if that backend cannot send on this server version.
 */
public final class MapPacketDispatcher {
    private static final String PACKET_EVENTS_SENDER =
            "cn.whiteg.bnes.packet.PacketEventsMapPacketSender";
    private static final String PROTOCOL_LIB_SENDER =
            "cn.whiteg.bnes.packet.ProtocolLibMapPacketSender";

    private final BNes plugin;
    private final List<MapPacketSender> senders;
    private final AtomicInteger activeSender = new AtomicInteger();

    public MapPacketDispatcher(BNes plugin) {
        this.plugin = plugin;
        List<MapPacketSender> available = new ArrayList<>(3);

        if (isPluginEnabled("packetevents")) {
            addOptional(available, PACKET_EVENTS_SENDER, "PacketEvents");
        }
        if (isPluginEnabled("ProtocolLib")) {
            addOptional(available, PROTOCOL_LIB_SENDER, "ProtocolLib");
        }
        try {
            available.add(new NativeMapPacketSender());
        } catch (ReflectiveOperationException exception) {
            plugin.getLogger().log(Level.SEVERE,
                    "Native map packet sender is not compatible with this server", exception);
        }

        if (available.isEmpty()) {
            throw new IllegalStateException("No compatible map packet sender is available");
        }
        senders = List.copyOf(available);
        plugin.getLogger().info("Map packet backend: " + senders.get(0).name()
                + formatFallbacks(senders));
    }

    public void sendMap(Player player, int mapId, byte[] colors) {
        // Full-map buffers are shared with the renderer and keep changing, so
        // snapshot them before a network backend queues the packet.
        MapPatch patch = new MapPatch(0, 0, 128, 128, colors.clone());
        send(player, new MapUpdate(mapId, (byte) 3, true, patch));
    }

    public void send(Player player, MapUpdate... updates) {
        if (player == null || !player.isOnline() || updates.length == 0) {
            return;
        }

        int start = activeSender.get();
        for (int index = start; index < senders.size(); index++) {
            MapPacketSender sender = senders.get(index);
            try {
                sender.send(player, updates);
                activeSender.accumulateAndGet(index, Math::max);
                return;
            } catch (VirtualMachineError fatal) {
                throw fatal;
            } catch (Exception | LinkageError failure) {
                int next = index + 1;
                if (activeSender.compareAndSet(index, next)) {
                    String nextName = next < senders.size() ? senders.get(next).name() : "none";
                    plugin.getLogger().log(Level.WARNING,
                            "Map packet backend " + sender.name() + " failed; falling back to "
                                    + nextName + ": " + rootMessage(failure));
                    if (plugin.setting != null && plugin.setting.DEBUG) {
                        plugin.getLogger().log(Level.WARNING, "Packet backend failure details", failure);
                    }
                }
            }
        }
    }

    public String getActiveBackendName() {
        int index = activeSender.get();
        return index < senders.size() ? senders.get(index).name() : "none";
    }

    private boolean isPluginEnabled(String name) {
        for (Plugin candidate : plugin.getServer().getPluginManager().getPlugins()) {
            if (candidate.getName().equalsIgnoreCase(name)) {
                return candidate.isEnabled();
            }
        }
        return false;
    }

    private void addOptional(List<MapPacketSender> available, String className, String backendName) {
        try {
            Class<?> senderClass = Class.forName(className, true, getClass().getClassLoader());
            available.add((MapPacketSender) senderClass.getDeclaredConstructor().newInstance());
        } catch (InvocationTargetException exception) {
            logUnavailable(backendName, exception.getCause() == null ? exception : exception.getCause());
        } catch (ReflectiveOperationException | LinkageError exception) {
            logUnavailable(backendName, exception);
        }
    }

    private void logUnavailable(String backendName, Throwable failure) {
        plugin.getLogger().warning(backendName + " is installed but its map packet backend could not start: "
                + rootMessage(failure));
    }

    private static String formatFallbacks(List<MapPacketSender> senders) {
        if (senders.size() == 1) {
            return "";
        }
        return " (fallbacks: " + senders.subList(1, senders.size()).stream()
                .map(MapPacketSender::name).reduce((left, right) -> left + " -> " + right).orElse("") + ")";
    }

    private static String rootMessage(Throwable failure) {
        Throwable root = failure;
        while (root.getCause() != null && root.getCause() != root) {
            root = root.getCause();
        }
        String message = root.getMessage();
        return root.getClass().getSimpleName() + (message == null ? "" : ": " + message);
    }
}
