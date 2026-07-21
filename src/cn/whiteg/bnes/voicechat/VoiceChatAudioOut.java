package cn.whiteg.bnes.voicechat;

import cn.whiteg.bnes.BNes;
import cn.whiteg.bnes.render.BukkitRender;
import com.grapeshot.halfnes.audio.AudioOutInterface;
import org.bukkit.Location;
import su.plo.slib.api.server.position.ServerPos3d;
import su.plo.slib.api.server.world.McServerWorld;
import su.plo.voice.api.server.audio.line.ServerSourceLine;
import su.plo.voice.api.server.audio.provider.ArrayAudioFrameProvider;
import su.plo.voice.api.server.audio.source.AudioSender;
import su.plo.voice.api.server.audio.source.ServerStaticSource;

public class VoiceChatAudioOut implements AudioOutInterface {
    private final int pipeSize;
    private final float outputVol;
    final private VoiceChatPlugin voiceChatPlugin;
    final private BukkitRender render;
    int bufPer = 0;
    short[] audioBuff;
    Location loc;
    ServerStaticSource audioSource;
    AudioSender audioSender;
    ArrayAudioFrameProvider frameProvider;
    private short distance = 32;

    public VoiceChatAudioOut(final BukkitRender render, VoiceChatPlugin voiceChatPlugin) {
        this.render = render;
        this.voiceChatPlugin = voiceChatPlugin;
        outputVol = BNes.plugin.setting.audioOutputVol;
        // Use a minimum distance of 16 blocks to ensure audio is audible
        float dist = BNes.plugin.setting.audioOutputDistance;
        this.distance = (short) Math.max(dist, 16);
        pipeSize = 960 * 6;
        audioBuff = new short[pipeSize];
    }

    @Override
    public final void flushFrame(final boolean waitIfBufferFull) {
        final int read = 960;
        if (bufPer < read) return;
        if (channelLost()) {
            for (org.bukkit.entity.Player player : render.getPlayerInput().getPlayers()) {
                if (player != null && !player.isDead()) {
                    updateLoc(player.getLocation());
                    break;
                }
            }
        }
        if (audioSource != null && loc != null && frameProvider != null) {
            short[] samples = readAudioBuff(read);
            // Apply volume to the samples
            for (int i = 0; i < samples.length; i++) {
                int s = (int) (samples[i] * outputVol);
                if (s < Short.MIN_VALUE) s = Short.MIN_VALUE;
                if (s > Short.MAX_VALUE) s = Short.MAX_VALUE;
                samples[i] = (short) s;
            }
            frameProvider.addSamples(samples);
        }
    }

    public short[] readAudioBuff(int size) {
        if (bufPer < size) return new short[0];
        final short[] shorts = new short[size];
        System.arraycopy(audioBuff, 0, shorts, 0, size);
        bufPer -= size;
        System.arraycopy(audioBuff, size, audioBuff, 0, bufPer);
        return shorts;
    }

    @Override
    public final void outputSample(int sample) {
        if (bufPer >= pipeSize) return;
        sample *= outputVol;
        if (sample < Short.MIN_VALUE) sample = Short.MIN_VALUE;
        if (sample > Short.MAX_VALUE) sample = Short.MAX_VALUE;
        audioBuff[bufPer] = (short) sample;
        bufPer++;
    }

    @Override
    public void pause() {
        flushFrame(false);
        bufPer = 0;
    }

    @Override
    public void resume() {
        updateLoc(loc);
    }

    @Override
    public final void destroy() {
        if (audioSender != null) {
            audioSender.stop();
            audioSender = null;
        }
        if (frameProvider != null) {
            frameProvider.close();
            frameProvider = null;
        }
        if (audioSource != null) {
            audioSource.remove();
            audioSource = null;
        }
        bufPer = 0;
    }

    @Override
    public final boolean bufferHasLessThan(final int samples) {
        return true;
    }

    public void updateLoc(Location loc) {
        if (loc == null || loc.getWorld() == null || (this.loc != null && this.loc.equals(loc))) return;
        if (!voiceChatPlugin.isAvailable()) return;

        ServerSourceLine line = voiceChatPlugin.getSourceLine();
        if (line == null) return;

        try {
            McServerWorld world = voiceChatPlugin.getVoiceServer().getMinecraftServer()
                    .getWorlds().stream()
                    .filter(w -> w.getName().equals(loc.getWorld().getName()))
                    .findAny()
                    .orElse(null);
            if (world == null) return;

            if (audioSource == null || this.loc == null || loc.getWorld() != this.loc.getWorld()) {
                // Create new static source
                var pos3d = new ServerPos3d(world, loc.getX(), loc.getY(), loc.getZ());
                audioSource = line.createStaticSource(pos3d, false);
                if (audioSource != null) {
                    frameProvider = new ArrayAudioFrameProvider(voiceChatPlugin.getVoiceServer(), false);
                    audioSender = audioSource.createAudioSender(frameProvider, distance);
                    audioSender.start();
                    audioSender.onStop(() -> {
                        if (frameProvider != null) frameProvider.close();
                        if (audioSource != null) audioSource.remove();
                        audioSender = null;
                        frameProvider = null;
                        audioSource = null;
                    });
                }
            } else {
                // Update position
                var newPos3d = new ServerPos3d(world, loc.getX(), loc.getY(), loc.getZ());
                audioSource.setPosition(newPos3d);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        this.loc = loc.clone();
    }

    public BukkitRender getRender() {
        return render;
    }

    public boolean channelLost() {
        if (audioSource != null && frameProvider != null && audioSender != null) return false;
        if (loc == null) return true;
        if (!voiceChatPlugin.isAvailable()) return true;

        ServerSourceLine line = voiceChatPlugin.getSourceLine();
        if (line == null) return true;

        try {
            McServerWorld world = voiceChatPlugin.getVoiceServer().getMinecraftServer()
                    .getWorlds().stream()
                    .filter(w -> w.getName().equals(loc.getWorld().getName()))
                    .findAny()
                    .orElse(null);
            if (world == null) return true;

            audioSource = line.createStaticSource(
                    new ServerPos3d(world, loc.getX(), loc.getY(), loc.getZ()),
                    false
            );
            if (audioSource != null) {
                frameProvider = new ArrayAudioFrameProvider(voiceChatPlugin.getVoiceServer(), false);
                audioSender = audioSource.createAudioSender(frameProvider, distance);
                audioSender.start();
                audioSender.onStop(() -> {
                    if (frameProvider != null) frameProvider.close();
                    if (audioSource != null) audioSource.remove();
                    audioSender = null;
                    frameProvider = null;
                    audioSource = null;
                });
            }
        } catch (Exception e) {
            e.printStackTrace();
            return true;
        }
        return false;
    }

    public boolean activate() {
        return audioSource != null;
    }
}
