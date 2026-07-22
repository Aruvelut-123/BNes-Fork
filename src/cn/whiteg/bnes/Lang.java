package cn.whiteg.bnes;

import org.bukkit.ChatColor;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

public final class Lang {
    private final BNes plugin;
    private YamlConfiguration selected = new YamlConfiguration();
    private YamlConfiguration fallback = new YamlConfiguration();

    public Lang(BNes plugin) {
        this.plugin = plugin;
    }

    public void reload(String locale) {
        File dir = new File(plugin.getDataFolder(), "lang");
        if (!dir.exists() && !dir.mkdirs()) plugin.getLogger().warning("Unable to create lang directory");
        saveBundled("en_US.yml");
        saveBundled("zh_CN.yml");
        fallback = YamlConfiguration.loadConfiguration(new File(dir, "en_US.yml"));
        File requested = new File(dir, safeLocale(locale) + ".yml");
        selected = requested.isFile() ? YamlConfiguration.loadConfiguration(requested) : fallback;
        if (!requested.isFile()) plugin.getLogger().warning("Language " + locale + " was not found; using en_US");
    }

    private void saveBundled(String name) {
        File target = new File(plugin.getDataFolder(), "lang/" + name);
        if (!target.exists()) plugin.saveResource("lang/" + name, false);
    }

    private String safeLocale(String locale) {
        return locale != null && locale.matches("[A-Za-z0-9_-]+") ? locale : "en_US";
    }

    public String text(String key, Object... replacements) {
        String value = selected.getString(key, fallback.getString(key, key));
        return replace(color(value), replacements);
    }

    public List<String> list(String key, Object... replacements) {
        List<String> values = selected.isList(key) ? selected.getStringList(key) : fallback.getStringList(key);
        if (values == null) return Collections.emptyList();
        List<String> result = new ArrayList<>(values.size());
        for (String value : values) result.add(replace(color(value), replacements));
        return result;
    }

    public String message(String key, Object... replacements) {
        return text("prefix") + text(key, replacements);
    }

    private String replace(String input, Object... replacements) {
        String result = input == null ? "" : input;
        for (int i = 0; i + 1 < replacements.length; i += 2) {
            result = result.replace("{" + replacements[i] + "}", String.valueOf(replacements[i + 1]));
        }
        return result;
    }

    private String color(String input) {
        return ChatColor.translateAlternateColorCodes('&', input == null ? "" : input);
    }
}
