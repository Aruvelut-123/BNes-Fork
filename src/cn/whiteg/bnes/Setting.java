package cn.whiteg.bnes;

import cn.whiteg.bnes.render.PlayerController;
import cn.whiteg.bnes.utils.CommonUtils;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class Setting {
    private static final int CONFIG_VERSION = 10;
    private static FileConfiguration storage;
    private final BNes plugin;
    private YamlConfiguration config;

    public boolean DEBUG;
    public String lang = "en_US";
    public int emulationSpeed = 100;
    public boolean audioEnabled = true;
    public boolean savesEnabled = true;
    public int maxSaves = 10;
    public boolean saveShared = true;
    public double cartridgePrice;
    public Material cardItem = Material.MUSIC_DISC_13;
    public int cardCustomModelData = 1;
    public Material saveItem = Material.WRITABLE_BOOK;
    public int saveCustomModelData = 2;
    public int menuRows = 6;
    public String resetBinding = "START+A";
    public String saveBinding = "SELECT+A";
    public long idleSleep;
    public long updateTime;
    public boolean showFps;
    public String defaultRom = "none";
    public int updateMaxSizeLimit;
    public long letheTime;
    public boolean letheClearup;
    public double createPrice;
    public boolean sendFullFrame;
    public PlayerController.Button onSwap = PlayerController.Button.B;
    public PlayerController.Button onJump = PlayerController.Button.A;
    public PlayerController.Button onLMB = PlayerController.Button.SELECT;
    public PlayerController.Button onRMB = PlayerController.Button.START;
    public PlayerController.Button onDrop;
    public int playerInputFps;
    public boolean activelyRenderEveryone;
    public float audioOutputVol = 0.3f;
    public float audioOutputDistance = 16f;

    public Setting(BNes plugin) {
        this.plugin = plugin;
        reload();
    }

    public synchronized void reload() {
        File file = new File(plugin.getDataFolder(), "config.yml");
        config = YamlConfiguration.loadConfiguration(file);
        YamlConfiguration defaults = new YamlConfiguration();
        try (var stream = plugin.getResource("config.yml")) {
            if (stream == null) throw new IOException("Bundled config.yml is missing");
            defaults.load(new InputStreamReader(stream, StandardCharsets.UTF_8));
        } catch (IOException | InvalidConfigurationException e) {
            throw new IllegalStateException("Unable to load default configuration", e);
        }

        migrateLegacy(config);
        normalize(config, defaults);
        config.set("config-version", CONFIG_VERSION);
        try {
            config.save(file);
        } catch (IOException e) {
            plugin.getLogger().warning("Unable to save normalized config.yml: " + e.getMessage());
        }

        DEBUG = config.getBoolean("debug");
        lang = config.getString("lang", "en_US");
        emulationSpeed = clamp(config.getInt("emulation-speed", 100), 10, 1000);
        updateTime = Math.max(1L, Math.round(1000d / clamp(config.getInt("frame-rate", 20), 1, 60)));
        audioEnabled = config.getBoolean("audio-enabled", true);
        savesEnabled = config.getBoolean("saves.enabled", true);
        maxSaves = Math.max(1, config.getInt("saves.max-count", 10));
        saveShared = config.getBoolean("saves.shared", true);
        cartridgePrice = Math.max(0, config.getDouble("cartridge.price", 0));
        cardItem = material("cartridge.item", Material.MUSIC_DISC_13);
        cardCustomModelData = Math.max(0, config.getInt("cartridge.custom-model-data", 1));
        saveItem = material("save-item.item", Material.WRITABLE_BOOK);
        saveCustomModelData = Math.max(0, config.getInt("save-item.custom-model-data", 2));
        menuRows = clamp(config.getInt("menu.rows", 6), 1, 6);
        resetBinding = config.getString("key-bindings.reset", "START+A");
        saveBinding = config.getString("key-bindings.save", "SELECT+A");
        onSwap = button("key-bindings.swap", PlayerController.Button.B);
        onJump = button("key-bindings.jump", PlayerController.Button.A);
        onLMB = button("key-bindings.left-click", PlayerController.Button.SELECT);
        onRMB = button("key-bindings.right-click", PlayerController.Button.START);
        onDrop = button("key-bindings.drop", null);
        idleSleep = CommonUtils.getTimeMintoh(config.getString("render.idle-timeout", "50s"));
        playerInputFps = (int) Math.max(1, Math.round(1000d / clamp(config.getInt("render.input-frame-rate", 20), 1, 60)));
        updateMaxSizeLimit = Math.max(0, config.getInt("render.update-size-limit", 768));
        sendFullFrame = config.getBoolean("render.send-full-frame");
        showFps = config.getBoolean("render.show-fps");
        activelyRenderEveryone = config.getBoolean("render.actively-render-everyone");
        letheTime = CommonUtils.getTimeMintoh(config.getString("render.abandoned-after", "30d"));
        letheClearup = config.getBoolean("render.close-abandoned");
        audioOutputVol = Math.max(0f, (float) config.getDouble("audio.volume", 0.3));
        audioOutputDistance = Math.max(1f, (float) config.getDouble("audio.distance", 16));
        createPrice = Math.max(0, config.getDouble("console-create-price", 0));
        loadStorage(file.getParentFile());
        plugin.getLogger().info("Configuration normalized (v" + CONFIG_VERSION + ", lang=" + lang + ")");
    }

    private void normalize(YamlConfiguration user, YamlConfiguration defaults) {
        List<String> keys = new ArrayList<>(user.getKeys(true));
        keys.sort(Comparator.comparingInt(String::length).reversed());
        for (String key : keys) if (!defaults.contains(key)) {
            user.set(key, null);
            plugin.getLogger().info("Removed obsolete config key: " + key);
        }
        for (String key : defaults.getKeys(true)) {
            if (defaults.isConfigurationSection(key)) {
                if (!user.isConfigurationSection(key)) {
                    user.set(key, null);
                    user.createSection(key);
                    plugin.getLogger().info("Repaired config section: " + key);
                }
            } else if (!user.contains(key) || user.isConfigurationSection(key)) {
                user.set(key, defaults.get(key));
                plugin.getLogger().info("Added missing config key: " + key);
            }
        }
    }

    private void migrateLegacy(YamlConfiguration c) {
        alias(c, "UpdateMaxFps", "frame-rate");
        alias(c, "SoundEnable", "audio-enabled");
        alias(c, "CardItem", "cartridge.item");
        alias(c, "CreatePrice", "console-create-price");
        alias(c, "IdleSleep", "render.idle-timeout");
        alias(c, "PlayerInputFps", "render.input-frame-rate");
        alias(c, "UpdateMaxSizeLimit", "render.update-size-limit");
        alias(c, "SendFullFrame", "render.send-full-frame");
        alias(c, "ShowFps", "render.show-fps");
        alias(c, "ActivelyRenderEveryone", "render.actively-render-everyone");
        alias(c, "LetheTime", "render.abandoned-after");
        alias(c, "LetheClose", "render.close-abandoned");
        alias(c, "AudioOutputVol", "audio.volume");
        alias(c, "AudioOutputDistance", "audio.distance");
        alias(c, "KeyMapping.onSwap", "key-bindings.swap");
        alias(c, "KeyMapping.onJump", "key-bindings.jump");
        alias(c, "KeyMapping.onLMB", "key-bindings.left-click");
        alias(c, "KeyMapping.onRMB", "key-bindings.right-click");
        alias(c, "KeyMapping.onDrop", "key-bindings.drop");
    }

    private void alias(YamlConfiguration c, String oldKey, String newKey) {
        if (!c.contains(newKey) && c.contains(oldKey)) c.set(newKey, c.get(oldKey));
    }

    private Material material(String key, Material fallback) {
        Material value = Material.matchMaterial(config.getString(key, ""));
        if (value == null || !value.isItem()) {
            plugin.getLogger().warning("Invalid item material at " + key + "; using " + fallback);
            return fallback;
        }
        return value;
    }

    private PlayerController.Button button(String key, PlayerController.Button fallback) {
        String value = config.getString(key, "");
        if (value == null || value.isBlank()) return null;
        try { return PlayerController.Button.valueOf(value.trim().toUpperCase()); }
        catch (IllegalArgumentException e) {
            plugin.getLogger().warning("Invalid controller button at " + key + ": " + value);
            return fallback;
        }
    }

    public synchronized void setEmulationSpeed(int speed) {
        emulationSpeed = clamp(speed, 10, 1000);
        config.set("emulation-speed", emulationSpeed);
        try { config.save(new File(plugin.getDataFolder(), "config.yml")); }
        catch (IOException e) { plugin.getLogger().warning("Unable to persist speed: " + e.getMessage()); }
    }

    private void loadStorage(File dir) {
        storage = new YamlConfiguration();
        storage.options().pathSeparator('/');
        File file = new File(dir, "storage.yml");
        try { if (file.exists()) storage.load(file); }
        catch (IOException | InvalidConfigurationException e) { plugin.getLogger().warning("Unable to load storage.yml: " + e.getMessage()); }
    }

    public void saveStorage() {
        try { storage.save(new File(plugin.getDataFolder(), "storage.yml")); }
        catch (IOException e) { plugin.getLogger().warning("Unable to save storage.yml: " + e.getMessage()); }
    }

    public FileConfiguration getStorage() { return storage; }
    private static int clamp(int value, int min, int max) { return Math.max(min, Math.min(max, value)); }
}
