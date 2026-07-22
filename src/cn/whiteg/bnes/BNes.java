package cn.whiteg.bnes;

import cn.whiteg.bnes.common.CommandManage;
import cn.whiteg.bnes.common.PluginBase;
import cn.whiteg.bnes.listener.PlayerListener;
import cn.whiteg.bnes.nms.PlayerNms;
import cn.whiteg.bnes.packet.MapPacketDispatcher;
import cn.whiteg.bnes.render.BukkitRender;
import cn.whiteg.bnes.render.BukkitRender1x;
import cn.whiteg.bnes.utils.CardFactory;
import cn.whiteg.bnes.utils.CommonUtils;
import cn.whiteg.bnes.utils.SchedulerUtil;
import cn.whiteg.bnes.voicechat.VoiceChatPlugin;
import net.milkbowl.vault.economy.Economy;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.RegisteredServiceProvider;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.logging.Logger;

public class BNes extends PluginBase {
    public static BNes plugin;
    public final File NON_CARD;
    public File romDir;
    public File saveDir;
    public Setting setting;
    public Lang lang;
    PlayerNms playerNms;
    private MapPacketDispatcher mapPacketDispatcher;
    Map<String, BukkitRender> nameRenderMap = new HashMap<>();
    Map<Integer, BukkitRender> idRenderMap = new HashMap<>();
    CardFactory cardFactory;
    private SaveManager saveManager;
    private MenuManager menuManager;
    private CommandManage commandManage;
    private Economy economy;
    private VoiceChatPlugin voiceChatPlugin;

    public BNes() {
        NON_CARD = new File(getDataFolder(),"non_card.nes");
    }

    public static BNes getPlugin() {
        return plugin;
    }

    @SuppressWarnings("ResultOfMethodCallIgnored")
    @Override
    public void onLoad() {
        saveDefaultConfig();
        plugin = this;
        setting = new Setting(this);
        lang = new Lang(this);
        lang.reload(setting.lang);
        romDir = new File(getDataFolder(),"roms");
        if (!romDir.exists()) romDir.mkdir();
        saveDir = new File(getDataFolder(), "saves");
        if (!saveDir.exists()) saveDir.mkdir();
        if (!NON_CARD.exists()){
            try{
                NON_CARD.createNewFile();
                try (var input = getResource("non_card.nes"); var outPut = new FileOutputStream(NON_CARD)){
                    if (input == null) return;
                    outPut.write(input.readAllBytes());
                }
            }catch (IOException e){
                e.printStackTrace();
            }
        }

        playerNms = PlayerNms.getInstance();
    }

    @Override
    public void onEnable() {
        mapPacketDispatcher = new MapPacketDispatcher(this);
        commandManage = new CommandManage(this);
        // The public plugin name is BNes-Fork, while the stable command remains /bnes.
        commandManage.setExecutor("bnes");
        cardFactory = new CardFactory(this, romDir);
        saveManager = new SaveManager(this, saveDir);
        regListener(new PlayerListener(this));
        menuManager = new MenuManager(this);
        regListener(menuManager);
        // Create VoiceChatPlugin early so initAudio() can find it
        Plugin plasmoPlugin = Bukkit.getPluginManager().getPlugin("plasmovoice");
        if (plasmoPlugin != null){
            voiceChatPlugin = new VoiceChatPlugin(this);
            getLogger().info("hooked: " + plasmoPlugin.getDescription().getFullName());
        }
        loadRenders();
        final Logger logger = getLogger();
        logger.info("Current Nms: " + playerNms.getClass().getSimpleName());
        SchedulerUtil.run(this, () -> {
            Plugin vaultPlugin = Bukkit.getPluginManager().getPlugin("Vault");
            if (vaultPlugin != null){
                RegisteredServiceProvider<Economy> economyProvider = getServer().getServicesManager().getRegistration(Economy.class);
                if (economyProvider != null){
                    this.economy = economyProvider.getProvider();
                    logger.info("hooked: " + vaultPlugin.getDescription().getFullName());
                }
            }
        });

    }

    @Override
    public void onDisable() {
        unregListener();
        saveRenders();
        for (BukkitRender value : nameRenderMap.values()) {
            try{
                value.close();
            }catch (Exception exception){
                exception.printStackTrace();
            }
        }
        nameRenderMap.clear();
        idRenderMap.clear();
        commandManage = null;
        if (saveManager != null) saveManager.close();
    }

    public void loadRenders() {
        ConfigurationSection renderStore = getRenderStore();
        var keys = renderStore.getKeys(false);
        boolean update = false;
        for (String key : keys) {
            try{
                var r_config = renderStore.getConfigurationSection(key);
                Long lastRender = r_config.getLong("last-render");
                if (lastRender != null){
                    long time = System.currentTimeMillis() - lastRender;
                    if (time > setting.letheTime){
                        if (setting.letheClearup){
                            plugin.getLogger().warning("§b实例 §f" + key + " §b已有§f " + CommonUtils.tanMintoh(time) + " §b未更新，已关闭实例");
                            renderStore.set(key,null);
                            update = true;
                            continue;
                        } else {
                            plugin.getLogger().warning("§b实例 §f" + key + " §b已有§f " + CommonUtils.tanMintoh(time) + " §b未更新,这可能是个被抛弃的游戏机，你可以使用§a/ns close§b来关闭这个实例");
                        }
                    }
                }
                //noinspection ConstantConditions
                BukkitRender render = r_config.getList("ids",Collections.emptyList()).size() > 1 ? new BukkitRender(key,this) : new BukkitRender1x(key,this);
                render.form(r_config);
                render.initRender();
                putRender(render);
            }catch (Exception exception){
                getLogger().warning("加载实例" + key + "异常");
                exception.printStackTrace();
            }
        }
        if (update){
            saveRenders();
        }
    }

    public ConfigurationSection getRenderStore() {
        var renderStore = setting.getStorage().getConfigurationSection("renders");
        if (renderStore == null){
            renderStore = setting.getStorage().createSection("renders");
        }
        return renderStore;
    }

    public void saveRenders() {
        ConfigurationSection renders = getRenderStore();
        for (Map.Entry<String, BukkitRender> entry : nameRenderMap.entrySet()) {
            try{
                entry.getValue().saveTo(renders.createSection(entry.getKey()));
            }catch (Exception exception){
                getLogger().warning("储存" + entry.getKey() + "异常");
                exception.printStackTrace();
            }
        }
        setting.saveStorage();
    }

    public Map<String, BukkitRender> getRenderMap() {
        return nameRenderMap;
    }

    public void putRender(BukkitRender render) {
        nameRenderMap.put(render.getName(),render);
        for (Integer id : render.getIds()) {
            idRenderMap.put(id,render);
        }
    }

    public PlayerNms getPlayerNms() {
        return playerNms;
    }

    public MapPacketDispatcher getMapPacketDispatcher() {
        return mapPacketDispatcher;
    }

    public Set<String> getRenders() {
        return nameRenderMap.keySet();
    }

    public BukkitRender getRender(String name) {
        return nameRenderMap.get(name);
    }

    public BukkitRender getRender(int id) {
        return idRenderMap.get(id);
    }

    public BukkitRender removeRender(String name) {
        BukkitRender render = nameRenderMap.remove(name);
        if (render != null) for (Integer id : render.getIds()) {
            idRenderMap.remove(id);
        }
        return render;
    }

    public CardFactory getCardFactory() {
        return cardFactory;
    }

    public SaveManager getSaveManager() {
        return saveManager;
    }

    public MenuManager getMenuManager() {
        return menuManager;
    }

    public void reloadPlugin() {
        setting.reload();
        lang.reload(setting.lang);
        cardFactory = new CardFactory(this, romDir);
        for (BukkitRender render : nameRenderMap.values()) {
            render.applySpeed(setting.emulationSpeed);
            render.reloadAudio();
        }
        getLogger().info("Reloaded configuration, language, emulator speed and audio settings");
    }

    public Economy getEconomy() {
        return economy;
    }

    public CommandManage getCommandManage() {
        return commandManage;
    }

    public VoiceChatPlugin getVoiceChatPlugin() {
        return voiceChatPlugin;
    }
}

