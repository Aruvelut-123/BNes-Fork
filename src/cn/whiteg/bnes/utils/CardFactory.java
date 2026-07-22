package cn.whiteg.bnes.utils;

import cn.whiteg.bnes.BNes;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

public final class CardFactory {
    private final BNes plugin;
    private final File dir;
    private final NamespacedKey markerKey;
    private final NamespacedKey romKey;

    public CardFactory(BNes plugin, File dir) {
        this.plugin = plugin;
        this.dir = dir;
        markerKey = new NamespacedKey(plugin, "cartridge");
        romKey = new NamespacedKey(plugin, "rom_file");
    }

    public ItemStack makeCard(String fileName) {
        ItemStack item = new ItemStack(plugin.setting.cardItem);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(displayName(fileName));
        meta.setLore(plugin.lang.list("menu.cartridge-lore", "file", fileName,
                "price", plugin.setting.cartridgePrice));
        if (plugin.setting.cardCustomModelData > 0) meta.setCustomModelData(plugin.setting.cardCustomModelData);
        meta.getPersistentDataContainer().set(markerKey, PersistentDataType.BYTE, (byte) 1);
        meta.getPersistentDataContainer().set(romKey, PersistentDataType.STRING, fileName);
        item.setItemMeta(meta);
        return item;
    }

    public File readCard(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return null;
        ItemMeta meta = item.getItemMeta();
        String name = meta.getPersistentDataContainer().get(romKey, PersistentDataType.STRING);
        if (!meta.getPersistentDataContainer().has(markerKey, PersistentDataType.BYTE)) {
            // Pre-1.2 compatibility: old cards used model data 1 and a one-line lore.
            List<String> lore = meta.getLore();
            if (!meta.hasCustomModelData() || meta.getCustomModelData() != 1 || lore == null || lore.size() != 1) return null;
            name = lore.get(0);
        }
        if (name == null) return null;
        try {
            File candidate = new File(dir, name).getCanonicalFile();
            if (!candidate.toPath().startsWith(dir.getCanonicalFile().toPath()) || !candidate.isFile()) return null;
            return candidate;
        } catch (IOException e) {
            return null;
        }
    }

    public boolean isCard(ItemStack item) { return readCard(item) != null; }
    public String displayName(String fileName) {
        String clean = new File(fileName).getName();
        int dot = clean.lastIndexOf('.');
        return dot > 0 ? clean.substring(0, dot) : clean;
    }
    public String removeFormat(String fileName) { return displayName(fileName); }

    public int getCardNumber() { return romFiles().size(); }

    public List<ItemStack> getCardItems(int page, int number) {
        List<File> files = romFiles();
        int from = page * number;
        if (from < 0 || from >= files.size()) return Collections.emptyList();
        int to = Math.min(from + number, files.size());
        List<ItemStack> result = new ArrayList<>(to - from);
        for (int i = from; i < to; i++) result.add(makeCard(files.get(i).getName()));
        return result;
    }

    public List<String> romNames() {
        return romFiles().stream().map(File::getName).toList();
    }

    private List<File> romFiles() {
        File[] files = dir.listFiles(file -> file.isFile() && file.getName().toLowerCase().endsWith(".nes"));
        if (files == null) return Collections.emptyList();
        Arrays.sort(files, Comparator.comparing(File::getName, String.CASE_INSENSITIVE_ORDER));
        return Arrays.asList(files);
    }

    public static boolean hasInesHeader(byte[] data) {
        return data != null && data.length >= 16 && data[0] == 'N' && data[1] == 'E' && data[2] == 'S' && data[3] == 0x1A;
    }
}
