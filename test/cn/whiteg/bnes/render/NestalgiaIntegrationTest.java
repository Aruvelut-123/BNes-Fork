package cn.whiteg.bnes.render;

import br.tiagohm.nestalgia.core.AudioDevice;
import br.tiagohm.nestalgia.core.Console;
import br.tiagohm.nestalgia.core.ControllerType;
import br.tiagohm.nestalgia.core.EmulationSettings;
import br.tiagohm.nestalgia.core.Emulator;
import br.tiagohm.nestalgia.core.RenderingDevice;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertTrue;

class NestalgiaIntegrationTest {
    @Test
    void loadsRomProducesVideoAndRoundTripsState() throws Exception {
        CountDownLatch frame = new CountDownLatch(1);
        RenderingDevice video = new RenderingDevice() {
            @Override public void updateFrame(int[] buffer, int width, int height) {
                if (buffer.length > 0 && width == 256 && height == 240) frame.countDown();
            }
            @Override public void render() { }
            @Override public void reset(boolean softReset) { }
            @Override public void close() { }
        };
        AudioDevice audio = new AudioDevice() {
            @Override public void play(short[] buffer, int length, int sampleRate, boolean stereo) { }
            @Override public void stop() { }
            @Override public void pause() { }
            @Override public void processEndOfFrame() { }
            @Override public void close() { }
        };
        EmulationSettings settings = new EmulationSettings();
        settings.port1.type = ControllerType.NES_CONTROLLER;
        var executor = Executors.newSingleThreadExecutor();
        Emulator emulator = new Emulator(new Console(settings), audio, video, new NoopKeyManager(), List.of(), executor);
        try {
            byte[] rom = Files.readAllBytes(Path.of("res", "non_card.nes"));
            assertTrue(emulator.load(rom, "non_card.nes", new byte[0]));
            assertTrue(frame.await(5, TimeUnit.SECONDS), "Nestalgia did not produce a 256x240 frame");
            byte[] state = emulator.saveState();
            assertTrue(state.length > 0, "Nestalgia returned an empty save state");
            emulator.restoreState(state);
        } finally {
            emulator.close();
            executor.shutdownNow();
        }
    }
}
