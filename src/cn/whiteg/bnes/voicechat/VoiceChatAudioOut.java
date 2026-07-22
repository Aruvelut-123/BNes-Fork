package cn.whiteg.bnes.voicechat;

import cn.whiteg.bnes.BNes;
import cn.whiteg.bnes.render.BukkitRender;
import br.tiagohm.nestalgia.core.AudioDevice;
import org.bukkit.Location;
import su.plo.slib.api.server.position.ServerPos3d;
import su.plo.slib.api.server.world.McServerWorld;
import su.plo.voice.api.audio.codec.AudioEncoder;
import su.plo.voice.api.encryption.Encryption;
import su.plo.voice.api.server.PlasmoVoiceServer;
import su.plo.voice.api.server.audio.line.ServerSourceLine;
import su.plo.voice.api.server.audio.provider.AudioFrameProvider;
import su.plo.voice.api.server.audio.provider.AudioFrameResult;
import su.plo.voice.api.server.audio.source.AudioSender;
import su.plo.voice.api.server.audio.source.ServerStaticSource;

import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.TimeUnit;

public class VoiceChatAudioOut implements AudioDevice {
    public static final int SAMPLE_RATE = 48_000;
    private static final int SAMPLES_PER_FRAME = SAMPLE_RATE / 50;
    private static final int SAMPLE_BUFFER_SIZE = SAMPLES_PER_FRAME * 3;
    private static final int MAX_QUEUED_FRAMES = 10;
    private static final long RECONNECT_INTERVAL_NANOS = TimeUnit.SECONDS.toNanos(1);

    private final float outputVolume;
    private final VoiceChatPlugin voiceChatPlugin;
    private final BukkitRender render;
    private final short distance;
    private final short[] sampleBuffer = new short[SAMPLE_BUFFER_SIZE];
    private final Object sampleBufferLock = new Object();

    private int bufferedSamples;
    private volatile boolean paused;
    private volatile StreamingFrameProvider frameProvider;
    private Location location;
    private String sourceWorldName;
    private ServerStaticSource audioSource;
    private AudioSender audioSender;
    private long nextReconnectNanos;

    public VoiceChatAudioOut(BukkitRender render, VoiceChatPlugin voiceChatPlugin) {
        this.render = render;
        this.voiceChatPlugin = voiceChatPlugin;
        this.outputVolume = BNes.plugin.setting.audioOutputVol;

        // Plasmo Voice accepts an integer distance. Keep the existing usable minimum,
        // while also preventing a bad configuration value from overflowing a short.
        double configuredDistance = Math.ceil(BNes.plugin.setting.audioOutputDistance);
        this.distance = (short) Math.max(16, Math.min(Short.MAX_VALUE, configuredDistance));
    }

    private void outputSample(int sample) {
        StreamingFrameProvider provider = frameProvider;
        if (paused || provider == null || provider.isClosed()) return;

        int scaledSample = Math.round(sample * outputVolume);
        scaledSample = Math.max(Short.MIN_VALUE, Math.min(Short.MAX_VALUE, scaledSample));

        synchronized (sampleBufferLock) {
            if (bufferedSamples == sampleBuffer.length) {
                // This should only happen after a severe emulator stall. Drop the oldest
                // frame so that recovery favors current game audio over stale audio.
                System.arraycopy(sampleBuffer, SAMPLES_PER_FRAME, sampleBuffer, 0,
                        sampleBuffer.length - SAMPLES_PER_FRAME);
                bufferedSamples -= SAMPLES_PER_FRAME;
            }
            sampleBuffer[bufferedSamples++] = (short) scaledSample;
        }
    }

    private void flushFrame() {
        StreamingFrameProvider provider = frameProvider;
        if (provider == null || provider.isClosed()) {
            clearSampleBuffer();
            tryReconnect();
            return;
        }

        synchronized (sampleBufferLock) {
            while (bufferedSamples >= SAMPLES_PER_FRAME) {
                short[] frame = new short[SAMPLES_PER_FRAME];
                System.arraycopy(sampleBuffer, 0, frame, 0, SAMPLES_PER_FRAME);
                bufferedSamples -= SAMPLES_PER_FRAME;
                if (bufferedSamples > 0) {
                    System.arraycopy(sampleBuffer, SAMPLES_PER_FRAME, sampleBuffer, 0, bufferedSamples);
                }
                provider.addSamples(frame);
            }
        }
    }

    @Override
    public void pause() {
        paused = true;
        clearSampleBuffer();

        StreamingFrameProvider provider = frameProvider;
        if (provider != null) provider.clear();

        AudioSender sender;
        synchronized (this) {
            sender = audioSender;
        }
        if (sender != null) sender.pause();
    }

    public void resume() {
        paused = false;

        AudioSender sender;
        synchronized (this) {
            sender = audioSender;
        }
        if (sender != null) {
            sender.resume();
        } else {
            reconnect();
        }
    }

    public synchronized void destroy() {
        paused = true;
        clearSampleBuffer();
        disconnectLocked();
    }

    public boolean bufferHasLessThan(int samples) {
        synchronized (sampleBufferLock) {
            return bufferedSamples < samples;
        }
    }

    public synchronized void updateLoc(Location newLocation) {
        if (newLocation == null || newLocation.getWorld() == null) return;
        location = newLocation.clone();

        if (!voiceChatPlugin.isAvailable()) return;
        ServerSourceLine sourceLine = voiceChatPlugin.getSourceLine();
        PlasmoVoiceServer voiceServer = voiceChatPlugin.getVoiceServer();
        if (sourceLine == null || voiceServer == null) return;

        McServerWorld voiceWorld = voiceServer.getMinecraftServer().getWorlds().stream()
                .filter(world -> world.getName().equals(newLocation.getWorld().getName()))
                .findAny()
                .orElse(null);
        if (voiceWorld == null) {
            logWarning("Unable to find Plasmo Voice world " + newLocation.getWorld().getName(), null);
            return;
        }

        ServerPos3d position = new ServerPos3d(
                voiceWorld, newLocation.getX(), newLocation.getY(), newLocation.getZ());
        if (!channelLostLocked() && voiceWorld.getName().equals(sourceWorldName)) {
            audioSource.setPosition(position);
            return;
        }

        disconnectLocked();
        try {
            ServerStaticSource createdSource = sourceLine.createStaticSource(position, false);
            if (createdSource == null) {
                logWarning("Plasmo Voice did not create an audio source", null);
                return;
            }

            StreamingFrameProvider createdProvider = new StreamingFrameProvider(voiceServer);
            AudioSender createdSender = createdSource.createAudioSender(createdProvider, distance);

            audioSource = createdSource;
            frameProvider = createdProvider;
            audioSender = createdSender;
            sourceWorldName = voiceWorld.getName();

            createdSender.onStop(() -> onSenderStopped(createdSender, createdProvider, createdSource));
            createdSender.start();
            if (paused) createdSender.pause();
            if (BNes.plugin.setting.DEBUG) {
                BNes.plugin.getLogger().info("[Audio] Started Plasmo Voice source for "
                        + render.getName() + " in " + sourceWorldName + " at "
                        + newLocation.getBlockX() + "," + newLocation.getBlockY() + ","
                        + newLocation.getBlockZ());
            }
        } catch (Exception exception) {
            disconnectLocked();
            logWarning("Unable to start Plasmo Voice audio source", exception);
        }
    }

    public void reconnect() {
        Location savedLocation;
        synchronized (this) {
            savedLocation = location == null ? null : location.clone();
        }
        if (savedLocation != null) updateLoc(savedLocation);
    }

    public void resetConnection() {
        Location savedLocation;
        synchronized (this) {
            savedLocation = location == null ? null : location.clone();
            clearSampleBuffer();
            disconnectLocked();
        }
        if (savedLocation != null) updateLoc(savedLocation);
    }

    public synchronized boolean channelLost() {
        return channelLostLocked();
    }

    public synchronized boolean activate() {
        return !channelLostLocked();
    }

    public BukkitRender getRender() {
        return render;
    }

    @Override
    public void play(short[] buffer, int length, int sampleRate, boolean stereo) {
        if (buffer == null || length <= 0) return;
        int channels = stereo ? 2 : 1;
        int frames = Math.min(length, buffer.length / channels);
        for (int i = 0; i < frames; i++) {
            int sample = buffer[i * channels];
            if (stereo) sample = (sample + buffer[i * channels + 1]) / 2;
            outputSample(sample);
        }
        flushFrame();
    }

    @Override
    public void stop() {
        pause();
    }

    @Override
    public void processEndOfFrame() {
        flushFrame();
        tryReconnect();
    }

    @Override
    public void close() {
        destroy();
    }

    private void tryReconnect() {
        if (paused || !voiceChatPlugin.isAvailable()) return;

        long now = System.nanoTime();
        synchronized (this) {
            if (!channelLostLocked() || location == null || now < nextReconnectNanos) return;
            nextReconnectNanos = now + RECONNECT_INTERVAL_NANOS;
        }
        reconnect();
    }

    private synchronized void onSenderStopped(
            AudioSender stoppedSender,
            StreamingFrameProvider stoppedProvider,
            ServerStaticSource stoppedSource
    ) {
        // stop() completes asynchronously. Never let an old sender callback tear down
        // a newer source that was already installed during a reconnect.
        if (audioSender != stoppedSender) return;

        audioSender = null;
        frameProvider = null;
        audioSource = null;
        sourceWorldName = null;
        stoppedProvider.close();
        removeSource(stoppedSource);
    }

    private boolean channelLostLocked() {
        return audioSource == null
                || audioSender == null
                || frameProvider == null
                || frameProvider.isClosed();
    }

    private void disconnectLocked() {
        AudioSender oldSender = audioSender;
        StreamingFrameProvider oldProvider = frameProvider;
        ServerStaticSource oldSource = audioSource;

        // Invalidate the fields before stop(), because its callback is asynchronous.
        audioSender = null;
        frameProvider = null;
        audioSource = null;
        sourceWorldName = null;

        if (oldSender != null) {
            try {
                oldSender.stop();
            } catch (RuntimeException exception) {
                logWarning("Unable to stop Plasmo Voice audio sender", exception);
            }
        }
        if (oldProvider != null) oldProvider.close();
        if (oldSource != null) removeSource(oldSource);
    }

    private void clearSampleBuffer() {
        synchronized (sampleBufferLock) {
            bufferedSamples = 0;
        }
    }

    private void removeSource(ServerStaticSource source) {
        try {
            source.remove();
        } catch (RuntimeException exception) {
            logWarning("Unable to remove Plasmo Voice audio source", exception);
        }
    }

    private void logWarning(String message, Throwable throwable) {
        if (throwable == null) {
            BNes.plugin.getLogger().warning("[Audio] " + message);
        } else {
            BNes.plugin.getLogger().warning("[Audio] " + message + ": " + throwable.getMessage());
        }
    }

    /**
     * A streaming provider for live emulator audio. Plasmo Voice's collection
     * providers append an end marker after each addSamples call, which is correct
     * for clips but stops a live sender after every frame. This provider keeps the
     * stream open, encodes PCM as Opus, and encrypts frames before handing them to
     * AudioSender.
     */
    private final class StreamingFrameProvider implements AudioFrameProvider, AutoCloseable {
        private final Queue<byte[]> encodedFrames = new ConcurrentLinkedQueue<>();
        private final AudioEncoder encoder;
        private final Encryption encryption;
        private volatile boolean closed;
        private long nextErrorLogNanos;

        private StreamingFrameProvider(PlasmoVoiceServer voiceServer) {
            encoder = voiceServer.createOpusEncoder(false);
            encryption = voiceServer.getDefaultEncryption();
        }

        private synchronized void addSamples(short[] samples) {
            if (closed) return;
            try {
                byte[] encodedFrame = encoder.encode(samples);
                byte[] encryptedFrame = encryption.encrypt(encodedFrame);

                // Bound latency. If the sender falls behind, old game audio is less
                // useful than current audio and must not accumulate indefinitely.
                while (encodedFrames.size() >= MAX_QUEUED_FRAMES) encodedFrames.poll();
                encodedFrames.offer(encryptedFrame);
            } catch (Exception exception) {
                long now = System.nanoTime();
                if (now >= nextErrorLogNanos) {
                    nextErrorLogNanos = now + TimeUnit.SECONDS.toNanos(5);
                    logWarning("Unable to encode Plasmo Voice frame", exception);
                }
            }
        }

        @Override
        public AudioFrameResult provide20ms() {
            if (closed) return AudioFrameResult.Finished.INSTANCE;
            // A Provided(null) result tells AudioSender to wait and try again; it does
            // not end the live stream.
            return new AudioFrameResult.Provided(encodedFrames.poll());
        }

        private void clear() {
            encodedFrames.clear();
        }

        private boolean isClosed() {
            return closed;
        }

        @Override
        public synchronized void close() {
            if (closed) return;
            closed = true;
            encodedFrames.clear();
            encoder.close();
        }
    }
}
