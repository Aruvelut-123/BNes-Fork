package cn.whiteg.bnes;

import cn.whiteg.bnes.render.BukkitRender;
import cn.whiteg.bnes.utils.SchedulerUtil;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class SaveManager implements AutoCloseable {
    private final BNes plugin;
    private final File root;
    private final ExecutorService executor;
    private final NamespacedKey marker;
    private final NamespacedKey owner;
    private final NamespacedKey rom;
    private final NamespacedKey timestamp;
    private final NamespacedKey payload;
    private final NamespacedKey menuPath;

    public SaveManager(BNes plugin, File root) {
        this.plugin = plugin;
        this.root = root;
        if (!root.exists() && !root.mkdirs()) plugin.getLogger().warning("Unable to create saves directory");
        executor = Executors.newSingleThreadExecutor(r -> {
            Thread thread = new Thread(r, "BNes-Saves");
            thread.setDaemon(true);
            return thread;
        });
        marker = new NamespacedKey(plugin, "save_item");
        owner = new NamespacedKey(plugin, "save_owner");
        rom = new NamespacedKey(plugin, "save_rom");
        timestamp = new NamespacedKey(plugin, "save_time");
        payload = new NamespacedKey(plugin, "save_data");
        menuPath = new NamespacedKey(plugin, "save_menu_path");
    }

    public void saveAsync(Player player, BukkitRender render) {
        UUID id = player.getUniqueId();
        String playerName = player.getName();
        executor.execute(() -> {
            String romName = render.getRomFileName();
            if (romName == null || render.getRomFileName().equals(plugin.NON_CARD.getName())) return;
            try {
                byte[] data = render.saveState();
                long now = System.currentTimeMillis();
                File playerDir = new File(root, id.toString());
                if (!playerDir.exists() && !playerDir.mkdirs()) throw new IOException("cannot create player save directory");
                File save = new File(playerDir, now + "_" + safe(romName) + ".nst");
                Files.write(save.toPath(), data);
                prune(playerDir);
                plugin.getLogger().info("[Save] " + playerName + " saved " + romName + " to " + save.getName());
                SchedulerUtil.run(player, plugin, () -> player.sendMessage(plugin.lang.message("save.created", "rom", romName)));
            } catch (Exception e) {
                plugin.getLogger().warning("[Save] Failed for " + playerName + ": " + e.getMessage());
                SchedulerUtil.run(player, plugin, () -> player.sendMessage(plugin.lang.message("save.failed", "error", e.getMessage())));
            }
        });
    }

    private void prune(File playerDir) {
        List<File> entries = listFiles(playerDir);
        for (int i = plugin.setting.maxSaves; i < entries.size(); i++) {
            try { Files.deleteIfExists(entries.get(i).toPath()); }
            catch (IOException e) { plugin.getLogger().warning("Unable to prune " + entries.get(i)); }
        }
    }

    public List<SaveEntry> list(Player player) {
        File dir = new File(root, player.getUniqueId().toString());
        List<SaveEntry> result = new ArrayList<>();
        for (File file : listFiles(dir)) {
            String name = file.getName();
            int split = name.indexOf('_');
            int suffix = name.lastIndexOf(".nst");
            if (split < 1 || suffix <= split) continue;
            try {
                long time = Long.parseLong(name.substring(0, split));
                String romName = new String(Base64.getUrlDecoder().decode(name.substring(split + 1, suffix)), StandardCharsets.UTF_8);
                result.add(new SaveEntry(file, romName, time));
            } catch (NumberFormatException ignored) { }
        }
        return result;
    }

    private List<File> listFiles(File dir) {
        File[] files = dir.listFiles(f -> f.isFile() && f.getName().endsWith(".nst"));
        if (files == null) return new ArrayList<>();
        List<File> result = new ArrayList<>(List.of(files));
        result.sort(Comparator.comparingLong(File::lastModified).reversed());
        return result;
    }

    public ItemStack menuItem(Player player, SaveEntry entry) {
        ItemStack item = makeItem(player.getUniqueId(), player.getName(), entry.rom(), entry.time(), read(entry.file()));
        ItemMeta meta = item.getItemMeta();
        meta.setLore(plugin.lang.list("menu.save-lore", "rom", entry.rom(), "time", format(entry.time())));
        meta.getPersistentDataContainer().set(menuPath, PersistentDataType.STRING, entry.file().getName());
        item.setItemMeta(meta);
        return item;
    }

    public ItemStack downloadItem(Player player, ItemStack menuItem) {
        PersistentDataContainer pdc = menuItem.getItemMeta().getPersistentDataContainer();
        String name = pdc.get(menuPath, PersistentDataType.STRING);
        if (name == null) return null;
        File file = safePlayerFile(player, name);
        if (!file.isFile()) return null;
        String romName = pdc.get(rom, PersistentDataType.STRING);
        Long time = pdc.get(timestamp, PersistentDataType.LONG);
        return makeItem(player.getUniqueId(), player.getName(), romName, time == null ? file.lastModified() : time, read(file));
    }

    private ItemStack makeItem(UUID ownerId, String ownerName, String romName, long time, byte[] data) {
        ItemStack item = new ItemStack(plugin.setting.saveItem);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(plugin.lang.text("items.save-name", "rom", romName));
        meta.setLore(plugin.lang.list("items.save-lore", "owner", ownerName, "time", format(time)));
        if (plugin.setting.saveCustomModelData > 0) meta.setCustomModelData(plugin.setting.saveCustomModelData);
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        pdc.set(marker, PersistentDataType.BYTE, (byte) 1);
        pdc.set(owner, PersistentDataType.STRING, ownerId.toString());
        pdc.set(rom, PersistentDataType.STRING, romName == null ? "unknown.nes" : romName);
        pdc.set(timestamp, PersistentDataType.LONG, time);
        pdc.set(payload, PersistentDataType.BYTE_ARRAY, data);
        item.setItemMeta(meta);
        return item;
    }

    public boolean isSave(ItemStack item) {
        return item != null && item.hasItemMeta() && item.getItemMeta().getPersistentDataContainer().has(marker, PersistentDataType.BYTE);
    }

    public boolean load(Player player, ItemStack item, BukkitRender render) {
        if (!isSave(item)) return false;
        PersistentDataContainer pdc = item.getItemMeta().getPersistentDataContainer();
        String ownerId = pdc.get(owner, PersistentDataType.STRING);
        String romName = pdc.get(rom, PersistentDataType.STRING);
        byte[] data = pdc.get(payload, PersistentDataType.BYTE_ARRAY);
        if (!plugin.setting.saveShared && !player.getUniqueId().toString().equals(ownerId)) {
            player.sendMessage(plugin.lang.message("save.not-owner"));
            return true;
        }
        if (romName == null || !romName.equalsIgnoreCase(render.getRomFileName())) {
            player.sendMessage(plugin.lang.message("save.wrong-rom", "rom", romName));
            return true;
        }
        try {
            if (data == null || data.length == 0) throw new IOException("empty save payload");
            render.restoreState(data);
            player.sendMessage(plugin.lang.message("save.loaded"));
            plugin.getLogger().info("[Save] " + player.getName() + " loaded item for " + romName);
        } catch (Exception e) {
            player.sendMessage(plugin.lang.message("save.load-failed", "error", e.getMessage()));
        }
        return true;
    }

    public boolean delete(Player player, ItemStack menuItem) {
        String name = menuItem.getItemMeta().getPersistentDataContainer().get(menuPath, PersistentDataType.STRING);
        if (name == null) return false;
        try { return Files.deleteIfExists(safePlayerFile(player, name).toPath()); }
        catch (IOException e) { return false; }
    }

    private File safePlayerFile(Player player, String name) {
        return new File(new File(root, player.getUniqueId().toString()), new File(name).getName());
    }
    private byte[] read(File file) { try { return Files.readAllBytes(file.toPath()); } catch (IOException e) { return new byte[0]; } }
    private String safe(String value) { return Base64.getUrlEncoder().withoutPadding().encodeToString(value.getBytes(StandardCharsets.UTF_8)); }
    private String format(long time) { return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date(time)); }
    @Override public void close() { executor.shutdownNow(); }
    public record SaveEntry(File file, String rom, long time) { }
}
