package cn.whiteg.bnes.voicechat;

import cn.whiteg.bnes.BNes;
import com.grapeshot.halfnes.PrefsSingleton;
import su.plo.voice.api.addon.AddonInitializer;
import su.plo.voice.api.addon.InjectPlasmoVoice;
import su.plo.voice.api.addon.annotation.Addon;
import su.plo.voice.api.server.PlasmoVoiceServer;
import su.plo.voice.api.server.audio.line.ServerSourceLine;
import su.plo.voice.api.server.audio.line.ServerSourceLineManager;

import java.io.IOException;
import java.io.InputStream;

public class VoiceChatPlugin {
    final BNes plugin;
    volatile PlasmoVoiceServer voiceServer;
    volatile ServerSourceLine sourceLine;

    @Addon(id = "bnes", name = "BNes-Fork", version = "1.0.0", authors = {"MoeWhite", "Baymaxawa"})
    public static class BNesAddon implements AddonInitializer {
        @InjectPlasmoVoice
        private PlasmoVoiceServer voiceServer;
        private VoiceChatPlugin parent;

        @Override
        public void onAddonInitialize() {
            if (parent != null) {
                parent.onVoiceServerReady(voiceServer);
            }
        }
    }

    private final BNesAddon addon = new BNesAddon();

    public VoiceChatPlugin(BNes plugin) {
        this.plugin = plugin;
        addon.parent = this;
        // Plasmo Voice consumes 48 kHz, 20 ms Opus frames. Set this before the
        // addon can initialize and before any HalfNES APU is constructed.
        PrefsSingleton.get().putInt("sampleRate",VoiceChatAudioOut.SAMPLE_RATE);
        try {
            PlasmoVoiceServer.getAddonsLoader().load(addon);
        } catch (Exception e) {
            plugin.getLogger().warning("Failed to load Plasmo Voice addon: " + e.getMessage());
        }
    }

    private void onVoiceServerReady(PlasmoVoiceServer server) {
        this.voiceServer = server;
        ServerSourceLineManager lineManager = server.getSourceLineManager();
        // Re-register the line so a plugin/Plasmo Voice reload cannot retain old
        // metadata (in particular the formerly empty icon).
        lineManager.unregister("bnes");
        try (InputStream icon = plugin.getResource("icon.png")) {
            if (icon == null) {
                plugin.getLogger().warning("Bundled icon.png is missing; registering Plasmo Voice without an icon");
                sourceLine = lineManager.createBuilder(addon, "bnes", plugin.getName(), "", 0).build();
            } else {
                // The InputStream overload performs the base64 conversion required by
                // the Plasmo Voice protocol.
                sourceLine = lineManager.createBuilder(addon, "bnes", plugin.getName(), icon, 0).build();
            }
        } catch (IOException exception) {
            plugin.getLogger().warning("Failed to read icon.png for Plasmo Voice: " + exception.getMessage());
            sourceLine = lineManager.createBuilder(addon, "bnes", plugin.getName(), "", 0).build();
        }
        plugin.getLogger().info("Hooked Plasmo Voice");
        plugin.getRenderMap().values().forEach(render -> {
            render.tryReconnectVoiceChat();
            render.initAudio();
        });
    }

    public PlasmoVoiceServer getVoiceServer() {
        return voiceServer;
    }

    public ServerSourceLine getSourceLine() {
        return sourceLine;
    }

    public boolean isAvailable() {
        return voiceServer != null && sourceLine != null;
    }
}
