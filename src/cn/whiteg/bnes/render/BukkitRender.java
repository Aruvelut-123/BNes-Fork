package cn.whiteg.bnes.render;

import cn.whiteg.bnes.BNes;
import cn.whiteg.bnes.buffmap.BuffMapConstructor;
import cn.whiteg.bnes.buffmap.CAndSConstructor;
import cn.whiteg.bnes.buffmap.NoneConstructor;
import cn.whiteg.bnes.nms.PlayerNms;
import cn.whiteg.bnes.packet.MapPatch;
import cn.whiteg.bnes.packet.MapUpdate;
import cn.whiteg.bnes.utils.FpsMonitor;
import cn.whiteg.bnes.utils.MapUtils;
import cn.whiteg.bnes.voicechat.VoiceChatAudioOut;
import br.tiagohm.nestalgia.core.Console;
import br.tiagohm.nestalgia.core.ControllerType;
import br.tiagohm.nestalgia.core.EmulationSettings;
import br.tiagohm.nestalgia.core.Emulator;
import br.tiagohm.nestalgia.core.RenderingDevice;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.MapMeta;
import org.bukkit.map.MapRenderer;
import org.bukkit.map.MapView;

import java.io.File;
import java.io.IOException;
import java.lang.ref.WeakReference;
import java.nio.file.Files;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

public class BukkitRender implements RenderingDevice {
    final BNes plugin;
    final Map<Player, Long> observers = new HashMap<>(0);
    private final StringBuffer errorMsg = new StringBuffer(16);
    WeakReference<Set<Player>> observersSetTmp = new WeakReference<>(null);
    ItemStack card;
    PlayerInput playerInput;
    ImageMapRender[] imageMapRenders;
    MapView[] mapViews;
    byte[][] colors;
    long lastRender;
    String file;
    String name;
    FpsMonitor renderFps = new FpsMonitor();
    FpsMonitor updateFps = new FpsMonitor();
    BuffMapConstructor[] buffMap;
    int size = 2;
    private Emulator emulator;
    private ExecutorService emulatorExecutor;
    private final SwitchableAudioDevice audioDevice = new SwitchableAudioDevice();
    private final AtomicBoolean closing = new AtomicBoolean();
    private volatile boolean active;
    private long nextSendTime;
    private List<Integer> ids = new ArrayList<>(4); //MapIds
    VoiceChatAudioOut audioOutInterface;


    public BukkitRender(String name,BNes plugin) {
        this.name = name;
        this.plugin = plugin;
    }

    //初始化
    public void initRender() {
        if (mapViews != null) return;
        synchronized (this) {
            if (mapViews != null) return;
        int blockSize = size * size;
        buffMap = new BuffMapConstructor[blockSize]; //图片主动发送缓存
        imageMapRenders = new ImageMapRender[blockSize];   //创建地图渲染块
        mapViews = new MapView[blockSize];
        colors = new byte[blockSize][];
        for (int i = 0; i < mapViews.length; i++) {
            MapView view;
            if (i < ids.size()){
                Integer id = ids.get(i);
                if (plugin.getRender(id) != null){ //如果id已存在一个实例
                    view = Bukkit.createMap(Bukkit.getWorlds().get(0));
                    int newId = view.getId();
                    ids.set(i,newId);
                    plugin.getLogger().warning(name + "存在MapId冲突 " + id + " 已创建新Id " + newId);
                } else {
                    view = Bukkit.getMap(id.shortValue());
                    if (view == null){
                        view = Bukkit.createMap(Bukkit.getWorlds().get(0));
                        ids.set(i,(int) view.getId());
                    }
                }
            } else {
                view = Bukkit.createMap(Bukkit.getWorlds().get(0));
                ids.add((int) view.getId());
            }
            mapViews[i] = view;
            view.setScale(MapView.Scale.FAR);

            view.setLocked(true); //锁住地图
            //获取颜色数组
            colors[i] = MapUtils.getBytes(view);

            //获取更新缓存
            buffMap[i] = plugin.setting.sendFullFrame ? new NoneConstructor() : new CAndSConstructor(4);

            buffMap[i].makeUpdate(colors[i]); //更新一下缓存

            //移除所有渲染器
            for (MapRenderer renderer : view.getRenderers()) {
                view.removeRenderer(renderer);
            }
            //添加新渲染器
            ImageMapRender renderBlock = new ImageMapRender(this,colors[i],ids.get(i));
            imageMapRenders[i] = renderBlock;
            view.addRenderer(renderBlock);
        }
        PlayerController[] controllers = new PlayerController[]{new PlayerController(),new PlayerController()};
        playerInput = new PlayerInput(this,controllers);
        if (file == null) file = plugin.NON_CARD.toString();
        }
    }

    public synchronized void initNes(boolean load) {
        if (emulator == null){
            initRender();
            EmulationSettings settings = new EmulationSettings();
            settings.emulationSpeed(plugin.setting.emulationSpeed);
            settings.setSampleRate(VoiceChatAudioOut.SAMPLE_RATE);
            settings.port1.type = ControllerType.NES_CONTROLLER;
            settings.port2.type = ControllerType.NES_CONTROLLER;
            emulatorExecutor = Executors.newSingleThreadExecutor(r -> {
                Thread thread = new Thread(r, "BNes-" + name);
                thread.setDaemon(true);
                return thread;
            });
            emulator = new Emulator(new Console(settings), audioDevice, this, new NoopKeyManager(),
                    List.of(playerInput), emulatorExecutor);
            if (load){
                if (!loadRom(new File(file))) loadRom(plugin.NON_CARD);
                initAudio();
            }
        }
    }

    public synchronized void start() {
        initRender();
        initNes(true);
        nextSendTime = System.currentTimeMillis();
        active = true;
        emulator.resume();
        if (audioOutInterface != null) audioOutInterface.resume();
        playerInput.start();
    }

    @Override
    public synchronized void close() {
        if (!closing.compareAndSet(false, true)) return;
        active = false;
        playerInput.shutdown();
        if (emulator != null) emulator.close();
        if (emulatorExecutor != null) emulatorExecutor.shutdownNow();
        audioDevice.close();
        if (mapViews != null) for (int i = 0; i < mapViews.length; i++) {
            mapViews[i].removeRenderer(imageMapRenders[i]);
        }
    }

    @Override
    public void updateFrame(int[] frame, int width, int height) {
        if (colors == null) return;
        for (int fi = 0; fi < colors.length; fi++) {
            int fx = (fi % size) * 128, fy = (fi / size) * 128; //地图切割坐标偏移
            for (int x = 0; x < 128; x++) {
                for (int y = 0; y < 128; y++) {
                    int index = (y + fy) * width + x + fx;
                    if (index >= frame.length) continue;
                    colors[fi][y * 128 + x] = MapUtils.matchColor(frame[index] & 0xFFFFFF);
                }
            }
        }
        renderFps.draw();
    }

    public void messageBox(String s) {
        if (!errorMsg.isEmpty()) errorMsg.append("\n");
        errorMsg.append(s);
    }

    @Override
    public void render() {
        if (!active) return;
        playerInput.update();
        lastRender = System.currentTimeMillis();
        if (!playerInput.isPlaying() && lastRender - playerInput.lastPlay >= plugin.setting.idleSleep) {
            active = false;
            emulator.pause();
            if (audioOutInterface != null) audioOutInterface.pause();
            playerInput.shutdown();
            plugin.getLogger().info("[Emulator] " + name + " paused after idle timeout");
            return;
        }
        //主动更新画面到玩家
        if (lastRender >= nextSendTime){
            //获取发送字节数，自动调整fps
            int size = renderToPlayer();
            if (plugin.setting.updateMaxSizeLimit == 0 || size == 0){
                nextSendTime += plugin.setting.updateTime;
            } else {
                size = size / plugin.setting.updateMaxSizeLimit;
                nextSendTime += Math.max(plugin.setting.updateTime,size);
            }
        }
    }

    public synchronized void open(String file) {
        initNes(false);
        this.file = file;
        if (!loadRom(new File(file))) loadRom(plugin.NON_CARD);
        initRender();
        initAudio();
    }

    private boolean loadRom(File rom) {
        try {
            boolean loaded = emulator.load(Files.readAllBytes(rom.toPath()), rom.getName(), new byte[0]);
            if (!loaded) messageBox(plugin.lang.text("console.rom-rejected", "rom", rom.getName()));
            else plugin.getLogger().info("[Emulator] " + name + " loaded " + rom.getName());
            return loaded;
        } catch (IOException | RuntimeException e) {
            messageBox(e.getMessage());
            plugin.getLogger().warning("[Emulator] Failed to load " + rom + ": " + e.getMessage());
            return false;
        }
    }

    // Called by VoiceChatPlugin to force source re-creation after addon init
    public void tryReconnectVoiceChat() {
        if (audioOutInterface != null) {
            // The callback can also happen after a Plasmo Voice reload. A source,
            // provider, and encoder created by the old server must not be reused.
            audioOutInterface.resetConnection();
        }
    }

    //初始化语音输出
    public synchronized void initAudio() {
        if (plugin.setting.audioEnabled && plugin.getVoiceChatPlugin() != null) {
            if (audioOutInterface == null) audioOutInterface = new VoiceChatAudioOut(this, plugin.getVoiceChatPlugin());
            audioDevice.setDelegate(audioOutInterface);
            if (active) audioOutInterface.resume();
        } else {
            audioDevice.setDelegate(null);
        }
    }

    public synchronized void reloadAudio() {
        audioDevice.setDelegate(null);
        audioOutInterface = null;
        if (emulator != null) initAudio();
    }

    public void saveTo(ConfigurationSection sc) {
        if (!ids.isEmpty()) sc.set("ids",ids);
        sc.set("file",file);
        sc.set("card",card);
        sc.set("last-render",lastRender);
    }

    public void form(ConfigurationSection sc) {
        ids = sc.getIntegerList("ids");
        file = sc.getString("file");
        card = sc.getItemStack("card");
        lastRender = sc.getLong("last-render",System.currentTimeMillis());
    }

    public void readCard() {
        File file = plugin.getCardFactory().readCard(card);
        open((file == null ? plugin.NON_CARD : file).toString());
    }

    public ItemStack setCard(ItemStack itemStack) {
        ItemStack card1 = this.card;
        this.card = itemStack;
        readCard();
        return card1;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public void reset() {
        initNes(true);
        emulator.reset(true);
    }

    @Override
    public void reset(boolean softReset) {
        if (!softReset && colors != null) for (byte[] color : colors) Arrays.fill(color, (byte) 0);
    }

    public byte[] saveState() {
        initNes(true);
        return emulator.saveState();
    }

    public void restoreState(byte[] data) {
        initNes(true);
        emulator.restoreState(data);
    }

    public void applySpeed(int percent) {
        if (emulator != null) emulator.getSettings().emulationSpeed(percent);
    }

    public String getRomFileName() {
        return file == null ? null : new File(file).getName();
    }

    //画面同步更新渲染
    public int renderToPlayer() {
        updateFps.draw();
        final Collection<Player> players = getObservers();
        if (players.isEmpty()){
            return 0;
        }
        int length = colors.length;
        MapUpdate[][] frames = new MapUpdate[length][]; //画面集合
        int size = 0;
        for (int i = 0; i < length; i++) {
            List<MapPatch> mapData = buffMap[i].makeUpdate(colors[i]);
            if (mapData != null && !mapData.isEmpty()){
                MapUpdate[] packets = new MapUpdate[mapData.size()];
                for (int i1 = 0; i1 < packets.length; i1++) {
                    MapPatch mapPatch = mapData.get(i1);
                    packets[i1] = new MapUpdate(ids.get(i), (byte) 3, true, mapPatch);
                    size += mapPatch.colors().length + 16;
                }
                frames[i] = packets;
            }
        }

        //发送错误信息 (感觉没太必要
        String errorMsg = getErrorMsg();
        if (errorMsg != null){
            playerInput.message(errorMsg);
        }

        final PlayerNms playerNms = plugin.getPlayerNms();

        for (Player player : players) {
            for (MapUpdate[] packets : frames) {
                if (packets == null) continue;
                plugin.getMapPacketDispatcher().send(player,packets);
            }
            //显示Fps
            if (plugin.setting.showFps && System.nanoTime() % 3 == 1 && (!plugin.setting.activelyRenderEveryone || playerInput.isPlaying(player))){
                //使用spigot的ActionBar
                player.sendActionBar(plugin.lang.text("hud.fps", "render", renderFps.getFpsText(),
                        "update", updateFps.getFpsText(), "debug", plugin.setting.DEBUG ? " " + playerNms.getInputY(player) : ""));
            }
        }
        return size;
    }

    public String getErrorMsg() {
        if (errorMsg.isEmpty()) return null;
        var msg = errorMsg.toString();
        errorMsg.setLength(0);
        return msg;
    }

    public List<Integer> getIds() {
        initRender();
        return ids;
    }

    public MapView[] getMapViews() {
        initRender();
        return mapViews;
    }

    public ItemStack[] getMaps() {
        initRender();
        ItemStack[] itemStacks = new ItemStack[mapViews.length];
        for (int i = 0; i < mapViews.length; i++) {
            MapView mapView = mapViews[i];
            var item = new ItemStack(Material.FILLED_MAP);
            var meta = item.getItemMeta();
            if (meta instanceof MapMeta maps){
                maps.setMapView(mapView);
                item.setItemMeta(meta);
            }
            itemStacks[i] = item;
        }
        return itemStacks;
    }

    public boolean isActive() {
        return active;
    }

    public long lastRender() {
        return lastRender;
    }

    public PlayerInput getPlayerInput() {
        return playerInput;
    }

    public String getDisplayName() {
        if (card != null && card.hasItemMeta()){
            ItemMeta meta = card.getItemMeta();
            if (meta != null && meta.hasDisplayName()){
                return meta.getDisplayName() + "§7(" + name + ")";
            }
        }
        return (file != null ? plugin.getCardFactory().removeFormat(new File(file).getName()) : "test_card") + "§7(" + name + ")";
    }

    public Collection<Player> getObservers() {
        if (plugin.setting.activelyRenderEveryone){
            synchronized (observers) {
                if (observers.isEmpty()){
                    return Collections.emptyList();
                }
                final long now = System.currentTimeMillis();
                final Set<Player> set = getObserversSetTmp(observers.size());
                final Iterator<Map.Entry<Player, Long>> it = observers.entrySet().iterator();
                while (it.hasNext()) {
                    final Map.Entry<Player, Long> entry = it.next();
                    final Player player = entry.getKey();
                    if (!player.isOnline() || player.isDead() || entry.getValue() < now){
                        if (plugin.setting.DEBUG) plugin.getLogger().info(getName() + "已移除渲染" + player.getName());
                        //移出不在线，或者超时未刷新的玩家
                        it.remove();
                    } else {
                        set.add(player);
                    }
                }
                return set;
            }
        } else if (playerInput.isPlaying()){
            final Player[] players = playerInput.getPlayers();
            final Set<Player> set = getObserversSetTmp(players.length);
            for (Player player : players) {
                if (player != null && player.isOnline()) set.add(player);
            }
            return set;
        }
        return Collections.emptyList();
    }

    //添加观察者
    public void putObservers(Player player) {
        boolean newObserver;
        synchronized (observers) {
            newObserver = !observers.containsKey(player);
            observers.put(player,System.currentTimeMillis() + 1000L * 20); //每次调用这个方法，为玩家主动渲染20秒
        }
        if (newObserver) {
            // Delta updates are shared by all viewers. A late/remote viewer
            // needs one complete snapshot before it can apply those deltas.
            for (int i = 0; i < ids.size(); i++) {
                plugin.getMapPacketDispatcher().sendMap(player,ids.get(i),colors[i]);
            }
        }
    }

    //获取观测者缓存
    Set<Player> getObserversSetTmp(int initialCapacity) {
        Set<Player> set = observersSetTmp.get();
        if (set == null){
            set = new HashSet<>(initialCapacity);
            observersSetTmp = new WeakReference<>(set);
        } else {
            set.clear();
        }
        return set;
    }
}
