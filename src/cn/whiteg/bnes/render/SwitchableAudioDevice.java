package cn.whiteg.bnes.render;

import br.tiagohm.nestalgia.core.AudioDevice;

public final class SwitchableAudioDevice implements AudioDevice {
    private volatile AudioDevice delegate;

    public void setDelegate(AudioDevice next) {
        AudioDevice old = delegate;
        delegate = next;
        if (old != null && old != next) {
            try { old.close(); } catch (Exception ignored) { }
        }
    }

    @Override public void play(short[] buffer, int length, int sampleRate, boolean stereo) {
        AudioDevice current = delegate;
        if (current != null) current.play(buffer, length, sampleRate, stereo);
    }
    @Override public void stop() { AudioDevice current = delegate; if (current != null) current.stop(); }
    @Override public void pause() { AudioDevice current = delegate; if (current != null) current.pause(); }
    @Override public void processEndOfFrame() { AudioDevice current = delegate; if (current != null) current.processEndOfFrame(); }
    @Override public void close() { setDelegate(null); }
}
