package cn.whiteg.bnes.voicechat;

import cn.whiteg.bnes.BNes;
import com.grapeshot.halfnes.PrefsSingleton;
import su.plo.voice.api.addon.AddonInitializer;
import su.plo.voice.api.addon.InjectPlasmoVoice;
import su.plo.voice.api.addon.annotation.Addon;
import su.plo.voice.api.server.PlasmoVoiceServer;
import su.plo.voice.api.server.audio.line.ServerSourceLine;
import su.plo.voice.api.server.audio.line.ServerSourceLineManager;

import java.util.Optional;

public class VoiceChatPlugin {
    final BNes plugin;
    PlasmoVoiceServer voiceServer;
    ServerSourceLine sourceLine;

    @Addon(id = "bnes", name = "BNes", version = "1.4.5", authors = {"MoeWhite"})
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
        try {
            PlasmoVoiceServer.getAddonsLoader().load(addon);
        } catch (Exception e) {
            plugin.getLogger().warning("Failed to load Plasmo Voice addon: " + e.getMessage());
        }
        PrefsSingleton.get().putInt("sampleRate", 48000);
    }

    private void onVoiceServerReady(PlasmoVoiceServer server) {
        this.voiceServer = server;
        ServerSourceLineManager lineManager = server.getSourceLineManager();
        Optional<ServerSourceLine> existing = lineManager.getLineByName("bnes");
        sourceLine = existing.orElseGet(() ->
                lineManager.createBuilder(addon, "bnes", plugin.getName(), "", 0)
                        .build()
        );
        plugin.getLogger().info("Hooked Plasmo Voice");
        // Re-init audio on all renders now that voice server is available
        plugin.getRenderMap().values().forEach(render -> render.initAudio());
    }

    public PlasmoVoiceServer getVoiceServer() {
        return voiceServer;
    }

    public ServerSourceLine getSourceLine() {
        return sourceLine;
    }

    public boolean isAvailable() {
        return voiceServer != null;
    }
}
