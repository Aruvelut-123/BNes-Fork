package cn.whiteg.bnes.commands;

import cn.whiteg.bnes.BNes;
import cn.whiteg.bnes.common.HasCommandInterface;
import cn.whiteg.bnes.utils.CardFactory;
import cn.whiteg.bnes.utils.SchedulerUtil;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.time.Duration;
import java.util.List;

public class card extends HasCommandInterface {
    private static final int MAX_ROM_BYTES = 16 * 1024 * 1024;
    private final BNes plugin;
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10))
            .followRedirects(HttpClient.Redirect.NORMAL).build();
    public card(BNes plugin) { this.plugin = plugin; }

    @Override public boolean executo(CommandSender sender, Command cmd, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(plugin.lang.message("commands.player-only"));
            return false;
        }
        if (args.length == 0) {
            sender.sendMessage(getDescription());
            return false;
        }
        String value = args[0];
        if (value.startsWith("https://") || value.startsWith("http://")) return download(player, value);
        java.io.File file = new java.io.File(plugin.romDir, new java.io.File(value).getName());
        if (!file.isFile()) {
            player.sendMessage(plugin.lang.message("commands.card.missing", "name", value));
            return false;
        }
        plugin.getPlayerNms().addInvOrDrop(player.getInventory(), plugin.getCardFactory().makeCard(file.getName()));
        player.sendMessage(plugin.lang.message("commands.card.received", "name", file.getName()));
        return true;
    }

    private boolean download(Player player, String value) {
        URI uri;
        try { uri = URI.create(value); }
        catch (IllegalArgumentException e) {
            player.sendMessage(plugin.lang.message("commands.card.download-failed", "error", e.getMessage()));
            return false;
        }
        String path = uri.getPath();
        String name = new java.io.File(path == null ? "download.nes" : path).getName();
        if (name.isBlank()) name = "download.nes";
        if (!name.toLowerCase().endsWith(".nes")) name += ".nes";
        final String fileName = name;
        player.sendMessage(plugin.lang.message("commands.card.downloading"));
        HttpRequest request = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(30))
                .header("User-Agent", "BNes-Fork/1.2.0").GET().build();
        client.sendAsync(request, HttpResponse.BodyHandlers.ofByteArray()).thenAccept(response -> {
            try {
                byte[] data = response.body();
                if (response.statusCode() / 100 != 2) throw new IllegalStateException("HTTP " + response.statusCode());
                if (data.length > MAX_ROM_BYTES) throw new IllegalStateException("ROM exceeds 16 MiB");
                if (!CardFactory.hasInesHeader(data)) throw new IllegalStateException("not an iNES/NES 2.0 ROM");
                java.io.File target = new java.io.File(plugin.romDir, fileName);
                Files.write(target.toPath(), data);
                plugin.getLogger().info("[Cartridge] " + player.getName() + " downloaded " + uri + " as " + fileName);
                SchedulerUtil.run(player, plugin, () -> {
                    plugin.getPlayerNms().addInvOrDrop(player.getInventory(), plugin.getCardFactory().makeCard(fileName));
                    player.sendMessage(plugin.lang.message("commands.card.downloaded", "name", fileName));
                });
            } catch (Exception e) {
                plugin.getLogger().warning("[Cartridge] Download failed: " + e.getMessage());
                SchedulerUtil.run(player, plugin, () -> player.sendMessage(plugin.lang.message("commands.card.download-failed", "error", e.getMessage())));
            }
        }).exceptionally(error -> {
            SchedulerUtil.run(player, plugin, () -> player.sendMessage(plugin.lang.message("commands.card.download-failed", "error", error.getMessage())));
            return null;
        });
        return true;
    }

    @Override public List<String> complete(CommandSender sender, Command cmd, String label, String[] args) {
        return getMatches(args, plugin.getCardFactory().romNames());
    }
    @Override public String getDescription() { return plugin.lang.text("commands.card.description"); }
}
